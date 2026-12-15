package com.fabeta.minhasfinancas.data

import java.time.LocalDate
import java.time.YearMonth

data class ResumoCartao(
    val cartao: Cartao,
    val emAberto: Double, // compras ainda não vencidas (usam o limite)
    val fatura: Double, // o que vence no mês escolhido
    val compras: Int, // lançamentos e contas ligados ao cartão
) {
    val temLimite: Boolean get() = cartao.limite > 0
    val disponivel: Double get() = cartao.limite - emAberto
}

/**
 * Limite usado = tudo que foi comprado no cartão e ainda não venceu (parcelas futuras incluídas).
 * Quando a data de vencimento passa, a parcela conta como paga e libera o limite.
 */
object Cartoes {
    fun resumo(d: AppData, c: Cartao, mes: YearMonth, hoje: LocalDate = LocalDate.now()): ResumoCartao {
        val doCartao = d.lancamentos.filter { it.kind == Kind.EXPENSE && c.eh(it.conta) }
        val contas = d.contas.filter { c.eh(it.origem) }
        val mesHoje = YearMonth.from(hoje)
        var aberto = 0.0

        doCartao.forEach { l ->
            if (!l.recorrente) {
                if (!l.quando.isBefore(hoje)) aberto += l.valor
            } else {
                // Assinatura: usa o limite só a cobrança deste mês (e a do próximo, se a deste já passou).
                val prox = listOf(mesHoje, mesHoje.plusMonths(1)).firstNotNullOfOrNull { ym -> l.em(ym)?.takeIf { !it.quando.isBefore(hoje) } }
                if (prox != null) aberto += prox.valor
            }
        }
        contas.forEach { k ->
            val atual = k.parcelaEm(mesHoje)
            when (k.tipo) {
                TipoConta.PARCELADA -> {
                    val prim = (k.inicio.year - mesHoje.year) * 12 + k.inicio.monthValue - mesHoje.monthValue // meses até a 1ª
                    val restantes = when {
                        atual != null -> k.parcelas - atual + (if (k.pagoEm(mesHoje)) 0 else 1)
                        prim > 0 -> k.parcelas
                        else -> 0
                    }
                    aberto += k.valor * restantes
                }
                TipoConta.FIXA -> if (atual != null && !k.pagoEm(mesHoje)) aberto += k.valor
                TipoConta.UNICA -> if (!k.inicio.isBefore(mesHoje) && !k.pagoEm(k.inicio)) aberto += k.valor
            }
        }
        val fatura = doCartao.mapNotNull { it.em(mes) }.sumOf { it.valor } + contas.sumOf { it.valorEm(mes) ?: 0.0 }
        return ResumoCartao(c, Math.round(aberto * 100) / 100.0, fatura, doCartao.size + contas.size)
    }
}
