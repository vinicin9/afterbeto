package com.vinicin9.afterbeto

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private val BG = Color.parseColor("#0B0C16")
private val BAR = Color.parseColor("#0F1120")
private val CARD = Color.parseColor("#151826")
private val ACCENT = Color.parseColor("#6D4AFF")
private val ACCENT_LIGHT = Color.parseColor("#8E78FF")
private val MUTED = Color.parseColor("#9AA0B8")
private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

private fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

private fun Context.rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radiusDp).toFloat()
}

private fun Context.label(t: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
    TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

// w e h em pixels; margens em dp
private fun Context.lp(
    w: Int, h: Int, weight: Float = 0f,
    l: Int = 0, t: Int = 0, r: Int = 0, b: Int = 0
) = LinearLayout.LayoutParams(w, h, weight).apply { setMargins(dp(l), dp(t), dp(r), dp(b)) }

private fun Context.card(icon: String, title: String, desc: String, onClick: () -> Unit) =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(CARD, 14)
        setPadding(dp(14), dp(14), dp(14), dp(14))
        addView(label(icon, 20f, ACCENT_LIGHT))
        addView(label(title, 14f, bold = true), lp(WRAP, WRAP, t = 8))
        addView(label(desc, 11f, MUTED), lp(WRAP, WRAP, t = 2))
        setOnClickListener { onClick() }
    }

private data class Proj(val name: String, val info: String, val dur: String, val color: Int)

