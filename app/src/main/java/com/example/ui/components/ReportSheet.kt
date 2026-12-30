package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AddressLookup
import com.example.data.GeoPoint
import com.example.data.ObrenovacGeo
import com.example.data.ReportType
import com.example.data.TrafficReport
import com.example.ui.theme.ClearEmerald
import com.example.ui.theme.RadarCyan
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.VoidMidnight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(
    editingReport: TrafficReport? = null,
    userLocation: GeoPoint?,
    targetCoords: GeoPoint? = null,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        type: ReportType,
        zone: String,
        direction: String,
        note: String,
        speedLimit: Int,
        useGpsCoords: Boolean,
        customCoords: GeoPoint?
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveCoords = when {
        editingReport != null -> null
        targetCoords != null -> targetCoords
        userLocation != null -> userLocation
        else -> null
    }
    val distanceFromUser = remember(targetCoords, userLocation) {
        if (targetCoords != null && userLocation != null) {
            ObrenovacGeo.distanceMeters(
                userLocation.lat,
                userLocation.lon,
                targetCoords.lat,
                targetCoords.lon
            )
        } else {
            null
        }
    }
    val fallbackZone = remember(editingReport, effectiveCoords) {
        editingReport?.zone
            ?: effectiveCoords?.let { ObrenovacGeo.nearestZone(it.lat, it.lon).name }
            ?: "Centar"
    }

    var selectedType by remember(editingReport) {
        mutableStateOf(editingReport?.reportType ?: ReportType.PATROLA)
    }
    var addressText by remember(editingReport, targetCoords) {
        mutableStateOf(editingReport?.zone ?: fallbackZone)
    }
    var addressEditedByUser by remember(editingReport, targetCoords) {
        mutableStateOf(editingReport != null)
    }
    var isLookingUpAddress by remember(editingReport, targetCoords) {
        mutableStateOf(false)
    }
    var note by remember(editingReport) {
        mutableStateOf(editingReport?.note ?: "")
    }
    val useGps = editingReport == null && targetCoords == null && userLocation != null

    // Automatically resolve street & house number for new reports
    LaunchedEffect(editingReport, effectiveCoords) {
        if (editingReport == null && effectiveCoords != null && !addressEditedByUser) {
            isLookingUpAddress = true
            val resolved = AddressLookup.lookupStreetAddress(
                context = context,
                lat = effectiveCoords.lat,
                lon = effectiveCoords.lon
            )
            if (!addressEditedByUser && resolved.isNotBlank()) {
                addressText = resolved
            }
            isLookingUpAddress = false
        }
    }

    val safeAddress = addressText.trim().ifBlank { fallbackZone }.take(100)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(selectedType.containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Radar,
                        contentDescription = null,
                        tint = selectedType.color,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingReport == null) "Brza prijava" else "Izmeni prijavu",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Prijava važi max 2 sata na mapi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Fast, large, unmistakable action buttons for each report type
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ReportType.entries.forEach { type ->
                    val selected = selectedType == type
                    Surface(
                        onClick = { selectedType = type },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) type.containerColor else SlateElevated,
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) type.color else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_type_${type.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(type.color.copy(alpha = if (selected) 0.25f else 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = type.icon,
                                    contentDescription = null,
                                    tint = type.color,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) type.color else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = type.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(type.color),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Izabrano",
                                        tint = VoidMidnight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Location status pill (tapped map pin vs automatic GPS vs center fallback)
            val isPinnedOnMap = targetCoords != null && editingReport == null
            val pillColor = when {
                isPinnedOnMap -> RadarCyan
                useGps -> ClearEmerald
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VoidMidnight.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (isPinnedOnMap || useGps) pillColor.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isPinnedOnMap) Icons.Rounded.Place else Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = pillColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isPinnedOnMap && distanceFromUser != null ->
                                "Lokacija sa mape (${ObrenovacGeo.formatDistance(distanceFromUser)} od tebe)"
                            useGps -> "Automatska GPS lokacija"
                            editingReport != null -> "Izmena postojeće lokacije na mapi"
                            else -> "GPS nije aktivan (pin u centru Obrenovca)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillColor
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Editable street + house number / intersection field
            Text(
                text = "Ulica i broj / ugao",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = addressText,
                onValueChange = {
                    if (it.length <= 100) {
                        addressText = it
                        addressEditedByUser = true
                    }
                },
                placeholder = { Text("Npr. Miloša Obrenovića 42 ili ugao sa Cara Lazara") },
                singleLine = true,
                trailingIcon = {
                    if (isLookingUpAddress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = RadarCyan,
                            strokeWidth = 2.dp
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = selectedType.color,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = VoidMidnight,
                    unfocusedContainerColor = VoidMidnight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_address_input")
            )

            Spacer(Modifier.height(12.dp))

            // Simple optional description text box only
            Text(
                text = "Kratak opis (opciono)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                placeholder = { Text("Npr. kod pumpe, tamna Škoda, zaustavljaju…") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = selectedType.color,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = VoidMidnight,
                    unfocusedContainerColor = VoidMidnight
                ),
                supportingText = {
                    Text(
                        text = "${note.length}/200",
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("report_note_input")
            )

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = {
                    onSubmit(
                        selectedType,
                        safeAddress,
                        editingReport?.direction ?: "Oba smera",
                        note,
                        editingReport?.speedLimit?.toInt() ?: 0,
                        useGps,
                        targetCoords
                    )
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = selectedType.color,
                    contentColor = VoidMidnight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("submit_report_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = VoidMidnight,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (editingReport == null) {
                            stringResource(R.string.action_send_report)
                        } else {
                            stringResource(R.string.action_update_report)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
