package com.vinicin9.afterbeto

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

internal val BG = Color.parseColor("#0B0C16")
internal val BAR = Color.parseColor("#0F1120")
internal val CARD = Color.parseColor("#151826")
internal val CARD2 = Color.parseColor("#1F2338")
internal val ACCENT = Color.parseColor("#6D4AFF")
internal val ACCENT_LIGHT = Color.parseColor("#8E78FF")
internal val MUTED = Color.parseColor("#9AA0B8")
internal val GREEN = Color.parseColor("#00E57A")
internal const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

internal fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

internal fun Context.rounded(color: Int, radiusDp: Int): GradientDrawable =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

internal fun Context.label(
    t: String,
    size: Float,
    color: Int = Color.WHITE,
    bold: Boolean = false
): TextView = TextView(this).apply {
    text = t
    textSize = size
    setTextColor(color)
    if (bold) setTypeface(typeface, Typeface.BOLD)
}

// w e h em pixels; margens em dp
internal fun Context.lp(
    w: Int, h: Int, weight: Float = 0f,
    l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(l), dp(t), dp(r), dp(b)) }

internal fun Context.toast(msg: String) {
    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
