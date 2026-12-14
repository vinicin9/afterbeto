
package com.vinicin9.afterbeto

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import android.widget.VideoView

class EditorActivity : Activity() {

    private lateinit var video: VideoView
    private lateinit var timeline: LinearLayout
    private lateinit var info: TextView
    private var videoUri: Uri? = null

    private val bg = Color.rgb(12, 13, 23)
    private val card = Color.rgb(27, 29, 44)
    private val purple = Color.rgb(109, 74, 255)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val name = intent.getStringExtra("name") ?: "Novo projeto"
        val width = intent.getIntExtra("width", 1920)
        val height = intent.getIntExtra("height", 1080)
        val fps = intent.getIntExtra("fps", 30)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        // BARRA SUPERIOR
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 12, 12, 12)
            setBackgroundColor(card)
        }

        val back = Button(this).apply {
            text = "‹"
            setOnClickListener { finish() }
        }

        val title = TextView(this).apply {
            text = "$name  •  ${width}x$height  •  ${fps} FPS"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(8, 8, 8, 8)
        }

        top.addView(back)
        top.addView(title)

        root.addView(top)

        // PREVIEW
        val preview = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        video = VideoView(this)

        info = TextView(this).apply {
            text = "Importe um vídeo para começar"
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            textSize = 15f
        }

        preview.addView(video,
            FrameLayout.LayoutParams(-1, -1))
        preview.addView(info,
            FrameLayout.LayoutParams(-1, -1))

        root.addView(preview,
            LinearLayout.LayoutParams(-1, 0, 5f))

        // CONTROLES
        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(card)
        }

        val play = Button(this).apply {
            text = "▶"
            setOnClickListener {
                if (videoUri != null) {
                    if (video.isPlaying) video.pause()
                    else video.start()
                }
            }
        }

        val stop = Button(this).apply {
            text = "■"
            setOnClickListener {
                video.pause()
                video.seekTo(0)
            }
        }

        controls.addView(play)
        controls.addView(stop)

        root.addView(controls)

        // TIMELINE
        val timelineTitle = TextView(this).apply {
            text = "TIMELINE  |  CAMADAS"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(12, 14, 12, 10)
        }

        root.addView(timelineTitle)

        val timelineScroll = HorizontalScrollView(this)

        timeline = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 12, 12, 12)
        }

        timelineScroll.addView(timeline)

        root.addView(timelineScroll,
            LinearLayout.LayoutParams(-1, 75))

        // FERRAMENTAS
        val toolsScroll = HorizontalScrollView(this)

        val tools = LinearLayout(this).apply {
            setBackgroundColor(card)
            gravity = Gravity.CENTER_VERTICAL
        }

        addTool(tools, "＋\nImportar") {
            importVideo()
        }

        addTool(tools, "✂\nDividir") {
            if (videoUri == null) {
                toast("Importe um vídeo primeiro")
            } else {
                toast("Marque o ponto de divisão no próximo passo")
            }
        }

        addTool(tools, "⌖\nRecortar") {
            toast("Ferramenta de recorte em desenvolvimento")
        }

        addTool(tools, "◇\nKeyframes") {
            toast("Editor de keyframes em desenvolvimento")
        }

        addTool(tools, "⚙\nAjustes") {
            toast("Composição: ${width}x$height • $fps FPS")
        }

        toolsScroll.addView(tools)

        root.addView(toolsScroll,
            LinearLayout.LayoutParams(-1, 75))

        setContentView(root)
    }

    private fun addTool(
        parent: LinearLayout,
        name: String,
        action: () -> Unit
    ) {
        val button = Button(this).apply {
            text = name
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(card)
            setOnClickListener { action() }
        }

        parent.addView(button,
            LinearLayout.LayoutParams(105, 70))
    }

    private fun importVideo() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "video/*"
            addCategory(Intent.CATEGORY_OPENABLE)
        }

        startActivityForResult(intent, 100)
    }

    @Deprecated("Usado para compatibilidade")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            videoUri = data.data

            try {
                contentResolver.takePersistableUriPermission(
                    videoUri!!,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            info.visibility = View.GONE
            video.setVideoURI(videoUri)
            video.setOnPreparedListener {
                it.start()
            }

            timeline.removeAllViews()

            val clip = TextView(this).apply {
                text = "  🎬 VÍDEO IMPORTADO  "
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(18, 18, 18, 18)
                setBackgroundColor(purple)
            }

            timeline.addView(clip)
            toast("Vídeo importado!")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
