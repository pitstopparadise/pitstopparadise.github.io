package com.example.data

import com.google.firebase.Timestamp
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lon: Double)

data class ObrenovacZone(
    val name: String,
    val lat: Double,
    val lon: Double,
    val isMajorLabel: Boolean = false
)

object ObrenovacGeo {
    // Center: Trg dr Zorana Đinđića, Obrenovac
    const val CENTER_LAT = 44.6549
    const val CENTER_LON = 20.2002

    // Map viewport bounding box covering entire Obrenovac municipality corridors (North-up)
    const val MIN_LAT = 44.585
    const val MAX_LAT = 44.715
    const val MIN_LON = 20.095
    const val MAX_LON = 20.315

    // Max allowed distance from user's GPS when tapping a custom report point on the map
    const val MAX_MAP_REPORT_DISTANCE_METERS = 500.0

    // Foreground proximity alert radius and hysteresis reset radius
    const val MAX_ALERT_DISTANCE_METERS = 500.0
    const val ALERT_EXIT_DISTANCE_METERS = 650.0

    val zones: List<ObrenovacZone> = listOf(
        ObrenovacZone("Centar", 44.6549, 20.2002, isMajorLabel = true),
        ObrenovacZone("Barič", 44.6512, 20.2588, isMajorLabel = true),
        ObrenovacZone("Mala Moštanica", 44.6612, 20.2925, isMajorLabel = true),
        ObrenovacZone("Zvečka", 44.6485, 20.1680, isMajorLabel = true),
        ObrenovacZone("Rvati", 44.6598, 20.1930, isMajorLabel = false),
        ObrenovacZone("Rojkovac", 44.6525, 20.2185, isMajorLabel = false),
        ObrenovacZone("Belo Polje", 44.6400, 20.2140, isMajorLabel = true),
        ObrenovacZone("Mislođin", 44.6340, 20.2360, isMajorLabel = true),
        ObrenovacZone("Zabran", 44.6660, 20.2260, isMajorLabel = true),
        ObrenovacZone("Topolice", 44.6580, 20.2110, isMajorLabel = false),
        ObrenovacZone("Dudovi", 44.6490, 20.2115, isMajorLabel = false),
        ObrenovacZone("Jasenak", 44.6225, 20.2685, isMajorLabel = false),
        ObrenovacZone("Autoput Miloš Veliki", 44.6305, 20.2700, isMajorLabel = true),
        ObrenovacZone("Stubline", 44.6020, 20.1450, isMajorLabel = true),
        ObrenovacZone("Brović", 44.6065, 20.1650, isMajorLabel = false),
        ObrenovacZone("Piroman", 44.6095, 20.1300, isMajorLabel = false),
        ObrenovacZone("Grabovac", 44.6345, 20.1350, isMajorLabel = true),
        ObrenovacZone("Krtinska", 44.6710, 20.1550, isMajorLabel = true),
        ObrenovacZone("Urovci", 44.6680, 20.1320, isMajorLabel = false),
        ObrenovacZone("Skela", 44.6840, 20.1200, isMajorLabel = true),
        ObrenovacZone("Draževac", 44.6010, 20.2280, isMajorLabel = true),
        ObrenovacZone("Konatice", 44.5930, 20.2160, isMajorLabel = false),
        ObrenovacZone("Baljevac", 44.5975, 20.2580, isMajorLabel = false),
        ObrenovacZone("Veliko Polje", 44.6140, 20.1900, isMajorLabel = false),
    )

    val directions: List<String> = listOf(
        "Oba smera",
        "Ka Beogradu",
        "Ka Obrenovcu",
        "Ka Šapcu",
        "Ka Valjevu",
        "Ka Ubu (E-763)"
    )

    val speedLimits: List<Int> = listOf(50, 60, 80, 100, 130)

    val quickNotes: List<String> = listOf(
        "Tronožac iza znaka",
        "Parkiran auto pored puta",
        "Zaustavljaju oba smera",
        "Alkotest kontrola",
        "Tamna Škoda / Golf",
        "Kolona i usporen saobraćaj"
    )

    data class NamedStreet(
        val name: String,
        val points: List<GeoPoint>,
        val isArterial: Boolean = false,
        val labelAt: GeoPoint? = null
    )

