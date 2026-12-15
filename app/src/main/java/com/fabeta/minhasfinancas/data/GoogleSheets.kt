package com.fabeta.minhasfinancas.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Erro da API do Google, com o código HTTP (404 = planilha apagada, 401 = login vencido...). */
class GoogleApiException(val code: Int, message: String) : IOException(message)

/**
 * Escreve as abas direto pela API do Google Sheets, com a permissão "drive.file":
 * o app só enxerga as planilhas que ele mesmo criou.
 */
object GoogleSheets {
    private const val API = "https://sheets.googleapis.com/v4/spreadsheets"

    data class Criada(val id: String, val url: String, val abaPadrao: Int)
    private data class AbaExistente(val id: Int, val titulo: String, val regras: Int)

    fun criar(token: String, titulo: String = "Minhas Finanças"): Criada {
        val corpo = JSONObject().put(
            "properties",
            JSONObject().put("title", titulo).put("locale", "pt_BR").put("timeZone", "America/Sao_Paulo"),
        )
        val r = chamar("POST", API, token, corpo.toString())
        val primeira = r.optJSONArray("sheets")?.optJSONObject(0)?.optJSONObject("properties")?.optInt("sheetId", 0) ?: 0
        return Criada(r.getString("spreadsheetId"), r.optString("spreadsheetUrl"), primeira)
    }

