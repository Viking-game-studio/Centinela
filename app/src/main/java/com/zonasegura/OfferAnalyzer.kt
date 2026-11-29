package com.zonasegura

import android.content.Context
import android.os.SystemClock
import java.text.Normalizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Recibe lo que se lee de la pantalla, detecta pedidos, saca las direcciones y avisa si caen en
 * una zona marcada. Cada pedido es un "episodio": mientras sea el mismo pedido en pantalla,
 * la alarma suena UNA sola vez, aunque se lea muchas veces con pequeñas diferencias.
 */
object OfferAnalyzer {
    private val exec = Executors.newSingleThreadExecutor()

    private val kmMin = Regex("\\d\\s*(km|min)\\b", RegexOption.IGNORE_CASE)
    private val minWord = Regex("\\d\\s*min", RegexOption.IGNORE_CASE)
    private val leadingTrip = Regex("^\\d+\\s*min\\s*\\(\\s*[\\d.,]+\\s*km\\s*\\)\\s*", RegexOption.IGNORE_CASE)
    private val letters = Regex("\\p{L}{3,}")
    private val tripSplit = Regex("(?=\\d+\\s*min\\s*\\(\\s*[\\d.,]+\\s*km\\s*\\))")

    // --- Estado del pedido que está en pantalla ahora ---
    private var episodeId = 0L
    private var episodeAddrs: List<String> = emptyList()
    private var episodeAlerted = AtomicBoolean(false)
    private var analyses = 0
    private var misses = 0
    private var lastSeen = 0L
    private var emptyLogged = false

    /** ¿Este texto parece la tarjeta de un pedido (precio, minutos y km)? */
    fun looksLikeOffer(text: String): Boolean {
        val hasKm = text.contains("km", ignoreCase = true)
        val minCount = minWord.findAll(text).count()
        return hasKm && ((text.contains("$") && minCount >= 1) || minCount >= 2)
    }

    // Texto de la tarjeta que NO es una dirección: calificación del pasajero, "Verificado", etc.
    private val junk = Regex(
        "verificad|calificaci|\\(\\s*\\d+\\s*\\)|^[*★\\s]*\\d+[,.]\\d+\\b",
        RegexOption.IGNORE_CASE
    )
    private val numToken = Regex("\\b[0-9IlO|]{2,}\\b|\\b[Il|]\\d+\\b")

    /** Corrige errores típicos de lectura en los números: "1l46" -> "1146", "I229" -> "1229". */
    private fun fixDigits(s: String): String =
        numToken.replace(s) { m ->
            val t = m.value
            if (t.none { it.isDigit() }) t
            else t.map { ch -> if (ch == 'I' || ch == 'l' || ch == '|') '1' else if (ch == 'O') '0' else ch }
                .joinToString("")
        }

    /** Líneas que parecen direcciones: en orden, primero retiro y después destino. */
    fun addresses(text: String): List<String> =
        text.split("\n")
            .flatMap { it.split(tripSplit) }
            .map { leadingTrip.replace(it.trim(), "").trim() }
            .filter {
                it.contains(",") && !it.contains("$") && it.length > 6 &&
                    letters.containsMatchIn(it) && !kmMin.containsMatchIn(it) &&
                    !junk.containsMatchIn(it)
            }
            .map { fixDigits(it) }
            .distinct()

    /** Compatibilidad: archivos viejos que pudieron quedar en el repositorio todavía llaman a esto. */
    fun analyze(ctx: Context, text: String) {
        onFrame(ctx, text)
    }

    /**
     * Se llama con CADA lectura de pantalla. [text] es el texto leído, o null si no hay nada útil.
     */
    @Synchronized
    fun onFrame(ctx: Context, text: String?) {
        val offer = text != null && looksLikeOffer(text)
        if (!offer || text == null) {
            // Si se pierde el pedido en 2 lecturas seguidas, se considera terminado
            if (episodeId != 0L) {
                misses++
                if (misses >= 2) episodeId = 0L
            }
            return
        }
        misses = 0

        val addrs = addresses(text)
        val now = SystemClock.elapsedRealtime()
        val isNew = episodeId == 0L ||
            now - lastSeen > 30000 ||
            (addrs.isNotEmpty() && episodeAddrs.isNotEmpty() && !similar(addrs, episodeAddrs))
        if (isNew) {
            episodeId = System.currentTimeMillis()
            episodeAddrs = emptyList()
            episodeAlerted = AtomicBoolean(false)
            analyses = 0
            emptyLogged = false
        }
        lastSeen = now

        if (addrs.isEmpty()) {
            if (!emptyLogged) {
                emptyLogged = true
                LogStore.add(ctx, "PEDIDO: " + text.replace("\n", " | ") + "\n→ No encontré direcciones en el texto")
            }
            return
        }
        if (episodeAddrs.isEmpty()) episodeAddrs = addrs
        if (analyses >= 2) return // como mucho 2 análisis por pedido (el segundo corrige lecturas incompletas)
        analyses++

        val ep = episodeId
        val flag = episodeAlerted
        exec.execute { run(ctx, text, addrs, ep, flag) }
    }

