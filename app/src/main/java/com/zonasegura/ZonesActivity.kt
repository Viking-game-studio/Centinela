package com.zonasegura

import android.app.Activity
import android.Manifest
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.view.Gravity
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline

class ZonesActivity : Activity() {

    private lateinit var map: MapView
    private lateinit var hint: TextView
    private val current = ArrayList<GeoPoint>()
    private var zones: MutableList<Zone> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Ui.BG_TOP
        window.navigationBarColor = Ui.BG

        Configuration.getInstance().load(applicationContext, getSharedPreferences("osm", MODE_PRIVATE))
        Configuration.getInstance().userAgentValue = packageName
        Configuration.getInstance().osmdroidBasePath = java.io.File(cacheDir, "osm")
        Configuration.getInstance().osmdroidTileCache = java.io.File(cacheDir, "osm/tiles")

        zones = ZoneStore.load(this)

        map = MapView(this)
        map.setTileSource(TileSourceFactory.MAPNIK)
        map.setMultiTouchControls(true)
        map.controller.setZoom(12.0)
        val first = zones.firstOrNull()?.points?.firstOrNull()
        map.controller.setCenter(
            if (first != null) GeoPoint(first.first, first.second) else GeoPoint(-34.52, -58.70)
        )

        val pad = Ui.dp(this, 16)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.background = Ui.screenBackground()
        root.setPadding(pad, pad, pad, pad)

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val back = Ui.circleIcon(this, "‹", Ui.LIGHT, 40)
        back.textSize = 24f
        back.setOnClickListener { finish() }
        (back.layoutParams as LinearLayout.LayoutParams).rightMargin = Ui.dp(this, 12)
        head.addView(back)
        head.addView(Ui.text(this, "Mis zonas peligrosas", 22f, Ui.TEXT, true))
        root.addView(head)
        hint = Ui.text(this, "", 13f, Ui.MUTED)
        hint.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10))
        root.addView(hint)

        val mapBox = LinearLayout(this)
        mapBox.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2))
        mapBox.background = Ui.shape(this, Ui.PANEL, Ui.BORDER, 20, 2)
        val mapFrame = FrameLayout(this)
        mapFrame.addView(map, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val cross = Ui.text(this, "✛", 26f, Ui.withAlpha(Color.WHITE, 230), true)
        cross.setShadowLayer(6f, 0f, 0f, Color.BLACK)
        mapFrame.addView(cross, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        mapBox.addView(mapFrame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(mapBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Panel de acciones: dos filas de botones cuadrados, siempre de una sola línea
        val panel = LinearLayout(this)
        panel.orientation = LinearLayout.VERTICAL
        panel.setPadding(0, Ui.dp(this, 2), 0, 0)
        panel.addView(Ui.outline(this, "🔎 Agregar localidad o barrio completo") { addLocality() })
        val r1 = LinearLayout(this)
        r1.orientation = LinearLayout.HORIZONTAL
        r1.addView(tile("✔", "Guardar", Ui.LIGHT, true) { saveZone() })
        r1.addView(tile("↺", "Deshacer", Ui.LIGHT, false) {
            if (current.isNotEmpty()) current.removeAt(current.size - 1)
            redraw()
        })
        r1.addView(tile("✖", "Borrar", Ui.RED, false) { deleteZoneDialog() })
        val r2 = LinearLayout(this)
        r2.orientation = LinearLayout.HORIZONTAL
        r2.addView(tile("◎", "Ubicación", Ui.LIGHT, false) { goToMe() })
        r2.addView(tile("⚑", "Reportar", Ui.YELLOW, false) { reportHere() })
        r2.addView(tile("✎", "Editar", Ui.LIGHT, false) { editZoneDialog() })
        panel.addView(r1)
        panel.addView(r2)
        root.addView(panel)

        setContentView(root)
        redraw()
    }

    private fun tile(symbol: String, label: String, color: Int, filled: Boolean, onClick: () -> Unit): LinearLayout {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.gravity = Gravity.CENTER
        val tc = if (filled) Ui.BG else color
        if (filled) {
            val g = android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#D4A5FF"), Color.parseColor("#B070F8"))
            )
            g.cornerRadius = Ui.dp(this, 18).toFloat()
            t.background = g
        } else {
            t.background = Ui.shape(this, Ui.withAlpha(color, 22), Ui.withAlpha(color, 120), 18, 1)
        }
        val sym = Ui.text(this, symbol, 19f, tc, true)
        sym.gravity = Gravity.CENTER
        val lab = Ui.text(this, label, 12f, tc, true)
        lab.gravity = Gravity.CENTER
        lab.setSingleLine(true)
        t.addView(sym)
        t.addView(lab)
        t.setOnClickListener { onClick() }
        val lp = LinearLayout.LayoutParams(0, Ui.dp(this, 64), 1f)
        lp.topMargin = Ui.dp(this, 8)
        lp.leftMargin = Ui.dp(this, 4)
        lp.rightMargin = Ui.dp(this, 4)
        t.layoutParams = lp
        return t
    }

    // ---------- Localidad o barrio completo ----------

    private fun addLocality() {
        val input = Ui.input(this, "Ej: Villa de Mayo")
        val box = LinearLayout(this)
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), 0)
        box.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        AlertDialog.Builder(this)
            .setTitle("¿Qué localidad o barrio?")
            .setView(box)
            .setPositiveButton("Buscar") { _, _ ->
                val q = input.text.toString().trim()
                if (q.isEmpty()) return@setPositiveButton
                Toast.makeText(this, "Buscando…", Toast.LENGTH_SHORT).show()
                Thread {
                    val found = Places.search(q)
                    runOnUiThread { showAreas(q, found) }
                }.start()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun showAreas(q: String, found: List<Area>) {
        if (found.isEmpty()) {
            Toast.makeText(
                this, "No encontré \"$q\" con su contorno. Probá con otro nombre o dibujala a mano.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val labels = found.map { a ->
            val rest = a.full.split(",").map { it.trim() }.drop(1).take(3).joinToString(", ")
            a.name + (if (rest.isNotEmpty()) "\n" + rest else "")
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Elegí la zona")
            .setItems(labels) { _, which ->
                val a = found[which]
                val first = a.rings[0]
                val base = Zone(a.name, first)
                zoneForm("Zona: ${a.name}", base, false) { z ->
                    a.rings.forEachIndexed { i, ring ->
                        val name = if (i == 0) z.name else "${z.name} (${i + 1})"
                        zones.removeAll { it.name == name }
                        zones.add(z.copy(name = name, points = ring))
                    }
                    ZoneStore.save(this, zones)
                    map.controller.setZoom(14.0)
                    map.controller.setCenter(
                        GeoPoint(first.map { it.first }.average(), first.map { it.second }.average())
                    )
                    redraw()
                    Toast.makeText(this, "Zona guardada: ${z.name}", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun updateHint() {
        hint.text = when {
            current.isEmpty() && zones.isEmpty() ->
                "Tocá el mapa para marcar esquinas, o usá \"Reportar acá\" en el centro (✛)."
            current.isEmpty() ->
                "${zones.size} zonas guardadas. Tocá el mapa para empezar una nueva."
            current.size < 3 ->
                "${current.size} puntos marcados. Marcá al menos 3 esquinas."
            else ->
                "${current.size} puntos marcados. Tocá \"Guardar zona\" cuando cierres el contorno."
        }
    }

    private fun redraw() {
        map.overlays.clear()

        for (z in zones) {
            val poly = Polygon(map)
            poly.points = z.points.map { GeoPoint(it.first, it.second) }
            val c = when (z.level) {
                1 -> Color.parseColor("#FACC15")
                2 -> Color.parseColor("#F97316")
                else -> Color.parseColor("#F87171")
            }
            val a = if (z.activeNow()) 85 else 30
            poly.fillPaint.color = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
            poly.outlinePaint.color = c
            poly.outlinePaint.strokeWidth = 4f
            map.overlays.add(poly)
        }

        if (current.isNotEmpty()) {
            val line = Polyline(map)
            line.setPoints(ArrayList(current))
            line.outlinePaint.color = Color.parseColor("#A855F7")
            line.outlinePaint.strokeWidth = 7f
            map.overlays.add(line)
            for (p in current) {
                val m = Marker(map)
                m.position = p
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                map.overlays.add(m)
            }
        }

        // Este debe ir último para que los toques lleguen primero acá
        map.overlays.add(MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                current.add(GeoPoint(p.latitude, p.longitude))
                redraw()
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }))
        map.invalidate()
        updateHint()
    }

    private fun saveZone() {
        if (current.size < 3) {
            Toast.makeText(this, "Marcá al menos 3 puntos", Toast.LENGTH_SHORT).show()
            return
        }
        val pts = current.map { Pair(it.latitude, it.longitude) }
        zoneForm("Nueva zona", Zone("Zona ${zones.size + 1}", pts), false) { z ->
            zones.add(z)
            ZoneStore.save(this, zones)
            current.clear()
            redraw()
            Toast.makeText(this, "Zona guardada", Toast.LENGTH_SHORT).show()
        }
    }

    /** Reporte rápido: crea una zona circular alrededor del centro del mapa (✛). */
    private fun reportHere() {
        val c = map.mapCenter
        val kinds = arrayOf("Robo / asalto", "Zona oscura o sola", "Zona conflictiva", "Otro")
        AlertDialog.Builder(this)
            .setTitle("¿Qué pasó ahí?")
            .setItems(kinds) { _, which ->
                val note = kinds[which]
                val pts = circle(c.latitude, c.longitude, 150.0)
                val base = Zone(
                    "Reporte ${zones.count { it.reported } + 1}", pts,
                    if (which == 0) 3 else 2, true, 0, 0, note, true
                )
                zoneForm("Reporte en este lugar", base, true) { z ->
                    zones.add(z)
                    ZoneStore.save(this, zones)
                    redraw()
                    Toast.makeText(this, "Reporte guardado", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun circle(lat: Double, lon: Double, radiusM: Double): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>()
        val dLat = radiusM / 111320.0
        val dLon = radiusM / (111320.0 * Math.cos(Math.toRadians(lat)))
        for (k in 0 until 16) {
            val a = Math.PI * 2 * k / 16
            out.add(Pair(lat + dLat * Math.sin(a), lon + dLon * Math.cos(a)))
        }
        return out
    }

    /** Formulario de nombre, nivel, horario y nota. Devuelve la zona ya armada. */
    private fun zoneForm(title: String, base: Zone, askRadius: Boolean, onOk: (Zone) -> Unit) {
        val pad = Ui.dp(this, 18)
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(pad, Ui.dp(this, 8), pad, 0)

        val name = Ui.input(this, "Nombre (ej: Barrio X)")
        name.setText(base.name)
        box.addView(name)

        box.addView(Ui.label(this, "Nivel de peligro").also { it.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4)) })
        val group = RadioGroup(this)
        group.orientation = RadioGroup.VERTICAL
        val opts = listOf(
            Triple(3, "🔴 Peligro: alarma fuerte", Ui.RED),
            Triple(2, "🟠 Precaución: aviso medio", Color.parseColor("#F97316")),
            Triple(1, "🟡 Atención: aviso suave, sin sonido", Ui.YELLOW)
        )
        for ((lv, label, color) in opts) {
            val rb = RadioButton(this)
            rb.id = 100 + lv
            rb.text = label
            rb.setTextColor(color)
            group.addView(rb)
        }
        group.check(100 + base.level)
        box.addView(group)

        box.addView(Ui.label(this, "Horario").also { it.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4)) })
        val all = CheckBox(this)
        all.text = "Todo el día"
        all.setTextColor(Ui.TEXT)
        all.isChecked = base.allDay
        box.addView(all)
        var startMin = if (base.allDay) 20 * 60 else base.startMin
        var endMin = if (base.allDay) 6 * 60 else base.endMin
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        val b1 = Ui.outline(this, "Desde ${Zone.fmt(startMin)}") {}
        val b2 = Ui.outline(this, "Hasta ${Zone.fmt(endMin)}") {}
        b1.layoutParams = Ui.weighted(this)
        b2.layoutParams = Ui.weighted(this)
        b1.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                startMin = h * 60 + m
                b1.text = "Desde ${Zone.fmt(startMin)}"
            }, startMin / 60, startMin % 60, true).show()
        }
        b2.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                endMin = h * 60 + m
                b2.text = "Hasta ${Zone.fmt(endMin)}"
            }, endMin / 60, endMin % 60, true).show()
        }
        row.addView(b1)
        row.addView(b2)
        row.visibility = if (base.allDay) View.GONE else View.VISIBLE
        box.addView(row)
        all.setOnCheckedChangeListener { _, on -> row.visibility = if (on) View.GONE else View.VISIBLE }

        val note = Ui.input(this, "Nota (qué pasó, opcional)")
        note.setText(base.note)
        box.addView(note)

        var radiusM = 150
        val radiusGroup = RadioGroup(this)
        if (askRadius) {
            box.addView(Ui.label(this, "Tamaño de la zona").also { it.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4)) })
            radiusGroup.orientation = RadioGroup.HORIZONTAL
            for ((id, m) in listOf(201 to 100, 202 to 150, 203 to 300, 204 to 500)) {
                val rb = RadioButton(this)
                rb.id = id
                rb.text = "${m} m"
                rb.setTextColor(Ui.TEXT)
                radiusGroup.addView(rb)
            }
            radiusGroup.check(202)
            box.addView(radiusGroup)
        }

        val scroll = ScrollView(this)
        scroll.addView(box)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton("Guardar") { _, _ ->
                val n = name.text.toString().ifBlank { base.name }
                val lv = group.checkedRadioButtonId - 100
                var pts = base.points
                if (askRadius) {
                    radiusM = when (radiusGroup.checkedRadioButtonId) { 201 -> 100; 203 -> 300; 204 -> 500; else -> 150 }
                    val cLat = base.points.map { it.first }.average()
                    val cLon = base.points.map { it.second }.average()
                    pts = circle(cLat, cLon, radiusM.toDouble())
                }
                onOk(
                    Zone(
                        n, pts, lv.coerceIn(1, 3), all.isChecked, startMin, endMin,
                        note.text.toString().trim(), base.reported
                    )
                )
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun editZoneDialog() {
        if (zones.isEmpty()) {
            Toast.makeText(this, "No hay zonas guardadas", Toast.LENGTH_SHORT).show()
            return
        }
        val names = zones.map { it.name + "  ·  " + Zone.levelName(it.level) + "  ·  " + it.scheduleText() }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("¿Qué zona editar?")
            .setItems(names) { _, which ->
                val old = zones[which]
                zoneForm("Editar zona", old, false) { z ->
                    zones[which] = z
                    ZoneStore.save(this, zones)
                    redraw()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------- Mi ubicación ----------

    private fun goToMe() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 90)
            return
        }
        try {
            val lm = getSystemService(LocationManager::class.java)
            var best: Location? = null
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                val l = try { lm.getLastKnownLocation(p) } catch (_: Exception) { null }
                if (l != null && (best == null || l.time > best!!.time)) best = l
            }
            if (best != null) {
                map.controller.setZoom(16.0)
                map.controller.animateTo(GeoPoint(best.latitude, best.longitude))
                return
            }
            val provider = if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) LocationManager.GPS_PROVIDER
            else LocationManager.NETWORK_PROVIDER
            Toast.makeText(this, "Buscando tu ubicación…", Toast.LENGTH_SHORT).show()
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(provider, object : LocationListener {
                override fun onLocationChanged(l: Location) {
                    map.controller.setZoom(16.0)
                    map.controller.animateTo(GeoPoint(l.latitude, l.longitude))
                }
                @Deprecated("") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }, mainLooper)
        } catch (e: Exception) {
            Toast.makeText(this, "No pude obtener tu ubicación", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 90 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) goToMe()
    }

    private fun deleteZoneDialog() {
        if (zones.isEmpty()) {
            Toast.makeText(this, "No hay zonas guardadas", Toast.LENGTH_SHORT).show()
            return
        }
        val names = zones.map { it.name }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("¿Qué zona borrar?")
            .setItems(names) { _, which ->
                zones.removeAt(which)
                ZoneStore.save(this, zones)
                redraw()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        CaptureService.appVisible = true
        map.onResume()
    }

    override fun onPause() {
        super.onPause()
        CaptureService.appVisible = false
        map.onPause()
    }
}
