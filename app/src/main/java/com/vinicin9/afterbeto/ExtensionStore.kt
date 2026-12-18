
package com.vincin9.afterbeto

import android.content.Context
import org.json.JSONObject

data class CepExtension(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val type: String,
    val enabled: Boolean
)

class ExtensionStore(private val context: Context) {

    private val cepPath = "CEP/extensions"

    fun loadExtensions(): List<CepExtension> {
        val extensions = mutableListOf<CepExtension>()

        try {
            val files = context.assets.list(cepPath) ?: return emptyList()

            for (fileName in files) {
                if (!fileName.endsWith(".cep")) continue

                try {
                    val content = context.assets
                        .open("$cepPath/$fileName")
                        .bufferedReader()
                        .use { it.readText() }

                    val json = JSONObject(content)

                    extensions.add(
                        CepExtension(
                            id = json.optString("id"),
                            name = json.optString("name"),
                            version = json.optString("version"),
                            author = json.optString("author"),
                            description = json.optString("description"),
                            type = json.optString("type"),
                            enabled = json.optBoolean("enabled", true)
                        )
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return extensions
    }
}
