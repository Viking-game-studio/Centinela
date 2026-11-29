package com.zonasegura

import android.animation.ValueAnimator
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private lateinit var statusChip: TextView
    private lateinit var heroCard: LinearLayout
    private lateinit var shield: ImageView
    private lateinit var pulse1: View
    private lateinit var pulse2: View
    private lateinit var heroTitle: TextView
    private lateinit var heroSub: TextView
    private lateinit var heroButtonBox: LinearLayout
    private lateinit var lastBox: LinearLayout
    private lateinit var setupBox: LinearLayout
    private lateinit var zonesBox: LinearLayout
    private lateinit var historyBox: LinearLayout

    private var pulseAnim: ValueAnimator? = null
    private var showTech = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG_TOP
        window.navigationBarColor = Ui.BG

        val pad = Ui.dp(this, 18)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad, pad, pad * 2)

        // ---------------- Encabezado ----------------
        val header = LinearLayout(this)
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL

        val logo = ImageView(this)
        logo.setImageResource(R.drawable.ic_launcher_fg)
        header.addView(logo, LinearLayout.LayoutParams(Ui.dp(this, 68), Ui.dp(this, 68)))

        val names = LinearLayout(this)
        names.orientation = LinearLayout.VERTICAL
        val word = Ui.text(this, "CENTINELA", 26f, Color.WHITE, true)
        word.letterSpacing = 0.08f
        word.paint.shader = LinearGradient(
            0f, 0f, word.paint.measureText("CENTINELA"), 0f,
            intArrayOf(Color.WHITE, Ui.LIGHT), null, Shader.TileMode.CLAMP
        )
        names.addView(word)
        names.addView(Ui.text(this, "Vigilancia de pedidos para Uber Moto", 12f, Ui.MUTED))
        header.addView(names, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        statusChip = Ui.chip(this, "● APAGADA", Ui.MUTED)
        header.addView(statusChip)
        root.addView(header)

        // ---------------- Tarjeta principal ----------------
        heroCard = Ui.card(this)
        heroCard.gravity = Gravity.CENTER_HORIZONTAL

        val size = Ui.dp(this, 132)
        val frame = FrameLayout(this)
        pulse1 = ring()
        pulse2 = ring()
        frame.addView(pulse1, FrameLayout.LayoutParams(size, size))
        frame.addView(pulse2, FrameLayout.LayoutParams(size, size))
        shield = ImageView(this)
        shield.setImageResource(R.drawable.ic_launcher_fg)
        frame.addView(shield, FrameLayout.LayoutParams(size, size))
        heroCard.addView(frame, LinearLayout.LayoutParams(size, size))

        heroTitle = Ui.text(this, "", 22f, Color.WHITE, true)
        heroTitle.gravity = Gravity.CENTER
        heroCard.addView(heroTitle)
        heroSub = Ui.text(this, "", 13f, Ui.MUTED)
        heroSub.gravity = Gravity.CENTER
        heroSub.setPadding(0, Ui.dp(this, 6), 0, 0)
        heroCard.addView(heroSub)
        heroButtonBox = LinearLayout(this)
        heroButtonBox.orientation = LinearLayout.VERTICAL
        heroCard.addView(
            heroButtonBox,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        root.addView(heroCard)

        // ---------------- Reporte rápido ----------------
        val quick = Ui.card(this)
        quick.addView(Ui.title(this, "Reporte rápido"))
        val qsub = Ui.text(this, "Marcá un lugar peligroso donde estás parado ahora.", 13f, Ui.MUTED)
        qsub.setPadding(0, Ui.dp(this, 4), 0, 0)
        quick.addView(qsub)
        val qrow = LinearLayout(this)
        qrow.orientation = LinearLayout.HORIZONTAL
        fun qbtn(label: String, color: Int, kind: Int) {
            val b = Ui.outline(this, label, color) {
                QuickReport.here(this, kind) { refresh() }
            }
            b.layoutParams = Ui.weighted(this)
            b.setSingleLine(true)
            qrow.addView(b)
        }
        qbtn("🚩 Robo", Ui.RED, QuickReport.ROBO)
        qbtn("🌑 Oscura", Color.parseColor("#FB923C"), QuickReport.OSCURA)
        qbtn("⚠ Conflictiva", Ui.YELLOW, QuickReport.CONFLICTIVA)
        quick.addView(qrow)
        root.addView(quick)

        // ---------------- Secciones que se rearman solas ----------------
        lastBox = Ui.card(this)
        root.addView(lastBox)
        setupBox = Ui.card(this)
        root.addView(setupBox)
        zonesBox = Ui.card(this)
        root.addView(zonesBox)

        // ---------------- Avisos ----------------
        val opt = Ui.card(this)
        opt.addView(Ui.title(this, "Cómo te aviso"))
        opt.addView(switchRow("Sonido de alarma", Prefs.sound(this)) { Prefs.setSound(this, it) })
        opt.addView(switchRow("Vibración", Prefs.vibrate(this)) { Prefs.setVibrate(this, it) })
        opt.addView(switchRow("Cartel rojo sobre Uber", Prefs.overlay(this)) { Prefs.setOverlay(this, it) })
        opt.addView(switchRow("Botón flotante de reporte", Prefs.bubble(this)) {
            Prefs.setBubble(this, it)
            if (CaptureService.running) {
                if (it) QuickBubble.show(this) else QuickBubble.hide(this)
            }
        })
        opt.addView(Ui.outline(this, "Probar la alarma") {
            AlertHelper.alert(
                applicationContext, "⚠ ZONA INSEGURA", "Retiro en Zona 10 · Destino en Zona 9",
                "Retiro: Lavoisier, Ingeniero Pablo Nogues  ⚠ Zona 10\n" +
                    "Destino: Avenida Libertador General San Martín, Villa De Mayo  ⚠ Zona 9"
            )
        })
        root.addView(opt)

        // ---------------- Probar una dirección ----------------
        val test = Ui.card(this)
        test.addView(Ui.title(this, "Probar una dirección"))
        val tsub = Ui.text(this, "Fijate si una dirección cae en alguna de tus zonas.", 13f, Ui.MUTED)
        tsub.setPadding(0, Ui.dp(this, 4), 0, 0)
        test.addView(tsub)
        val addr = Ui.input(this, "Ej: Tte Agneta, Bella Vista, San Miguel")
        test.addView(addr)
        test.addView(Ui.primary(this, "Probar dirección") {
            val q = addr.text.toString().trim()
            if (q.isEmpty()) {
                Toast.makeText(this, "Escribí una dirección", Toast.LENGTH_SHORT).show()
            } else {
                thread {
                    val pt = Geo.geocode(applicationContext, q)
                    val msg = if (pt == null) {
                        "No pude ubicar esa dirección"
                    } else {
                        val z = ZoneStore.load(applicationContext)
                            .firstOrNull { Geo.contains(it, pt.first, pt.second) }
                        if (z != null) "⚠ ZONA INSEGURA: ${z.name}" else "Fuera de tus zonas marcadas"
                    }
                    runOnUiThread { Toast.makeText(this, msg, Toast.LENGTH_LONG).show() }
                }
            }
        })
        root.addView(test)

        historyBox = Ui.card(this)
        root.addView(historyBox)

        val scroll = ScrollView(this)
        scroll.background = Ui.screenBackground()
        scroll.isFillViewport = true
        scroll.addView(root)
        setContentView(scroll)

        // Entrada suave de las tarjetas, una tras otra
        for (i in 0 until root.childCount) {
            val v = root.getChildAt(i)
            v.alpha = 0f
            v.translationY = Ui.dp(this, 26).toFloat()
            v.animate().alpha(1f).translationY(0f).setStartDelay(i * 70L).setDuration(380).start()
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    override fun onResume() {
        super.onResume()
        CaptureService.appVisible = true
        refresh()
    }

    override fun onPause() {
        super.onPause()
        CaptureService.appVisible = false
        pulseAnim?.cancel()
        pulseAnim = null
    }

    private fun postRefresh() {
        Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 800)
    }

    private fun startCaptureRequest() {
        val mpm = getSystemService(MediaProjectionManager::class.java)
        startActivityForResult(mpm.createScreenCaptureIntent(), 78)
    }

    // ---------------------------------------------------------------- pantalla

    private fun refresh() {
        val on = CaptureService.running

        Ui.styleChip(this, statusChip, if (on) "● ACTIVA" else "● APAGADA", if (on) Ui.GREEN else Ui.MUTED)
        heroTitle.text = if (on) "Vigilancia activa" else "Vigilancia apagada"
        heroTitle.setTextColor(if (on) Ui.GREEN else Color.WHITE)
        heroSub.text = if (on) {
            "Leyendo los pedidos de Uber en pantalla.\nSe pausa mientras tenés esta app abierta."
        } else {
            "Activala cuando te conectes en Uber."
        }
        heroCard.background = Ui.gradientShape(
            this,
            if (on) Color.parseColor("#12301F") else Ui.PANEL_TOP,
            Ui.PANEL_BOTTOM,
            if (on) Ui.GREEN else Ui.BORDER_SOFT,
            22,
            if (on) 2 else 1
        )
        shield.alpha = if (on) 1f else 0.55f
        setPulse(on)

        heroButtonBox.removeAllViews()
        if (on) {
            heroButtonBox.addView(Ui.outline(this, "Detener vigilancia", Ui.RED) {
                startService(Intent(this, CaptureService::class.java).setAction("STOP"))
                postRefresh()
            })
        } else {
            heroButtonBox.addView(Ui.primary(this, "Activar vigilancia") {
                if (QuickReport.hasLocation(this)) {
                    startCaptureRequest()
                } else {
                    requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 91)
                }
            })
        }

        fillLast()
        fillSetup()
        fillZones()
        fillHistory()
    }

    private fun ring(): View {
        val v = View(this)
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(Color.TRANSPARENT)
        g.setStroke(Ui.dp(this, 3), Ui.LIGHT)
        v.background = g
        v.alpha = 0f
        return v
    }

    private fun ringStep(v: View, p: Float) {
        val s = 0.55f + p * 0.75f
        v.scaleX = s
        v.scaleY = s
        v.alpha = (1f - p) * 0.7f
    }

    private fun setPulse(on: Boolean) {
        if (!on) {
            pulseAnim?.cancel()
            pulseAnim = null
            pulse1.alpha = 0f
            pulse2.alpha = 0f
            return
        }
        if (pulseAnim != null) return
        val a = ValueAnimator.ofFloat(0f, 1f)
        a.duration = 2200
        a.repeatCount = ValueAnimator.INFINITE
        a.interpolator = LinearInterpolator()
        a.addUpdateListener { va ->
            val p = va.animatedValue as Float
            ringStep(pulse1, p)
            ringStep(pulse2, (p + 0.5f) % 1f)
        }
        a.start()
        pulseAnim = a
    }

    private fun fillLast() {
        lastBox.removeAllViews()
        val e = HistoryStore.all(this).firstOrNull()

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.addView(
            Ui.label(this, "Último pedido"),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        if (e != null) top.addView(Ui.text(this, hour(e.time), 12f, Ui.MUTED))
        lastBox.addView(top)

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(0, Ui.dp(this, 12), 0, 0)

        if (e == null) {
            val icon = Ui.circleIcon(this, "◎", Ui.MUTED, 46)
            (icon.layoutParams as LinearLayout.LayoutParams).rightMargin = Ui.dp(this, 14)
            head.addView(icon)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(Ui.text(this, "Esperando pedidos", 18f, Color.WHITE, true))
            col.addView(Ui.text(this, "Cuando llegue uno, lo ves acá.", 13f, Ui.MUTED))
            head.addView(col)
            lastBox.addView(head)
            lastBox.background = Ui.gradientShape(this, Ui.PANEL_TOP, Ui.PANEL_BOTTOM, Ui.BORDER_SOFT, 22, 1)
            return
        }

        val color: Int
        val symbol: String
        val titleText: String
        val subText: String
        val tint: Int
        when (e.verdict) {
            "D" -> {
                color = Ui.RED; symbol = "⚠"; titleText = "Zona insegura"
                subText = "Mirá bien este pedido antes de aceptar."
                tint = Color.parseColor("#3B1620")
            }
            "U" -> {
                color = Ui.YELLOW; symbol = "?"; titleText = "No pude ubicar una dirección"
                subText = "Revisá este pedido a mano."
                tint = Color.parseColor("#33290F")
            }
            else -> {
                color = Ui.GREEN; symbol = "✓"; titleText = "Fuera de tus zonas"
                subText = "El retiro y el destino no caen en zonas marcadas."
                tint = Color.parseColor("#12301F")
            }
        }
        val icon = Ui.circleIcon(this, symbol, color, 46)
        (icon.layoutParams as LinearLayout.LayoutParams).rightMargin = Ui.dp(this, 14)
        head.addView(icon)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.text(this, titleText, 20f, color, true))
        col.addView(Ui.text(this, subText, 13f, Ui.MUTED))
        head.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        lastBox.addView(head)

        lastBox.addView(Ui.divider(this))
        lastBox.addView(endpointBlock("Retiro", e.pickup, e.pickupZone))
        lastBox.addView(endpointBlock("Destino", e.dest, e.destZone))

        lastBox.background = Ui.gradientShape(this, tint, Ui.PANEL_BOTTOM, color, 22, if (e.verdict == "D") 2 else 1)
    }

    private fun endpointBlock(label: String, address: String, zone: String): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(0, Ui.dp(this, 12), 0, 0)
        box.addView(Ui.label(this, label, Ui.MUTED))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, Ui.dp(this, 3), 0, 0)
        val danger = zone.isNotEmpty() && zone != "?"
        row.addView(
            Ui.text(this, short(address), 16f, if (danger) Ui.RED else Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        if (address.isNotEmpty()) {
            when {
                danger -> row.addView(Ui.chip(this, zone, levelColor(ZoneStore.levelOf(this, zone))))
                zone == "?" -> row.addView(Ui.chip(this, "sin ubicar", Ui.YELLOW))
                else -> row.addView(Ui.chip(this, "libre", Ui.GREEN))
            }
        }
        box.addView(row)
        return box
    }

    private fun fillSetup() {
        setupBox.removeAllViews()
        setupBox.addView(Ui.title(this, "Para que funcione"))

        val nm = getSystemService(NotificationManager::class.java)
        val notifOk = nm.areNotificationsEnabled()
        setupBox.addView(
            checkRow(
                notifOk, "Avisos del sistema",
                if (notifOk) "Permitidos" else "Sin permiso: la alarma no se vería"
            )
        )
        if (!notifOk) {
            setupBox.addView(Ui.outline(this, "Permitir avisos") {
                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                i.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                startActivity(i)
            })
        }

        val overlayOk = AlertOverlay.canShow(this)
        setupBox.addView(
            checkRow(
                overlayOk, "Cartel rojo sobre Uber",
                if (overlayOk) "Permitido" else "Falta el permiso \"Mostrar sobre otras apps\""
            )
        )
        if (!overlayOk) {
            setupBox.addView(Ui.outline(this, "Permitir cartel sobre otras apps") {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            })
        }

        val locOk = QuickReport.hasLocation(this)
        setupBox.addView(
            checkRow(
                locOk, "Ubicación (reporte rápido)",
                if (locOk) "Permitida" else "Falta para poder reportar donde estás"
            )
        )
        if (!locOk) {
            setupBox.addView(Ui.outline(this, "Permitir ubicación") {
                requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 92)
            })
        }

        val n = ZoneStore.load(this).size
        setupBox.addView(
            checkRow(
                n > 0, "Zonas peligrosas",
                if (n > 0) "$n guardadas" else "Todavía no cargaste ninguna"
            )
        )

        val info = Ui.text(
            this,
            "Al activar la vigilancia, Android te pide permiso para ver la pantalla. " +
                "Te lo pide cada vez que la activás. La imagen no se guarda ni se envía.",
            12f, Ui.MUTED
        )
        info.setPadding(0, Ui.dp(this, 14), 0, 0)
        setupBox.addView(info)
    }

    private fun fillZones() {
        zonesBox.removeAllViews()
        val zones = ZoneStore.load(this)

        val top = LinearLayout(this)
        top.orientation = LinearLayout.HORIZONTAL
        top.gravity = Gravity.CENTER_VERTICAL
        top.addView(
            Ui.title(this, "Mis zonas peligrosas"),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        top.addView(Ui.chip(this, "${zones.size}", Ui.LIGHT))
        zonesBox.addView(top)

        if (zones.isEmpty()) {
            val t = Ui.text(this, "No tenés zonas. Dibujalas en el mapa o reportá un lugar.", 13f, Ui.YELLOW)
            t.setPadding(0, Ui.dp(this, 8), 0, 0)
            zonesBox.addView(t)
        } else {
            val flow = FlowLayout(this, Ui.dp(this, 6), Ui.dp(this, 6))
            flow.setPadding(0, Ui.dp(this, 10), 0, 0)
            for (z in zones.take(14)) {
                val c = levelColor(z.level)
                val tag = (if (z.reported) "🚩 " else "") + z.name + (if (z.allDay) "" else " · " + z.scheduleText())
                flow.addView(Ui.chip(this, tag, if (z.activeNow()) c else Ui.MUTED))
            }
            if (zones.size > 14) flow.addView(Ui.chip(this, "+${zones.size - 14} más", Ui.MUTED))
            zonesBox.addView(
                flow,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        zonesBox.addView(Ui.primary(this, "Dibujar o editar zonas") {
            startActivity(Intent(this, ZonesActivity::class.java))
        })
        zonesBox.addView(Ui.outline(this, "Guardar copia de seguridad") {
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            i.addCategory(Intent.CATEGORY_OPENABLE)
            i.type = "application/json"
            i.putExtra(
                Intent.EXTRA_TITLE,
                "centinela-zonas-" + SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(Date()) + ".json"
            )
            startActivityForResult(i, 79)
        })
        zonesBox.addView(Ui.outline(this, "Restaurar copia de seguridad") {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
            i.addCategory(Intent.CATEGORY_OPENABLE)
            i.type = "*/*"
            startActivityForResult(i, 77)
        })
    }

    private fun fillHistory() {
        historyBox.removeAllViews()
        historyBox.addView(Ui.title(this, "Historial"))
        val items = HistoryStore.all(this)
        if (items.isEmpty()) {
            val t = Ui.text(this, "Acá van a aparecer los pedidos que se lean.", 13f, Ui.MUTED)
            t.setPadding(0, Ui.dp(this, 6), 0, 0)
            historyBox.addView(t)
        }
        for ((index, e) in items.take(15).withIndex()) {
            if (index > 0) historyBox.addView(Ui.divider(this))
            val color: Int
            val symbol: String
            val label: String
            when (e.verdict) {
                "D" -> { color = Ui.RED; symbol = "⚠"; label = "Zona insegura" }
                "U" -> { color = Ui.YELLOW; symbol = "?"; label = "Sin ubicar" }
                else -> { color = Ui.GREEN; symbol = "✓"; label = "Fuera de zonas" }
            }
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(0, Ui.dp(this, 12), 0, 0)
            val icon = Ui.circleIcon(this, symbol, color, 36)
            (icon.layoutParams as LinearLayout.LayoutParams).rightMargin = Ui.dp(this, 12)
            row.addView(icon)
            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL
            col.addView(Ui.text(this, label, 14f, color, true))
            col.addView(
                Ui.text(
                    this,
                    short(e.pickup) + mark(e.pickupZone) + "  →  " + short(e.dest) + mark(e.destZone),
                    12f, Ui.MUTED
                )
            )
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(Ui.text(this, hour(e.time), 12f, Ui.MUTED))
            historyBox.addView(row)
        }

        historyBox.addView(Ui.outline(this, if (showTech) "Ocultar registro técnico" else "Ver registro técnico") {
            showTech = !showTech
            refresh()
        })
        if (showTech) {
            val raw = LogStore.all(this).joinToString("\n\n")
            val tv = Ui.text(this, if (raw.isEmpty()) "(vacío)" else raw, 11f, Ui.MUTED)
            tv.setTextIsSelectable(true)
            tv.setPadding(0, Ui.dp(this, 12), 0, 0)
            historyBox.addView(tv)
        }
        historyBox.addView(Ui.outline(this, "Borrar historial", Ui.RED) {
            HistoryStore.clear(this)
            LogStore.clear(this)
            refresh()
        })
    }

    // ---------------------------------------------------------------- piezas

    private fun switchRow(label: String, initial: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, Ui.dp(this, 12), 0, 0)
        row.addView(
            Ui.text(this, label, 15f, Ui.TEXT),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val sw = Switch(this)
        Ui.tintSwitch(sw)
        sw.isChecked = initial
        sw.setOnCheckedChangeListener { _, checked -> onChange(checked) }
        row.addView(sw)
        return row
    }

    private fun checkRow(ok: Boolean, title: String, detail: String): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, Ui.dp(this, 14), 0, 0)
        val icon = Ui.circleIcon(this, if (ok) "✓" else "!", if (ok) Ui.GREEN else Ui.YELLOW, 36)
        (icon.layoutParams as LinearLayout.LayoutParams).rightMargin = Ui.dp(this, 12)
        row.addView(icon)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.addView(Ui.text(this, title, 15f, Ui.TEXT, true))
        col.addView(Ui.text(this, detail, 12f, Ui.MUTED))
        row.addView(col)
        return row
    }

    private fun levelColor(l: Int): Int = when (l) {
        1 -> Ui.YELLOW
        2 -> Color.parseColor("#FB923C")
        else -> Ui.RED
    }

    private fun short(address: String): String {
        if (address.isEmpty()) return "—"
        return address.split(",").map { it.trim() }.take(2).joinToString(", ")
    }

    private fun mark(zone: String): String = when {
        zone.isEmpty() -> ""
        zone == "?" -> " (sin ubicar)"
        else -> " ⚠ $zone"
    }

    private fun hour(t: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t))

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 91) startCaptureRequest() // se activa igual, con o sin ubicación
        refresh()
    }

    // ---------------------------------------------------------------- resultados

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 78) {
            if (resultCode == RESULT_OK && data != null) {
                val i = Intent(this, CaptureService::class.java)
                i.putExtra("code", resultCode)
                i.putExtra("data", data)
                startForegroundService(i)
                Toast.makeText(this, "Vigilancia activada", Toast.LENGTH_SHORT).show()
            }
            postRefresh()
            refresh()
            return
        }
        if (requestCode == 79) {
            val out = data?.data
            if (resultCode == RESULT_OK && out != null) {
                try {
                    contentResolver.openOutputStream(out)!!.use { it.write(ZoneStore.exportJson(this).toByteArray()) }
                    Toast.makeText(this, "Copia guardada (${ZoneStore.load(this).size} zonas)", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "No pude guardar la copia: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
            return
        }
        if (requestCode != 77 || resultCode != RESULT_OK || data == null) return
        val uri = data.data ?: return
        try {
            val text = contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val n = ZoneStore.importAny(this, text)
            Toast.makeText(this, "Zonas importadas: $n", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "No pude leer el archivo: ${e.message}", Toast.LENGTH_LONG).show()
        }
        refresh()
    }
}
