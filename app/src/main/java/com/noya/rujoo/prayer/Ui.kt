package com.noya.rujoo.prayer

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

object Pal {
    val cream = Color.rgb(247, 241, 230)
    val creamDeep = Color.rgb(239, 230, 214)
    val navy = Color.rgb(20, 33, 61)
    val navySoft = Color.rgb(38, 54, 84)
    val terra = Color.rgb(180, 99, 58)
    val line = Color.rgb(219, 207, 187)
    val ink = Color.rgb(43, 43, 43)
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun roundRect(color: Int, radius: Int, stroke: Int = 0, strokeColor: Int = 0): GradientDrawable {
    val d = GradientDrawable()
    d.shape = GradientDrawable.RECTANGLE
    d.cornerRadius = radius.toFloat()
    d.setColor(color)
    if (stroke > 0) d.setStroke(stroke, strokeColor)
    return d
}

fun Context.text(
    s: CharSequence,
    size: Float,
    color: Int = Pal.ink,
    bold: Boolean = false,
    serif: Boolean = false,
    gravity: Int = Gravity.START
): TextView {
    val t = TextView(this)
    t.text = s
    t.setTextColor(color)
    t.textSize = size
    t.gravity = gravity
    t.typeface = if (serif) Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    else Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
    t.layoutDirection = View.LAYOUT_DIRECTION_RTL
    return t
}

fun Context.column(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.VERTICAL
    l.layoutDirection = View.LAYOUT_DIRECTION_RTL
    return l
}

fun Context.row(): LinearLayout {
    val l = LinearLayout(this)
    l.orientation = LinearLayout.HORIZONTAL
    l.layoutDirection = View.LAYOUT_DIRECTION_RTL
    l.gravity = Gravity.CENTER_VERTICAL
    return l
}

fun Context.spacer(h: Int): View {
    val v = View(this)
    v.layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(h))
    return v
}

fun Context.hairline(): View {
    val v = View(this)
    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
    lp.topMargin = dp(10)
    lp.bottomMargin = dp(10)
    v.layoutParams = lp
    v.setBackgroundColor(Pal.line)
    return v
}

/** زر بسيط: كحلي مليان أو كريمي بإطار. */
fun Context.button(label: String, filled: Boolean, onClick: () -> Unit = {}): TextView {
    val b = text(label, 16f, if (filled) Pal.cream else Pal.navy, bold = false, gravity = Gravity.CENTER)
    b.setPadding(dp(18), dp(14), dp(18), dp(14))
    b.background = if (filled) roundRect(Pal.navy, dp(14))
    else roundRect(Color.TRANSPARENT, dp(14), dp(1), Pal.navy)
    b.isClickable = true
    b.setOnClickListener { onClick() }
    return b
}