/** Monta a tela inicial inteira. Use: setContentView(buildNovaHome(this)) */
fun buildNovaHome(act: Activity): View {
    act.window.statusBarColor = BG
    act.window.navigationBarColor = BAR

    fun toast(msg: String) = Toast.makeText(act, msg, Toast.LENGTH_SHORT).show()

    val root = FrameLayout(act).apply { setBackgroundColor(BG) }
    val col = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(act.dp(14), act.dp(14), act.dp(14), act.dp(110))
    }

    // ---------- Topo ----------
    col.addView(LinearLayout(act).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(act.label("After Beto", 18f, bold = true), act.lp(0, WRAP, 1f))
        addView(
            act.label("A", 16f, bold = true).apply {
                gravity = Gravity.CENTER
                background = act.rounded(Color.parseColor("#FF8A1F"), 18)
            },
            act.lp(act.dp(36), act.dp(36))
        )
    })

    // ---------- Banner ----------
    col.addView(LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.BOTTOM
        minimumHeight = act.dp(170)
        setPadding(act.dp(18), act.dp(18), act.dp(18), act.dp(18))
        background = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.parseColor("#1B1440"), Color.parseColor("#3B2A8C"))
        ).apply { cornerRadius = act.dp(16).toFloat() }
        addView(act.label("BEM-VINDO", 10f, Color.WHITE, true))
        addView(act.label("Transforme suas ideias em realidade.", 22f, bold = true), act.lp(WRAP, WRAP, t = 4))
        addView(act.label("Edição profissional no seu bolso.", 12f, MUTED), act.lp(WRAP, WRAP, t = 2))
        addView(
            act.label("+  Nova composição", 13f, bold = true).apply {
                background = act.rounded(ACCENT, 20)
                setPadding(act.dp(16), act.dp(9), act.dp(16), act.dp(9))
                setOnClickListener { toast("Nova composição") }
            },
            act.lp(WRAP, WRAP, t = 14)
        )
    }, act.lp(MATCH, WRAP, t = 12))

    // ---------- Atalhos ----------
    col.addView(LinearLayout(act).apply {
        addView(act.card("⚗", "Lab de IA", "Ferramentas avançadas para elevar suas edições.") { toast("Lab de IA") },
            act.lp(0, WRAP, 1f, r = 5))
        addView(act.card("▣", "Projetos", "Acesse, organize e continue editando.") { toast("Projetos") },
            act.lp(0, WRAP, 1f, l = 5))
    }, act.lp(MATCH, WRAP, t = 12))

    fun section(title: String, tag: String) = LinearLayout(act).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(act.label(title, 15f, bold = true), act.lp(0, WRAP, 1f))
        addView(act.label("$tag  ›", 11f, MUTED))
    }

    // ---------- Seus projetos ----------
    col.addView(section("Seus projetos", "Ver todos"), act.lp(MATCH, WRAP, t = 22, b = 10))

    // Troque por seus projetos reais depois (nome, info, duração)
    val projetos = listOf(
        Proj("Novo projeto 26", "16:9 · 1080p · 60fps", "00:00:12", Color.parseColor("#5A2A2A")),
        Proj("Novo projeto 25", "16:9 · 1080p · 30fps", "00:00:02", Color.parseColor("#2A2A3A")),
        Proj("Novo projeto 24", "1:1 · 720p · 60fps", "00:00:06", Color.parseColor("#4A3A2A")),
        Proj("Novo projeto 23", "1:1 · 1080p · 30fps", "00:00:02", Color.parseColor("#2A3A3A")),
        Proj("Novo projeto 22", "16:9 · 1080p · 30fps", "00:00:05", Color.parseColor("#2A2A2A"))
    )
    val rowProj = LinearLayout(act)
    for (p in projetos) {
        val thumb = FrameLayout(act).apply {
            background = act.rounded(p.color, 12)
            addView(
                act.label(p.dur, 10f, bold = true).apply {
                    background = act.rounded(Color.parseColor("#99000000"), 6)
                    setPadding(act.dp(6), act.dp(2), act.dp(6), act.dp(2))
                },
                FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.START)
                    .apply { setMargins(act.dp(6), 0, 0, act.dp(6)) }
            )
        }
        rowProj.addView(LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            addView(thumb, act.lp(MATCH, act.dp(96)))
            addView(act.label(p.name, 12f, bold = true), act.lp(WRAP, WRAP, t = 6))
            addView(act.label(p.info, 10f, MUTED), act.lp(WRAP, WRAP, t = 1))
            setOnClickListener { toast(p.name) }
        }, act.lp(act.dp(140), WRAP, r = 10))
    }
    col.addView(HorizontalScrollView(act).apply {
        isHorizontalScrollBarEnabled = false
        addView(rowProj)
    })

    // ---------- Ferramentas de IA ----------
    col.addView(section("Ferramentas de IA", "Ver todas"), act.lp(MATCH, WRAP, t = 22, b = 10))

    val ferramentas = listOf(
        Triple("✂", "Recortar fundo", "Isola o sujeito e devolve com transparência de verdade"),
        Triple("HD", "Aumentar resolução", "Quadruplica o tamanho sem virar borrão"),
        Triple("🎨", "Colorizar", "Traço em preto e branco ganha cor"),
        Triple("✦", "Separar em camadas", "Divide a imagem em partes. Custo varia com o tamanho"),
        Triple("▲", "Mapa de profundidade", "Gera um mapa de profundidade pronto para paralaxe e desfoque de lente"),
        Triple("▲", "Mapa de normais", "Gera um mapa de normais para a luz seguir o volume do desenho"),
        Triple("♫", "Limpar o áudio", "Tira o chiado/eco/ruído de fundo e deixa a voz mais clara")
    )
    ferramentas.chunked(2).forEach { par ->
        col.addView(LinearLayout(act).apply {
            par.forEachIndexed { i, f ->
                addView(
                    act.card(f.first, f.second, f.third) { toast(f.second) },
                    act.lp(0, MATCH, 1f, l = if (i == 1) 5 else 0, r = if (i == 0) 5 else 0)
                )
            }
            if (par.size == 1) addView(View(act), act.lp(0, 0, 1f))
        }, act.lp(MATCH, WRAP, b = 10))
    }

    root.addView(ScrollView(act).apply {
        isVerticalScrollBarEnabled = false
        addView(col)
    }, FrameLayout.LayoutParams(MATCH, MATCH))

    // ---------- Barra inferior ----------
    fun tab(icon: String, name: String, selected: Boolean) = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        val cor = if (selected) ACCENT_LIGHT else MUTED
        addView(act.label(icon, 18f, cor))
        addView(act.label(name, 10f, cor))
        setOnClickListener { toast(name) }
    }

    root.addView(LinearLayout(act).apply {
        setBackgroundColor(BAR)
        addView(tab("⌂", "Início", true), act.lp(0, MATCH, 1f))
        addView(tab("▣", "Projetos", false), act.lp(0, MATCH, 1f))
        addView(View(act), act.lp(0, MATCH, 1f)) // espaço do botão +
        addView(tab("▦", "Presets", false), act.lp(0, MATCH, 1f))
        addView(tab("☺", "Perfil", false), act.lp(0, MATCH, 1f))
    }, FrameLayout.LayoutParams(MATCH, act.dp(68), Gravity.BOTTOM))

    root.addView(
        act.label("+", 28f, bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACCENT) }
            elevation = act.dp(6).toFloat()
            setOnClickListener { toast("Nova composição") }
        },
        FrameLayout.LayoutParams(act.dp(56), act.dp(56), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = act.dp(34) }
    )

    return root
}
