package com.fabeta.minhasfinancas.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max

/**
 * Monta as abas da planilha (no estilo da planilha original) a partir dos dados do app.
 * O app calcula tudo; o Apps Script só escreve os valores e aplica a formatação.
 *
 * O formato segue o que o FBT Finanças sabe ler:
 *  - "Despesas do Mês": blocos lado a lado que começam em "Salário dia XX",
 *    com Despesas | Parcelas | Valor | Próx Mês | Próx 2 Mês, e as linhas Total e Sobra / Falta;
 *  - abas de cartão com Compra | Prox. Parcela | Parcelas | Valor | Próx Mês.
 */

/** Formatação de um intervalo (A1). Campos nulos não mudam nada. */
data class Estilo(
    val a1: String,
    val bg: String? = null,
    val fg: String? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val size: Int? = null,
    val fmt: String? = null,
    val align: String? = null, // left, center, right
    val merge: Boolean = false,
    val border: String? = null, // top, bottom, box
    val sinal: Boolean = false, // verde se positivo, vermelho se negativo
    val wrap: Boolean = false,
)

data class Aba(
    val nome: String,
    val valores: List<List<Any?>>, // String (com "=" vira fórmula; "'" força texto), Double, Int, LocalDate ou null
    val estilos: List<Estilo>,
    val larguras: Map<Int, Int>, // coluna (1 = A) -> pixels
    val congelar: Int = 0,
)

object Planilha {
    const val MOEDA = "\"R$\" #,##0.00;-\"R$\" #,##0.00"
    const val DATA = "dd/mm/yyyy"

    // Cores (as mesmas do app)
    private const val VERDE = "#1E9E62"
    private const val VERDE_CLARO = "#E3F4EB"
    private const val AZUL = "#2F4FB5"
    private const val AZUL_CLARO = "#E6EBFA"
    private const val CINZA = "#F1F3F4"
    private const val ROXO = "#4B3F9E"

    private val pt = Locale.forLanguageTag("pt-BR")

    fun col(c: Int): String { // 0 -> A
        var n = c + 1
        var s = ""
        while (n > 0) { val m = (n - 1) % 26; s = ('A' + m) + s; n = (n - 1) / 26 }
        return s
    }

    /** Intervalo A1 a partir de linha/coluna 0-based. */
    fun a1(r: Int, c: Int, nr: Int = 1, nc: Int = 1): String =
        if (nr == 1 && nc == 1) "${col(c)}${r + 1}" else "${col(c)}${r + 1}:${col(c + nc - 1)}${r + nr}"

    fun nomeMes(ym: YearMonth): String =
        ym.month.getDisplayName(TextStyle.FULL, pt).replaceFirstChar { it.titlecase(pt) } + " " + ym.year

    /** Na planilha todo bloco começa com "Salário dia XX" (como na planilha original e no leitor do FBT). */
    fun tituloBloco(titulo: String, dia: Int): String {
        val base = "Salário dia %02d".format(dia)
        return if (titulo.startsWith("Salário") || titulo.startsWith("Adiantamento") || titulo.startsWith("Pagamento dia")) base
        else "$base • $titulo"
    }

    // Datas vão como LocalDate: cada forma de envio converte do jeito certo
    // (API do Google: número de série; Apps Script: fórmula DATE em inglês).
    private fun dataFormula(d: LocalDate): LocalDate = d

    /** Grade que cresce sozinha conforme as células são preenchidas. */
    private class Grade {
        val linhas = mutableListOf<MutableList<Any?>>()
        val estilos = mutableListOf<Estilo>()
        fun set(r: Int, c: Int, v: Any?) {
            while (linhas.size <= r) linhas += mutableListOf<Any?>()
            val l = linhas[r]
            while (l.size <= c) l += null
            l[c] = v
        }
        fun st(e: Estilo) { estilos += e }
        fun valores(): List<List<Any?>> {
            val w = linhas.maxOfOrNull { it.size } ?: 1
            return linhas.map { l -> l + List(w - l.size) { null } }
        }
    }

