package com.zonasegura

import android.content.Context
import android.location.Geocoder
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

/**
 * Zona peligrosa. level: 1 = atención (amarillo), 2 = precaución (naranja), 3 = peligro (rojo).
 * Si allDay es false, solo vale entre startMin y endMin (minutos desde las 00:00; puede cruzar la medianoche).
 * reported = la marcaste vos con "Reportar acá"; note = qué pasó ahí.
 */
data class Zone(
    val name: String,
    val points: List<Pair<Double, Double>>,
    val level: Int = 3,
    val allDay: Boolean = true,
    val startMin: Int = 0,
    val endMin: Int = 0,
    val note: String = "",
    val reported: Boolean = false
) {
    fun activeNow(): Boolean {
        if (allDay) return true
        val c = Calendar.getInstance()
        val m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        return if (startMin <= endMin) m in startMin until endMin else (m >= startMin || m < endMin)
    }

    fun scheduleText(): String =
        if (allDay) "Todo el día" else "${fmt(startMin)} a ${fmt(endMin)}"

    companion object {
        fun fmt(min: Int): String = "%02d:%02d".format(min / 60, min % 60)
        fun levelName(l: Int) = when (l) { 1 -> "Atención"; 2 -> "Precaución"; else -> "Peligro" }
    }
}

object Geo {

    /** Devuelve true si el punto (lat, lon) está dentro de la zona dibujada. */
    fun contains(zone: Zone, lat: Double, lon: Double): Boolean {
        val p = zone.points
        if (p.size < 3) return false
        var inside = false
        var j = p.size - 1
        for (i in p.indices) {
            val yi = p[i].first
            val xi = p[i].second
            val yj = p[j].first
            val xj = p[j].second
            if ((yi > lat) != (yj > lat) &&
                lon < (xj - xi) * (lat - yi) / (yj - yi) + xi
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    private val cache = HashMap<String, Pair<Double, Double>>()

    /** Convierte una dirección de texto en coordenadas. Llamar desde un hilo secundario. */
    fun geocode(ctx: Context, address: String): Pair<Double, Double>? {
        val q = if (address.contains("argentina", ignoreCase = true)) address else "$address, Argentina"
        synchronized(cache) {
            cache[q]?.let { return it }
        }
        var res: Pair<Double, Double>? = null
        try {
            if (Geocoder.isPresent()) {
                @Suppress("DEPRECATION")
                val l = Geocoder(ctx, Locale("es", "AR")).getFromLocationName(q, 1)
                if (!l.isNullOrEmpty()) res = Pair(l[0].latitude, l[0].longitude)
            }
        } catch (_: Exception) {
        }
        if (res == null) res = nominatim(q)
        if (res != null) {
            synchronized(cache) { cache[q] = res }
        }
        return res
    }

    private fun nominatim(q: String): Pair<Double, Double>? {
        return try {
            val url = URL(
                "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=ar&q=" +
                    URLEncoder.encode(q, "UTF-8")
            )
            val c = url.openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "ZonaSegura/1.0 (uso personal)")
            c.connectTimeout = 6000
            c.readTimeout = 6000
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val a = JSONArray(body)
            if (a.length() > 0) {
                val o: JSONObject = a.getJSONObject(0)
                Pair(o.getString("lat").toDouble(), o.getString("lon").toDouble())
            } else null
        } catch (_: Exception) {
            null
        }
    }
}