    /**
     * Redesenha as abas do app numa única chamada.
     * `antigas` = nomes das abas que o app criou antes; as que sumiram são apagadas.
     * Abas criadas à mão pela pessoa não são tocadas.
     */
    fun escrever(token: String, planilhaId: String, abas: List<Aba>, antigas: List<String>) {
        val meta = chamar(
            "GET", "$API/$planilhaId?fields=" + enc("sheets(properties(sheetId,title,index),conditionalFormats(ranges(sheetId)))"),
            token, null,
        )
        val existentes = mutableListOf<AbaExistente>()
        meta.optJSONArray("sheets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val s = arr.getJSONObject(i)
                val p = s.getJSONObject("properties")
                existentes += AbaExistente(p.getInt("sheetId"), p.getString("title"), s.optJSONArray("conditionalFormats")?.length() ?: 0)
            }
        }
        val reqs = pedidos(abas, existentes.map { Triple(it.id, it.titulo, it.regras) }, antigas)
        chamar("POST", "$API/$planilhaId:batchUpdate", token, JSONObject().put("requests", reqs).toString())
    }

    /** Monta a lista de pedidos do batchUpdate (separado para poder testar). */
    fun pedidos(abas: List<Aba>, existentes: List<Triple<Int, String, Int>>, antigas: List<String>): JSONArray {
        val reqs = JSONArray()
        val usados = existentes.map { it.first }.toMutableSet()
        var proximo = 1000
        fun novoId(): Int { while (proximo in usados) proximo++; return proximo.also { usados += it } }

        val ids = abas.mapIndexed { i, aba ->
            val ex = existentes.firstOrNull { it.second == aba.nome }
            val linhas = aba.valores.size + 5
            val colunas = (aba.valores.maxOfOrNull { it.size } ?: 1) + 1
            val grid = JSONObject().put("rowCount", maxOf(linhas, 50)).put("columnCount", maxOf(colunas, 10))
                .put("frozenRowCount", aba.congelar).put("hideGridlines", true)
            if (ex == null) {
                val id = novoId()
                reqs.put(JSONObject().put("addSheet", JSONObject().put("properties",
                    JSONObject().put("sheetId", id).put("title", aba.nome).put("index", i).put("gridProperties", grid))))
                id
            } else {
                val id = ex.first
                // Limpa tudo o que o app escreveu antes: valores, formatos, mesclagens e cores condicionais.
                repeat(ex.third) { reqs.put(JSONObject().put("deleteConditionalFormatRule", JSONObject().put("sheetId", id).put("index", 0))) }
                reqs.put(JSONObject().put("unmergeCells", JSONObject().put("range", JSONObject().put("sheetId", id))))
                reqs.put(JSONObject().put("updateCells", JSONObject().put("range", JSONObject().put("sheetId", id)).put("fields", "userEnteredValue,userEnteredFormat")))
                reqs.put(JSONObject().put("updateSheetProperties", JSONObject()
                    .put("properties", JSONObject().put("sheetId", id).put("index", i).put("gridProperties", grid))
                    .put("fields", "index,gridProperties(rowCount,columnCount,frozenRowCount,hideGridlines)")))
                id
            }
        }

        // Apaga a aba vazia da planilha nova e as abas que o app criou e não existem mais.
        val nomes = abas.map { it.nome }.toSet()
        existentes.filter { (_, t, _) -> t !in nomes && (t in antigas || Regex("^(Página|Pagina|Sheet|Planilha)\\s?\\d+$").matches(t)) }
            .forEach { reqs.put(JSONObject().put("deleteSheet", JSONObject().put("sheetId", it.first))) }

        abas.forEachIndexed { i, aba ->
            val id = ids[i]
            reqs.put(JSONObject().put("updateCells", JSONObject()
                .put("start", JSONObject().put("sheetId", id).put("rowIndex", 0).put("columnIndex", 0))
                .put("rows", linhas(aba))
                .put("fields", "userEnteredValue")))
            // Fonte e alinhamento vertical de toda a área usada
            reqs.put(repeat(range(id, 0, 0, aba.valores.size, aba.valores.maxOfOrNull { it.size } ?: 1),
                JSONObject().put("textFormat", JSONObject().put("fontFamily", "Roboto")).put("verticalAlignment", "MIDDLE"),
                "userEnteredFormat.textFormat.fontFamily,userEnteredFormat.verticalAlignment"))
            aba.estilos.forEach { e -> estilo(reqs, id, e) }
            aba.larguras.forEach { (c, px) ->
                reqs.put(JSONObject().put("updateDimensionProperties", JSONObject()
                    .put("range", JSONObject().put("sheetId", id).put("dimension", "COLUMNS").put("startIndex", c - 1).put("endIndex", c))
                    .put("properties", JSONObject().put("pixelSize", px)).put("fields", "pixelSize")))
            }
        }
        return reqs
    }

    private fun linhas(aba: Aba): JSONArray = JSONArray().apply {
        aba.valores.forEach { l ->
            put(JSONObject().put("values", JSONArray().apply {
                l.forEach { v ->
                    val uev = when (v) {
                        null -> null
                        is Double -> JSONObject().put("numberValue", Math.round(v * 100) / 100.0)
                        is Int -> JSONObject().put("numberValue", v)
                        // Data como número de série (dias desde 30/12/1899): não depende do idioma da planilha.
                        is java.time.LocalDate -> JSONObject().put("numberValue", java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.of(1899, 12, 30), v).toDouble())
                        else -> v.toString().let { s ->
                            when {
                                s.startsWith("=") -> JSONObject().put("formulaValue", s)
                                s.startsWith("'") -> JSONObject().put("stringValue", s.substring(1))
                                else -> JSONObject().put("stringValue", s)
                            }
                        }
                    }
                    put(if (uev == null) JSONObject() else JSONObject().put("userEnteredValue", uev))
                }
            }))
        }
    }

    private fun estilo(reqs: JSONArray, id: Int, e: Estilo) {
        val g = gridRange(id, e.a1)
        val fmt = JSONObject()
        val campos = mutableListOf<String>()
        val tf = JSONObject()
        val tfCampos = mutableListOf<String>()
        e.bg?.let { fmt.put("backgroundColor", cor(it)); campos += "backgroundColor" }
        e.fg?.let { tf.put("foregroundColor", cor(it)); tfCampos += "foregroundColor" }
        if (e.bold) { tf.put("bold", true); tfCampos += "bold" }
        if (e.italic) { tf.put("italic", true); tfCampos += "italic" }
        e.size?.let { tf.put("fontSize", it); tfCampos += "fontSize" }
        if (tfCampos.isNotEmpty()) { fmt.put("textFormat", tf); campos += tfCampos.map { "textFormat.$it" } }
        e.fmt?.let {
            fmt.put("numberFormat", JSONObject().put("type", if (it.contains("yy")) "DATE" else "NUMBER").put("pattern", it))
            campos += "numberFormat"
        }
        e.align?.let { fmt.put("horizontalAlignment", it.uppercase()); campos += "horizontalAlignment" }
        if (e.wrap) { fmt.put("wrapStrategy", "WRAP"); campos += "wrapStrategy" }
        if (campos.isNotEmpty()) reqs.put(repeat(g, fmt, campos.joinToString(",") { "userEnteredFormat.$it" }))
        if (e.merge) reqs.put(JSONObject().put("mergeCells", JSONObject().put("range", g).put("mergeType", "MERGE_ALL")))
        e.border?.let { b ->
            fun borda(c: String) = JSONObject().put("style", "SOLID").put("color", cor(c))
            val ub = JSONObject().put("range", g)
            when (b) {
                "top" -> ub.put("top", borda("#9AA0A6"))
                "bottom" -> ub.put("bottom", borda("#9AA0A6"))
                "box" -> { val x = borda("#BDC1C6"); ub.put("top", x).put("bottom", x).put("left", x).put("right", x) }
            }
            reqs.put(JSONObject().put("updateBorders", ub))
        }
        if (e.sinal) {
            fun regra(tipo: String, c: String) = JSONObject().put("addConditionalFormatRule", JSONObject().put("index", 0).put("rule", JSONObject()
                .put("ranges", JSONArray().put(g))
                .put("booleanRule", JSONObject()
                    .put("condition", JSONObject().put("type", tipo).put("values", JSONArray().put(JSONObject().put("userEnteredValue", "0"))))
                    .put("format", JSONObject().put("textFormat", JSONObject().put("foregroundColor", cor(c)))))))
            reqs.put(regra("NUMBER_LESS", "#C62828"))
            reqs.put(regra("NUMBER_GREATER", "#1E8E3E"))
        }
    }

    private fun repeat(range: JSONObject, fmt: JSONObject, fields: String) =
        JSONObject().put("repeatCell", JSONObject().put("range", range).put("cell", JSONObject().put("userEnteredFormat", fmt)).put("fields", fields))

    private fun range(id: Int, r: Int, c: Int, nr: Int, nc: Int) = JSONObject().put("sheetId", id)
        .put("startRowIndex", r).put("endRowIndex", r + maxOf(nr, 1)).put("startColumnIndex", c).put("endColumnIndex", c + maxOf(nc, 1))

    /** "B2:F3" -> GridRange (índices 0-based, fim exclusivo). */
    fun gridRange(id: Int, a1: String): JSONObject {
        val m = Regex("^([A-Z]+)(\\d+)(?::([A-Z]+)(\\d+))?$").find(a1) ?: throw IllegalArgumentException("A1 inválido: $a1")
        fun col(s: String) = s.fold(0) { n, ch -> n * 26 + (ch - 'A' + 1) } - 1
        val c1 = col(m.groupValues[1]); val r1 = m.groupValues[2].toInt() - 1
        val c2 = if (m.groupValues[3].isNotEmpty()) col(m.groupValues[3]) else c1
        val r2 = if (m.groupValues[4].isNotEmpty()) m.groupValues[4].toInt() - 1 else r1
        return range(id, r1, c1, r2 - r1 + 1, c2 - c1 + 1)
    }

    private fun cor(hex: String): JSONObject {
        val h = hex.removePrefix("#")
        fun p(i: Int) = h.substring(i, i + 2).toInt(16) / 255.0
        return JSONObject().put("red", p(0)).put("green", p(2)).put("blue", p(4))
    }

    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    private fun chamar(metodo: String, url: String, token: String, corpo: String?): JSONObject {
        val con = URL(url).openConnection() as HttpURLConnection
        con.requestMethod = metodo
        con.connectTimeout = 20000
        con.readTimeout = 60000
        con.setRequestProperty("Authorization", "Bearer $token")
        if (corpo != null) {
            con.doOutput = true
            con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            con.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
        }
        val code = con.responseCode
        val txt = (if (code in 200..299) con.inputStream else con.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        con.disconnect()
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(txt).getJSONObject("error").getString("message") }.getOrNull()
            throw GoogleApiException(code, explicar(code, msg))
        }
        return if (txt.isBlank()) JSONObject() else JSONObject(txt)
    }

    private fun explicar(code: Int, msg: String?): String = when {
        msg != null && (msg.contains("has not been used", true) || msg.contains("is disabled", true)) ->
            "a Google Sheets API não está ativada no projeto do Google Cloud."
        code == 401 -> "o login do Google venceu. Toque em Conectar com o Google de novo."
        code == 403 -> "o Google negou o acesso" + (msg?.let { ": $it" } ?: ".")
        code == 404 -> "a planilha não foi encontrada (foi apagada?)."
        else -> "erro $code do Google" + (msg?.let { ": $it" } ?: ".")
    }
}
