package com.fabeta.minhasfinancas.data

import android.content.Context
import java.io.File

/** Guarda todos os dados num arquivo dentro do app. Nada sai do celular. */
class Storage(context: Context) {
    private val file = File(context.filesDir, "dados.json")
    private val tmp = File(context.filesDir, "dados.json.tmp")

    fun load(): AppData = try {
        if (file.exists()) Json.fromJson(file.readText()) else AppData()
    } catch (e: Exception) {
        AppData()
    }

    @Synchronized
    fun save(d: AppData) {
        tmp.writeText(Json.toJson(d))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
