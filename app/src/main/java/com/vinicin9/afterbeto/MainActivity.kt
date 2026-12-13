package com.vinicin9.afterbeto

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val tela = TextView(this)
        tela.text = "After Beto"
        tela.textSize = 28f

        setContentView(tela)
    }
}
