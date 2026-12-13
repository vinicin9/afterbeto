package com.vinicin9.afterbeto

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** Configuração de uma composição. Salva em arquivo próprio: <id>.afterbeto (JSON). */
data class ProjectConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val background: Int,
    val aspect: String,
    val resolution: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    val sizeText: String get() = "$width × $height"
    val summary: String get() = "$aspect · $resolution · ${fps}fps"

    fun toJson(): JSONObject = JSONObject().apply {
        put("version", 1)
        put("id", id)
        put("name", name)
        put("width", width)
        put("height", height)
        put("fps", fps)
        put("background", background)
        put("aspect", aspect)
        put("resolution", resolution)
        put("createdAt", createdAt)
    }

    companion object {
        fun fromJson(o: JSONObject): ProjectConfig = ProjectConfig(
            id = o.getString("id"),
            name = o.getString("name"),
            width = o.getInt("width"),
            height = o.getInt("height"),
            fps = o.getInt("fps"),
            background = o.getInt("background"),
            aspect = o.optString("aspect", "16:9"),
            resolution = o.optString("resolution", "1080p"),
            createdAt = o.optLong("createdAt", 0L)
        )
    }
}

/** Guarda os projetos na memória interna do app (filesDir/projects). */
class ProjectStore(context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }

    fun save(p: ProjectConfig) {
        File(dir, "${p.id}.afterbeto").writeText(p.toJson().toString())
    }

    fun delete(id: String) {
        File(dir, "$id.afterbeto").delete()
    }

    fun list(): List<ProjectConfig> {
        val files = dir.listFiles() ?: return emptyList()
        return files
            .filter { it.extension == "afterbeto" }
            .mapNotNull {
                try {
                    ProjectConfig.fromJson(JSONObject(it.readText()))
                } catch (e: Exception) {
                    null
                }
            }
            .sortedByDescending { it.createdAt }
    }

    fun nextName(): String {
        val regex = Regex("""Novo projeto (\d+)""")
        val max = list()
            .mapNotNull { regex.matchEntire(it.name)?.groupValues?.get(1)?.toIntOrNull() }
            .maxOrNull() ?: 0
        return "Novo projeto ${max + 1}"
    }
}