    data class MapLandmark(
        val name: String,
        val lat: Double,
        val lon: Double,
        val tag: String // "BRIDGE", "TOLL", "POWER", "PARK"
    )

    // Realistic polylines of Sava, Kolubara, and Tamnava rivers near Obrenovac
    val savaRiver: List<GeoPoint> = listOf(
        GeoPoint(44.706, 20.095),
        GeoPoint(44.701, 20.114),
        GeoPoint(44.691, 20.136),
        GeoPoint(44.682, 20.158),
        GeoPoint(44.677, 20.184),
        GeoPoint(44.675, 20.205),
        GeoPoint(44.672, 20.222),
        GeoPoint(44.668, 20.240),
        GeoPoint(44.662, 20.261),
        GeoPoint(44.668, 20.285),
        GeoPoint(44.675, 20.302),
        GeoPoint(44.682, 20.320),
    )

    val kolubaraRiver: List<GeoPoint> = listOf(
        GeoPoint(44.669, 20.241),
        GeoPoint(44.660, 20.236),
        GeoPoint(44.652, 20.231),
        GeoPoint(44.643, 20.227),
        GeoPoint(44.632, 20.221),
        GeoPoint(44.620, 20.217),
        GeoPoint(44.607, 20.212),
        GeoPoint(44.585, 20.205),
    )

    val tamnavaRiver: List<GeoPoint> = listOf(
        GeoPoint(44.645, 20.228),
        GeoPoint(44.642, 20.210),
        GeoPoint(44.638, 20.194),
        GeoPoint(44.631, 20.174),
        GeoPoint(44.625, 20.154),
        GeoPoint(44.619, 20.132),
        GeoPoint(44.613, 20.095),
    )

    // Major highways & corridors
    val milosVelikiHighway: List<GeoPoint> = listOf(
        GeoPoint(44.686, 20.312),
        GeoPoint(44.670, 20.292),
        GeoPoint(44.655, 20.281),
        GeoPoint(44.640, 20.273),
        GeoPoint(44.622, 20.261),
        GeoPoint(44.603, 20.248),
        GeoPoint(44.584, 20.236),
    )

    val obrenovackiPut: List<GeoPoint> = listOf(
        GeoPoint(44.666, 20.318),
        GeoPoint(44.660, 20.294),
        GeoPoint(44.654, 20.272),
        GeoPoint(44.651, 20.258),
        GeoPoint(44.651, 20.238),
        GeoPoint(44.652, 20.224),
        GeoPoint(44.6549, 20.202),
    )

    val sabackiPut: List<GeoPoint> = listOf(
        GeoPoint(44.6549, 20.202),
        GeoPoint(44.658, 20.184),
        GeoPoint(44.664, 20.168),
        GeoPoint(44.670, 20.155),
        GeoPoint(44.674, 20.138),
        GeoPoint(44.684, 20.120),
        GeoPoint(44.692, 20.095),
    )

    val valjevskiPut: List<GeoPoint> = listOf(
        GeoPoint(44.6549, 20.202),
        GeoPoint(44.651, 20.184),
        GeoPoint(44.6485, 20.168),
        GeoPoint(44.636, 20.153),
        GeoPoint(44.621, 20.146),
        GeoPoint(44.602, 20.145),
        GeoPoint(44.585, 20.132),
    )

    val mislodjinStepojevac: List<GeoPoint> = listOf(
        GeoPoint(44.651, 20.232),
        GeoPoint(44.643, 20.225),
        GeoPoint(44.634, 20.236),
        GeoPoint(44.620, 20.233),
        GeoPoint(44.601, 20.228),
        GeoPoint(44.585, 20.225),
    )

