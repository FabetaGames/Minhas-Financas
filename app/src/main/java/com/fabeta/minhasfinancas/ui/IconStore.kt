package com.fabeta.minhasfinancas.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.fabeta.minhasfinancas.ui.norm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Imagens escolhidas pelo usuário para cada conta. Ficam salvas só no celular
 * (pasta interna do app); a planilha não é alterada.
 */
object IconStore {
    private const val SIZE = 192
    private val icons = mutableStateMapOf<String, ImageBitmap>()
    private var dir: File? = null

    private fun key(name: String) = norm(name)
    private fun file(k: String) = File(dir, Integer.toHexString(k.hashCode()) + "_" + k.length + ".png")

    fun init(context: Context) {
        if (dir != null) return
        val d = File(context.filesDir, "icons").apply { mkdirs() }
        dir = d
        val index = File(d, "index.txt")
        if (!index.exists()) return
        index.readLines().forEach { line ->
            val k = line.trim()
            if (k.isEmpty()) return@forEach
            val f = file(k)
            if (f.exists()) BitmapFactory.decodeFile(f.path)?.let { icons[k] = it.asImageBitmap() }
        }
    }

    fun get(name: String): ImageBitmap? = icons[key(name)]

    private fun writeIndex() {
        val d = dir ?: return
        File(d, "index.txt").writeText(icons.keys.joinToString("\n"))
    }

    fun remove(name: String) {
        val k = key(name)
        icons.remove(k)
        if (dir != null) {
            file(k).delete()
            writeIndex()
        }
    }

    private suspend fun store(name: String, src: Bitmap) {
        val k = key(name)
        val out = withContext(Dispatchers.Default) {
            val side = minOf(src.width, src.height)
            val cropped = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            if (side > SIZE) Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true) else cropped
        }
        withContext(Dispatchers.IO) {
            val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
            file(k).writeBytes(bytes)
        }
        icons[k] = out.asImageBitmap()
        withContext(Dispatchers.IO) { writeIndex() }
    }

    private fun decode(bytes: ByteArray): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= SIZE && bounds.outHeight / (sample * 2) >= SIZE) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IOException("Não foi possível abrir essa imagem (formatos aceitos: JPG, PNG, WEBP, GIF).")
    }

    /** Imagem da galeria ou copiada de outro app. */
    suspend fun fromUri(context: Context, name: String, uri: Uri) {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IOException("Não foi possível ler a imagem.")
        }
        store(name, decode(bytes))
    }

    /** Imagem a partir de um link (endereço da imagem ou logo de um site). */
    suspend fun fromUrl(name: String, url: String) {
        val bytes = withContext(Dispatchers.IO) {
            val conn = URL(url.trim()).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) MinhasFinancas")
                if (conn.responseCode !in 200..299) throw IOException("Não foi possível baixar a imagem (HTTP ${conn.responseCode}).")
                conn.inputStream.use { input ->
                    val buf = ByteArrayOutputStream()
                    val chunk = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(chunk)
                        if (n < 0) break
                        buf.write(chunk, 0, n)
                        if (buf.size() > 8 * 1024 * 1024) throw IOException("Imagem grande demais.")
                    }
                    buf.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
        store(name, decode(bytes))
    }

    fun siteLogoUrl(site: String): String {
        val domain = site.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        return "https://www.google.com/s2/favicons?sz=256&domain=" + java.net.URLEncoder.encode(domain, "UTF-8")
    }

    fun googleImagesUrl(name: String): String =
        "https://www.google.com/search?tbm=isch&q=" + java.net.URLEncoder.encode("$name logo", "UTF-8")
}
