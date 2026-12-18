
package com.vinicin9.afterbeto

import android.app.Activity
import android.os.Bundle
import java.io.File

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Criar a pasta CEP
        createCEPFolders()

        // Abrir a tela principal do After Beto
        setContentView(buildNovaHome(this))
    }

    private fun createCEPFolders() {

        val cepFolder = File(filesDir, "CEP")

        val extensionsFolder = File(
            cepFolder,
            "extensions"
        )

        if (!extensionsFolder.exists()) {
            extensionsFolder.mkdirs()
        }
    }
}