    val secondaryRoads: List<List<GeoPoint>> = listOf(
        // Put za Grabovac / Piroman
        listOf(GeoPoint(44.6485, 20.168), GeoPoint(44.640, 20.149), GeoPoint(44.6345, 20.135), GeoPoint(44.618, 20.128), GeoPoint(44.6095, 20.130)),
        // Put za Veliko Polje / Brović
        listOf(GeoPoint(44.640, 20.214), GeoPoint(44.627, 20.202), GeoPoint(44.614, 20.190), GeoPoint(44.6065, 20.165), GeoPoint(44.602, 20.145)),
        // Barič -> Mislođin -> Jasenak -> E-763 petlja
        listOf(GeoPoint(44.6512, 20.2588), GeoPoint(44.641, 20.246), GeoPoint(44.634, 20.236)),
        listOf(GeoPoint(44.634, 20.236), GeoPoint(44.626, 20.255), GeoPoint(44.6225, 20.2685)),
        // Mala Moštanica -> Barič loop
        listOf(GeoPoint(44.6612, 20.2925), GeoPoint(44.652, 20.281), GeoPoint(44.642, 20.273)),
        // Draževac -> Baljevac -> Konatice
        listOf(GeoPoint(44.601, 20.228), GeoPoint(44.5975, 20.258)),
        listOf(GeoPoint(44.601, 20.228), GeoPoint(44.593, 20.216), GeoPoint(44.585, 20.208)),
        // Skela -> Urovci -> TENT A
        listOf(GeoPoint(44.684, 20.120), GeoPoint(44.675, 20.129), GeoPoint(44.668, 20.132), GeoPoint(44.671, 20.155)),
        // Krtinska -> Zvečka connector
        listOf(GeoPoint(44.671, 20.155), GeoPoint(44.659, 20.160), GeoPoint(44.6485, 20.168)),
        // Obilaznica ka Zabranu
        listOf(GeoPoint(44.658, 20.211), GeoPoint(44.665, 20.220), GeoPoint(44.666, 20.226)),
        // Tamnava south loop
        listOf(GeoPoint(44.621, 20.146), GeoPoint(44.614, 20.190), GeoPoint(44.601, 20.228)),
    )

    // Detailed named city streets inside Obrenovac urban area
    val namedStreets: List<NamedStreet> = listOf(
        NamedStreet(
            name = "Miloša Obrenovića",
            points = listOf(GeoPoint(44.6558, 20.184), GeoPoint(44.6552, 20.196), GeoPoint(44.6548, 20.208), GeoPoint(44.6538, 20.222)),
            isArterial = true,
            labelAt = GeoPoint(44.6555, 20.202)
        ),
        NamedStreet(
            name = "Kralja Petra I",
            points = listOf(GeoPoint(44.6600, 20.190), GeoPoint(44.6572, 20.198), GeoPoint(44.6549, 20.202), GeoPoint(44.6500, 20.209)),
            isArterial = true,
            labelAt = GeoPoint(44.6585, 20.194)
        ),
        NamedStreet(
            name = "Vojvode Mišića",
            points = listOf(GeoPoint(44.6549, 20.202), GeoPoint(44.6495, 20.205), GeoPoint(44.6442, 20.209), GeoPoint(44.6400, 20.214)),
            isArterial = true,
            labelAt = GeoPoint(44.6465, 20.207)
        ),
        NamedStreet(
            name = "Cara Lazara",
            points = listOf(GeoPoint(44.6590, 20.203), GeoPoint(44.6578, 20.212), GeoPoint(44.6562, 20.221), GeoPoint(44.6525, 20.225)),
            isArterial = false,
            labelAt = GeoPoint(44.6575, 20.214)
        ),
        NamedStreet(
            name = "Kralja Aleksandra I",
            points = listOf(GeoPoint(44.6512, 20.192), GeoPoint(44.6505, 20.180), GeoPoint(44.6485, 20.168)),
            isArterial = true,
            labelAt = GeoPoint(44.6508, 20.182)
        ),
        NamedStreet(
            name = "Alekse Šantića",
            points = listOf(GeoPoint(44.6535, 20.210), GeoPoint(44.6515, 20.216), GeoPoint(44.6490, 20.220), GeoPoint(44.6455, 20.220)),
            isArterial = false,
            labelAt = GeoPoint(44.6505, 20.217)
        ),
        NamedStreet(
            name = "Zabranski put",
            points = listOf(GeoPoint(44.6580, 20.211), GeoPoint(44.6625, 20.217), GeoPoint(44.6672, 20.224)),
            isArterial = false,
            labelAt = GeoPoint(44.6635, 20.218)
        ),
        NamedStreet(
            name = "Valjevski put",
            points = listOf(GeoPoint(44.6485, 20.168), GeoPoint(44.636, 20.153), GeoPoint(44.621, 20.146)),
            isArterial = false,
            labelAt = GeoPoint(44.634, 20.154)
        ),
        NamedStreet(
            name = "Šabački put",
            points = listOf(GeoPoint(44.658, 20.184), GeoPoint(44.666, 20.162), GeoPoint(44.674, 20.138)),
            isArterial = false,
            labelAt = GeoPoint(44.665, 20.164)
        ),
        NamedStreet(
            name = "Obrenovački put",
            points = listOf(GeoPoint(44.651, 20.238), GeoPoint(44.6512, 20.2588), GeoPoint(44.656, 20.280)),
            isArterial = false,
            labelAt = GeoPoint(44.652, 20.256)
        ),
    )

