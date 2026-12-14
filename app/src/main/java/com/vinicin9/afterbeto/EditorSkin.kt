package com.vinicin9.afterbeto

import android.graphics.Color
import android.graphics.drawable.GradientDrawable

/** Tema visual do editor, escrito em Kotlin e usado pelo EditorActivity.java. */
object EditorSkin {
    @JvmField val BG: Int = Color.parseColor("#0b0d1a")
    @JvmField val BAR: Int = Color.parseColor("#121629")
    @JvmField val PANEL: Int = Color.parseColor("#0f1222")
    @JvmField val CARD: Int = Color.parseColor("#1b2040")
    @JvmField val ACCENT: Int = Color.parseColor("#00e676")
    @JvmField val MUTED: Int = Color.parseColor("#9aa3c0")
    @JvmField val KEY: Int = Color.parseColor("#FFD54F")

    /** Fundo com cantos arredondados. */
    @JvmStatic
    fun rounded(color: Int, radiusPx: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.setCornerRadius(radiusPx.toFloat())
        return d
    }
}