    fun abas(d: AppData, hoje: LocalDate = LocalDate.now(), agora: LocalDateTime = LocalDateTime.now()): List<Aba> {
        val mes = YearMonth.from(hoje)
        val abas = mutableListOf(info(d, mes, hoje, agora), despesasDoMes(d, mes))
        val nomesCartao = d.cartoes.map { it.nome }
        d.cartoes.forEach { abas += abaCartao(d, it.nome, it, mes, hoje) }
        d.contas.map { it.origem.trim() }.filter { it.isNotBlank() }.distinct()
            .filter { o -> nomesCartao.none { it.equals(o, ignoreCase = true) } }
            .forEach { abas += abaCartao(d, it, null, mes, hoje) }
        abas += lancamentos(d)
        abas += mesesAnteriores(d, mes)
        // Nomes de aba não podem repetir nem passar de 100 caracteres.
        val vistos = mutableSetOf<String>()
        return abas.map { a ->
            var n = a.nome.replace(Regex("[\\[\\]*?/\\\\:]"), " ").trim().take(90).ifBlank { "Aba" }
            var k = 2
            val base = n
            while (!vistos.add(n.lowercase())) n = "$base ($k)".also { k++ }
            a.copy(nome = n)
        }
    }

    // ------------------------------------------------------------------ info

