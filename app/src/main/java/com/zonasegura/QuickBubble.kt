package com.zonasegura

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Botón flotante de reporte rápido. Se ve sobre Uber mientras la vigilancia está activa.
 * Un toque lo abre (Robo / Oscura / Conflictiva), se puede arrastrar para cambiarlo de lugar.
 */
object QuickBubble {
    private val handler = Handler(Looper.getMainLooper())
    private var root: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null

    fun show(ctx: Context) {
        val app = ctx.applicationContext
        if (!Prefs.bubble(app) || !Settings.canDrawOverlays(app)) return
        handler.post {
            if (root != null) return@post
            try {
                val wm = app.getSystemService(WindowManager::class.java)
                val v = build(app)
                val lp = WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                )
                lp.gravity = Gravity.TOP or Gravity.END
                lp.x = Ui.dp(app, 4)
                lp.y = Ui.dp(app, 220)
                wm.addView(v, lp)
                root = v
                params = lp
            } catch (_: Exception) {
            }
        }
    }

    fun hide(ctx: Context) {
        val app = ctx.applicationContext
        handler.post {
            val v = root ?: return@post
            root = null
            params = null
            try {
                app.getSystemService(WindowManager::class.java).removeView(v)
            } catch (_: Exception) {
            }
        }
    }

    private fun build(ctx: Context): LinearLayout {
        val box = LinearLayout(ctx)
        box.orientation = LinearLayout.HORIZONTAL
        box.gravity = Gravity.CENTER_VERTICAL

        // Panel con las opciones (oculto hasta tocar el botón)
        val panel = LinearLayout(ctx)
        panel.orientation = LinearLayout.HORIZONTAL
        panel.gravity = Gravity.CENTER_VERTICAL
        val pp = Ui.dp(ctx, 8)
        panel.setPadding(pp, pp, pp, pp)
        panel.background = Ui.gradientShape(ctx, Ui.PANEL_TOP, Ui.PANEL_BOTTOM, Ui.BORDER, 26, 2)
        panel.visibility = View.GONE

        val bubble = TextView(ctx)
        bubble.text = "🚩"
        bubble.textSize = 22f
        bubble.gravity = Gravity.CENTER
        bubble.background = circleBg(ctx, Ui.VIOLET)
        val size = Ui.dp(ctx, 54)

        fun option(label: String, color: Int, kind: Int): TextView {
            val t = Ui.text(ctx, label, 13f, color, true)
            t.gravity = Gravity.CENTER
            t.setSingleLine(true)
            val h = Ui.dp(ctx, 12)
            t.setPadding(h, Ui.dp(ctx, 10), h, Ui.dp(ctx, 10))
            t.background = Ui.shape(ctx, Ui.withAlpha(color, 30), Ui.withAlpha(color, 140), 20, 1)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.rightMargin = Ui.dp(ctx, 6)
            t.layoutParams = lp
            t.setOnClickListener {
                panel.visibility = View.GONE
                bubble.text = "…"
                QuickReport.here(ctx, kind) { msg ->
                    bubble.text = if (msg.startsWith("✓")) "✓" else "!"
                    handler.postDelayed({ bubble.text = "🚩" }, 2000)
                }
            }
            return t
        }
        panel.addView(option("Robo", Ui.RED, QuickReport.ROBO))
        panel.addView(option("Oscura", Color.parseColor("#FB923C"), QuickReport.OSCURA))
        panel.addView(option("Conflictiva", Ui.YELLOW, QuickReport.CONFLICTIVA))
        box.addView(panel)
        box.addView(bubble, LinearLayout.LayoutParams(size, size))

        // Toque = abrir/cerrar. Arrastre = mover.
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        bubble.setOnTouchListener { _, e ->
            val lp = params ?: return@setOnTouchListener false
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (Math.abs(dx) > Ui.dp(ctx, 8) || Math.abs(dy) > Ui.dp(ctx, 8)) moved = true
                    if (moved) {
                        lp.x = startX - dx.toInt() // con gravedad END el eje X va al revés
                        lp.y = startY + dy.toInt()
                        try {
                            ctx.getSystemService(WindowManager::class.java).updateViewLayout(box, lp)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                    }
                    true
                }
                else -> false
            }
        }
        return box
    }

    private fun circleBg(ctx: Context, color: Int): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#C084FC"), Color.parseColor("#7C3AED"))
        )
        g.shape = GradientDrawable.OVAL
        g.setStroke(Ui.dp(ctx, 2), Color.WHITE)
        return g
    }
}