    val localGridStreets: List<List<GeoPoint>> = listOf(
        // Centar fine street grid
        listOf(GeoPoint(44.6578, 20.194), GeoPoint(44.6572, 20.210)),
        listOf(GeoPoint(44.6530, 20.192), GeoPoint(44.6522, 20.214)),
        listOf(GeoPoint(44.6502, 20.195), GeoPoint(44.6488, 20.215)),
        listOf(GeoPoint(44.6600, 20.198), GeoPoint(44.6470, 20.200)),
        listOf(GeoPoint(44.6592, 20.206), GeoPoint(44.6462, 20.208)),
        listOf(GeoPoint(44.6578, 20.214), GeoPoint(44.6460, 20.216)),
        listOf(GeoPoint(44.6564, 20.188), GeoPoint(44.6488, 20.190)),
        // Rojkovac / Dudovi blocks
        listOf(GeoPoint(44.6545, 20.212), GeoPoint(44.6540, 20.224)),
        listOf(GeoPoint(44.6518, 20.212), GeoPoint(44.6510, 20.223)),
        listOf(GeoPoint(44.6478, 20.208), GeoPoint(44.6470, 20.220)),
        // Zvečka grid
        listOf(GeoPoint(44.6510, 20.172), GeoPoint(44.6455, 20.171)),
        listOf(GeoPoint(44.6495, 20.162), GeoPoint(44.6460, 20.176)),
        listOf(GeoPoint(44.6462, 20.161), GeoPoint(44.6458, 20.174)),
        // Barič grid
        listOf(GeoPoint(44.6538, 20.252), GeoPoint(44.6485, 20.254)),
        listOf(GeoPoint(44.6532, 20.262), GeoPoint(44.6478, 20.264)),
        listOf(GeoPoint(44.6492, 20.249), GeoPoint(44.6485, 20.266)),
        // Belo Polje grid
        listOf(GeoPoint(44.6425, 20.208), GeoPoint(44.6378, 20.220)),
        listOf(GeoPoint(44.6420, 20.219), GeoPoint(44.6372, 20.210)),
        // Rvati grid
        listOf(GeoPoint(44.6625, 20.188), GeoPoint(44.6578, 20.197)),
        listOf(GeoPoint(44.6615, 20.196), GeoPoint(44.6582, 20.188)),
    )

    // Urban settlement footprint polygons for visual city texture
    val urbanBlocks: List<List<GeoPoint>> = listOf(
        // Centar + Topolice + Dudovi
        listOf(
            GeoPoint(44.6612, 20.191),
            GeoPoint(44.6602, 20.216),
            GeoPoint(44.6530, 20.224),
            GeoPoint(44.6460, 20.218),
            GeoPoint(44.6472, 20.190),
            GeoPoint(44.6548, 20.184),
        ),
        // Zvečka
        listOf(
            GeoPoint(44.6530, 20.160),
            GeoPoint(44.6525, 20.177),
            GeoPoint(44.6442, 20.176),
            GeoPoint(44.6448, 20.159),
        ),
        // Barič
        listOf(
            GeoPoint(44.6552, 20.247),
            GeoPoint(44.6545, 20.268),
            GeoPoint(44.6468, 20.267),
            GeoPoint(44.6476, 20.246),
        ),
        // Belo Polje
        listOf(
            GeoPoint(44.6438, 20.207),
            GeoPoint(44.6435, 20.221),
            GeoPoint(44.6365, 20.220),
            GeoPoint(44.6370, 20.207),
        ),
        // Mislođin
        listOf(
            GeoPoint(44.6378, 20.231),
            GeoPoint(44.6372, 20.243),
            GeoPoint(44.6302, 20.242),
            GeoPoint(44.6308, 20.230),
        ),
        // Mala Moštanica
        listOf(
            GeoPoint(44.6645, 20.285),
            GeoPoint(44.6642, 20.299),
            GeoPoint(44.6578, 20.298),
            GeoPoint(44.6582, 20.284),
        ),
    )

