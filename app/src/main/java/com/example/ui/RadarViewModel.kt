package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ADMIN_EMAIL
import com.example.data.ChatMessage
import com.example.data.DriverProfile
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.PresenceSnapshot
import com.example.data.RadarRepository
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.data.UiState
import com.example.data.VoteType
import com.example.data.firstNameOnly
import com.example.data.friendlySerbianFirestoreError
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class RadarViewModel(
    private val repository: RadarRepository,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String?,
    val currentUserPhotoUrl: String?
) : ViewModel() {

    val isAdmin: Boolean = currentUserEmail?.equals(ADMIN_EMAIL, ignoreCase = true) == true
    private var sentInitialLocationHeartbeat = false

    private val _selectedFilter = MutableStateFlow<ReportType?>(null)
    val selectedFilter: StateFlow<ReportType?> = _selectedFilter.asStateFlow()

    private val _selectedReportId = MutableStateFlow<String?>(null)
    val selectedReportId: StateFlow<String?> = _selectedReportId.asStateFlow()

    private val _userLocation = MutableStateFlow<GeoPoint?>(null)
    val userLocation: StateFlow<GeoPoint?> = _userLocation.asStateFlow()

    // Real GPS fix only when physically inside Obrenovac (never the fallback center pin)
    private val _realUserLocation = MutableStateFlow<GeoPoint?>(null)

    private val _proximityAlertsEnabled = MutableStateFlow(true)
    private val alertedReportIds = mutableSetOf<String>()
    private val knownReportIds = mutableSetOf<String>()
    private var hasInitialReportSnapshot = false

    private val _activeProximityAlert = MutableStateFlow<ProximityAlertEvent?>(null)
    val activeProximityAlert: StateFlow<ProximityAlertEvent?> = _activeProximityAlert.asStateFlow()

    private val _proximitySoundTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val proximitySoundTrigger: SharedFlow<Unit> = _proximitySoundTrigger.asSharedFlow()

    private val _hasGpsPermission = MutableStateFlow(false)
    val hasGpsPermission: StateFlow<Boolean> = _hasGpsPermission.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _votingReportIds = MutableStateFlow<Set<String>>(emptySet())
    val votingReportIds: StateFlow<Set<String>> = _votingReportIds.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isSendingChat = MutableStateFlow(false)
    val isSendingChat: StateFlow<Boolean> = _isSendingChat.asStateFlow()

    // Ticks every 15s so expired reports (>2h) & chat messages (>30 min) vanish live and countdowns update
    val nowMillis: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(UI_TICK_MILLIS)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = System.currentTimeMillis()
    )

    // Refreshes Firestore query cutoffs every 2 minutes so long sessions stay inside rule windows
    private val queryWindowTick = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(WINDOW_REFRESH_MILLIS)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rawActiveReportsState: StateFlow<UiState<List<TrafficReport>>> =
        queryWindowTick
            .flatMapLatest { now ->
                repository.observeActiveReports(
                    currentUserId = currentUserId,
                    sinceMs = now - RadarRepository.REPORT_TTL_MILLIS
                )
                    .map<List<TrafficReport>, UiState<List<TrafficReport>>> { UiState.Success(it) }
                    .retryWhen { error, attempt ->
                        if (isPermissionDenied(error) && attempt < LOGIN_RETRY_ATTEMPTS) {
                            delay(LOGIN_RETRY_DELAY_MILLIS)
                            true
                        } else {
                            false
                        }
                    }
                    .catch { error ->
                        val firestoreError = findFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing active reports", rootError)
                        emit(UiState.Error(friendlySerbianFirestoreError(rootError)))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val activeReportsState: StateFlow<UiState<List<TrafficReport>>> =
        combine(rawActiveReportsState, nowMillis) { state, now ->
            when (state) {
                is UiState.Success -> {
                    val fresh = state.data.filter { report ->
                        val ts = report.createdAt?.toDate()?.time ?: now
                        now - ts < RadarRepository.REPORT_TTL_MILLIS
                    }
                    UiState.Success(fresh)
                }
                else -> state
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val filteredReportsState: StateFlow<UiState<List<TrafficReport>>> =
        combine(activeReportsState, _selectedFilter) { state, filter ->
            when (state) {
                is UiState.Success -> {
                    val filtered = if (filter == null) state.data
                    else state.data.filter { it.reportType == filter }
                    UiState.Success(filtered)
                }
                else -> state
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val myReportsState: StateFlow<UiState<List<TrafficReport>>> =
        repository.observeMyReports(currentUserId)
            .map<List<TrafficReport>, UiState<List<TrafficReport>>> { UiState.Success(it) }
            .retryWhen { error, attempt ->
                if (isPermissionDenied(error) && attempt < LOGIN_RETRY_ATTEMPTS) {
                    delay(LOGIN_RETRY_DELAY_MILLIS)
                    true
                } else {
                    false
                }
            }
            .catch { error ->
                val firestoreError = findFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing user reports", rootError)
                emit(UiState.Error(friendlySerbianFirestoreError(rootError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val driverProfileState: StateFlow<DriverProfile?> =
        repository.observeDriverProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing driver profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val selectedReport: StateFlow<TrafficReport?> =
        combine(activeReportsState, _selectedReportId) { state, id ->
            if (id == null || state !is UiState.Success) null
            else state.data.firstOrNull { it.id == id }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val rawChatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        queryWindowTick
            .flatMapLatest { now ->
                repository.observeChatMessages(
                    currentUserId = currentUserId,
                    sinceMs = now - RadarRepository.CHAT_TTL_MILLIS
                )
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .retryWhen { error, attempt ->
                        if (isPermissionDenied(error) && attempt < LOGIN_RETRY_ATTEMPTS) {
                            delay(LOGIN_RETRY_DELAY_MILLIS)
                            true
                        } else {
                            false
                        }
                    }
                    .catch { error ->
                        val firestoreError = findFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing chat messages", rootError)
                        emit(UiState.Error(friendlySerbianFirestoreError(rootError)))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val chatMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(rawChatMessagesState, nowMillis) { state, now ->
            when (state) {
                is UiState.Success -> {
                    val fresh = state.data.filter { msg ->
                        val ts = msg.createdAt?.toDate()?.time ?: now
                        now - ts < RadarRepository.CHAT_TTL_MILLIS
                    }
                    UiState.Success(fresh)
                }
                else -> state
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    private val presenceState: StateFlow<PresenceSnapshot> =
        queryWindowTick
            .flatMapLatest { now ->
                repository.observePresence(
                    currentUserId = currentUserId,
                    sinceMs = now - RadarRepository.PRESENCE_WINDOW_MILLIS
                )
                    .retryWhen { error, attempt ->
                        if (isPermissionDenied(error) && attempt < LOGIN_RETRY_ATTEMPTS) {
                            delay(LOGIN_RETRY_DELAY_MILLIS)
                            true
                        } else {
                            false
                        }
                    }
                    .catch { error ->
                        val firestoreError = findFirestoreException(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing presence", firestoreError ?: error)
                        emit(PresenceSnapshot())
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = PresenceSnapshot()
            )

    val onlineCount: StateFlow<Int> = presenceState
        .map { it.onlineCount }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 1
        )

    val otherDriverDots: StateFlow<List<GeoPoint>> = presenceState
        .map { it.otherDriverDots }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch {
            val res = repository.ensureDriverProfile(
                displayName = currentUserName,
                email = currentUserEmail,
                photoUrl = currentUserPhotoUrl
            )
            if (res.exceptionOrNull()?.let(::isPermissionDenied) == true) {
                delay(LOGIN_RETRY_DELAY_MILLIS)
                repository.ensureDriverProfile(
                    displayName = currentUserName,
                    email = currentUserEmail,
                    photoUrl = currentUserPhotoUrl
                )
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val res = repository.sendPresenceHeartbeat(_userLocation.value)
                if (res.exceptionOrNull()?.let(::isPermissionDenied) == true) {
                    delay(LOGIN_RETRY_DELAY_MILLIS)
                    repository.sendPresenceHeartbeat(_userLocation.value)
                }
                delay(HEARTBEAT_INTERVAL_MILLIS)
            }
        }
        // Watch active reports + real GPS position for foreground 500m proximity alerts
        viewModelScope.launch {
            combine(activeReportsState, _realUserLocation, _proximityAlertsEnabled) { state, gps, enabled ->
                Triple(state, gps, enabled)
            }.collect { (state, gps, enabled) ->
                if (state is UiState.Success) {
                    evaluateProximityAlerts(state.data, gps, enabled)
                }
            }
        }
    }

    fun setProximityAlertsEnabled(enabled: Boolean) {
        _proximityAlertsEnabled.value = enabled
        if (!enabled) {
            _activeProximityAlert.value = null
        }
    }

    fun dismissProximityAlert() {
        _activeProximityAlert.value = null
    }

    private fun evaluateProximityAlerts(
        reports: List<TrafficReport>,
        gps: GeoPoint?,
        enabled: Boolean
    ) {
        val activeIds = reports.mapTo(mutableSetOf()) { it.id }
        alertedReportIds.retainAll(activeIds)

        if (!enabled) {
            knownReportIds.clear()
            knownReportIds.addAll(activeIds)
            hasInitialReportSnapshot = true
            return
        }

        if (gps == null) {
            knownReportIds.addAll(activeIds)
            hasInitialReportSnapshot = true
            return
        }

        // Allow re-alerting if driver leaves beyond hysteresis threshold (650m) and returns inside 500m
        for (report in reports) {
            if (report.id in alertedReportIds) {
                val dist = ObrenovacGeo.distanceMeters(gps.lat, gps.lon, report.latitude, report.longitude)
                if (dist > ObrenovacGeo.ALERT_EXIT_DISTANCE_METERS) {
                    alertedReportIds.remove(report.id)
                }
            }
        }

        val currentAlertId = _activeProximityAlert.value?.report?.id
        if (currentAlertId != null && currentAlertId !in activeIds) {
            _activeProximityAlert.value = null
        }

        val closestCandidate = reports
            .asSequence()
            .filter { it.id.isNotBlank() && it.userId != currentUserId && it.id !in alertedReportIds }
            .map { report ->
                val dist = ObrenovacGeo.distanceMeters(gps.lat, gps.lon, report.latitude, report.longitude)
                report to dist
            }
            .filter { (_, dist) -> dist <= ObrenovacGeo.MAX_ALERT_DISTANCE_METERS }
            .minByOrNull { (_, dist) -> dist }

        if (closestCandidate != null) {
            val (report, dist) = closestCandidate
            val isNew = hasInitialReportSnapshot && report.id !in knownReportIds
            alertedReportIds.add(report.id)
            _activeProximityAlert.value = ProximityAlertEvent(
                report = report,
                distanceMeters = dist,
                isNewReport = isNew
            )
            _proximitySoundTrigger.tryEmit(Unit)
        }

        knownReportIds.clear()
        knownReportIds.addAll(activeIds)
        hasInitialReportSnapshot = true
    }

    fun selectFilter(filter: ReportType?) {
        _selectedFilter.value = filter
    }

    fun selectReport(reportId: String?) {
        _selectedReportId.value = reportId
    }

    fun updateGpsPermission(granted: Boolean) {
        _hasGpsPermission.value = granted
    }

    fun updateUserLocation(lat: Double, lon: Double) {
        val inside = ObrenovacGeo.isInsideRegion(lat, lon)
        val next = if (inside) {
            val real = GeoPoint(lat, lon)
            _realUserLocation.value = real
            real
        } else {
            // Keep marker focused on Obrenovac center if emulator is placed outside Serbia
            GeoPoint(ObrenovacGeo.CENTER_LAT, ObrenovacGeo.CENTER_LON)
        }
        _userLocation.value = next
        if (!sentInitialLocationHeartbeat) {
            sentInitialLocationHeartbeat = true
            viewModelScope.launch {
                repository.sendPresenceHeartbeat(next)
            }
        }
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    fun createReport(
        type: ReportType,
        zone: String,
        direction: String,
        note: String,
        speedLimit: Int,
        useGpsCoords: Boolean,
        customCoords: GeoPoint? = null,
        onSuccess: (String) -> Unit
    ) {
        if (_isSubmitting.value) return
        val gps = _userLocation.value
        val coords = if (customCoords != null) {
            if (gps == null) {
                _events.tryEmit("Uključi GPS da bi prijavio tačnu lokaciju na mapi.")
                return
            }
            val dist = ObrenovacGeo.distanceMeters(
                gps.lat,
                gps.lon,
                customCoords.lat,
                customCoords.lon
            )
            if (dist > ObrenovacGeo.MAX_MAP_REPORT_DISTANCE_METERS) {
                _events.tryEmit("Na mapi možeš prijaviti samo do 500 m od svoje lokacije.")
                return
            }
            customCoords
        } else if (useGpsCoords && gps != null && ObrenovacGeo.isInsideRegion(gps.lat, gps.lon)) {
            gps
        } else {
            val zoneInfo = ObrenovacGeo.nearestZone(
                gps?.lat ?: ObrenovacGeo.CENTER_LAT,
                gps?.lon ?: ObrenovacGeo.CENTER_LON
            )
            // Slight deterministic jitter when multiple reports share same zone center so pins stay tappable
            val hash = ((System.currentTimeMillis() % 1000L) - 500L) / 1000.0
            GeoPoint(
                lat = zoneInfo.lat + hash * 0.004,
                lon = zoneInfo.lon + hash * 0.006
            )
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createReport(
                reporterName = firstNameOnly(currentUserName),
                type = type,
                zone = zone,
                direction = direction,
                note = note,
                speedLimit = speedLimit,
                latitude = coords.lat,
                longitude = coords.lon
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { newId ->
                    _selectedReportId.value = newId
                    _events.tryEmit("Prijava je uspešno objavljena (važi 2h)!")
                    onSuccess(newId)
                },
                onFailure = { err ->
                    _events.tryEmit(friendlySerbianFirestoreError(err))
                }
            )
        }
    }

    fun updateReport(
        reportId: String,
        type: ReportType,
        zone: String,
        direction: String,
        note: String,
        speedLimit: Int,
        onSuccess: () -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateReport(
                reportId = reportId,
                type = type,
                zone = zone,
                direction = direction,
                note = note,
                speedLimit = speedLimit
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Izmena prijave je sačuvana.")
                    onSuccess()
                },
                onFailure = { err ->
                    _events.tryEmit(friendlySerbianFirestoreError(err))
                }
            )
        }
    }

    fun voteOnReport(reportId: String, voteType: VoteType) {
        if (reportId in _votingReportIds.value) return
        viewModelScope.launch {
            _votingReportIds.value = _votingReportIds.value + reportId
            val result = repository.voteOnReport(reportId, voteType)
            _votingReportIds.value = _votingReportIds.value - reportId
            result.fold(
                onSuccess = { outcome ->
                    val message = when (outcome) {
                        RadarRepository.VoteOutcome.CONFIRMED -> "Hvala! Potvrdio si da je prijava i dalje aktivna."
                        RadarRepository.VoteOutcome.MARKED_CLEARED -> "Zabeleženo — još potvrda i prijava se uklanja."
                        RadarRepository.VoteOutcome.AUTO_CLEARED -> "Prijava je uklonjena jer je više vozača potvrdilo da je put čist."
                        RadarRepository.VoteOutcome.ALREADY_VOTED -> "Već si glasao za ovu prijavu."
                        RadarRepository.VoteOutcome.ALREADY_CLEARED -> "Ova prijava je već uklonjena."
                        RadarRepository.VoteOutcome.NOT_FOUND -> "Prijava više nije dostupna."
                    }
                    if (outcome == RadarRepository.VoteOutcome.AUTO_CLEARED && _selectedReportId.value == reportId) {
                        _selectedReportId.value = null
                    }
                    _events.tryEmit(message)
                },
                onFailure = { err ->
                    _events.tryEmit(friendlySerbianFirestoreError(err))
                }
            )
        }
    }

    fun markClearedByOwner(reportId: String) {
        viewModelScope.launch {
            val result = repository.markReportClearedByOwner(reportId)
            result.fold(
                onSuccess = {
                    if (_selectedReportId.value == reportId) _selectedReportId.value = null
                    _events.tryEmit("Prijava je označena kao završena.")
                },
                onFailure = { err ->
                    _events.tryEmit(friendlySerbianFirestoreError(err))
                }
            )
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            val result = repository.deleteReport(reportId)
            result.fold(
                onSuccess = {
                    if (_selectedReportId.value == reportId) _selectedReportId.value = null
                    _events.tryEmit("Prijava je obrisana.")
                },
                onFailure = { err ->
                    _events.tryEmit(friendlySerbianFirestoreError(err))
                }
            )
        }
    }

    fun sendChatMessage(text: String, onSuccess: () -> Unit) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _isSendingChat.value) return
        viewModelScope.launch {
            _isSendingChat.value = true
            val result = repository.sendChatMessage(
                senderName = firstNameOnly(currentUserName),
                text = trimmed
            )
            _isSendingChat.value = false
            result.fold(
                onSuccess = { onSuccess() },
                onFailure = { err -> _events.tryEmit(friendlySerbianFirestoreError(err)) }
            )
        }
    }

    fun deleteChatMessage(messageId: String) {
        viewModelScope.launch {
            val result = repository.deleteChatMessage(messageId)
            result.onFailure { err ->
                _events.tryEmit(friendlySerbianFirestoreError(err))
            }
        }
    }

    suspend fun clearPresenceBeforeSignOut() {
        repository.clearPresence()
    }

    private fun findFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun isPermissionDenied(error: Throwable): Boolean =
        findFirestoreException(error)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED

    private companion object {
        const val TAG = "RadarVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val UI_TICK_MILLIS = 15_000L
        const val HEARTBEAT_INTERVAL_MILLIS = 120_000L
        const val WINDOW_REFRESH_MILLIS = 2L * 60_000L
        const val LOGIN_RETRY_ATTEMPTS = 2L
        const val LOGIN_RETRY_DELAY_MILLIS = 1_200L
    }
}
