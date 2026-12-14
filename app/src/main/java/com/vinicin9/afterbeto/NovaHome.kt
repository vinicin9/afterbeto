
package com.vinicin9.afterbeto

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun buildNovaHome(act: Activity): View = NovaHome(act).root

class NovaHome(private val act: Activity) {

    private val store = ProjectStore(act)
    private val projectsRow = LinearLayout(act)
    val root = FrameLayout(act)

    init {
        act.window.statusBarColor = BG
        act.window.navigationBarColor = BAR
        build()
        refreshProjects()
    }

    // ABRIR EDITOR
    private fun openEditor(p: ProjectConfig) {
        try {
            val dimensions = Regex("""(\d+)\s*[x×]\s*(\d+)""")
                .find(p.sizeText)

            val width = dimensions?.groupValues?.get(1)
                ?.toIntOrNull() ?: 1920

            val height = dimensions?.groupValues?.get(2)
                ?.toIntOrNull() ?: 1080

            val intent = Intent(act, EditorActivity::class.java).apply {
                putExtra("name", p.name)
                putExtra("width", width)
                putExtra("height", height)
                putExtra("fps", p.fps)
                putExtra("background", p.background)
                putExtra("aspect", p.aspect)
            }

            act.startActivity(intent)

        } catch (e: Exception) {
            act.toast("Erro ao abrir editor: ${e.message}")
        }
    }

    // CRIAR COMPOSIÇÃO
    private fun openSheet() {
        NewProjectSheet(act, store) { project ->

            refreshProjects()

            act.toast("Composição criada!")

            openEditor(project)

        }.show()
    }

    private fun notAvailable() {
        act.toast("Ainda não disponível nesta versão")
    }

    // LISTAR PROJETOS
    private fun showAllProjects() {
        val list = store.list()

        if (list.isEmpty()) {
            act.toast("Você ainda não tem projetos. Toque em + para criar.")
            return
        }

        AlertDialog.Builder(act)
            .setTitle("Projetos")
            .setItems(
                list.map { "${it.name} (${it.summary})" }.toTypedArray()
            ) { _, i ->
                showProject(list[i])
            }
            .setNegativeButton("Fechar", null)
            .show()
    }

    // DETALHES DO PROJETO
    private fun showProject(p: ProjectConfig) {

        val df = SimpleDateFormat(
            "dd/MM/yyyy HH:mm",
            Locale.getDefault()
        )

        val msg =
            "Tamanho: ${p.sizeText}\n" +
            "Proporção: ${p.aspect}\n" +
            "Quadros por segundo: ${p.fps}\n" +
            "Fundo: ${String.format("#%06X", 0xFFFFFF and p.background)}\n" +
            "Criado em: ${df.format(Date(p.createdAt))}"

        AlertDialog.Builder(act)
            .setTitle(p.name)
            .setMessage(msg)
            .setPositiveButton("Abrir editor") { _, _ ->
                openEditor(p)
            }
            .setNeutralButton("Renomear") { _, _ ->
                rename(p)
            }
            .setNegativeButton("Excluir") { _, _ ->
                confirmDelete(p)
            }
            .show()
    }

