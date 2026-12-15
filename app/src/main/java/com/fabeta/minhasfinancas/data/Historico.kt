package com.fabeta.minhasfinancas.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth

/** Um mês que já terminou, guardado como estava (mudanças futuras não alteram). */
data class MesRegistrado(
    val mes: YearMonth,
    val registradoEm: LocalDate,
    val blocos: List<Bloco>,
) {
    val entrada: Double get() = blocos.sumOf { it.entrada }
    val contas: Double get() = blocos.sumOf { it.total }
    val sobra: Double get() = entrada - contas
}

object Historico {
    /** Meses entre a instalação e o mês passado que ainda não foram registrados. */
    fun registrar(d: AppData, hoje: LocalDate = LocalDate.now()): AppData {
        val atual = YearMonth.from(hoje)
        val instalado = d.instaladoEm ?: atual
        var h = d.historico
        var m = instalado
        while (m < atual) {
            if (h.none { it.mes == m }) h = h + foto(d, m, hoje)
            m = m.plusMonths(1)
        }
        return if (d.instaladoEm == instalado && h === d.historico) d
        else d.copy(instaladoEm = instalado, historico = h.sortedBy { it.mes })
    }

    /** Guarda o mês como está agora (sem ligações com contas e lançamentos, que podem mudar). */
    fun foto(d: AppData, m: YearMonth, hoje: LocalDate = LocalDate.now()) = MesRegistrado(
        m, hoje,
        Plano.blocos(d, m).map { b ->
            b.copy(itens = b.itens.map { ItemBloco(it.nome, it.valor, detalhe = it.detalhe, pago = it.pago || it.conta == null) })
        },
    )

    /** Blocos do mês: o registro, se o mês já fechou; senão, calculados na hora. */
    fun blocos(d: AppData, m: YearMonth): List<Bloco> = d.historico.firstOrNull { it.mes == m }?.blocos ?: Plano.blocos(d, m)

    fun totais(d: AppData, m: YearMonth, bloco: Int? = null): MonthTotals {
        val b = blocos(d, m)
        val sel = if (bloco == null || bloco !in b.indices) b else listOf(b[bloco])
        return MonthTotals(m, sel.sumOf { it.entrada }, sel.sumOf { it.total })
    }

    fun toJson(h: List<MesRegistrado>) = JSONArray().apply {
        h.forEach { r ->
            put(JSONObject().apply {
                put("mes", r.mes.toString())
                put("registradoEm", r.registradoEm.toString())
                put("blocos", JSONArray().apply {
                    r.blocos.forEach { b ->
                        put(JSONObject().apply {
                            put("titulo", b.titulo); put("dia", b.dia); put("entrada", b.entrada)
                            put("itens", JSONArray().apply {
                                b.itens.forEach { i ->
                                    put(JSONObject().put("nome", i.nome).put("valor", i.valor).put("detalhe", i.detalhe).put("pago", i.pago))
                                }
                            })
                        })
                    }
                })
            })
        }
    }

    fun fromJson(a: JSONArray?): List<MesRegistrado> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { k ->
        runCatching {
            val o = a.getJSONObject(k)
            val bs = o.optJSONArray("blocos") ?: JSONArray()
            MesRegistrado(
                YearMonth.parse(o.getString("mes")),
                runCatching { LocalDate.parse(o.optString("registradoEm")) }.getOrDefault(LocalDate.now()),
                (0 until bs.length()).map { j ->
                    val b = bs.getJSONObject(j)
                    val its = b.optJSONArray("itens") ?: JSONArray()
                    Bloco(
                        b.optString("titulo"), b.optInt("dia", 1), b.optDouble("entrada", 0.0),
                        (0 until its.length()).map { x ->
                            val i = its.getJSONObject(x)
                            ItemBloco(i.optString("nome"), i.optDouble("valor", 0.0), detalhe = i.optString("detalhe"), pago = i.optBoolean("pago"))
                        },
                    )
                },
            )
        }.getOrNull()
    }
}
