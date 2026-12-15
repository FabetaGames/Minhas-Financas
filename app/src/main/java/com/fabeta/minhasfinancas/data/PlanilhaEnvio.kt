package com.fabeta.minhasfinancas.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Envia as abas para o Apps Script da planilha (web app /exec). */
object PlanilhaEnvio {
    fun payload(abas: List<Aba>, token: String): String = JSONObject().apply {
        put("token", token)
        put("app", "minhas-financas")
        put("abas", JSONArray().apply {
            abas.forEach { a ->
                put(JSONObject().apply {
                    put("nome", a.nome)
                    put("congelar", a.congelar)
                    put("valores", JSONArray().apply {
                        a.valores.forEach { l ->
                            put(JSONArray().apply {
                                l.forEach { v ->
                                    when (v) {
                                        null -> put(JSONObject.NULL)
                                        is Double -> put(Math.round(v * 100) / 100.0)
                                        is Int -> put(v)
                                        is java.time.LocalDate -> put("=DATE(${v.year},${v.monthValue},${v.dayOfMonth})")
                                        else -> put(v.toString())
                                    }
                                }
                            })
                        }
                    })
                    put("estilos", JSONArray().apply {
                        a.estilos.forEach { e ->
                            put(JSONObject().apply {
                                put("a1", e.a1)
                                e.bg?.let { put("bg", it) }
                                e.fg?.let { put("fg", it) }
                                if (e.bold) put("bold", true)
                                if (e.italic) put("italic", true)
                                e.size?.let { put("size", it) }
                                e.fmt?.let { put("fmt", it) }
                                e.align?.let { put("align", it) }
                                if (e.merge) put("merge", true)
                                e.border?.let { put("border", it) }
                                if (e.sinal) put("sinal", true)
                                if (e.wrap) put("wrap", true)
                            })
                        }
                    })
                    put("larguras", JSONObject().apply { a.larguras.forEach { (c, px) -> put(c.toString(), px) } })
                })
            }
        })
    }.toString()

    /** POST no /exec. O Google responde com um redirecionamento; seguimos com GET, como o navegador faz. */
    fun enviar(url: String, corpo: String): JSONObject {
        var con = URL(url.trim()).openConnection() as HttpURLConnection
        con.instanceFollowRedirects = false
        con.connectTimeout = 20000
        con.readTimeout = 60000
        con.requestMethod = "POST"
        con.doOutput = true
        con.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
        con.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
        var code = con.responseCode
        var saltos = 0
        while (code in 300..399 && saltos < 5) {
            val loc = con.getHeaderField("Location") ?: break
            con.disconnect()
            con = URL(loc).openConnection() as HttpURLConnection
            con.instanceFollowRedirects = false
            con.connectTimeout = 20000
            con.readTimeout = 60000
            code = con.responseCode
            saltos++
        }
        return ler(con, code)
    }

    fun testar(url: String, token: String): JSONObject {
        val sep = if (url.contains("?")) "&" else "?"
        val con = URL(url.trim() + sep + "token=" + URLEncoder.encode(token, "UTF-8")).openConnection() as HttpURLConnection
        con.instanceFollowRedirects = true
        con.connectTimeout = 20000
        con.readTimeout = 30000
        return ler(con, con.responseCode)
    }

    private fun ler(con: HttpURLConnection, code: Int): JSONObject {
        val txt = (if (code in 200..299) con.inputStream else con.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        con.disconnect()
        if (code !in 200..299) throw IOException("O Google respondeu com erro $code.")
        return try {
            JSONObject(txt)
        } catch (e: Exception) {
            throw IOException(
                if (txt.contains("<html", ignoreCase = true)) "A URL não respondeu como o script. Confira se a implantação é \"App da Web\" com acesso para \"Qualquer pessoa\"."
                else "Resposta inesperada da planilha."
            )
        }
    }
}
