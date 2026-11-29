package com.zonasegura

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** Estilo visual común de Centinela (fondo oscuro, violeta, tarjetas redondeadas). */
object Ui {
    val BG = Color.parseColor("#0D0B12")
    val BG_TOP = Color.parseColor("#170B26")
    val PANEL = Color.parseColor("#21152F")
    val PANEL_TOP = Color.parseColor("#2A1744")
    val PANEL_BOTTOM = Color.parseColor("#1A1026")
    val VIOLET = Color.parseColor("#A855F7")
    val LIGHT = Color.parseColor("#C084FC")
    val BORDER = Color.parseColor("#654187")
    val BORDER_SOFT = Color.parseColor("#3F2A5C")
    val GREEN = Color.parseColor("#4ADE80")
    val RED = Color.parseColor("#F87171")
    val YELLOW = Color.parseColor("#FACC6B")
    val TEXT = Color.WHITE
    val MUTED = Color.parseColor("#C4B5D5")

    private val MEDIUM: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun dp(ctx: Context, n: Int): Int = (n * ctx.resources.displayMetrics.density).toInt()

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))

    fun shape(ctx: Context, fill: Int, stroke: Int, radiusDp: Int, strokeDp: Int = 1): GradientDrawable {
        val g = GradientDrawable()
        g.shape = GradientDrawable.RECTANGLE
        g.setColor(fill)
        g.cornerRadius = dp(ctx, radiusDp).toFloat()
        if (strokeDp > 0) g.setStroke(dp(ctx, strokeDp), stroke)
        return g
    }

    fun gradientShape(
        ctx: Context, top: Int, bottom: Int, stroke: Int, radiusDp: Int, strokeDp: Int = 1
    ): GradientDrawable {
        val g = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom))
        g.cornerRadius = dp(ctx, radiusDp).toFloat()
        if (strokeDp > 0) g.setStroke(dp(ctx, strokeDp), stroke)
        return g
    }

    fun text(ctx: Context, s: CharSequence, sp: Float, color: Int = TEXT, bold: Boolean = false): TextView {
        val t = TextView(ctx)
        t.text = s
        t.textSize = sp
        t.setTextColor(color)
        if (bold) t.setTypeface(MEDIUM, Typeface.BOLD)
        return t
    }

    /** Título de sección. */
    fun title(ctx: Context, s: String, sp: Float = 17f): TextView = text(ctx, s, sp, TEXT, true)

    /** Etiqueta chica en mayúsculas con letras separadas. */
    fun label(ctx: Context, s: String, color: Int = LIGHT): TextView {
        val t = text(ctx, s.uppercase(), 11f, color, true)
        t.letterSpacing = 0.14f
        return t
    }

    /** Tarjeta vertical con degradado suave y borde. Se agrega a un LinearLayout vertical. */
    fun card(ctx: Context, stroke: Int = BORDER_SOFT): LinearLayout {
        val c = LinearLayout(ctx)
        c.orientation = LinearLayout.VERTICAL
        val p = dp(ctx, 18)
        c.setPadding(p, p, p, p)
        c.background = gradientShape(ctx, PANEL_TOP, PANEL_BOTTOM, stroke, 22)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(ctx, 14)
        c.layoutParams = lp
        return c
    }

    fun gap(ctx: Context, hDp: Int): View {
        val v = View(ctx)
        v.layoutParams = LinearLayout.LayoutParams(1, dp(ctx, hDp))
        return v
    }

    fun divider(ctx: Context): View {
        val v = View(ctx)
        v.setBackgroundColor(withAlpha(Color.WHITE, 22))
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 1))
        lp.topMargin = dp(ctx, 12)
        v.layoutParams = lp
        return v
    }

    /** Píldora de color suave (por ejemplo, el nombre de una zona o un estado). */
    fun chip(ctx: Context, s: String, color: Int): TextView {
        val t = text(ctx, s, 12f, color, true)
        styleChip(ctx, t, s, color)
        return t
    }

    fun styleChip(ctx: Context, t: TextView, s: String, color: Int) {
        t.text = s
        t.setTextColor(color)
        val h = dp(ctx, 10)
        val v = dp(ctx, 5)
        t.setPadding(h, v, h, v)
        t.background = shape(ctx, withAlpha(color, 36), withAlpha(color, 110), 20, 1)
    }

    /** Círculo con un símbolo adentro, de color suave. */
    fun circleIcon(ctx: Context, symbol: String, color: Int, sizeDp: Int = 40): TextView {
        val t = text(ctx, symbol, 18f, color, true)
        t.gravity = Gravity.CENTER
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(withAlpha(color, 45))
        g.setStroke(dp(ctx, 1), withAlpha(color, 120))
        t.background = g
        t.layoutParams = LinearLayout.LayoutParams(dp(ctx, sizeDp), dp(ctx, sizeDp))
        return t
    }

    fun primary(ctx: Context, label: String, onClick: () -> Unit): Button {
        val b = Button(ctx)
        b.text = label
        b.isAllCaps = false
        b.textSize = 15f
        b.setTextColor(BG)
        b.setTypeface(MEDIUM, Typeface.BOLD)
        b.stateListAnimator = null
        val g = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#D4A5FF"), Color.parseColor("#B070F8"))
        )
        g.cornerRadius = dp(ctx, 28).toFloat()
        b.background = g
        b.minHeight = dp(ctx, 52)
        b.minimumHeight = dp(ctx, 52)
        b.setOnClickListener { onClick() }
        b.layoutParams = buttonParams(ctx)
        return b
    }

    fun outline(ctx: Context, label: String, color: Int = LIGHT, onClick: () -> Unit): Button {
        val b = Button(ctx)
        b.text = label
        b.isAllCaps = false
        b.textSize = 14f
        b.setTextColor(color)
        b.setTypeface(MEDIUM, Typeface.NORMAL)
        b.stateListAnimator = null
        b.background = shape(ctx, withAlpha(color, 18), withAlpha(color, 140), 28, 1)
        b.minHeight = dp(ctx, 46)
        b.minimumHeight = dp(ctx, 46)
        b.setOnClickListener { onClick() }
        b.layoutParams = buttonParams(ctx)
        return b
    }

    private fun buttonParams(ctx: Context): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(ctx, 12)
        return lp
    }

    /** Parámetros para botones que comparten una fila en partes iguales. */
    fun weighted(ctx: Context): LinearLayout.LayoutParams {
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp.topMargin = dp(ctx, 12)
        lp.leftMargin = dp(ctx, 4)
        lp.rightMargin = dp(ctx, 4)
        return lp
    }

    fun input(ctx: Context, hint: String): EditText {
        val e = EditText(ctx)
        e.hint = hint
        e.textSize = 15f
        e.setTextColor(TEXT)
        e.setHintTextColor(Color.parseColor("#856A99"))
        e.setSingleLine(true)
        val p = dp(ctx, 14)
        e.setPadding(p, p, p, p)
        e.background = shape(ctx, BG, BORDER_SOFT, 16, 1)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(ctx, 12)
        e.layoutParams = lp
        return e
    }

    fun tintSwitch(sw: Switch) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.thumbTintList = ColorStateList(states, intArrayOf(LIGHT, Color.parseColor("#9CA3AF")))
        sw.trackTintList = ColorStateList(
            states, intArrayOf(Color.parseColor("#593486"), Color.parseColor("#3A3A46"))
        )
    }

    /** Fondo general con degradado suave de arriba hacia abajo. */
    fun screenBackground(): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(BG_TOP, BG, BG))
}
