package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.RadarRepository
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.data.VoteType
import com.example.ui.theme.ClearEmerald
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoidMidnight

@Composable
fun FilterChipsRow(
    selectedFilter: ReportType?,
    onSelectFilter: (ReportType?) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedFilter == null,
            onClick = { onSelectFilter(null) },
            label = {
                Text(
                    text = stringResource(R.string.filter_all),
                    style = MaterialTheme.typography.labelLarge
                )
            },
            shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(
                containerColor = SlateSurface.copy(alpha = 0.92f),
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                selectedContainerColor = RadarCyan,
                selectedLabelColor = VoidMidnight
            ),
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selectedFilter == null,
                borderColor = MaterialTheme.colorScheme.outline,
                selectedBorderColor = RadarCyan
            ),
            modifier = Modifier.testTag("filter_chip_all")
        )
        ReportType.entries.forEach { type ->
            val selected = selectedFilter == type
            FilterChip(
                selected = selected,
                onClick = { onSelectFilter(if (selected) null else type) },
                leadingIcon = {
                    Icon(
                        imageVector = type.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (selected) VoidMidnight else type.color
                    )
                },
                label = {
                    Text(
                        text = type.shortLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = SlateSurface.copy(alpha = 0.92f),
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = type.color,
                    selectedLabelColor = VoidMidnight
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = type.color.copy(alpha = 0.4f),
                    selectedBorderColor = type.color
                ),
                modifier = Modifier.testTag("filter_chip_${type.name.lowercase()}")
            )
        }
    }
}

@Composable
fun ReportCard(
    report: TrafficReport,
    currentUserId: String,
    userLocation: GeoPoint?,
    isVoting: Boolean,
    onConfirm: () -> Unit,
    onMarkCleared: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onClick: (() -> Unit)? = null,
    nowMillis: Long = System.currentTimeMillis(),
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val type = report.reportType
    val canManage = report.userId == currentUserId || isAdmin
    val referencePoint = userLocation ?: GeoPoint(ObrenovacGeo.CENTER_LAT, ObrenovacGeo.CENTER_LON)
    val distanceMeters = ObrenovacGeo.distanceMeters(
        referencePoint.lat,
        referencePoint.lon,
        report.latitude,
        report.longitude
    )

    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = RoundedCornerShape(20.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, type.color.copy(alpha = 0.30f)),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("report_card_${report.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(type.containerColor)
                        .border(1.dp, type.color.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = type.icon,
                        contentDescription = type.label,
                        tint = type.color,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = type.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = type.color,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (report.speedLimit > 0L) {
                            SpeedLimitBadge(limitKmh = report.speedLimit.toInt())
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = report.zone,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = ObrenovacGeo.formatDistance(distanceMeters),
                        style = MaterialTheme.typography.labelMedium,
                        color = RadarCyan
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = ObrenovacGeo.formatRelativeTime(report.createdAt, nowMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = ObrenovacGeo.formatRemainingTime(
                            report.createdAt,
                            RadarRepository.REPORT_TTL_MILLIS,
                            nowMillis
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ClearEmerald.copy(alpha = 0.85f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Direction + reporter pills
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = SlateElevated
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = report.direction.ifBlank { "Oba smera" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Text(
                    text = "• ${report.displayReporterName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (report.note.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = report.note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Action row: Vote Confirm / Clear + Owner Edit / Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onConfirm,
                    enabled = !isVoting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ClearEmerald.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ClearEmerald
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("confirm_report_button")
                ) {
                    if (isVoting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = ClearEmerald,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${stringResource(R.string.action_confirm_here)} (${report.confirmCount})",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onMarkCleared,
                    enabled = !isVoting,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SignalRed.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SignalRed
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("clear_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ThumbDown,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.action_mark_cleared)} (${report.clearedCount})",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (canManage) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_edit_report))
                    }
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = SignalRed),
                        modifier = Modifier.testTag("delete_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_delete_report))
                    }
                }
            }
        }
    }
}

@Composable
fun SelectedMapReportBanner(
    report: TrafficReport,
    currentUserId: String,
    userLocation: GeoPoint?,
    isVoting: Boolean,
    onConfirm: () -> Unit,
    onMarkCleared: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .background(SlateSurface.copy(alpha = 0.92f), CircleShape)
                    .testTag("dismiss_map_report_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        ReportCard(
            report = report,
            currentUserId = currentUserId,
            userLocation = userLocation,
            isVoting = isVoting,
            onConfirm = onConfirm,
            onMarkCleared = onMarkCleared,
            onEdit = onEdit,
            onDelete = onDelete,
            nowMillis = nowMillis,
            isAdmin = isAdmin
        )
    }
}

@Composable
fun SpeedLimitBadge(limitKmh: Int) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = BorderStroke(2.5.dp, SignalRed)
    ) {
        Text(
            text = limitKmh.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MyReportCompactRow(
    report: TrafficReport,
    onMarkDone: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = report.reportType
    val isActive = report.status == "ACTIVE"
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SlateSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(type.containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = type.icon,
                    contentDescription = type.label,
                    tint = type.color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${type.shortLabel} • ${report.zone}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isActive) "Aktivno" else "Završeno"} • ${ObrenovacGeo.formatRelativeTime(report.createdAt)} • ${report.confirmCount} potvrda",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) ClearEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isActive) {
                IconButton(
                    onClick = onMarkDone,
                    modifier = Modifier.testTag("my_report_done_${report.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Označi kao završeno",
                        tint = ClearEmerald,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("my_report_delete_${report.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.action_delete_report),
                    tint = SignalRed,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