    private fun info(d: AppData, mes: YearMonth, hoje: LocalDate, agora: LocalDateTime): Aba {
        val g = Grade()
        var r = 1
        fun secao(t: String) {
            g.set(r, 1, t)
            g.st(Estilo(a1(r, 1, 1, 2), bg = VERDE, fg = "#FFFFFF", bold = true, merge = true))
            r++
        }
        fun linha(t: String, v: Double?, bold: Boolean = false) {
            g.set(r, 1, t); g.set(r, 2, v)
            g.st(Estilo(a1(r, 2), fmt = MOEDA, bold = bold))
            if (bold) g.st(Estilo(a1(r, 1), bold = true))
            r++
        }
        fun texto(t: String, v: String) { g.set(r, 1, t); g.set(r, 2, "'$v"); g.st(Estilo(a1(r, 2), align = "right")); r++ }

        g.set(0, 1, "Minhas Finanças • ${nomeMes(mes)}")
        g.st(Estilo(a1(0, 1, 1, 2), bold = true, size = 14, merge = true))

        val pags = Pagamentos.doMes(d.perfil, mes)
        if (d.perfil.tipo == TipoTrabalho.CLT) {
            val c = d.perfil.clt
            val h = Salario.clt(c)
            val adiant = if (c.adiantamento) (if (c.adiantamentoPorValor) c.valorAdiantamento else c.bruto * c.pctAdiantamento / 100.0) else 0.0
            pags.forEach { p ->
                r++
                secao(tituloBloco(p.titulo, p.dia))
                if (p.titulo.startsWith("Adiantamento")) {
                    linha(p.titulo, p.valor, bold = true)
                } else {
                    linha(p.titulo, h.bruto - adiant)
                    h.adicionais.forEach { linha("Adc " + it.first, it.second) }
                    h.descontos.forEach { linha(it.first, -it.second) }
                    linha("Pgt com Desc.", p.valor, bold = true)
                }
            }
            r++
            linha("Salário Liquido", h.liquido, bold = true)
            linha("Salário Bruto", h.bruto)
            if (h.adicionais.isNotEmpty()) linha("Total de proventos", h.proventos)
        } else {
            val a = d.perfil.autonomo
            val rr = Salario.autonomo(a)
            pags.forEach { p ->
                r++
                secao(tituloBloco(p.titulo, p.dia))
                linha(p.titulo, p.valor, bold = true)
            }
            r++
            secao("Autônomo • ${a.frequencia.label.lowercase()}")
            linha("Valor por ${a.frequencia.unidade}", a.valor)
            linha("Média por mês", rr.porMes)
            if (rr.inss > 0) linha(rr.inssLabel, -rr.inss)
            if (rr.custos > 0) linha("Custos do trabalho", -rr.custos)
            linha("Líquido médio por mês", rr.liquido, bold = true)
        }

        val receitas = d.lancamentosDoMes(mes).filter { it.kind == Kind.INCOME }
        if (receitas.isNotEmpty()) {
            r++
            secao("Outras receitas de ${nomeMes(mes)}")
            receitas.sortedBy { it.quando }.forEach { linha(it.titulo, it.valor) }
            linha("Total", receitas.sumOf { it.valor }, bold = true)
        }

        if (d.cartoes.isNotEmpty()) {
            r++
            secao("Saldo dos Cartões")
            d.cartoes.forEach { c ->
                val rs = Cartoes.resumo(d, c, mes, hoje)
                if (rs.temLimite) linha("${c.nome} Saldo", rs.disponivel, bold = true)
                else linha("${c.nome} em aberto", rs.emAberto, bold = true)
                linha("Fatura de ${nomeMes(mes)}", rs.fatura)
            }
        }

        r++
        g.set(r, 1, "Atualizado pelo app em ${agora.format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm"))}")
        g.st(Estilo(a1(r, 1, 1, 2), italic = true, fg = "#80868B", merge = true))
        return Aba("info", g.valores(), g.estilos, mapOf(1 to 20, 2 to 240, 3 to 140))
    }

    // ------------------------------------------------------------------ Despesas do Mês

    private fun chave(i: ItemBloco): String =
        i.conta?.id ?: i.lancamento?.let { it.grupo.ifBlank { it.id } } ?: ("auto:" + i.nome)

    private fun parcelaTexto(i: ItemBloco, ym: YearMonth): String {
        i.conta?.let { c ->
            return when (c.tipo) {
                TipoConta.FIXA -> "-"
                TipoConta.UNICA -> "'1/1"
                TipoConta.PARCELADA -> c.parcelaEm(ym)?.let { "'$it/${c.parcelas}" } ?: ""
            }
        }
        i.lancamento?.let { l ->
            if (l.recorrente) return l.totalRepeticoes?.let { "'${l.repeticaoEm(ym)}/$it" } ?: "-"
            if (l.parcelado) return "'${l.parcela}/${l.parcelas}"
        }
        return ""
    }

    private fun despesasDoMes(d: AppData, mes: YearMonth): Aba {
        val g = Grade()
        val meses = (0..2).map { mes.plusMonths(it.toLong()) }
        val blocos = meses.map { Plano.blocos(d, it) }
        val n = blocos[0].size
        val largura = 7 // A..F + coluna vazia
        val topo = 1 // linha do cabeçalho "Salário dia XX"

        // Linhas de cada bloco: a união dos itens dos 3 meses, na ordem em que aparecem.
        data class Linha(val nome: String, val parcela: String, val valores: List<Double?>, val pago: Boolean)
        val linhasPorBloco = (0 until n).map { b ->
            val ordem = LinkedHashMap<String, MutableList<ItemBloco?>>()
            blocos.forEachIndexed { m, bl ->
                bl.getOrNull(b)?.itens?.forEach { item ->
                    ordem.getOrPut(chave(item)) { MutableList(3) { null } }[m] = item
                }
            }
            ordem.values.map { porMes ->
                val m0 = porMes.indexOfFirst { it != null }
                val ref = porMes[m0]!!
                Linha(
                    nome = ref.nome,
                    parcela = if (m0 == 0) parcelaTexto(ref, mes) else "",
                    valores = porMes.map { it?.valor },
                    pago = porMes[0]?.let { it.conta != null && it.pago } ?: false,
                )
            }
        }
        val maxLinhas = max(1, linhasPorBloco.maxOfOrNull { it.size } ?: 1)
        val linhaTotal = topo + 1 + maxLinhas + 1
        val linhaSobra = linhaTotal + 1
        val linhaEntrada = linhaTotal + 2

        g.set(0, 0, "Despesas do Mês • ${nomeMes(mes)}")
        g.st(Estilo(a1(0, 0, 1, 6), bold = true, size = 14, merge = true))

        (0 until n).forEach { b ->
            val c0 = b * largura
            val cab = listOf(tituloBloco(blocos[0][b].titulo, blocos[0][b].dia), "Despesas", "Parcelas", "Valor", "Próx Mês", "Próx 2 Mês")
            cab.forEachIndexed { k, t -> g.set(topo, c0 + k, t) }
            g.st(Estilo(a1(topo, c0), bg = AZUL, fg = "#FFFFFF", bold = true))
            g.st(Estilo(a1(topo, c0 + 1, 1, 5), bg = VERDE, fg = "#FFFFFF", bold = true, align = "center"))

            linhasPorBloco[b].forEachIndexed { k, l ->
                val r = topo + 1 + k
                g.set(r, c0, if (l.pago) "✓ pago" else null)
                g.set(r, c0 + 1, l.nome)
                g.set(r, c0 + 2, l.parcela.ifBlank { null })
                l.valores.forEachIndexed { m, v -> g.set(r, c0 + 3 + m, v) }
                if (k % 2 == 1) g.st(Estilo(a1(r, c0 + 1, 1, 5), bg = CINZA))
            }
            g.st(Estilo(a1(topo + 1, c0, maxLinhas, 1), fg = VERDE, italic = true, align = "center"))
            g.st(Estilo(a1(topo + 1, c0 + 2, maxLinhas, 1), align = "center"))

            val ini = topo + 2
            val fim = linhaTotal // linha em branco antes do Total entra na soma sem problema
            g.set(linhaTotal, c0 + 1, "Total")
            g.set(linhaSobra, c0 + 1, "Sobra / Falta")
            g.set(linhaEntrada, c0 + 1, "Entrada")
            (0..2).forEach { m ->
                val cc = col(c0 + 3 + m)
                g.set(linhaTotal, c0 + 3 + m, "=SUM($cc$ini:$cc$fim)")
                g.set(linhaEntrada, c0 + 3 + m, blocos[m].getOrNull(b)?.entrada ?: 0.0)
                g.set(linhaSobra, c0 + 3 + m, "=$cc${linhaEntrada + 1}-$cc${linhaTotal + 1}")
            }
            g.st(Estilo(a1(topo + 1, c0 + 3, linhaEntrada - topo, 3), fmt = MOEDA))
            g.st(Estilo(a1(linhaTotal, c0 + 1, 1, 5), bold = true, border = "top", bg = AZUL_CLARO))
            g.st(Estilo(a1(linhaSobra, c0 + 1, 1, 5), bold = true, bg = VERDE_CLARO))
            g.st(Estilo(a1(linhaSobra, c0 + 3, 1, 3), sinal = true))
            g.st(Estilo(a1(linhaEntrada, c0 + 1, 1, 5), italic = true, fg = "#5F6368"))
            g.st(Estilo(a1(topo, c0, linhaEntrada - topo + 1, 6), border = "box"))
        }
        // Mês de cada coluna, abaixo da tabela
        g.set(linhaEntrada + 2, 0, "Valor = ${nomeMes(meses[0])} • Próx Mês = ${nomeMes(meses[1])} • Próx 2 Mês = ${nomeMes(meses[2])}")
        g.st(Estilo(a1(linhaEntrada + 2, 0, 1, 6), italic = true, fg = "#80868B", merge = true))

        val larguras = mutableMapOf<Int, Int>()
        (0 until n).forEach { b ->
            val c = b * largura + 1
            larguras[c] = 150; larguras[c + 1] = 220; larguras[c + 2] = 80
            larguras[c + 3] = 115; larguras[c + 4] = 115; larguras[c + 5] = 115; larguras[c + 6] = 24
        }
        return Aba("Despesas do Mês", g.valores(), g.estilos, larguras, congelar = topo + 1)
    }

    // ------------------------------------------------------------------ cartões e grupos

    private fun abaCartao(d: AppData, nome: String, cartao: Cartao?, mes: YearMonth, hoje: LocalDate): Aba {
        val g = Grade()
        val prox = mes.plusMonths(1)
        val inicioMes = mes.atDay(1)
        g.set(1, 1, nome)
        g.st(Estilo(a1(1, 1, 1, 6), bold = true, size = 14, merge = true, fg = ROXO))
        var r = 2
        if (cartao != null) {
            val rs = Cartoes.resumo(d, cartao, mes, hoje)
            fun l(t: String, v: Double) { g.set(r, 1, t); g.set(r, 2, v); g.st(Estilo(a1(r, 2), fmt = MOEDA)); r++ }
            if (rs.temLimite) l("Limite", cartao.limite)
            l("Em aberto", rs.emAberto)
            if (rs.temLimite) { l("Disponível", rs.disponivel); g.st(Estilo(a1(r - 1, 1, 1, 2), bold = true)); g.st(Estilo(a1(r - 1, 2), sinal = true)) }
            l("Fatura de ${nomeMes(mes)}", rs.fatura)
            val dias = listOfNotNull(
                cartao.diaFechamento.takeIf { it in 1..31 }?.let { "fecha dia $it" },
                cartao.diaVencimento.takeIf { it in 1..31 }?.let { "vence dia $it" },
            )
            if (dias.isNotEmpty()) { g.set(r, 1, dias.joinToString(" • ").replaceFirstChar { it.uppercase() }); g.st(Estilo(a1(r, 1), italic = true, fg = "#5F6368")); r++ }
        }
        r++
        val cab = r
        listOf("Compra", "Prox. Parcela", "Parcelas", "Valor", "Próx Mês", "Restante", "Compra em").forEachIndexed { k, t -> g.set(cab, 1 + k, t) }
        g.st(Estilo(a1(cab, 1, 1, 7), bg = ROXO, fg = "#FFFFFF", bold = true, align = "center"))
        r = cab + 1

        data class Item(val nome: String, val prox: String, val parcelas: Int?, val v0: Double?, val v1: Double?, val restante: Double?, val compra: LocalDate?)
        val itens = mutableListOf<Item>()
        val eh: (String) -> Boolean = { it.trim().equals(nome.trim(), ignoreCase = true) }

        // Lançamentos (compras) desse cartão
        d.lancamentos.filter { it.kind == Kind.EXPENSE && eh(it.conta) }.groupBy { if (it.recorrente) it.id else it.grupo.ifBlank { it.id } }
            .forEach { (_, ls) ->
                val l0 = ls.first()
                if (l0.recorrente) {
                    val a = l0.em(mes)?.valor
                    val b = l0.em(prox)?.valor
                    if (a == null && b == null) return@forEach
                    itens += Item(l0.titulo, "-", l0.totalRepeticoes, a, b, null, null)
                } else {
                    val futuras = ls.filter { !it.quando.isBefore(inicioMes) }.sortedBy { it.quando }
                    if (futuras.isEmpty()) return@forEach
                    val v0 = ls.filter { YearMonth.from(it.quando) == mes }.sumOf { it.valor }.takeIf { it != 0.0 }
                    val v1 = ls.filter { YearMonth.from(it.quando) == prox }.sumOf { it.valor }.takeIf { it != 0.0 }
                    itens += Item(l0.titulo, "'" + futuras.first().parcela, l0.parcelas, v0, v1, futuras.sumOf { it.valor }, l0.data)
                }
            }
        // Contas da aba Info com esse cartão/grupo
        d.contas.filter { eh(it.origem) }.forEach { c ->
            val k = c.parcelaEm(mes)
            when (c.tipo) {
                TipoConta.FIXA -> if (k != null || c.valorEm(prox) != null) itens += Item(c.nome, "-", null, c.valorEm(mes), c.valorEm(prox), null, null)
                TipoConta.UNICA -> if (!c.inicio.isBefore(mes)) itens += Item(c.nome, "'1", 1, c.valorEm(mes), c.valorEm(prox), c.valor, null)
                TipoConta.PARCELADA -> {
                    val atual = k ?: if (c.inicio.isAfter(mes)) 1 else null
                    if (atual != null) {
                        val restantes = if (k != null) c.parcelas - k + 1 else c.parcelas
                        itens += Item(c.nome, "'$atual", c.parcelas, c.valorEm(mes), c.valorEm(prox), c.valor * restantes, null)
                    }
                }
            }
        }
        itens.sortedWith(compareBy({ it.prox == "-" }, { it.nome.lowercase() })).forEachIndexed { i, it ->
            g.set(r, 1, it.nome); g.set(r, 2, it.prox); g.set(r, 3, it.parcelas); g.set(r, 4, it.v0); g.set(r, 5, it.v1)
            g.set(r, 6, it.restante); g.set(r, 7, it.compra?.let { dataFormula(it) })
            if (i % 2 == 1) g.st(Estilo(a1(r, 1, 1, 7), bg = CINZA))
            r++
        }
        if (itens.isEmpty()) { g.set(r, 1, "Nenhuma compra em aberto"); g.st(Estilo(a1(r, 1), italic = true, fg = "#80868B")); r++ }
        val ini = cab + 2
        g.set(r, 1, "Total")
        listOf(4, 5, 6).forEach { c -> g.set(r, c, "=SUM(${col(c)}$ini:${col(c)}$r)") }
        g.st(Estilo(a1(cab + 1, 2, r - cab, 2), align = "center"))
        g.st(Estilo(a1(cab + 1, 4, r - cab, 3), fmt = MOEDA))
        g.st(Estilo(a1(cab + 1, 7, r - cab, 1), fmt = DATA, align = "center"))
        g.st(Estilo(a1(r, 1, 1, 7), bold = true, border = "top", bg = AZUL_CLARO))
        g.st(Estilo(a1(cab, 1, r - cab + 1, 7), border = "box"))
        r += 2
        g.set(r, 1, "Valor = ${nomeMes(mes)} • Próx Mês = ${nomeMes(prox)} • Restante = o que ainda vai vencer")
        g.st(Estilo(a1(r, 1, 1, 7), italic = true, fg = "#80868B", merge = true))
        return Aba(nome, g.valores(), g.estilos, mapOf(1 to 20, 2 to 220, 3 to 100, 4 to 80, 5 to 115, 6 to 115, 7 to 115, 8 to 100))
    }

    // ------------------------------------------------------------------ Lançamentos

    private fun lancamentos(d: AppData): Aba {
        val g = Grade()
        val cab = listOf("Data", "Vencimento", "Descrição", "Categoria", "Conta", "Tipo", "Valor", "Parcela", "Repete")
        cab.forEachIndexed { k, t -> g.set(0, k, t) }
        g.st(Estilo(a1(0, 0, 1, cab.size), bg = VERDE, fg = "#FFFFFF", bold = true, align = "center"))
        val lista = d.lancamentos.sortedWith(compareByDescending<Lancamento> { it.quando }.thenByDescending { it.data })
        lista.forEachIndexed { i, l ->
            val r = i + 1
            g.set(r, 0, dataFormula(l.data))
            g.set(r, 1, if (l.vencimento != null) dataFormula(l.quando) else null)
            g.set(r, 2, l.titulo + if (l.horaExtra) " (${horasTexto(l.minutosExtras)} a ${fmtPct(l.pctExtra)}%)" else "")
            g.set(r, 3, l.categoria.ifBlank { null })
            g.set(r, 4, l.conta.ifBlank { null })
            g.set(r, 5, if (l.kind == Kind.INCOME) "Receita" else "Despesa")
            g.set(r, 6, if (l.kind == Kind.INCOME) l.valor else -l.valor)
            g.set(r, 7, if (l.parcelado) "'${l.parcela}/${l.parcelas}" else null)
            g.set(r, 8, if (l.recorrente) (l.fim?.let { "Até ${nomeMes(it)}" } ?: "Todo mês") else null)
            if (i % 2 == 1) g.st(Estilo(a1(r, 0, 1, cab.size), bg = CINZA))
        }
        val n = max(1, lista.size)
        g.st(Estilo(a1(1, 0, n, 2), fmt = DATA, align = "center"))
        g.st(Estilo(a1(1, 6, n, 1), fmt = MOEDA, sinal = true))
        g.st(Estilo(a1(1, 7, n, 1), align = "center"))
        if (lista.isEmpty()) g.set(1, 0, "Nenhum lançamento ainda")
        return Aba(
            "Lançamentos", g.valores(), g.estilos,
            mapOf(1 to 95, 2 to 95, 3 to 240, 4 to 130, 5 to 130, 6 to 80, 7 to 110, 8 to 70, 9 to 130), congelar = 1,
        )
    }

    // ------------------------------------------------------------------ Meses anteriores

    private fun mesesAnteriores(d: AppData, mes: YearMonth): Aba {
        val g = Grade()
        g.set(0, 1, "Meses anteriores")
        g.st(Estilo(a1(0, 1, 1, 5), bold = true, size = 14, merge = true))
        val cab = listOf("Mês", "Entrada", "Contas", "Sobra / Falta", "Registrado em")
        cab.forEachIndexed { k, t -> g.set(2, 1 + k, t) }
        g.st(Estilo(a1(2, 1, 1, cab.size), bg = VERDE, fg = "#FFFFFF", bold = true, align = "center"))
        val lista = d.historico.sortedByDescending { it.mes }
        lista.forEachIndexed { i, r ->
            val row = 3 + i
            g.set(row, 1, nomeMes(r.mes)); g.set(row, 2, r.entrada); g.set(row, 3, r.contas)
            g.set(row, 4, "=C${row + 1}-D${row + 1}"); g.set(row, 5, r.registradoEm)
            if (i % 2 == 1) g.st(Estilo(a1(row, 1, 1, cab.size), bg = CINZA))
        }
        if (lista.isEmpty()) {
            g.set(3, 1, "Cada mês que terminar fica registrado aqui, do jeito que estava (desde ${nomeMes(d.instaladoEm ?: mes)}).")
            g.st(Estilo(a1(3, 1, 1, cab.size), italic = true, fg = "#80868B", merge = true))
        } else {
            val n = lista.size
            g.st(Estilo(a1(3, 2, n, 3), fmt = MOEDA))
            g.st(Estilo(a1(3, 4, n, 1), sinal = true, bold = true))
            g.st(Estilo(a1(3, 5, n, 1), fmt = DATA, align = "center"))
            g.st(Estilo(a1(2, 1, n + 1, cab.size), border = "box"))
            // Detalhe de cada mês: os pagamentos e as contas, como ficaram registrados
            var r = 3 + n + 2
            lista.forEach { m ->
                g.set(r, 1, nomeMes(m.mes))
                g.st(Estilo(a1(r, 1, 1, 5), bg = AZUL, fg = "#FFFFFF", bold = true, merge = true))
                r++
                m.blocos.forEach { b ->
                    g.set(r, 1, tituloBloco(b.titulo, b.dia)); g.set(r, 2, b.entrada); g.set(r, 3, b.total); g.set(r, 4, b.sobra)
                    g.st(Estilo(a1(r, 1, 1, 4), bold = true, bg = AZUL_CLARO))
                    g.st(Estilo(a1(r, 2, 1, 3), fmt = MOEDA))
                    g.st(Estilo(a1(r, 4), sinal = true))
                    r++
                    b.itens.forEach { it ->
                        g.set(r, 1, "   " + it.nome); g.set(r, 3, it.valor); g.set(r, 5, it.detalhe.ifBlank { null })
                        g.st(Estilo(a1(r, 3), fmt = MOEDA))
                        g.st(Estilo(a1(r, 5), fg = "#5F6368", italic = true))
                        r++
                    }
                }
                r++
            }
        }
        return Aba("Meses anteriores", g.valores(), g.estilos, mapOf(1 to 20, 2 to 220, 3 to 120, 4 to 120, 5 to 130, 6 to 160), congelar = 3)
    }

    private fun fmtPct(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString().replace('.', ',')
}

/** Configuração da planilha (opcional). */
data class PlanilhaConfig(
    val url: String = "", // URL /exec do Apps Script (jeito alternativo)
    val token: String = "",
    val ultimoEnvio: String = "",
    val erro: String = "",
    val pendente: Boolean = false,
    val modo: String = "", // "google" = Conectar com o Google; "" = Apps Script
    val planilhaId: String = "",
    val planilhaUrl: String = "",
    val abasGoogle: List<String> = emptyList(), // abas que o app criou na planilha do Google
) {
    val scriptValido: Boolean get() = url.trim().startsWith("https://script.google.com/") && url.trim().contains("/exec")
    val google: Boolean get() = modo == "google" && planilhaId.isNotBlank()
    val conectada: Boolean get() = google || (modo != "google" && scriptValido)
}
