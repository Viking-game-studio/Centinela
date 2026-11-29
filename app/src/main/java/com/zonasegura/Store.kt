package com.zonasegura

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ZoneStore {
    private fun prefs(c: Context) = c.getSharedPreferences("zonas", Context.MODE_PRIVATE)

    fun load(c: Context): MutableList<Zone> {
        return try {
            parse(JSONArray(prefs(c).getString("zones", "[]")))
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    private fun parse(arr: JSONArray): MutableList<Zone> {
        val out = mutableListOf<Zone>()
        try {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val pts = o.getJSONArray("p")
                val l = ArrayList<Pair<Double, Double>>()
                for (k in 0 until pts.length()) {
                    val a = pts.getJSONArray(k)
                    l.add(Pair(a.getDouble(0), a.getDouble(1)))
                }
                out.add(
                    Zone(
                        o.getString("n"), l,
                        o.optInt("lv", 3), o.optBoolean("all", true),
                        o.optInt("s", 0), o.optInt("e", 0),
                        o.optString("note", ""), o.optBoolean("rep", false)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    /** Copia de seguridad completa (zonas, niveles, horarios, notas y reportes) como texto JSON. */
    fun exportJson(c: Context): String {
        val root = JSONObject()
        root.put("format", "centinela.zones")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("zones", JSONArray(prefs(c).getString("zones", "[]")))
        return root.toString(2)
    }

    /**
     * Restaura una copia de seguridad de Centinela. Una zona con el mismo nombre se reemplaza.
     * Devuelve cuántas zonas se importaron.
     */
    fun importAny(c: Context, text: String): Int {
        val root = JSONObject(text)
        require(root.optString("format") == "centinela.zones") { "No es una copia de seguridad de Centinela" }
        val incoming = parse(root.getJSONArray("zones"))
        val current = load(c)
        for (z in incoming) {
            current.removeAll { it.name == z.name }
            current.add(z)
        }
        save(c, current)
        return incoming.size
    }

    /** Nivel (1 a 3) de una zona por su nombre; 3 si no se encuentra. */
    fun levelOf(c: Context, name: String): Int = load(c).firstOrNull { it.name == name }?.level ?: 3

    fun save(c: Context, zones: List<Zone>) {
        val arr = JSONArray()
        for (z in zones) {
            val o = JSONObject()
            o.put("n", z.name)
            val pts = JSONArray()
            for (p in z.points) {
                val a = JSONArray()
                a.put(p.first)
                a.put(p.second)
                pts.put(a)
            }
            o.put("p", pts)
            o.put("lv", z.level)
            o.put("all", z.allDay)
            o.put("s", z.startMin)
            o.put("e", z.endMin)
            o.put("note", z.note)
            o.put("rep", z.reported)
            arr.put(o)
        }
        prefs(c).edit().putString("zones", arr.toString()).apply()
    }
}

object LogStore {
    private const val MAX = 40

    private fun prefs(c: Context) = c.getSharedPreferences("registro", Context.MODE_PRIVATE)

    @Synchronized
    fun add(c: Context, line: String) {
        val old = try {
            JSONArray(prefs(c).getString("log", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            .format(java.util.Date())
        val neu = JSONArray()
        neu.put("[$stamp] $line")
        var i = 0
        while (i < old.length() && neu.length() < MAX) {
            neu.put(old.getString(i))
            i++
        }
        prefs(c).edit().putString("log", neu.toString()).apply()
    }

    @Synchronized
    fun all(c: Context): List<String> {
        val out = mutableListOf<String>()
        try {
            val a = JSONArray(prefs(c).getString("log", "[]"))
            for (i in 0 until a.length()) out.add(a.getString(i))
        } catch (_: Exception) {
        }
        return out
    }

    @Synchronized
    fun clear(c: Context) {
        prefs(c).edit().putString("log", "[]").apply()
    }
}


data class Entry(
    val time: Long,
    val verdict: String,      // "D" = zona insegura, "C" = fuera de las zonas, "U" = no pude ubicar
    val pickup: String,
    val pickupZone: String,   // "" = ninguna, "?" = no ubicada, o nombre de la zona
    val dest: String,
    val destZone: String,
    val episode: Long = 0L    // identifica el pedido: lecturas del mismo pedido se funden en una sola fila
)

object HistoryStore {
    private const val MAX = 30

    private fun prefs(c: Context) = c.getSharedPreferences("historial", Context.MODE_PRIVATE)

    @Synchronized
    fun add(c: Context, e: Entry) {
        val old = try {
            JSONArray(prefs(c).getString("items", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val first = if (old.length() > 0) old.getJSONObject(0) else null
        val sameEpisode = e.episode != 0L && first != null && first.optLong("e", 0L) == e.episode
        // Si ya había una alerta de este pedido, no la pisamos con una lectura "sin problema"
        if (sameEpisode && first!!.optString("v") == "D" && e.verdict != "D") return
        val neu = JSONArray()
        val o = JSONObject()
        o.put("e", e.episode)
        o.put("t", e.time)
        o.put("v", e.verdict)
        o.put("p", e.pickup)
        o.put("pz", e.pickupZone)
        o.put("d", e.dest)
        o.put("dz", e.destZone)
        neu.put(o)
        var i = if (sameEpisode) 1 else 0
        while (i < old.length() && neu.length() < MAX) {
            neu.put(old.getJSONObject(i))
            i++
        }
        prefs(c).edit().putString("items", neu.toString()).apply()
    }

    @Synchronized
    fun all(c: Context): List<Entry> {
        val out = mutableListOf<Entry>()
        try {
            val a = JSONArray(prefs(c).getString("items", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    Entry(
                        o.getLong("t"), o.getString("v"),
                        o.optString("p"), o.optString("pz"),
                        o.optString("d"), o.optString("dz"),
                        o.optLong("e", 0L)
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    @Synchronized
    fun clear(c: Context) {
        prefs(c).edit().putString("items", "[]").apply()
    }
}

object Prefs {
    private fun p(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    fun sound(c: Context) = p(c).getBoolean("sound", true)
    fun setSound(c: Context, v: Boolean) = p(c).edit().putBoolean("sound", v).apply()

    fun overlay(c: Context) = p(c).getBoolean("overlay", true)
    fun setOverlay(c: Context, v: Boolean) = p(c).edit().putBoolean("overlay", v).apply()

    fun vibrate(c: Context) = p(c).getBoolean("vibrate", true)
    fun setVibrate(c: Context, v: Boolean) = p(c).edit().putBoolean("vibrate", v).apply()

    fun bubble(c: Context) = p(c).getBoolean("bubble", true)
    fun setBubble(c: Context, v: Boolean) = p(c).edit().putBoolean("bubble", v).apply()
}