    // Key landmarks (bridges, TENT A, toll gate, parks)
    val landmarks: List<MapLandmark> = listOf(
        MapLandmark("TENT A", 44.6710, 20.1655, "POWER"),
        MapLandmark("Most na Savi", 44.6675, 20.2895, "BRIDGE"),
        MapLandmark("Most Kolubara", 44.6518, 20.2315, "BRIDGE"),
        MapLandmark("Naplatna rampa", 44.6405, 20.2735, "TOLL"),
        MapLandmark("Gradski park", 44.6562, 20.2045, "PARK"),
    )

    val roundabouts: List<GeoPoint> = listOf(
        GeoPoint(44.6549, 20.2020), // Centar / Hotel Obrenovac
        GeoPoint(44.6588, 20.1920), // Rvati
        GeoPoint(44.6512, 20.2588), // Barič
        GeoPoint(44.6400, 20.2730), // Petlja Obrenovac E-763
    )

    // Zabran forest / park polygon
    val zabranForestPolygon: List<GeoPoint> = listOf(
        GeoPoint(44.670, 20.212),
        GeoPoint(44.673, 20.226),
        GeoPoint(44.667, 20.239),
        GeoPoint(44.659, 20.231),
        GeoPoint(44.661, 20.215),
    )

    val gradskiParkPolygon: List<GeoPoint> = listOf(
        GeoPoint(44.6578, 20.2028),
        GeoPoint(44.6575, 20.2064),
        GeoPoint(44.6546, 20.2060),
        GeoPoint(44.6549, 20.2026),
    )

    val tentAZonePolygon: List<GeoPoint> = listOf(
        GeoPoint(44.6742, 20.1590),
        GeoPoint(44.6735, 20.1725),
        GeoPoint(44.6668, 20.1715),
        GeoPoint(44.6675, 20.1582),
    )

    fun findZone(name: String): ObrenovacZone =
        zones.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: zones.first()

    fun nearestZone(lat: Double, lon: Double): ObrenovacZone =
        zones.minByOrNull { distanceMeters(lat, lon, it.lat, it.lon) } ?: zones.first()

    fun clampToObrenovac(lat: Double, lon: Double): GeoPoint =
        GeoPoint(
            lat = lat.coerceIn(44.41, 44.89),
            lon = lon.coerceIn(19.81, 20.59)
        )

    fun isInsideRegion(lat: Double, lon: Double): Boolean =
        lat in 44.40..44.90 && lon in 19.80..20.60

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    fun formatDistance(meters: Double): String {
        return when {
            meters < 1000 -> "${(meters / 10).roundToInt() * 10} m"
            meters < 10000 -> String.format("%.1f km", meters / 1000.0)
            else -> "${(meters / 1000.0).roundToInt()} km"
        }
    }

    fun formatRelativeTime(timestamp: Timestamp?, nowMs: Long = System.currentTimeMillis()): String {
        val ts = timestamp ?: return "upravo sada"
        val diffSec = ((nowMs - ts.toDate().time) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 45L -> "upravo sada"
            diffSec < 3600L -> "pre ${diffSec / 60L} min"
            diffSec < 86400L -> "pre ${diffSec / 3600L} h"
            else -> "pre ${diffSec / 86400L} d"
        }
    }

    fun formatRemainingTime(
        timestamp: Timestamp?,
        ttlMillis: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val ts = timestamp ?: return "2 h"
        val remainingMs = (ttlMillis - (nowMs - ts.toDate().time)).coerceAtLeast(0L)
        val remainingMin = ((remainingMs + 59_999L) / 60_000L).toInt()
        return when {
            remainingMin <= 0 -> "ističe"
            remainingMin < 60 -> "još $remainingMin min"
            else -> {
                val h = remainingMin / 60
                val m = remainingMin % 60
                if (m == 0) "još $h h" else "još ${h}h ${m}m"
            }
        }
    }
}
