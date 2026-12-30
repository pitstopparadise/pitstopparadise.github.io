package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GeoPoint
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.data.UiState
import com.example.data.VoteType
import com.example.ui.components.FilterChipsRow
import com.example.ui.components.MapController
import com.example.ui.components.ObrenovacRadarMap
import com.example.ui.components.SelectedMapReportBanner
import com.example.ui.theme.ClearEmerald
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoidMidnight

@Composable
fun MapScreen(
    reportsState: UiState<List<TrafficReport>>,
    selectedFilter: ReportType?,
    selectedReport: TrafficReport?,
    onlineCount: Int,
    nowMillis: Long,
    currentUserId: String,
    isAdmin: Boolean = false,
    userLocation: GeoPoint?,
    driverDots: List<GeoPoint> = emptyList(),
    pendingTapCoords: GeoPoint?,
    hasGpsPermission: Boolean,
    votingReportIds: Set<String>,
    onSelectFilter: (ReportType?) -> Unit,
    onSelectReport: (String?) -> Unit,
    onMapTap: (GeoPoint) -> Unit,
    onRequestLocation: () -> Unit,
    onVote: (String, VoteType) -> Unit,
    onEditReport: (TrafficReport) -> Unit,
    onDeleteReport: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    var showHintBalloon by remember {
        mutableStateOf(!prefs.getBoolean(KEY_MAP_HINT_DISMISSED, false))
    }
    val mapController = remember { MapController() }
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    var isFollowingUser by remember { mutableStateOf(true) }

    LaunchedEffect(selectedReport?.id) {
        if (selectedReport != null) {
            isFollowingUser = false
        }
    }

    LaunchedEffect(userLocation, isFollowingUser, selectedReport?.id) {
        val gps = userLocation ?: return@LaunchedEffect
        if (isFollowingUser && selectedReport == null) {
            mapController.followTo(gps)
        }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        // 1. Full-bleed dark-mode OpenStreetMap (strictly North-up, every street & house number)
        ObrenovacRadarMap(
            reports = reports,
            selectedReportId = selectedReport?.id,
            userLocation = userLocation,
            pendingTapCoords = pendingTapCoords,
            driverDots = driverDots,
            controller = mapController,
            onSelectReport = { report ->
                if (report != null) {
                    isFollowingUser = false
                }
                onSelectReport(report?.id)
            },
            onMapTap = onMapTap,
            onUserDraggedMap = {
                isFollowingUser = false
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Top floating tactical HUD header + filter chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SlateSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RadarCyan.copy(alpha = 0.14f))
                            .border(1.dp, RadarCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = RadarCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ClearEmerald)
                            )
                            Spacer(Modifier.width(6.dp))
                            val onlineSuffix = " • ${formatOnlineUsers(onlineCount)}"
                            val countText = when (reportsState) {
                                is UiState.Loading -> "Učitavanje…$onlineSuffix"
                                is UiState.Error -> "Problem sa vezom$onlineSuffix"
                                is UiState.Success -> {
                                    val base = when (reports.size) {
                                        0 -> "Putevi čisti"
                                        1 -> "1 prijava"
                                        in 2..4 -> "${reports.size} prijave"
                                        else -> "${reports.size} prijava"
                                    }
                                    "$base$onlineSuffix"
                                }
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // GPS status / enable button
                    Surface(
                        onClick = onRequestLocation,
                        shape = CircleShape,
                        color = if (hasGpsPermission) {
                            ClearEmerald.copy(alpha = 0.15f)
                        } else {
                            VoidMidnight.copy(alpha = 0.7f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (hasGpsPermission) ClearEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier.testTag("gps_status_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hasGpsPermission) Icons.Rounded.GpsFixed else Icons.Rounded.GpsOff,
                                contentDescription = if (hasGpsPermission) {
                                    stringResource(R.string.map_gps_active)
                                } else {
                                    stringResource(R.string.action_grant_location)
                                },
                                tint = if (hasGpsPermission) ClearEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (hasGpsPermission) "GPS" else "Centar",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hasGpsPermission) ClearEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            FilterChipsRow(
                selectedFilter = selectedFilter,
                onSelectFilter = onSelectFilter
            )

            // Non-blocking error chip if stream fails
            if (reportsState is UiState.Error) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Text(
                        text = reportsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Loading indicator overlay
        if (reportsState is UiState.Loading) {
            Surface(
                shape = CircleShape,
                color = SlateSurface.copy(alpha = 0.88f),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = RadarCyan,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Skeniranje prijava…",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 2b. Fixed North-up compass badge (always points North / top)
        Surface(
            shape = CircleShape,
            color = SlateSurface.copy(alpha = 0.90f),
            border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.35f)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp)
                .testTag("map_north_compass")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Navigation,
                    contentDescription = "Sever gore",
                    tint = RadarCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "N",
                    style = MaterialTheme.typography.labelSmall,
                    color = RadarCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 3. Right-side Zoom & Recenter map controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateSurface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { mapController.zoomIn() },
                        modifier = Modifier.testTag("map_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Uvećaj mapu",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                    IconButton(
                        onClick = { mapController.zoomOut() },
                        modifier = Modifier.testTag("map_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Umanji mapu",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            val isFollowActive = isFollowingUser && userLocation != null
            Surface(
                shape = CircleShape,
                color = if (isFollowActive) RadarCyan else SlateSurface.copy(alpha = 0.90f),
                border = BorderStroke(
                    width = if (isFollowActive) 1.5.dp else 1.dp,
                    color = if (isFollowActive) RadarCyan else MaterialTheme.colorScheme.outline
                ),
                shadowElevation = if (isFollowActive) 6.dp else 0.dp
            ) {
                IconButton(
                    onClick = {
                        if (selectedReport != null) {
                            onSelectReport(null)
                        }
                        isFollowingUser = true
                        mapController.recenter(userLocation)
                    },
                    modifier = Modifier.testTag("map_recenter_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = if (isFollowActive) {
                            "Praćenje lokacije aktivno"
                        } else {
                            "Centriraj i uključi praćenje"
                        },
                        tint = if (isFollowActive) VoidMidnight else RadarCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Subtle required OpenStreetMap attribution (clear of lifted FAB)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = VoidMidnight.copy(alpha = 0.72f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 10.dp)
        ) {
            Text(
                text = "© OpenStreetMap",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Dismissible hint balloon explaining map tap (<=500m) vs "Prijavi" FAB
        AnimatedVisibility(
            visible = showHintBalloon && selectedReport == null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 112.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SlateSurface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, RadarCyan.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("map_hint_balloon")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = RadarCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.map_report_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            showHintBalloon = false
                            prefs.edit().putBoolean(KEY_MAP_HINT_DISMISSED, true).apply()
                        },
                        modifier = Modifier.testTag("map_hint_dismiss_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // 4. Bottom selected report preview card
        AnimatedVisibility(
            visible = selectedReport != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 112.dp)
        ) {
            selectedReport?.let { report ->
                SelectedMapReportBanner(
                    report = report,
                    currentUserId = currentUserId,
                    userLocation = userLocation,
                    isVoting = report.id in votingReportIds,
                    onConfirm = { onVote(report.id, VoteType.CONFIRM) },
                    onMarkCleared = { onVote(report.id, VoteType.CLEAR) },
                    onEdit = { onEditReport(report) },
                    onDelete = { onDeleteReport(report.id) },
                    onDismiss = { onSelectReport(null) },
                    nowMillis = nowMillis,
                    isAdmin = isAdmin
                )
            }
        }
    }
}

private const val PREFS_NAME = "radar_obrenovac_prefs"
private const val KEY_MAP_HINT_DISMISSED = "map_hint_dismissed_v1"
