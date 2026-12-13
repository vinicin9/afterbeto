package com.vinicin9.afterbeto

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Tela "Novo projeto": nome, mais usados, proporção, tamanho personalizado,
 * resolução, FPS (lista + slider + personalizado) e plano de fundo.
 * "CRIAR PROJETO" grava o projeto de verdade (formato .afterbeto).
 */
class NewProjectSheet(
    private val act: Activity,
    private val store: ProjectStore,
    private val onCreated: (ProjectConfig) -> Unit
) {
    private val aspects = listOf(
        Triple("16:9", 16, 9), Triple("9:16", 9, 16), Triple("4:5", 4, 5),
        Triple("1:1", 1, 1), Triple("21:9", 21, 9)
    )
    private val resolutions = listOf(
        "480p" to 480, "720p (HD)" to 720, "1080p (FHD)" to 1080,
        "1440p (QHD)" to 1440, "2160p (4K)" to 2160
    )
    private val fpsOptions = listOf(15, 24, 25, 30, 50, 60, 90, 120)
    private val backgrounds = listOf(
        "Preto" to "#000000", "Branco" to "#FFFFFF", "Cinza" to "#808080",
        "Vermelho" to "#E53935", "Azul" to "#1E88E5", "Verde" to "#43A047"
    )

    // ---- estado da composição ----
    private var ratioW = 16
    private var ratioH = 9
    private var shortSide = 1080
    private var aspectLabel = "16:9"
    private var resLabel = "1080p (FHD)"
    private var fps = 30
    private var bgName = "Preto"
    private var bgColor = Color.BLACK

    private val size: Pair<Int, Int> get() = sizeFor(ratioW, ratioH, shortSide)

    private val stylers = mutableListOf<() -> Unit>()
    private lateinit var sizeText: TextView
    private lateinit var resText: TextView
    private lateinit var fpsText: TextView
    private lateinit var bgText: TextView
    private lateinit var seek: SeekBar

    // ---- cálculos ----
    private fun evenInt(v: Int): Int = if (v % 2 == 0) v else v + 1

    private fun sizeFor(rw: Int, rh: Int, s: Int): Pair<Int, Int> =
        if (rw >= rh) {
            evenInt(Math.round(s * rw.toDouble() / rh).toInt()) to s
        } else {
            s to evenInt(Math.round(s * rh.toDouble() / rw).toInt())
        }

    private fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** Aplica um tamanho exato (ex.: vindo de "mais usados" ou do tamanho personalizado). */
    private fun applySize(w0: Int, h0: Int) {
        val w = evenInt(w0)
        val h = evenInt(h0)
        val g = gcd(w, h)
        ratioW = w / g
        ratioH = h / g
        shortSide = minOf(w, h)
        aspectLabel = aspects.firstOrNull { it.second == ratioW && it.third == ratioH }?.first
            ?: "Personalizado"
        resLabel = resolutions.firstOrNull { it.second == shortSide }?.first ?: "Personalizada"
    }

    private fun recents(): List<Triple<Int, Int, Int>> {
        val used = store.list().map { Triple(it.width, it.height, it.fps) }
            .distinct().take(3).toMutableList()
        listOf(
            Triple(1920, 1080, 30), Triple(1080, 1920, 30),
            Triple(1280, 720, 60), Triple(1080, 1080, 30)
        ).forEach { if (used.size < 3 && it !in used) used.add(it) }
        return used
    }

    private fun refresh() {
        val (w, h) = size
        sizeText.text = "$w × $h"
        resText.text = "$resLabel  ⌄"
        fpsText.text = "$fps fps  ⌄"
        if (seek.progress != fps - 1) seek.progress = fps - 1
        val s = SpannableString("●  $bgName  ⌄")
        s.setSpan(ForegroundColorSpan(bgColor), 0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        bgText.text = s
        stylers.forEach { it() }
    }

    // ---- helpers de UI ----
    private fun dropdown(): TextView = act.label("", 14f, bold = true).apply {
        setPadding(act.dp(14), act.dp(10), act.dp(14), act.dp(10))
        background = act.rounded(CARD2, 10)
    }

    private fun popup(anchor: View, options: List<String>, onPick: (String) -> Unit) {
        val m = PopupMenu(act, anchor)
        options.forEach { m.menu.add(it) }
        m.setOnMenuItemClickListener { item ->
            onPick(item.title.toString())
            true
        }
        m.show()
    }

    private fun numberEdit(hint: String, value: Int): EditText = EditText(act).apply {
        this.hint = hint
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(value.toString())
    }

    private fun askCustomSize() {
        val (cw, ch) = size
        val wEdit = numberEdit("Largura", cw)
        val hEdit = numberEdit("Altura", ch)
        val box = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(20), act.dp(8), act.dp(20), 0)
            addView(wEdit)
            addView(hEdit)
        }
        AlertDialog.Builder(act)
            .setTitle("Tamanho personalizado")
            .setView(box)
            .setPositiveButton("Aplicar") { _, _ ->
                val w = wEdit.text.toString().toIntOrNull()
                val h = hEdit.text.toString().toIntOrNull()
                if (w == null || h == null || w !in 64..7680 || h !in 64..7680) {
                    act.toast("Use valores entre 64 e 7680")
                } else {
                    applySize(w, h)
                    refresh()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun askCustomFps() {
        val edit = numberEdit("FPS (1 a 120)", fps)
        val box = LinearLayout(act).apply {
            setPadding(act.dp(20), act.dp(8), act.dp(20), 0)
            addView(edit, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        AlertDialog.Builder(act)
            .setTitle("FPS personalizado")
            .setView(box)
            .setPositiveButton("Aplicar") { _, _ ->
                val v = edit.text.toString().toIntOrNull()
                if (v == null || v !in 1..120) {
                    act.toast("Use um valor entre 1 e 120")
                } else {
                    fps = v
                    refresh()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---- construção da tela ----
    fun show() {
        stylers.clear()
        val dialog = Dialog(act)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val content = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(act.dp(20), act.dp(12), act.dp(20), act.dp(28))
        }

        // alça
        content.addView(
            View(act).apply { background = act.rounded(MUTED, 3) },
            LinearLayout.LayoutParams(act.dp(36), act.dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = act.dp(14)
            }
        )
        content.addView(act.label("NOVO PROJETO", 13f, GREEN, true), act.lp(WRAP, WRAP, b = 10))

        // nome
        val nameEdit = EditText(act).apply {
            setText(store.nextName())
            setTextColor(Color.WHITE)
            setHintTextColor(MUTED)
            hint = "Nome do projeto"
            textSize = 16f
            background = null
            setSingleLine(true)
        }
        content.addView(LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(nameEdit, act.lp(0, WRAP, 1f))
            addView(act.label("✕", 16f, MUTED).apply {
                setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6))
                setOnClickListener { nameEdit.setText("") }
            })
        }, act.lp(MATCH, WRAP))
        content.addView(
            View(act).apply { setBackgroundColor(Color.parseColor("#2A2F45")) },
            act.lp(MATCH, act.dp(1))
        )

        // mais usados
        content.addView(act.label("Seus mais usados", 11f, MUTED), act.lp(WRAP, WRAP, t = 14, b = 8))
        val chipsRow = LinearLayout(act)
        recents().forEach { (w, h, f) ->
            val chip = act.label("$w × $h · $f fps", 13f, bold = true).apply {
                setPadding(act.dp(12), act.dp(8), act.dp(12), act.dp(8))
            }
            stylers.add {
                val sel = size.first == w && size.second == h && fps == f
                chip.background = act.rounded(if (sel) Color.parseColor("#0F3D2C") else CARD2, 18)
                chip.setTextColor(if (sel) GREEN else Color.WHITE)
            }
            chip.setOnClickListener {
                applySize(w, h)
                fps = f
                refresh()
            }
            chipsRow.addView(chip, act.lp(WRAP, WRAP, r = 8))
        }
        content.addView(HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false
            addView(chipsRow)
        })

        // proporções
        val aspectRow = LinearLayout(act)
        aspects.forEach { (name, rw, rh) ->
            val boxW = if (rw >= rh) 22 else 22 * rw / rh
            val boxH = if (rw >= rh) 22 * rh / rw else 22
            val shape = View(act)
            val tv = act.label(name, 11f)
            val cell = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(shape, act.lp(act.dp(boxW), act.dp(boxH), b = 6))
                addView(tv)
                setOnClickListener {
                    ratioW = rw
                    ratioH = rh
                    aspectLabel = name
                    refresh()
                }
            }
            stylers.add {
                val sel = aspectLabel == name
                cell.background = act.rounded(if (sel) GREEN else CARD2, 12)
                shape.background = act.rounded(if (sel) Color.parseColor("#005A32") else MUTED, 3)
                tv.setTextColor(if (sel) Color.parseColor("#003820") else Color.WHITE)
            }
            aspectRow.addView(cell, act.lp(0, act.dp(62), 1f, r = 6))
        }
        content.addView(aspectRow, act.lp(MATCH, WRAP, t = 14))

        // tamanho personalizado
        content.addView(act.label("✎  Tamanho personalizado", 14f).apply {
            gravity = Gravity.CENTER
            setPadding(0, act.dp(12), 0, act.dp(12))
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(act.dp(1), Color.parseColor("#2A2F45"))
                cornerRadius = act.dp(10).toFloat()
            }
            setOnClickListener { askCustomSize() }
        }, act.lp(MATCH, WRAP, t = 10))

        // resolução
        sizeText = act.label("", 11f, MUTED)
        resText = dropdown()
        resText.setOnClickListener {
            popup(resText, resolutions.map { it.first }) { picked ->
                resLabel = picked
                shortSide = resolutions.first { it.first == picked }.second
                if (aspects.none { it.first == aspectLabel }) aspectLabel = "Personalizado"
                refresh()
            }
        }
        content.addView(LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                addView(act.label("Resolução", 14f, bold = true))
                addView(act.label("Tamanho da Composição", 11f, MUTED))
                addView(sizeText)
            }, act.lp(0, WRAP, 1f))
            addView(resText)
        }, act.lp(MATCH, WRAP, t = 18))

        // fps
        fpsText = dropdown()
        fpsText.setOnClickListener {
            popup(fpsText, fpsOptions.map { "$it fps" } + "Personalizado…") { picked ->
                if (picked.startsWith("Personalizado")) {
                    askCustomFps()
                } else {
                    fps = picked.substringBefore(" ").toInt()
                    refresh()
                }
            }
        }
        content.addView(LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(act.label("Quadros por segundo", 14f, bold = true), act.lp(0, WRAP, 1f))
            addView(fpsText)
        }, act.lp(MATCH, WRAP, t = 14))

        seek = SeekBar(act).apply {
            max = 119
            progressTintList = ColorStateList.valueOf(GREEN)
            thumbTintList = ColorStateList.valueOf(GREEN)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        fps = p + 1
                        refresh()
                    }
                }
                override fun onStartTrackingTouch(s: SeekBar) {}
                override fun onStopTrackingTouch(s: SeekBar) {}
            })
        }
        fun roundBtn(t: String, delta: Int) = act.label(t, 18f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = act.rounded(CARD2, 18)
            setOnClickListener {
                fps = (fps + delta).coerceIn(1, 120)
                refresh()
            }
        }
        content.addView(LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(roundBtn("−", -1), act.lp(act.dp(36), act.dp(36)))
            addView(seek, act.lp(0, WRAP, 1f, l = 6, r = 6))
            addView(roundBtn("+", 1), act.lp(act.dp(36), act.dp(36)))
        }, act.lp(MATCH, WRAP, t = 8))
        content.addView(LinearLayout(act).apply {
            addView(act.label("1 fps", 10f, MUTED), act.lp(0, WRAP, 1f))
            addView(act.label("120 fps", 10f, MUTED))
        }, act.lp(MATCH, WRAP, l = 42, r = 42))

        // plano de fundo
        bgText = dropdown()
        bgText.setOnClickListener {
            popup(bgText, backgrounds.map { it.first }) { picked ->
                bgName = picked
                bgColor = Color.parseColor(backgrounds.first { it.first == picked }.second)
                refresh()
            }
        }
        content.addView(LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(act.label("Plano de fundo", 14f, bold = true), act.lp(0, WRAP, 1f))
            addView(bgText)
        }, act.lp(MATCH, WRAP, t = 16))

        // criar
        val create = act.label("CRIAR PROJETO", 14f, GREEN, true).apply {
            setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10))
            setOnClickListener {
                val name = nameEdit.text.toString().trim().ifEmpty { store.nextName() }
                val (w, h) = size
                val p = ProjectConfig(
                    name = name, width = w, height = h, fps = fps,
                    background = bgColor, aspect = aspectLabel, resolution = "${shortSide}p"
                )
                try {
                    store.save(p)
                    dialog.dismiss()
                    onCreated(p)
                } catch (e: Exception) {
                    act.toast("Erro ao salvar o projeto: ${e.message}")
                }
            }
        }
        content.addView(create, LinearLayout.LayoutParams(WRAP, WRAP).apply {
            gravity = Gravity.END
            topMargin = act.dp(16)
        })
        content.addView(act.label("✕", 18f, MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(act.dp(20), act.dp(10), act.dp(20), act.dp(10))
            setOnClickListener { dialog.dismiss() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { gravity = Gravity.CENTER_HORIZONTAL })

        val r = act.dp(24).toFloat()
        val sheet = ScrollView(act).apply {
            background = GradientDrawable().apply {
                setColor(CARD)
                setCornerRadii(floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f))
            }
            addView(content)
        }
        dialog.setContentView(sheet)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(
                minOf(act.resources.displayMetrics.widthPixels, act.dp(520)),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            setGravity(Gravity.BOTTOM)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        refresh()
        dialog.show()
    }
}
