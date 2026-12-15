package com.fabeta.minhasfinancas.data

import java.time.YearMonth

/** Uma linha dentro do bloco de um pagamento. */
data class ItemBloco(
    val nome: String,
    val valor: Double,
    val conta: Conta? = null, // null = linha automática (gastos lançados, INSS do autônomo...)
    val lancamento: Lancamento? = null, // lançamento com vencimento ou parcelado
    val detalhe: String = "",
    val pago: Boolean = false,
)

data class Bloco(
    val titulo: String,
    val dia: Int,
    val entrada: Double,
    val itens: List<ItemBloco>,
) {
    val total: Double get() = itens.sumOf { it.valor }
    val sobra: Double get() = entrada - total
}

data class MonthTotals(val month: YearMonth, val income: Double, val expense: Double) {
    val balance: Double get() = income - expense
}

object Plano {
    /** Monta os blocos do mês: um por pagamento, com as contas e os lançamentos que caem nele. */
    fun blocos(d: AppData, ym: YearMonth): List<Bloco> {
        val pags = Pagamentos.doMes(d.perfil, ym)
        val n = pags.size
        val itens = List(n) { mutableListOf<ItemBloco>() }
        val extras = DoubleArray(n)

        d.contas.sortedBy { it.nome.lowercase() }.forEach { c ->
            val k = c.parcelaEm(ym) ?: return@forEach
            val det = when (c.tipo) {
                TipoConta.PARCELADA -> "Parcela $k de ${c.parcelas}"
                TipoConta.UNICA -> "Só neste mês"
                TipoConta.FIXA -> ""
            }.let { if (c.origem.isNotBlank()) listOf(it, c.origem).filter { s -> s.isNotBlank() }.joinToString(" • ") else it }
            itens[c.bloco.coerceIn(0, n - 1)] += ItemBloco(c.nome, c.valor, conta = c, detalhe = det, pago = c.pagoEm(ym))
        }

        // Autônomo: contribuição e custos saem do primeiro pagamento.
        if (d.perfil.tipo == TipoTrabalho.AUTONOMO) {
            val r = Salario.autonomo(d.perfil.autonomo)
            if (r.inss > 0) itens[0] += ItemBloco(r.inssLabel, r.inss, detalhe = "Automático (aba Info)")
            if (r.custos > 0) itens[0] += ItemBloco("Custos do trabalho", r.custos, detalhe = "Automático (aba Info)")
        }

        // Lançamentos: entram no pagamento que cobre o vencimento (ou a data).
        // Parcelados e com vencimento aparecem um a um; os outros, somados por categoria.
        val doMes = d.lancamentosDoMes(ym)
        doMes.groupBy { Pagamentos.indicePorDia(pags, it.quando.dayOfMonth) }.forEach { (i, lista) ->
            lista.filter { it.kind == Kind.INCOME }.forEach { extras[i] += it.valor }
            lista.filter { it.kind == Kind.EXPENSE && (it.parcelado || it.vencimento != null || it.recorrente) }
                .sortedBy { it.quando }
                .forEach { l ->
                    val det = listOfNotNull(
                        if (l.parcelado) "Parcela ${l.parcela} de ${l.parcelas}" else null,
                        if (l.recorrente) l.totalRepeticoes?.let { "Mês ${l.repeticaoEm(ym)} de $it" } ?: "Todo mês" else null,
                        "vence dia %02d".format(l.quando.dayOfMonth),
                        l.conta.ifBlank { null },
                    ).joinToString(" • ")
                    itens[i] += ItemBloco(l.titulo, l.valor, detalhe = det, lancamento = l)
                }
            lista.filter { it.kind == Kind.EXPENSE && !it.parcelado && it.vencimento == null && !it.recorrente }
                .groupBy { it.categoria.ifBlank { "Sem categoria" } }
                .toList().sortedByDescending { (_, l) -> l.sumOf { it.valor } }
                .forEach { (cat, l) ->
                    itens[i] += ItemBloco(
                        cat, l.sumOf { it.valor },
                        detalhe = "${l.size} ${if (l.size == 1) "lançamento" else "lançamentos"}",
                        pago = true,
                    )
                }
        }

        return pags.mapIndexed { i, p -> Bloco(p.titulo, p.dia, p.valor + extras[i], itens[i]) }
    }

    fun totais(d: AppData, ym: YearMonth, bloco: Int? = null): MonthTotals {
        val b = blocos(d, ym)
        val sel = if (bloco == null || bloco !in b.indices) b else listOf(b[bloco])
        return MonthTotals(ym, sel.sumOf { it.entrada }, sel.sumOf { it.total })
    }

    /** Para onde vai o dinheiro: contas (pela categoria, ou pelo nome) e gastos lançados. */
    fun fatias(blocos: List<Bloco>): List<Pair<String, Double>> =
        blocos.flatMap { it.itens }
            .groupBy { it.conta?.categoria?.ifBlank { null } ?: it.lancamento?.categoria?.ifBlank { null } ?: it.nome }
            .map { (k, v) -> k to v.sumOf { it.valor } }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }

    fun topWithOthers(items: List<Pair<String, Double>>, max: Int = 7): List<Pair<String, Double>> {
        if (items.size <= max) return items
        val head = items.take(max - 1)
        return head + ("Outros" to items.drop(max - 1).sumOf { it.second })
    }

    /** Bloco do pagamento que está valendo hoje. */
    fun blocoAtual(blocos: List<Bloco>, dia: Int): Int {
        val i = blocos.indexOfLast { it.dia <= dia }
        return if (i >= 0) i else blocos.lastIndex.coerceAtLeast(0)
    }
}
