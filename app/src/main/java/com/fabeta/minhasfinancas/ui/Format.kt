package com.fabeta.minhasfinancas.ui

import java.text.Normalizer
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val PtBR: Locale = Locale.forLanguageTag("pt-BR")
private val currency: NumberFormat = NumberFormat.getCurrencyInstance(PtBR)
private val dayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", PtBR)
private val shortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", PtBR)

fun brl(v: Double): String = currency.format(v)

private fun String.cap(): String = replaceFirstChar { if (it.isLowerCase()) it.titlecase(PtBR) else it.toString() }

fun monthLabel(ym: YearMonth): String = ym.month.getDisplayName(TextStyle.FULL, PtBR).cap() + " " + ym.year

fun monthShort(ym: YearMonth): String =
    ym.month.getDisplayName(TextStyle.SHORT, PtBR).replace(".", "").cap()

fun dayLabel(d: LocalDate?): String = d?.let { dayFmt.format(it).cap() } ?: "Sem data"

fun dataCurta(d: LocalDate): String = shortDay.format(d)

/** Texto sem acentos e em minúsculas, para buscas e comparações. */
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(PtBR).trim()

/** Lê valores digitados como "1.234,56", "1234,56" ou "1234.56". */
fun parseValor(s: String): Double {
    var t = s.trim().replace("R$", "").replace(" ", "")
    if (t.isEmpty()) return 0.0
    if (t.contains(',')) t = t.replace(".", "").replace(',', '.')
    return t.toDoubleOrNull() ?: 0.0
}

/** Valor para preencher um campo de texto (vazio quando zero). */
fun valorCampo(v: Double): String {
    if (v == 0.0) return ""
    val r = Math.round(v * 100) / 100.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else "%.2f".format(Locale.US, r).replace('.', ',')
}
