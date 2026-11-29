package com.zonasegura

import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Un barrio o localidad con su contorno, tal como lo marca OpenStreetMap. */
data class Area(val name: String, val full: String, val rings: List<List<Pair<Double, Double>>>)

object Places {

    /** Busca localidades, barrios o partidos por nombre. Llamar desde un hilo secundario. */
    fun search(query: String): List<Area> {
        val out = ArrayList<Area>()
        try {
            val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&polygon_geojson=1" +
                "&polygon_threshold=0.0002&limit=8&countrycodes=ar&accept-language=es&q=" +
                URLEncoder.encode(query, "UTF-8")
            val c = URL(url).openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", "com.zonasegura Centinela")
            c.connectTimeout = 15000
            c.readTimeout = 20000
            val body = c.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val g = o.optJSONObject("geojson") ?: continue
                val type = g.optString("type")
                val coords = g.optJSONArray("coordinates") ?: continue
                val rings = ArrayList<List<Pair<Double, Double>>>()
                if (type == "Polygon") {
                    ring(coords.getJSONArray(0))?.let { rings.add(it) }
                } else if (type == "MultiPolygon") {
                    for (k in 0 until coords.length()) {
                        ring(coords.getJSONArray(k).getJSONArray(0))?.let { rings.add(it) }
                    }
                } else continue
                if (rings.isEmpty()) continue

                // Nos quedamos con las partes grandes (las islitas se descartan)
                val biggest = rings.maxOf { area(it) }
                val keep = rings.filter { area(it) >= biggest * 0.05 }
                    .sortedByDescending { area(it) }
                    .take(4)
                val full = o.optString("display_name")
                val name = o.optString("name").ifBlank { full.substringBefore(",") }
                out.add(Area(name, full, keep))
            }
        } catch (_: Exception) {
        }
        return out
    }

    /** Pasa un anillo [lon, lat] a (lat, lon) y lo simplifica para que no pese de más. */
    private fun ring(a: JSONArray): List<Pair<Double, Double>>? {
        val pts = ArrayList<Pair<Double, Double>>()
        for (i in 0 until a.length()) {
            val p = a.getJSONArray(i)
            pts.add(Pair(p.getDouble(1), p.getDouble(0)))
        }
        if (pts.size < 4) return null
        if (pts.first() == pts.last()) pts.removeAt(pts.size - 1)
        var tol = 0.00015 // unos 15 metros
        var s = simplify(pts, tol)
        while (s.size > 300 && tol < 0.003) {
            tol *= 1.6
            s = simplify(pts, tol)
        }
        return if (s.size >= 3) s else null
    }

    private fun area(p: List<Pair<Double, Double>>): Double {
        var s = 0.0
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            s += a.second * b.first - b.second * a.first
        }
        return Math.abs(s) / 2
    }

    /** Douglas-Peucker: saca puntos que casi no cambian la forma. */
    private fun simplify(pts: List<Pair<Double, Double>>, tol: Double): List<Pair<Double, Double>> {
        if (pts.size < 4) return pts
        val keep = BooleanArray(pts.size)
        keep[0] = true
        keep[pts.size - 1] = true
        val stack = ArrayDeque<IntArray>()
        stack.add(intArrayOf(0, pts.size - 1))
        while (stack.isNotEmpty()) {
            val (s, e) = stack.removeLast()
            var maxD = 0.0
            var idx = -1
            for (i in s + 1 until e) {
                val d = dist(pts[i], pts[s], pts[e])
                if (d > maxD) {
                    maxD = d
                    idx = i
                }
            }
            if (idx != -1 && maxD > tol) {
                keep[idx] = true
                stack.add(intArrayOf(s, idx))
                stack.add(intArrayOf(idx, e))
            }
        }
        return pts.filterIndexed { i, _ -> keep[i] }
    }

    private fun dist(p: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
        val dx = b.second - a.second
        val dy = b.first - a.first
        val len2 = dx * dx + dy * dy
        if (len2 == 0.0) return Math.hypot(p.second - a.second, p.first - a.first)
        val t = (((p.second - a.second) * dx + (p.first - a.first) * dy) / len2).coerceIn(0.0, 1.0)
        return Math.hypot(p.second - (a.second + t * dx), p.first - (a.first + t * dy))
    }
}
