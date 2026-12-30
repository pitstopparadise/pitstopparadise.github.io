package com.example.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

object AddressLookup {

    /**
     * Resolves coordinates to a concise Serbian (Latin) street + house number (or nearest zone).
     * Never throws; always falls back to nearest Obrenovac settlement name.
     */
    suspend fun lookupStreetAddress(context: Context, lat: Double, lon: Double): String {
        val fallback = ObrenovacGeo.nearestZone(lat, lon).name

        val fromAndroid = withTimeoutOrNull(2500L) {
            tryAndroidGeocoder(context, lat, lon)
        }
        if (!fromAndroid.isNullOrBlank()) {
            return cyrillicToLatin(fromAndroid).trim().take(100)
        }

        val fromNominatim = withTimeoutOrNull(3500L) {
            tryNominatim(context.packageName, lat, lon)
        }
        if (!fromNominatim.isNullOrBlank()) {
            return cyrillicToLatin(fromNominatim).trim().take(100)
        }

        return fallback
    }

    private suspend fun tryAndroidGeocoder(context: Context, lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            if (!Geocoder.isPresent()) return@withContext null
            try {
                val geocoder = Geocoder(context, Locale.forLanguageTag("sr-Latn-RS"))
                val address = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lon, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lon, 1)?.firstOrNull()
                }
                formatAddress(address)
            } catch (_: Exception) {
                null
            }
        }

    private fun formatAddress(addr: Address?): String? {
        if (addr == null) return null
        val street = addr.thoroughfare?.trim().orEmpty()
        val number = addr.subThoroughfare?.trim().orEmpty()
        val locality = (addr.subLocality ?: addr.locality)?.trim().orEmpty()

        return when {
            street.isNotEmpty() && number.isNotEmpty() -> "$street $number"
            street.isNotEmpty() && locality.isNotEmpty() &&
                !street.contains(locality, ignoreCase = true) -> "$street, $locality"
            street.isNotEmpty() -> street
            else -> {
                val line = addr.getAddressLine(0)?.substringBefore(',')?.trim().orEmpty()
                line.takeIf { it.length >= 2 }
            }
        }
    }

    private suspend fun tryNominatim(packageName: String, lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlStr = String.format(
                    Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1&accept-language=sr-Latn",
                    lat,
                    lon
                )
                val url = URL(urlStr)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 3000
                    readTimeout = 3500
                    setRequestProperty("User-Agent", "$packageName/1.2 (Radar Obrenovac)")
                    setRequestProperty("Accept", "application/json")
                }
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
                val body = BufferedReader(InputStreamReader(connection.inputStream)).use { it.readText() }
                val json = JSONObject(body)
                val address = json.optJSONObject("address") ?: return@withContext null

                val road = listOf("road", "pedestrian", "footway", "street", "path")
                    .firstNotNullOfOrNull { key ->
                        address.optString(key).takeIf { it.isNotBlank() }
                    }
                    .orEmpty()
                val houseNumber = address.optString("house_number").trim()
                val area = listOf("neighbourhood", "suburb", "village", "town", "hamlet")
                    .firstNotNullOfOrNull { key ->
                        address.optString(key).takeIf { it.isNotBlank() }
                    }
                    .orEmpty()

                when {
                    road.isNotEmpty() && houseNumber.isNotEmpty() -> "$road $houseNumber"
                    road.isNotEmpty() && area.isNotEmpty() &&
                        !area.equals("Obrenovac", ignoreCase = true) -> "$road, $area"
                    road.isNotEmpty() -> road
                    area.isNotEmpty() -> area
                    else -> null
                }
            } catch (_: Exception) {
                null
            } finally {
                connection?.disconnect()
            }
        }

    // Converts Serbian Cyrillic characters to Latin so every address stays consistent
    fun cyrillicToLatin(input: String): String {
        val sb = StringBuilder(input.length + 8)
        for (ch in input) {
            when (ch) {
                'А' -> sb.append('A')
                'а' -> sb.append('a')
                'Б' -> sb.append('B')
                'б' -> sb.append('b')
                'В' -> sb.append('V')
                'в' -> sb.append('v')
                'Г' -> sb.append('G')
                'г' -> sb.append('g')
                'Д' -> sb.append('D')
                'д' -> sb.append('d')
                'Ђ' -> sb.append('Đ')
                'ђ' -> sb.append('đ')
                'Е' -> sb.append('E')
                'е' -> sb.append('e')
                'Ж' -> sb.append('Ž')
                'ж' -> sb.append('ž')
                'З' -> sb.append('Z')
                'з' -> sb.append('z')
                'И' -> sb.append('I')
                'и' -> sb.append('i')
                'Ј' -> sb.append('J')
                'ј' -> sb.append('j')
                'К' -> sb.append('K')
                'к' -> sb.append('k')
                'Л' -> sb.append('L')
                'л' -> sb.append('l')
                'Љ' -> sb.append("Lj")
                'љ' -> sb.append("lj")
                'М' -> sb.append('M')
                'м' -> sb.append('m')
                'Н' -> sb.append('N')
                'н' -> sb.append('n')
                'Њ' -> sb.append("Nj")
                'њ' -> sb.append("nj")
                'О' -> sb.append('O')
                'о' -> sb.append('o')
                'П' -> sb.append('P')
                'п' -> sb.append('p')
                'Р' -> sb.append('R')
                'р' -> sb.append('r')
                'С' -> sb.append('S')
                'с' -> sb.append('s')
                'Т' -> sb.append('T')
                'т' -> sb.append('t')
                'Ћ' -> sb.append('Ć')
                'ћ' -> sb.append('ć')
                'У' -> sb.append('U')
                'у' -> sb.append('u')
                'Ф' -> sb.append('F')
                'ф' -> sb.append('f')
                'Х' -> sb.append('H')
                'х' -> sb.append('h')
                'Ц' -> sb.append('C')
                'ц' -> sb.append('c')
                'Ч' -> sb.append('Č')
                'ч' -> sb.append('č')
                'Џ' -> sb.append("Dž")
                'џ' -> sb.append("dž")
                'Ш' -> sb.append('Š')
                'ш' -> sb.append('š')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
