package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.NoCrash
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.HazardContainer
import com.example.ui.theme.HazardGold
import com.example.ui.theme.InterceptorContainer
import com.example.ui.theme.InterceptorViolet
import com.example.ui.theme.PatrolBlue
import com.example.ui.theme.PatrolBlueContainer
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SignalRedContainer
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ReportType(
    val label: String,
    val shortLabel: String,
    val subtitle: String,
    val color: Color,
    val containerColor: Color,
    val icon: ImageVector,
    val supportsSpeedLimit: Boolean = false
) {
    PATROLA(
        label = "Policijska patrola",
        shortLabel = "Patrola",
        subtitle = "Statična ili patrola u pokretu",
        color = PatrolBlue,
        containerColor = PatrolBlueContainer,
        icon = Icons.Rounded.LocalPolice
    ),
    RADAR(
        label = "Radar / Kamera",
        shortLabel = "Radar",
        subtitle = "Mobilni radar ili tronožac",
        color = SignalRed,
        containerColor = SignalRedContainer,
        icon = Icons.Rounded.Speed,
        supportsSpeedLimit = true
    ),
    KONTROLA(
        label = "Kontrola saobraćaja",
        shortLabel = "Kontrola",
        subtitle = "Alkotest, pojas, dokumenta",
        color = AmberAlert,
        containerColor = AmberContainer,
        icon = Icons.Rounded.NoCrash
    ),
    PRESRETAC(
        label = "Presretač",
        shortLabel = "Presretač",
        subtitle = "Neobeleženo vozilo u pokretu",
        color = InterceptorViolet,
        containerColor = InterceptorContainer,
        icon = Icons.Rounded.Warning,
        supportsSpeedLimit = true
    ),
    ZASTOJ(
        label = "Zastoj / Opasnost",
        shortLabel = "Zastoj",
        subtitle = "Gužva, radovi ili nezgoda",
        color = HazardGold,
        containerColor = HazardContainer,
        icon = Icons.Rounded.Traffic
    );

    companion object {
        fun fromRaw(raw: String?): ReportType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PATROLA
    }
}

enum class ReportStatus {
    ACTIVE,
    CLEARED;

    companion object {
        fun fromRaw(raw: String?): ReportStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class VoteType {
    CONFIRM,
    CLEAR
}

@Keep
@IgnoreExtraProperties
data class TrafficReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reporterName: String = "Vozač",
    val type: String = ReportType.PATROLA.name,
    val zone: String = "Centar",
    val direction: String = "Oba smera",
    val note: String = "",
    val speedLimit: Long = 0L,
    val latitude: Double = ObrenovacGeo.CENTER_LAT,
    val longitude: Double = ObrenovacGeo.CENTER_LON,
    val status: String = ReportStatus.ACTIVE.name,
    val confirmCount: Long = 1L,
    val clearedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val reportType: ReportType
        get() = ReportType.fromRaw(type)

    val reportStatus: ReportStatus
        get() = ReportStatus.fromRaw(status)

    val displayTimestamp: Timestamp
        get() = updatedAt ?: createdAt ?: Timestamp.now()

    val displayReporterName: String
        get() = firstNameOnly(reporterName)
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Vozač",
    val email: String? = null,
    val photoUrl: String? = null,
    val preferredZone: String? = "Centar",
    val reportsSubmitted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val senderName: String = "Vozač",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val createdTimeMillis: Long
        get() = createdAt?.toDate()?.time ?: System.currentTimeMillis()

    val displaySenderName: String
        get() = firstNameOnly(senderName)
}

/**
 * Returns only the first name (up to 60 chars) so last names are never shown publicly
 * in reports or chat. Falls back to "Vozač".
 */
fun firstNameOnly(fullName: String?): String {
    val cleaned = fullName?.trim().orEmpty()
    if (cleaned.isEmpty()) return "Vozač"
    val first = cleaned.split(Regex("\\s+")).firstOrNull().orEmpty()
    return first.ifBlank { "Vozač" }.take(60)
}

data class PresenceSnapshot(
    val onlineCount: Int = 1,
    val otherDriverDots: List<GeoPoint> = emptyList()
)

const val ADMIN_EMAIL = "pitstopparadise@gmail.com"

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