    // RENOMEAR
    private fun rename(p: ProjectConfig) {

        val edit = EditText(act).apply {
            setText(p.name)
            setSingleLine(true)
        }

        val box = LinearLayout(act).apply {
            setPadding(
                act.dp(20),
                act.dp(8),
                act.dp(20),
                0
            )
            addView(edit, LinearLayout.LayoutParams(MATCH, WRAP))
        }

        AlertDialog.Builder(act)
            .setTitle("Renomear projeto")
            .setView(box)
            .setPositiveButton("Salvar") { _, _ ->

                val n = edit.text.toString().trim()

                if (n.isEmpty()) {
                    act.toast("O nome não pode ficar vazio")
                } else {
                    try {
                        store.save(p.copy(name = n))
                        refreshProjects()
                        act.toast("Projeto renomeado!")
                    } catch (e: Exception) {
                        act.toast("Erro ao salvar: ${e.message}")
                    }
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // EXCLUIR
    private fun confirmDelete(p: ProjectConfig) {

        AlertDialog.Builder(act)
            .setTitle("Excluir projeto?")
            .setMessage("\"${p.name}\" será apagado do aparelho.")
            .setPositiveButton("Excluir") { _, _ ->
                store.delete(p.id)
                refreshProjects()
                act.toast("Projeto excluído!")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ATUALIZAR PROJETOS
    private fun refreshProjects() {

        projectsRow.removeAllViews()

        val list = store.list()

        if (list.isEmpty()) {
            projectsRow.addView(
                act.label(
                    "Nenhum projeto ainda. Toque em + para criar.",
                    12f,
                    MUTED
                )
            )
            return
        }

        list.forEach {
            projectsRow.addView(
                projectCard(it),
                act.lp(act.dp(140), WRAP, r = 10)
            )
        }
    }

    // CARTÃO DO PROJETO
    private fun projectCard(p: ProjectConfig): View {

        val thumb = FrameLayout(act).apply {
            background = act.rounded(p.background, 12)

            addView(
                act.label(p.aspect, 10f, bold = true).apply {
                    background = act.rounded(
                        Color.parseColor("#99000000"),
                        6
                    )
                    setPadding(
                        act.dp(6),
                        act.dp(2),
                        act.dp(6),
                        act.dp(2)
                    )
                },
                FrameLayout.LayoutParams(
                    WRAP,
                    WRAP,
                    Gravity.BOTTOM or Gravity.START
                ).apply {
                    setMargins(
                        act.dp(6),
                        0,
                        0,
                        act.dp(6)
                    )
                }
            )
        }

        return LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL

            addView(thumb, act.lp(MATCH, act.dp(96)))

            addView(
                act.label(p.name, 12f, bold = true),
                act.lp(WRAP, WRAP, t = 6)
            )

            addView(
                act.label(p.summary, 10f, MUTED),
                act.lp(WRAP, WRAP, t = 1)
            )

            setOnClickListener {
                showProject(p)
            }
        }
    }

    // CARTÕES
    private fun card(
        icon: String,
        title: String,
        desc: String,
        onClick: () -> Unit
    ) =
        LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = act.rounded(CARD, 14)

            setPadding(
                act.dp(14),
                act.dp(14),
                act.dp(14),
                act.dp(14)
            )

            addView(act.label(icon, 20f, ACCENT_LIGHT))

            addView(
                act.label(title, 14f, bold = true),
                act.lp(WRAP, WRAP, t = 8)
            )

            addView(
                act.label(desc, 11f, MUTED),
                act.lp(WRAP, WRAP, t = 2)
            )

            setOnClickListener {
                onClick()
            }
        }

    // SEÇÕES
    private fun section(
        title: String,
        tag: String?,
        onTag: () -> Unit = {}
    ) =
        LinearLayout(act).apply {
            gravity = Gravity.CENTER_VERTICAL

            addView(
                act.label(title, 15f, bold = true),
                act.lp(0, WRAP, 1f)
            )

            if (tag != null) {
                addView(
                    act.label("$tag  ›", 11f, MUTED).apply {
                        setOnClickListener { onTag() }
                    }
                )
            }
        }

    // ABAS
    private fun tab(
        icon: String,
        name: String,
        selected: Boolean,
        onClick: () -> Unit
    ) =
        LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            val cor = if (selected) ACCENT_LIGHT else MUTED

            addView(act.label(icon, 18f, cor))
            addView(act.label(name, 10f, cor))

            setOnClickListener {
                onClick()
            }
        }

    // CONSTRUIR TELA
    private fun build() {

        root.setBackgroundColor(BG)

        root.setOnApplyWindowInsetsListener { v, ins ->
            v.setPadding(
                ins.systemWindowInsetLeft,
                ins.systemWindowInsetTop,
                ins.systemWindowInsetRight,
                ins.systemWindowInsetBottom
            )
            ins
        }

        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                act.dp(14),
                act.dp(14),
                act.dp(14),
                act.dp(110)
            )
        }

        // TOPO
        col.addView(
            LinearLayout(act).apply {
                gravity = Gravity.CENTER_VERTICAL

                addView(
                    act.label("After Beto", 18f, bold = true),
                    act.lp(0, WRAP, 1f)
                )

                addView(
                    act.label("A", 16f, bold = true).apply {
                        gravity = Gravity.CENTER
                        background = act.rounded(
                            Color.parseColor("#FF8A1F"),
                            18
                        )
                    },
                    act.lp(act.dp(36), act.dp(36))
                )
            }
        )

        // BANNER
        col.addView(
            LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM
                minimumHeight = act.dp(170)

                setPadding(
                    act.dp(18),
                    act.dp(18),
                    act.dp(18),
                    act.dp(18)
                )

                background = android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        Color.parseColor("#1B1440"),
                        Color.parseColor("#3B2A8C")
                    )
                ).apply {
                    cornerRadius = act.dp(16).toFloat()
                }

                addView(
                    act.label("BEM-VINDO", 10f, Color.WHITE, true)
                )

