package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.round

class RadarRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Moraš biti prijavljen putem Google naloga.")
        }
        return uid
    }

    // Real-time stream of ACTIVE reports in Obrenovac from the last 2 hours (single-field query, no composite index)
    fun observeActiveReports(currentUserId: String, sinceMs: Long): Flow<List<TrafficReport>> = flow {
        require(currentUserId.isNotBlank()) { "Nedostaje korisnički ID." }
        val cutoff = Timestamp(Date(sinceMs))
        emitAll(
            db.collection(COLLECTION_REPORTS)
                .whereGreaterThanOrEqualTo("createdAt", cutoff)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrafficReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .filter { it.reportStatus == ReportStatus.ACTIVE }
                        .sortedByDescending { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COLLECTION_REPORTS)
                    }
                    throw error
                }
        )
    }

    // Real-time stream of the signed-in driver's own reports (aligned with allow list rule)
    fun observeMyReports(currentUserId: String): Flow<List<TrafficReport>> = flow {
        require(currentUserId.isNotBlank()) { "Nedostaje korisnički ID." }
        emitAll(
            db.collection(COLLECTION_REPORTS)
                .whereEqualTo("userId", currentUserId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrafficReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COLLECTION_REPORTS)
                    }
                    throw error
                }
        )
    }

    fun observeDriverProfile(userId: String): Flow<DriverProfile?> = flow {
        require(userId.isNotBlank()) { "Nedostaje korisnički ID." }
        val path = "$COLLECTION_USERS/$userId"
        emitAll(
            db.collection(COLLECTION_USERS).document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            DriverProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureDriverProfile(
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Unit> {
        var path = COLLECTION_USERS
        return try {
            val uid = requireUserId()
            val docRef = db.collection(COLLECTION_USERS).document(uid)
            path = docRef.path
            val safeName = displayName.trim().ifBlank { "Vozač Obrenovac" }.take(60)
            val safeEmail = email?.trim()?.take(120)
            val safePhoto = photoUrl?.trim()?.take(500)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "preferredZone" to "Centar",
                    "reportsSubmitted" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createReport(
        reporterName: String,
        type: ReportType,
        zone: String,
        direction: String,
        note: String,
        speedLimit: Int,
        latitude: Double,
        longitude: Double
    ): Result<String> {
        var docPath = COLLECTION_REPORTS
        return try {
            val uid = requireUserId()
            val safeZone = zone.trim().take(100)
            require(safeZone.length >= 2) { "Upiši ulicu, broj ili ugao u Obrenovcu." }
            val safeName = reporterName.trim().ifBlank { "Vozač" }.take(60)
            val safeDirection = direction.trim().ifBlank { "Oba smera" }.take(40)
            val safeNote = note.trim().take(200)
            val safeSpeed = if (type.supportsSpeedLimit) speedLimit.coerceIn(0, 150) else 0
            val clamped = ObrenovacGeo.clampToObrenovac(latitude, longitude)

            val docRef = db.collection(COLLECTION_REPORTS).document()
            docPath = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "reporterName" to safeName,
                "type" to type.name,
                "zone" to safeZone,
                "direction" to safeDirection,
                "note" to safeNote,
                "speedLimit" to safeSpeed.toLong(),
                "latitude" to clamped.lat,
                "longitude" to clamped.lon,
                "status" to ReportStatus.ACTIVE.name,
                "confirmCount" to 1L,
                "clearedCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            docRef.set(payload).await()

            // Best-effort increment user stats counter
            val userRef = db.collection(COLLECTION_USERS).document(uid)
            try {
                userRef.update(
                    mapOf(
                        "reportsSubmitted" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (_: Exception) {
                // Non-fatal if profile doc is not yet created
            }

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateReport(
        reportId: String,
        type: ReportType,
        zone: String,
        direction: String,
        note: String,
        speedLimit: Int
    ): Result<Unit> {
        var docPath = "$COLLECTION_REPORTS/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "Nedostaje ID prijave." }
            val safeZone = zone.trim().take(100)
            require(safeZone.length >= 2) { "Upiši ulicu, broj ili ugao u Obrenovcu." }
            val safeDirection = direction.trim().ifBlank { "Oba smera" }.take(40)
            val safeNote = note.trim().take(200)
            val safeSpeed = if (type.supportsSpeedLimit) speedLimit.coerceIn(0, 150) else 0

            val docRef = db.collection(COLLECTION_REPORTS).document(reportId)
            docPath = docRef.path

            docRef.update(
                mapOf(
                    "type" to type.name,
                    "zone" to safeZone,
                    "direction" to safeDirection,
                    "note" to safeNote,
                    "speedLimit" to safeSpeed.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markReportClearedByOwner(reportId: String): Result<Unit> {
        var docPath = "$COLLECTION_REPORTS/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "Nedostaje ID prijave." }
            val docRef = db.collection(COLLECTION_REPORTS).document(reportId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to ReportStatus.CLEARED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> {
        var docPath = "$COLLECTION_REPORTS/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "Nedostaje ID prijave." }
            val docRef = db.collection(COLLECTION_REPORTS).document(reportId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Atomic transaction: creates /reports/{id}/votes/{uid} AND increments report counter
    suspend fun voteOnReport(reportId: String, voteType: VoteType): Result<VoteOutcome> {
        var docPath = "$COLLECTION_REPORTS/$reportId"
        return try {
            val uid = requireUserId()
            require(reportId.isNotBlank()) { "Nedostaje ID prijave." }

            val reportRef = db.collection(COLLECTION_REPORTS).document(reportId)
            val voteRef = reportRef.collection(SUBCOLLECTION_VOTES).document(uid)
            docPath = reportRef.path

            val outcome = db.runTransaction { tx ->
                val reportSnap = tx.get(reportRef)
                if (!reportSnap.exists()) {
                    return@runTransaction VoteOutcome.NOT_FOUND
                }
                val currentStatus = reportSnap.getString("status") ?: ReportStatus.ACTIVE.name
                if (currentStatus != ReportStatus.ACTIVE.name) {
                    return@runTransaction VoteOutcome.ALREADY_CLEARED
                }
                val voteSnap = tx.get(voteRef)
                if (voteSnap.exists()) {
                    return@runTransaction VoteOutcome.ALREADY_VOTED
                }

                val currentConfirms = reportSnap.getLong("confirmCount") ?: 0L
                val currentClears = reportSnap.getLong("clearedCount") ?: 0L

                tx.set(
                    voteRef,
                    mapOf(
                        "userId" to uid,
                        "voteType" to voteType.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                when (voteType) {
                    VoteType.CONFIRM -> {
                        tx.update(
                            reportRef,
                            mapOf(
                                "confirmCount" to currentConfirms + 1L,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        VoteOutcome.CONFIRMED
                    }

                    VoteType.CLEAR -> {
                        val nextClears = currentClears + 1L
                        val nextStatus = if (nextClears >= AUTO_CLEAR_THRESHOLD) {
                            ReportStatus.CLEARED.name
                        } else {
                            ReportStatus.ACTIVE.name
                        }
                        tx.update(
                            reportRef,
                            mapOf(
                                "clearedCount" to nextClears,
                                "status" to nextStatus,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (nextStatus == ReportStatus.CLEARED.name) {
                            VoteOutcome.AUTO_CLEARED
                        } else {
                            VoteOutcome.MARKED_CLEARED
                        }
                    }
                }
            }.await()

            Result.success(outcome)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // Real-time stream of recent text-only chat messages (last 30 minutes)
    fun observeChatMessages(currentUserId: String, sinceMs: Long): Flow<List<ChatMessage>> = flow {
        require(currentUserId.isNotBlank()) { "Nedostaje korisnički ID." }
        val cutoff = Timestamp(Date(sinceMs))
        emitAll(
            db.collection(COLLECTION_CHAT)
                .whereGreaterThanOrEqualTo("createdAt", cutoff)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COLLECTION_CHAT)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChatMessage(senderName: String, text: String): Result<Unit> {
        var docPath = COLLECTION_CHAT
        return try {
            val uid = requireUserId()
            val safeName = senderName.trim().ifBlank { "Vozač" }.take(60)
            val safeText = text.trim().take(MAX_CHAT_LENGTH)
            require(safeText.isNotEmpty()) { "Poruka ne može biti prazna." }
            val docRef = db.collection(COLLECTION_CHAT).document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "senderName" to safeName,
                    "text" to safeText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChatMessage(messageId: String): Result<Unit> {
        var docPath = "$COLLECTION_CHAT/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Nedostaje ID poruke." }
            val docRef = db.collection(COLLECTION_CHAT).document(messageId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // Single listener for live online count + anonymous approximate driver dots (no PII)
    fun observePresence(currentUserId: String, sinceMs: Long): Flow<PresenceSnapshot> = flow {
        require(currentUserId.isNotBlank()) { "Nedostaje korisnički ID." }
        val cutoff = Timestamp(Date(sinceMs))
        emitAll(
            db.collection(COLLECTION_PRESENCE)
                .whereGreaterThanOrEqualTo("lastSeenAt", cutoff)
                .snapshots()
                .map { snapshot ->
                    val dots = snapshot.documents.mapNotNull { doc ->
                        if (doc.id == currentUserId) return@mapNotNull null
                        val lat = (doc.get("lat") as? Number)?.toDouble() ?: return@mapNotNull null
                        val lon = (doc.get("lon") as? Number)?.toDouble() ?: return@mapNotNull null
                        if (!ObrenovacGeo.isInsideRegion(lat, lon)) return@mapNotNull null
                        GeoPoint(lat, lon)
                    }
                    PresenceSnapshot(
                        onlineCount = snapshot.size().coerceAtLeast(1),
                        otherDriverDots = dots
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == currentUserId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, COLLECTION_PRESENCE)
                    }
                    throw error
                }
        )
    }

    suspend fun sendPresenceHeartbeat(location: GeoPoint? = null): Result<Unit> {
        var docPath = COLLECTION_PRESENCE
        return try {
            val uid = requireUserId()
            val docRef = db.collection(COLLECTION_PRESENCE).document(uid)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "lastSeenAt" to FieldValue.serverTimestamp()
            )
            if (location != null && ObrenovacGeo.isInsideRegion(location.lat, location.lon)) {
                // Round to 3 decimal places (~80–110 m) for discreet presence without exposing exact addresses
                payload["lat"] = round(location.lat * 1000.0) / 1000.0
                payload["lon"] = round(location.lon * 1000.0) / 1000.0
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearPresence() {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection(COLLECTION_PRESENCE).document(uid).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup on sign-out
        }
    }

    enum class VoteOutcome {
        CONFIRMED,
        MARKED_CLEARED,
        AUTO_CLEARED,
        ALREADY_VOTED,
        ALREADY_CLEARED,
        NOT_FOUND
    }

    companion object {
        const val COLLECTION_REPORTS = "reports"
        const val SUBCOLLECTION_VOTES = "votes"
        const val COLLECTION_USERS = "users"
        const val COLLECTION_CHAT = "chat_messages"
        const val COLLECTION_PRESENCE = "presence"
        const val AUTO_CLEAR_THRESHOLD = 3L
        const val REPORT_TTL_MILLIS = 2L * 60L * 60L * 1000L
        const val CHAT_TTL_MILLIS = 30L * 60L * 1000L
        const val PRESENCE_WINDOW_MILLIS = 5L * 60L * 1000L
        const val MAX_CHAT_LENGTH = 300
    }
}
