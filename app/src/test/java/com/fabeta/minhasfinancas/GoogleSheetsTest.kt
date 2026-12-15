package com.fabeta.minhasfinancas

import com.fabeta.minhasfinancas.data.Aba
import com.fabeta.minhasfinancas.data.Estilo
import com.fabeta.minhasfinancas.data.GoogleSheets
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSheetsTest {
    private val aba = Aba(
        "info",
        listOf(listOf("Total", 10.5, "=SUM(B1:B2)", "'6/11", null)),
        listOf(Estilo("A1:B1", bg = "#1E9E62", bold = true, merge = true, sinal = true, fmt = "dd/mm/yyyy")),
        mapOf(2 to 240),
        congelar = 1,
    )

    @Test fun intervaloA1() {
        val g = GoogleSheets.gridRange(7, "B2:F3")
        assertEquals(7, g.getInt("sheetId"))
        assertEquals(1, g.getInt("startRowIndex")); assertEquals(3, g.getInt("endRowIndex"))
        assertEquals(1, g.getInt("startColumnIndex")); assertEquals(6, g.getInt("endColumnIndex"))
        val c = GoogleSheets.gridRange(0, "AA10")
        assertEquals(26, c.getInt("startColumnIndex")); assertEquals(27, c.getInt("endColumnIndex"))
    }

    @Test fun planilhaNova() {
        // Planilha recém-criada: só a "Página1" (id 0)
        val reqs = GoogleSheets.pedidos(listOf(aba), listOf(Triple(0, "Página1", 0)), emptyList())
        val tipos = (0 until reqs.length()).map { reqs.getJSONObject(it).keys().next() }
        assertEquals("addSheet", tipos[0])
        assertTrue(tipos.indexOf("deleteSheet") > tipos.indexOf("addSheet")) // nunca fica sem nenhuma aba
        val id = reqs.getJSONObject(0).getJSONObject("addSheet").getJSONObject("properties").getInt("sheetId")
        assertTrue(id != 0)
        val valores = reqs.getJSONObject(tipos.indexOf("updateCells")).getJSONObject("updateCells")
            .getJSONArray("rows").getJSONObject(0).getJSONArray("values")
        assertEquals("Total", valores.getJSONObject(0).getJSONObject("userEnteredValue").getString("stringValue"))
        assertEquals(10.5, valores.getJSONObject(1).getJSONObject("userEnteredValue").getDouble("numberValue"), 0.001)
        assertEquals("=SUM(B1:B2)", valores.getJSONObject(2).getJSONObject("userEnteredValue").getString("formulaValue"))
        assertEquals("6/11", valores.getJSONObject(3).getJSONObject("userEnteredValue").getString("stringValue"))
        assertTrue(!valores.getJSONObject(4).has("userEnteredValue"))
        assertTrue("mergeCells" in tipos)
        assertEquals(2, tipos.count { it == "addConditionalFormatRule" })
        assertTrue("updateDimensionProperties" in tipos)
    }

    @Test fun dataViraNumeroDeSerie() {
        val a = Aba("x", listOf(listOf(java.time.LocalDate.of(2026, 12, 15))), emptyList(), emptyMap())
        val reqs = GoogleSheets.pedidos(listOf(a), emptyList(), emptyList())
        val cel = (0 until reqs.length()).map { reqs.getJSONObject(it) }.first { it.has("updateCells") && it.getJSONObject("updateCells").has("rows") }
            .getJSONObject("updateCells").getJSONArray("rows").getJSONObject(0).getJSONArray("values").getJSONObject(0)
        assertEquals(46371.0, cel.getJSONObject("userEnteredValue").getDouble("numberValue"), 0.001) // 15/12/2026
    }

    @Test fun planilhaExistente() {
        // Já tem a aba info (com 2 regras de cor), uma aba do app que sumiu e uma aba feita à mão.
        val reqs = GoogleSheets.pedidos(
            listOf(aba),
            listOf(Triple(5, "info", 2), Triple(6, "Cartão Antigo", 0), Triple(9, "Minhas anotações", 0)),
            listOf("info", "Cartão Antigo"),
        )
        val lista = (0 until reqs.length()).map { reqs.getJSONObject(it) }
        val tipos = lista.map { it.keys().next() }
        assertTrue("addSheet" !in tipos)
        assertEquals(2, tipos.count { it == "deleteConditionalFormatRule" })
        val apagadas = lista.filter { it.has("deleteSheet") }.map { it.getJSONObject("deleteSheet").getInt("sheetId") }
        assertEquals(listOf(6), apagadas) // a feita à mão fica
        val fmt = lista.first { it.has("repeatCell") && it.toString().contains("backgroundColor") }.getJSONObject("repeatCell")
        assertTrue(fmt.getString("fields").contains("userEnteredFormat.backgroundColor"))
        assertEquals("DATE", fmt.getJSONObject("cell").getJSONObject("userEnteredFormat").getJSONObject("numberFormat").getString("type"))
        JSONObject().put("requests", reqs) // serializa sem erro
    }
}