                addView(
                    act.label(
                        "Transforme suas ideias em realidade.",
                        22f,
                        bold = true
                    ),
                    act.lp(WRAP, WRAP, t = 4)
                )

                addView(
                    act.label(
                        "Edição profissional no seu bolso.",
                        12f,
                        MUTED
                    ),
                    act.lp(WRAP, WRAP, t = 2)
                )

                addView(
                    act.label("+  Nova composição", 13f, bold = true).apply {
                        background = act.rounded(ACCENT, 20)

                        setPadding(
                            act.dp(16),
                            act.dp(9),
                            act.dp(16),
                            act.dp(9)
                        )

                        setOnClickListener {
                            openSheet()
                        }
                    },
                    act.lp(WRAP, WRAP, t = 14)
                )

            },
            act.lp(MATCH, WRAP, t = 12)
        )

        // PROJETOS
        col.addView(
            card(
                "▣",
                "Projetos",
                "Acesse, organize e continue editando."
            ) {
                showAllProjects()
            },
            act.lp(MATCH, WRAP, t = 12)
        )

        // SEUS PROJETOS
        col.addView(
            section("Seus projetos", "Ver todos") {
                showAllProjects()
            },
            act.lp(MATCH, WRAP, t = 22, b = 10)
        )

        col.addView(
            HorizontalScrollView(act).apply {
                isHorizontalScrollBarEnabled = false
                addView(projectsRow)
            }
        )

        // FERRAMENTAS DE IA
        col.addView(
            section("Ferramentas de IA", null),
            act.lp(MATCH, WRAP, t = 22, b = 10)
        )

        val ferramentas = listOf(
            Triple("✂", "Recortar fundo", "Isola o sujeito e devolve com transparência de verdade"),
            Triple("HD", "Aumentar resolução", "Quadruplica o tamanho sem virar borrão"),
            Triple("🎨", "Colorizar", "Traço em preto e branco ganha cor"),
            Triple("✦", "Separar em camadas", "Divide a imagem em partes."),
            Triple("▲", "Mapa de profundidade", "Gera mapa de profundidade pronto para paralaxe e desfoque de lente"),
            Triple("▲", "Mapa de normais", "Gera mapas de normais para a luz seguir o volume do desenho"),
            Triple("♫", "Limpar o áudio", "Tira o chiado/eco/ruído de fundo")
        )

        ferramentas.chunked(2).forEach { par ->

            col.addView(
                LinearLayout(act).apply {

                    par.forEachIndexed { i, f ->
                        addView(
                            card(f.first, f.second, f.third) {
                                notAvailable()
                            },
                            act.lp(
                                0,
                                MATCH,
                                1f,
                                l = if (i == 1) 5 else 0,
                                r = if (i == 0) 5 else 0
                            )
                        )
                    }

                    if (par.size == 1) {
                        addView(View(act), act.lp(0, 0, 1f))
                    }
                },
                act.lp(MATCH, WRAP, b = 10)
            )
        }

        // SCROLL
        root.addView(
            ScrollView(act).apply {
                isVerticalScrollBarEnabled = false
                addView(col)
            },
            FrameLayout.LayoutParams(MATCH, MATCH)
        )

        // BARRA INFERIOR
        root.addView(
            LinearLayout(act).apply {
                setBackgroundColor(BAR)

                addView(
                    tab("⌂", "Início", true) {},
                    act.lp(0, MATCH, 1f)
                )

                addView(
                    tab("▣", "Projetos", false) {
                        showAllProjects()
                    },
                    act.lp(0, MATCH, 1f)
                )

                addView(View(act), act.lp(0, MATCH, 1f))

                addView(
                    tab("▦", "Presets", false) {
                        notAvailable()
                    },
                    act.lp(0, MATCH, 1f)
                )

                addView(
                    tab("☺", "Perfil", false) {
                        notAvailable()
                    },
                    act.lp(0, MATCH, 1f)
                )
            },
            FrameLayout.LayoutParams(
                MATCH,
                act.dp(68),
                Gravity.BOTTOM
            )
        )

        // BOTÃO +
        root.addView(
            act.label("+", 28f, bold = true).apply {
                gravity = Gravity.CENTER

                background =
                    android.graphics.drawable.GradientDrawable().apply {
                        shape =
                            android.graphics.drawable.GradientDrawable.OVAL
                        setColor(ACCENT)
                    }

                elevation = act.dp(6).toFloat()

                setOnClickListener {
                    openSheet()
                }
            },
            FrameLayout.LayoutParams(
                act.dp(56),
                act.dp(56),
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply {
                bottomMargin = act.dp(34)
            }
        )
    }
}
