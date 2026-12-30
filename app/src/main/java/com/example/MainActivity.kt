package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.billing.BillingManager
import com.example.data.AppPreferences
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.RadarRepository
import com.example.data.TrafficReport
import com.example.ui.AuthScreen
import com.example.ui.ProximityAlertSound
import com.example.ui.RadarViewModel
import com.example.ui.components.AdMobBannerStrip
import com.example.ui.components.AppOpenAdManager
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.ProximityAlertPopup
import com.example.ui.components.ReportSheet
import com.example.ui.components.rememberIsOnline
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LiveFeedScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.RadarObrenovacTheme
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidMidnight
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        lifecycleScope.launch(Dispatchers.IO) {
            MobileAds.initialize(applicationContext) {}
        }
        setContent {
            RadarObrenovacTheme {
                RadarObrenovacApp()
            }
        }
    }
}

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    MAP(R.string.nav_map, Icons.Rounded.Map, Icons.Outlined.Map, "nav_tab_map"),
    LIVE(R.string.nav_live, Icons.Rounded.ListAlt, Icons.Outlined.ListAlt, "nav_tab_live"),
    CHAT(R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_tab_chat"),
    PROFILE(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_tab_profile")
}

@Composable
private fun RadarObrenovacApp() {
    val context = LocalContext.current
    val isOnline by rememberIsOnline(context)
    var offlineBannerDismissed by remember { mutableStateOf(false) }

    LaunchedEffect(isOnline) {
        if (isOnline) {
            offlineBannerDismissed = false
        }
    }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            // Key by uid so account switches cleanly tear down listeners & ViewModel state
            key(user.uid) {
                AuthenticatedRadarShell(
                    user = user,
                    onSignedOut = { currentUser = null }
                )
            }
        }

        OfflineNoticeBanner(
            visible = !isOnline && !offlineBannerDismissed,
            onDismiss = { offlineBannerDismissed = true },
            modifier = Modifier.zIndex(10f)
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun AuthenticatedRadarShell(
    user: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val appPrefs = remember(context) { AppPreferences(context) }
    var drivingPrefs by remember { mutableStateOf(appPrefs.load()) }
    val billingManager = remember(context) { BillingManager(context) }
    val premiumState by billingManager.state.collectAsStateWithLifecycle()
    val appOpenAdManager = remember(context, appPrefs) { AppOpenAdManager(context, appPrefs) }

    val viewModel: RadarViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RadarViewModel(
                    repository = RadarRepository(db),
                    currentUserId = user.uid,
                    currentUserName = user.displayName ?: user.email?.substringBefore('@') ?: "Vozač",
                    currentUserEmail = user.email,
                    currentUserPhotoUrl = user.photoUrl?.toString()
                )
            }
        }
    )

    val activeReportsState by viewModel.activeReportsState.collectAsStateWithLifecycle()
    val filteredReportsState by viewModel.filteredReportsState.collectAsStateWithLifecycle()
    val myReportsState by viewModel.myReportsState.collectAsStateWithLifecycle()
    val driverProfile by viewModel.driverProfileState.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedReport by viewModel.selectedReport.collectAsStateWithLifecycle()
    val userLocation by viewModel.userLocation.collectAsStateWithLifecycle()
    val hasGpsPermission by viewModel.hasGpsPermission.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val votingReportIds by viewModel.votingReportIds.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val onlineCount by viewModel.onlineCount.collectAsStateWithLifecycle()
    val otherDriverDots by viewModel.otherDriverDots.collectAsStateWithLifecycle()
    val isSendingChat by viewModel.isSendingChat.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val activeProximityAlert by viewModel.activeProximityAlert.collectAsStateWithLifecycle()

    LaunchedEffect(premiumState.isPremium) {
        if (premiumState.isPremium) {
            appOpenAdManager.clearAd()
        } else {
            appOpenAdManager.loadAd(isPremium = false)
        }
    }

    DisposableEffect(billingManager, lifecycleOwner, appOpenAdManager) {
        billingManager.startConnection()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> billingManager.refreshState()
                Lifecycle.Event.ON_START -> {
                    val activity = context.findActivity()
                    val isPremium = billingManager.state.value.isPremium
                    if (activity != null && !isPremium) {
                        appOpenAdManager.showAdIfAvailable(
                            activity = activity,
                            isPremium = false,
                            canShowNow = viewModel.activeProximityAlert.value == null
                        )
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            billingManager.destroy()
            appOpenAdManager.clearAd()
        }
    }

    LaunchedEffect(viewModel, drivingPrefs.proximityAlertsEnabled) {
        viewModel.setProximityAlertsEnabled(drivingPrefs.proximityAlertsEnabled)
    }

    // Keep screen awake while the app is open if enabled in Profile settings
    DisposableEffect(context, drivingPrefs.keepScreenOn) {
        val window = context.findActivity()?.window
        if (drivingPrefs.keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(viewModel, drivingPrefs.proximityAlertsEnabled, drivingPrefs.proximitySoundEnabled) {
        viewModel.proximitySoundTrigger.collect {
            if (drivingPrefs.proximityAlertsEnabled && drivingPrefs.proximitySoundEnabled) {
                ProximityAlertSound.playDiscreetChime(context)
            }
        }
    }

    // Auto-dismiss proximity popup after 10 seconds so drivers never have to reach for the screen
    LaunchedEffect(activeProximityAlert?.triggerId) {
        if (activeProximityAlert != null) {
            delay(10_000L)
            viewModel.dismissProximityAlert()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.MAP) }
    var showReportSheet by remember { mutableStateOf(false) }
    var editingReport by remember { mutableStateOf<TrafficReport?>(null) }
    var pendingMapCoords by remember { mutableStateOf<GeoPoint?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            if (msg.isNotBlank()) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Short
                )
            }
        }
    }

    // Back button returns secondary tabs back to Map
    BackHandler(enabled = currentTab != AppTab.MAP) {
        currentTab = AppTab.MAP
    }

    val fetchLocation: () -> Unit = remember(context, viewModel) {
        {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        viewModel.updateUserLocation(loc.latitude, loc.longitude)
                    } else {
                        fused.lastLocation.addOnSuccessListener { last ->
                            if (last != null) {
                                viewModel.updateUserLocation(last.latitude, last.longitude)
                            }
                        }
                    }
                }
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.updateGpsPermission(granted)
        if (granted) fetchLocation()
    }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val granted = fine || coarse
        viewModel.updateGpsPermission(granted)
        if (granted) fetchLocation()
    }

    // Foreground-only GPS updates adjusted by user's high-accuracy toggle; presence writes stay throttled to 2m in ViewModel
    DisposableEffect(context, lifecycleOwner, hasGpsPermission, drivingPrefs.highAccuracyGps) {
        if (!hasGpsPermission) {
            return@DisposableEffect onDispose {}
        }
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val request = if (drivingPrefs.highAccuracyGps) {
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
                .setMinUpdateIntervalMillis(2_000L)
                .setMinUpdateDistanceMeters(10f)
                .build()
        } else {
            LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 10_000L)
                .setMinUpdateIntervalMillis(5_000L)
                .setMinUpdateDistanceMeters(35f)
                .build()
        }
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                viewModel.updateUserLocation(loc.latitude, loc.longitude)
            }
        }

        fun startUpdates() {
            try {
                fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            } catch (_: SecurityException) {
                // Permission revoked while running
            }
        }

        fun stopUpdates() {
            fused.removeLocationUpdates(callback)
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startUpdates()
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> startUpdates()
                Lifecycle.Event.ON_PAUSE -> stopUpdates()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            stopUpdates()
        }
    }

    val requestLocationAction = {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            viewModel.updateGpsPermission(true)
            fetchLocation()
        } else {
            locationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isLandscapePhone = maxWidth > maxHeight && maxHeight < 600.dp
        val view = LocalView.current

        // Hide system navigation bar (Back, Home, Recents) in phone landscape for true fullscreen driving view;
        // edge swipe reveals them temporarily whenever needed.
        DisposableEffect(context, view, isLandscapePhone) {
            val window = context.findActivity()?.window
            val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isLandscapePhone) {
                controller?.hide(WindowInsetsCompat.Type.navigationBars())
            } else {
                controller?.show(WindowInsetsCompat.Type.navigationBars())
            }
            onDispose {
                if (isLandscapePhone) {
                    controller?.show(WindowInsetsCompat.Type.navigationBars())
                }
            }
        }

        Scaffold(
            containerColor = VoidMidnight,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useNavRail) 12.dp else 4.dp)
                ) { data ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateElevated,
                        contentColor = TextPrimary,
                        border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.45f)),
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("app_snackbar")
                    ) {
                        Text(
                            text = data.visuals.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                        )
                    }
                }
            },
            floatingActionButton = {
                if (currentTab != AppTab.PROFILE && currentTab != AppTab.CHAT) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingReport = null
                            pendingMapCoords = null
                            showReportSheet = true
                        },
                        containerColor = RadarCyan,
                        contentColor = VoidMidnight,
                        shape = RoundedCornerShape(18.dp),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AddAlert,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        text = {
                            Text(
                                text = stringResource(R.string.action_report),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier
                            .padding(bottom = if (currentTab == AppTab.MAP) 28.dp else 0.dp)
                            .testTag("fab_new_report")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        if (currentTab != AppTab.CHAT && !premiumState.isPremium) {
                            AdMobBannerStrip()
                        }
                        NavigationBar(
                            containerColor = SlateSurface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = VoidMidnight,
                                        selectedTextColor = RadarCyan,
                                        indicatorColor = RadarCyan,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                } else if (currentTab != AppTab.CHAT && !premiumState.isPremium) {
                    AdMobBannerStrip(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .zIndex(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(
                                if (isLandscapePhone) {
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                                } else {
                                    WindowInsets.navigationBars
                                }
                            )
                    ) {
                        Spacer(Modifier.weight(1f))
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VoidMidnight,
                                    selectedTextColor = RadarCyan,
                                    indicatorColor = RadarCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds()
                ) {
                    when (currentTab) {
                        AppTab.MAP -> MapScreen(
                            reportsState = filteredReportsState,
                            selectedFilter = selectedFilter,
                            selectedReport = selectedReport,
                            onlineCount = onlineCount,
                            nowMillis = nowMillis,
                            currentUserId = user.uid,
                            isAdmin = viewModel.isAdmin,
                            userLocation = userLocation,
                            driverDots = otherDriverDots,
                            pendingTapCoords = pendingMapCoords,
                            hasGpsPermission = hasGpsPermission,
                            votingReportIds = votingReportIds,
                            onSelectFilter = viewModel::selectFilter,
                            onSelectReport = viewModel::selectReport,
                            onMapTap = { tapped ->
                                if (selectedReport != null) {
                                    viewModel.selectReport(null)
                                } else {
                                    val gps = userLocation
                                    if (gps == null) {
                                        viewModel.emitMessage("Uključi GPS da bi prijavio lokaciju na mapi.")
                                        requestLocationAction()
                                    } else {
                                        val dist = ObrenovacGeo.distanceMeters(
                                            gps.lat,
                                            gps.lon,
                                            tapped.lat,
                                            tapped.lon
                                        )
                                        if (dist <= ObrenovacGeo.MAX_MAP_REPORT_DISTANCE_METERS) {
                                            editingReport = null
                                            pendingMapCoords = tapped
                                            showReportSheet = true
                                        } else {
                                            viewModel.emitMessage(
                                                "Previše daleko (${ObrenovacGeo.formatDistance(dist)}). Prijava na mapi je moguća do 500 m od tebe."
                                            )
                                        }
                                    }
                                }
                            },
                            onRequestLocation = requestLocationAction,
                            onVote = viewModel::voteOnReport,
                            onEditReport = { report ->
                                editingReport = report
                                pendingMapCoords = null
                                showReportSheet = true
                            },
                            onDeleteReport = viewModel::deleteReport
                        )

                        AppTab.LIVE -> LiveFeedScreen(
                            reportsState = filteredReportsState,
                            selectedFilter = selectedFilter,
                            currentUserId = user.uid,
                            isAdmin = viewModel.isAdmin,
                            isPremium = premiumState.isPremium,
                            userLocation = userLocation,
                            nowMillis = nowMillis,
                            votingReportIds = votingReportIds,
                            onSelectFilter = viewModel::selectFilter,
                            onVote = viewModel::voteOnReport,
                            onEditReport = { report ->
                                editingReport = report
                                pendingMapCoords = null
                                showReportSheet = true
                            },
                            onDeleteReport = viewModel::deleteReport,
                            onOpenNewReport = {
                                editingReport = null
                                pendingMapCoords = null
                                showReportSheet = true
                            },
                            onFocusOnMap = { report ->
                                viewModel.selectReport(report.id)
                                currentTab = AppTab.MAP
                            }
                        )

                        AppTab.CHAT -> ChatScreen(
                            messagesState = chatMessagesState,
                            onlineCount = onlineCount,
                            nowMillis = nowMillis,
                            currentUserId = user.uid,
                            isAdmin = viewModel.isAdmin,
                            isSending = isSendingChat,
                            onSendMessage = viewModel::sendChatMessage,
                            onDeleteMessage = viewModel::deleteChatMessage
                        )

                        AppTab.PROFILE -> ProfileScreen(
                            displayName = viewModel.currentUserName,
                            email = viewModel.currentUserEmail,
                            photoUrl = viewModel.currentUserPhotoUrl,
                            profile = driverProfile,
                            preferences = drivingPrefs,
                            premiumState = premiumState,
                            myReportsState = myReportsState,
                            onToggleKeepScreenOn = { enabled ->
                                appPrefs.setKeepScreenOn(enabled)
                                drivingPrefs = drivingPrefs.copy(keepScreenOn = enabled)
                            },
                            onToggleProximityAlerts = { enabled ->
                                appPrefs.setProximityAlertsEnabled(enabled)
                                drivingPrefs = drivingPrefs.copy(proximityAlertsEnabled = enabled)
                                viewModel.setProximityAlertsEnabled(enabled)
                            },
                            onToggleProximitySound = { enabled ->
                                appPrefs.setProximitySoundEnabled(enabled)
                                drivingPrefs = drivingPrefs.copy(proximitySoundEnabled = enabled)
                            },
                            onToggleHighAccuracyGps = { enabled ->
                                appPrefs.setHighAccuracyGps(enabled)
                                drivingPrefs = drivingPrefs.copy(highAccuracyGps = enabled)
                            },
                            onSubscribePremium = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    billingManager.launchPurchaseFlow(activity)
                                }
                            },
                            onManagePremium = {
                                BillingManager.openManageSubscription(context)
                            },
                            onInviteFriends = {
                                val shareText = context.getString(R.string.invite_share_text)
                                val chooserTitle = context.getString(R.string.invite_chooser_title)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
                            },
                            onMarkReportCleared = viewModel::markClearedByOwner,
                            onDeleteReport = viewModel::deleteReport,
                            onSignOut = {
                                scope.launch {
                                    withContext(NonCancellable) {
                                        viewModel.clearPresenceBeforeSignOut()
                                    }
                                    signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onSignOutComplete = onSignedOut
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        ProximityAlertPopup(
            alert = activeProximityAlert,
            onShowOnMap = { reportId ->
                viewModel.dismissProximityAlert()
                viewModel.selectReport(reportId)
                currentTab = AppTab.MAP
            },
            onDismiss = viewModel::dismissProximityAlert
        )
    }

    if (showReportSheet) {
        val currentEditing = editingReport
        val currentTargetCoords = pendingMapCoords
        ReportSheet(
            editingReport = currentEditing,
            userLocation = userLocation,
            targetCoords = currentTargetCoords,
            isSubmitting = isSubmitting,
            onDismiss = {
                showReportSheet = false
                editingReport = null
                pendingMapCoords = null
            },
            onSubmit = { type, zone, direction, note, speedLimit, useGps, customCoords ->
                if (currentEditing == null) {
                    viewModel.createReport(
                        type = type,
                        zone = zone,
                        direction = direction,
                        note = note,
                        speedLimit = speedLimit,
                        useGpsCoords = useGps,
                        customCoords = customCoords,
                        onSuccess = {
                            showReportSheet = false
                            editingReport = null
                            pendingMapCoords = null
                            currentTab = AppTab.MAP
                        }
                    )
                } else {
                    viewModel.updateReport(
                        reportId = currentEditing.id,
                        type = type,
                        zone = zone,
                        direction = direction,
                        note = note,
                        speedLimit = speedLimit,
                        onSuccess = {
                            showReportSheet = false
                            editingReport = null
                            pendingMapCoords = null
                        }
                    )
                }
            }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