    // ---------- ¿Es el mismo pedido? (tolera errores de lectura) ----------

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("[^a-z0-9]"), "")

    private fun trigrams(s: String): Set<String> {
        val out = HashSet<String>()
        for (i in 0..(s.length - 3)) out.add(s.substring(i, i + 3))
        return out
    }

    private fun similar(a: List<String>, b: List<String>): Boolean {
        val x = trigrams(norm(a.take(2).joinToString("")))
        val y = trigrams(norm(b.take(2).joinToString("")))
        if (x.isEmpty() || y.isEmpty()) return true
        val inter = x.count { it in y }
        val union = x.size + y.size - inter
        return inter.toDouble() / union >= 0.4
    }

    // ---------- Análisis ----------

    private fun shortAddr(a: String): String =
        a.split(",").map { it.trim() }.take(2).joinToString(", ")

    private fun run(ctx: Context, text: String, addrs: List<String>, episode: Long, alerted: AtomicBoolean) {
        val sb = StringBuilder("PEDIDO: " + text.replace("\n", " | "))

        val zones = ZoneStore.load(ctx)
        val labels = listOf("Retiro", "Destino")
        val bad = mutableListOf<String>()
        val hitZones = mutableListOf<Zone>()
        val found = mutableListOf<Pair<String, String>>() // dirección, zona ("" ninguna, "?" no ubicada)

        addrs.take(2).forEachIndexed { i, addr ->
            val pt = Geo.geocode(ctx, addr)
            if (pt == null) {
                found.add(Pair(addr, "?"))
                sb.append("\n→ ${labels[i]} '$addr': no pude ubicarla en el mapa")
            } else {
                val inside = zones.filter { Geo.contains(it, pt.first, pt.second) }
                val z = inside.filter { it.activeNow() }.maxByOrNull { it.level }
                if (z == null && inside.isNotEmpty()) {
                    sb.append("\n→ ${labels[i]} '$addr': en ${inside[0].name} pero fuera de horario (${inside[0].scheduleText()})")
                }
                if (z != null) {
                    hitZones.add(z)
                    bad.add("${labels[i]} en ${z.name}")
                    found.add(Pair(addr, z.name))
                    sb.append("\n→ ${labels[i]} '$addr': ZONA INSEGURA (${z.name})")
                } else {
                    found.add(Pair(addr, ""))
                    sb.append("\n→ ${labels[i]} '$addr': ok")
                }
            }
        }

        val verdict = when {
            bad.isNotEmpty() -> "D"
            found.any { it.second == "?" } -> "U"
            else -> "C"
        }
        HistoryStore.add(
            ctx,
            Entry(
                System.currentTimeMillis(), verdict,
                found.getOrNull(0)?.first ?: "", found.getOrNull(0)?.second ?: "",
                found.getOrNull(1)?.first ?: "", found.getOrNull(1)?.second ?: "",
                episode
            )
        )

        // La alarma suena una sola vez por pedido
        if (bad.isNotEmpty() && alerted.compareAndSet(false, true)) {
            val detail = found.mapIndexed { i, f ->
                val zone = if (f.second.isNotEmpty() && f.second != "?") "  ⚠ " + f.second else ""
                labels[i] + ": " + shortAddr(f.first) + zone
            }.joinToString("\n")
            val top = hitZones.maxByOrNull { it.level }!!
            val notes = hitZones.filter { it.note.isNotBlank() }.joinToString("\n") { "📝 ${it.name}: ${it.note}" }
            val title = when (top.level) {
                1 -> "ℹ ZONA DE ATENCIÓN"
                2 -> "⚠ PRECAUCIÓN"
                else -> "⚠ ZONA INSEGURA"
            }
            AlertHelper.alert(
                ctx, title, bad.joinToString(" · "),
                if (notes.isEmpty()) detail else detail + "\n" + notes, top.level
            )
        }
        LogStore.add(ctx, sb.toString())
    }
}
