package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.data.UiState
import com.example.data.VoteType
import com.example.ui.components.FilterChipsRow
import com.example.ui.components.NativeAdCard
import com.example.ui.components.ReportCard
import com.example.ui.theme.ClearEmerald
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoidMidnight

@Composable
fun LiveFeedScreen(
    reportsState: UiState<List<TrafficReport>>,
    selectedFilter: ReportType?,
    currentUserId: String,
    isAdmin: Boolean = false,
    isPremium: Boolean = false,
    userLocation: GeoPoint?,
    nowMillis: Long,
    votingReportIds: Set<String>,
    onSelectFilter: (ReportType?) -> Unit,
    onVote: (String, VoteType) -> Unit,
    onEditReport: (TrafficReport) -> Unit,
    onDeleteReport: (String) -> Unit,
    onOpenNewReport: () -> Unit,
    onFocusOnMap: (TrafficReport) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidMidnight)
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prijave uživo",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (userLocation != null) {
                            "Poslednja 2 sata • GPS udaljenost"
                        } else {
                            "Poslednja 2 sata • od centra Obrenovca"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (reportsState is UiState.Success) {
                    Surface(
                        shape = CircleShape,
                        color = ClearEmerald.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, ClearEmerald.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ClearEmerald)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${reportsState.data.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = ClearEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        FilterChipsRow(
            selectedFilter = selectedFilter,
            onSelectFilter = onSelectFilter,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        when (reportsState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = RadarCyan)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Učitavanje prijava u realnom vremenu…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = SlateSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = "Učitavanje nije uspelo",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = reportsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            is UiState.Success -> {
                if (reportsState.data.isEmpty()) {
                    EmptyFeedState(
                        onOpenNewReport = onOpenNewReport,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 104.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val adInsertIndex = if (reportsState.data.size >= 2) 1 else 0
                        itemsIndexed(
                            items = reportsState.data,
                            key = { _, it -> it.id.ifBlank { "${it.userId}_${it.zone}_${it.createdAt}" } }
                        ) { index, report ->
                            ReportCard(
                                report = report,
                                currentUserId = currentUserId,
                                userLocation = userLocation,
                                isVoting = report.id in votingReportIds,
                                onConfirm = { onVote(report.id, VoteType.CONFIRM) },
                                onMarkCleared = { onVote(report.id, VoteType.CLEAR) },
                                onEdit = { onEditReport(report) },
                                onDelete = { onDeleteReport(report.id) },
                                onClick = { onFocusOnMap(report) },
                                nowMillis = nowMillis,
                                isAdmin = isAdmin,
                                modifier = Modifier.widthIn(max = 620.dp)
                            )
                            if (!isPremium && index == adInsertIndex) {
                                Spacer(Modifier.height(12.dp))
                                NativeAdCard(
                                    modifier = Modifier.widthIn(max = 620.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyFeedState(
    onOpenNewReport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_road)
    } else {
        null
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 420.dp

        if (isCompactHeight) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_road,
                    contentDescription = "Čist noćni put bez patrola",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .weight(0.9f)
                        .heightIn(max = 176.dp)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(18.dp))
                )
                Column(
                    modifier = Modifier.weight(1.1f),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = stringResource(R.string.empty_feed_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.empty_feed_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onOpenNewReport,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RadarCyan,
                            contentColor = VoidMidnight
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("empty_state_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddAlert,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Pošalji prvu prijavu",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_road,
                    contentDescription = "Čist noćni put bez patrola",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.empty_feed_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.empty_feed_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onOpenNewReport,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RadarCyan,
                        contentColor = VoidMidnight
                    ),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("empty_state_report_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddAlert,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Pošalji prvu prijavu",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
