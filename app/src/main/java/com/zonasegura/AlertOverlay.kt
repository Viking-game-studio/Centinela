package com.zonasegura

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * Cartel rojo que aparece arriba de la pantalla (sobre Uber) cuando un pedido cae en zona insegura.
 * No se puede tocar (los toques pasan a Uber) y se cierra solo a los 9 segundos.
 * Necesita el permiso "Mostrar sobre otras apps".
 */
object AlertOverlay {
    private val handler = Handler(Looper.getMainLooper())
    private val hide = Runnable { dismiss() }
    private var view: View? = null
    private var anim: ValueAnimator? = null

    fun canShow(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    fun show(ctx: Context, title: String, msg: String, detail: String, level: Int = 3) {
        if (!Prefs.overlay(ctx) || !canShow(ctx)) return
        val app = ctx.applicationContext
        handler.post {
            try {
                dismiss()
                val wm = app.getSystemService(WindowManager::class.java)
                val v = build(app, title, msg, detail, level)
                val lp = WindowManager.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                )
                wm.addView(v, lp)
                view = v
                handler.postDelayed(hide, if (level == 1) 5000L else 9000L)
            } catch (_: Exception) {
            }
        }
    }

    fun dismiss() {
        handler.removeCallbacks(hide)
        anim?.cancel()
        anim = null
        val v = view ?: return
        view = null
        try {
            v.context.getSystemService(WindowManager::class.java).removeView(v)
        } catch (_: Exception) {
        }
    }

    private fun build(ctx: Context, title: String, msg: String, detail: String, level: Int): View {
        val strong = Color.parseColor(if (level == 3) "#EF4444" else if (level == 2) "#F97316" else "#FACC15")
        val cardBg = Color.parseColor(if (level == 3) "#B91C1C" else if (level == 2) "#C2410C" else "#A16207")
        val soft = Color.parseColor(if (level == 3) "#FEE2E2" else if (level == 2) "#FFEDD5" else "#FEF9C3")
        val rgb = strong
        val frame = FrameLayout(ctx)

        // Borde rojo que parpadea alrededor de toda la pantalla
        val border = View(ctx)
        val bg = GradientDrawable()
        bg.setColor(Color.argb(35, Color.red(rgb), Color.green(rgb), Color.blue(rgb)))
        bg.setStroke(Ui.dp(ctx, 12), strong)
        border.background = bg
        frame.addView(
            border,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        // Tarjeta arriba
        val card = LinearLayout(ctx)
        card.orientation = LinearLayout.VERTICAL
        val pad = Ui.dp(ctx, 20)
        card.setPadding(pad, pad, pad, pad)
        card.background = Ui.shape(ctx, cardBg, Color.WHITE, 22, 3)
        card.addView(Ui.text(ctx, title, 30f, Color.WHITE, true))
        val m = Ui.text(ctx, msg, 18f, Color.WHITE, true)
        m.setPadding(0, Ui.dp(ctx, 4), 0, 0)
        card.addView(m)
        if (detail.isNotEmpty()) {
            val d = Ui.text(ctx, detail, 14f, soft)
            d.setPadding(0, Ui.dp(ctx, 8), 0, 0)
            card.addView(d)
        }
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP
        )
        lp.setMargins(Ui.dp(ctx, 14), Ui.dp(ctx, 56), Ui.dp(ctx, 14), 0)
        frame.addView(card, lp)

        // Entra deslizándose desde arriba
        card.translationY = -Ui.dp(ctx, 320).toFloat()
        card.post { card.animate().translationY(0f).setDuration(280).start() }

        // Parpadeo del borde
        val a = ValueAnimator.ofFloat(1f, 0.2f)
        a.duration = 450
        a.repeatMode = ValueAnimator.REVERSE
        a.repeatCount = ValueAnimator.INFINITE
        a.addUpdateListener { border.alpha = it.animatedValue as Float }
        a.start()
        anim = a
        return frame
    }
}
