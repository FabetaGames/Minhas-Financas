package com.fabeta.minhasfinancas.data

import java.time.DayOfWeek
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** Tabelas de 2026 (INSS: Portaria Interministerial MPS/MF nº 13/2026; IRRF: Lei 15.270/2025). */
object Tabelas2026 {
    const val SALARIO_MINIMO = 1621.00
    val INSS = listOf(1621.00 to 0.075, 2902.84 to 0.09, 4354.27 to 0.12, 8475.55 to 0.14)
    val TETO_INSS get() = INSS.last().first

    // limite da faixa, alíquota, parcela a deduzir
    val IR = listOf(
        Triple(2428.80, 0.0, 0.0),
        Triple(2826.65, 0.075, 182.16),
        Triple(3751.05, 0.15, 394.16),
        Triple(4664.68, 0.225, 675.49),
        Triple(Double.MAX_VALUE, 0.275, 908.73),
    )
    const val IR_DEPENDENTE = 189.59
    const val IR_DESCONTO_SIMPLIFICADO = 607.20
    const val IR_ISENCAO_ATE = 5000.0
    const val IR_REDUCAO_ATE = 7350.0
}

private fun r2(v: Double) = (v * 100).roundToLong() / 100.0

data class ResultadoIr(val base: Double, val imposto: Double, val reducao: Double, val ir: Double, val simplificado: Boolean)

data class Holerite(
    val bruto: Double,
    val valorHora: Double,
    val adicionais: List<Pair<String, Double>>,
    val proventos: Double,
    val inss: Double,
    val ir: ResultadoIr,
    val descontos: List<Pair<String, Double>>,
    val totalDescontos: Double,
) {
    val liquido: Double get() = proventos - totalDescontos
}

data class RendaAutonomo(
    val porMes: Double,
    val porSemana: Double,
    val inss: Double,
    val inssLabel: String,
    val custos: Double,
) {
    val liquido: Double get() = porMes - inss - custos
}

object Salario {
    fun inss(base: Double): Double {
        var anterior = 0.0
        var total = 0.0
        for ((limite, aliquota) in Tabelas2026.INSS) {
            if (base > anterior) total += (min(base, limite) - anterior) * aliquota
            anterior = limite
        }
        return r2(total)
    }

    private fun irTabela(base: Double): Double {
        if (base <= 0) return 0.0
        for ((limite, aliquota, deduzir) in Tabelas2026.IR) if (base <= limite) return max(0.0, base * aliquota - deduzir)
        return 0.0
    }

    /** IRRF mensal: usa a menor base (deduções legais ou desconto simplificado) e aplica a redução de 2026. */
    fun ir(tributavel: Double, inss: Double, dependentes: Int, pensao: Double): ResultadoIr {
        val legal = tributavel - inss - dependentes * Tabelas2026.IR_DEPENDENTE - pensao
        val simpl = tributavel - Tabelas2026.IR_DESCONTO_SIMPLIFICADO
        val usaSimpl = simpl < legal
        val base = max(0.0, if (usaSimpl) simpl else legal)
        val imposto = irTabela(base)
        val reducao = when {
            tributavel <= Tabelas2026.IR_ISENCAO_ATE -> imposto
            tributavel <= Tabelas2026.IR_REDUCAO_ATE -> min(imposto, max(0.0, 978.62 - 0.133145 * tributavel))
            else -> 0.0
        }
        return ResultadoIr(base, imposto, reducao, r2(max(0.0, imposto - reducao)), usaSimpl)
    }

    fun clt(c: PerfilClt): Holerite {
        val bruto = c.bruto
        val jornada = if (c.jornada > 0) c.jornada else 220.0
        val peric = if (c.periculosidade) bruto * 0.30 else 0.0
        val hora = (bruto + peric) / jornada
        val ad = mutableListOf<Pair<String, Double>>()
        fun h(v: Double) = if (v % 1.0 == 0.0) v.toLong().toString() else v.toString().replace('.', ',')
        if (c.he50 > 0) ad += "Horas extras 50% (${h(c.he50)}h)" to c.he50 * hora * 1.5
        if (c.he100 > 0) ad += "Horas extras 100% (${h(c.he100)}h)" to c.he100 * hora * 2.0
        if (c.horasNoturnas > 0) ad += "Adicional noturno (${h(c.horasNoturnas)}h)" to c.horasNoturnas * hora * c.pctNoturno / 100.0
        if (c.insalubridade > 0) ad += "Insalubridade ${c.insalubridade}%" to Tabelas2026.SALARIO_MINIMO * c.insalubridade / 100.0
        if (peric > 0) ad += "Periculosidade 30%" to peric
        if (c.comissao > 0) ad += "Comissões / bônus" to c.comissao
        c.outrosAdicionais.filter { it.valor != 0.0 }.forEach { ad += it.nome.ifBlank { "Adicional" } to it.valor }
        val adicionais = ad.map { it.first to r2(it.second) }
        val proventos = bruto + adicionais.sumOf { it.second }
        val inss = inss(proventos)
        val ir = ir(proventos, inss, c.dependentes, c.pensao)
        val desc = mutableListOf("INSS" to inss)
        if (ir.ir > 0) desc += "IRRF" to ir.ir
        if (c.pensao > 0) desc += "Pensão alimentícia" to c.pensao
        if (c.valeTransporte) desc += "Vale-transporte (6%)" to r2(bruto * 0.06)
        c.outrosDescontos.filter { it.valor != 0.0 }.forEach { desc += it.nome.ifBlank { "Desconto" } to it.valor }
        return Holerite(bruto, if (bruto > 0) bruto / jornada else 0.0, adicionais, proventos, inss, ir, desc, desc.sumOf { it.second })
    }

    /** Valor da hora normal usado nas horas extras (CLT: salário + periculosidade ÷ jornada; diária: ÷ 8h). */
    fun valorHora(p: Perfil): Double = when (p.tipo) {
        TipoTrabalho.CLT -> {
            val c = p.clt
            val j = if (c.jornada > 0) c.jornada else 220.0
            (c.bruto + if (c.periculosidade) c.bruto * 0.30 else 0.0) / j
        }
        TipoTrabalho.AUTONOMO -> if (p.autonomo.frequencia == Frequencia.DIARIO) p.autonomo.valor / 8.0 else 0.0
    }

    fun autonomo(a: PerfilAutonomo): RendaAutonomo {
        val dias = a.diasPorSemana.coerceIn(1, 7)
        val mes = when (a.frequencia) {
            Frequencia.DIARIO -> a.valor * dias * 52.0 / 12.0
            Frequencia.SEMANAL -> a.valor * 52.0 / 12.0
            Frequencia.QUINZENAL -> a.valor * 2.0
            Frequencia.MENSAL -> a.valor
        }
        val sm = Tabelas2026.SALARIO_MINIMO
        val (inss, label) = when (a.inss) {
            ContribuicaoInss.NENHUMA -> 0.0 to ""
            ContribuicaoInss.MEI -> sm * 0.05 to "DAS MEI (5% do mínimo)"
            ContribuicaoInss.SIMPLIFICADO -> sm * 0.11 to "INSS simplificado (11%)"
            ContribuicaoInss.INDIVIDUAL -> min(max(mes, sm), Tabelas2026.TETO_INSS) * 0.20 to "INSS individual (20%)"
        }
        return RendaAutonomo(mes, mes * 12.0 / 52.0, r2(inss), label, a.custosMensais)
    }
}

/** Um recebimento dentro do mês. `dia` marca a partir de quando os gastos do mês contam para ele. */
data class Pagamento(val titulo: String, val dia: Int, val valor: Double)

object Pagamentos {
    private val SEMANA = listOf("segunda", "terça", "quarta", "quinta", "sexta", "sábado", "domingo")
    fun nomeDia(d: Int) = SEMANA[(d - 1).coerceIn(0, 6)]

    /** Dias trabalhados (ou dias de pagamento semanal) dentro de um intervalo do mês. */
    private fun contar(ym: YearMonth, de: Int, ate: Int, filtro: (DayOfWeek) -> Boolean): Int =
        (de..min(ate, ym.lengthOfMonth())).count { filtro(ym.atDay(it).dayOfWeek) }

    fun doMes(p: Perfil, ym: YearMonth): List<Pagamento> {
        val fim = ym.lengthOfMonth()
        fun dia(d: Int) = d.coerceIn(1, fim)
        return when (p.tipo) {
            TipoTrabalho.CLT -> {
                val c = p.clt
                val liquido = Salario.clt(c).liquido
                if (c.adiantamento) {
                    val adiant = if (c.adiantamentoPorValor) c.valorAdiantamento else c.bruto * c.pctAdiantamento / 100.0
                    listOf(
                        Pagamento("Salário dia %02d".format(dia(c.diaPagamento)), dia(c.diaPagamento), liquido - adiant),
                        Pagamento("Adiantamento dia %02d".format(dia(c.diaAdiantamento)), dia(c.diaAdiantamento), adiant),
                    ).sortedBy { it.dia }
                } else {
                    listOf(Pagamento("Salário dia %02d".format(dia(c.diaPagamento)), dia(c.diaPagamento), liquido))
                }
            }
            TipoTrabalho.AUTONOMO -> {
                val a = p.autonomo
                when (a.frequencia) {
                    Frequencia.MENSAL -> listOf(Pagamento("Pagamento dia %02d".format(dia(a.diaPagamento)), dia(a.diaPagamento), a.valor))
                    Frequencia.QUINZENAL -> listOf(
                        Pagamento("Pagamento dia %02d".format(dia(a.dia1Quinzena)), dia(a.dia1Quinzena), a.valor),
                        Pagamento("Pagamento dia %02d".format(dia(a.dia2Quinzena)), dia(a.dia2Quinzena), a.valor),
                    ).sortedBy { it.dia }.distinctBy { it.dia }
                    Frequencia.SEMANAL -> {
                        val alvo = DayOfWeek.of(a.diaSemanaPagamento.coerceIn(1, 7))
                        val q1 = contar(ym, 1, 15) { it == alvo }
                        val q2 = contar(ym, 16, fim) { it == alvo }
                        listOf(
                            Pagamento("1ª quinzena • $q1 ${if (q1 == 1) "semana" else "semanas"}", 1, a.valor * q1),
                            Pagamento("2ª quinzena • $q2 ${if (q2 == 1) "semana" else "semanas"}", 16, a.valor * q2),
                        )
                    }
                    Frequencia.DIARIO -> {
                        val n = a.diasPorSemana.coerceIn(1, 7)
                        val ok: (DayOfWeek) -> Boolean = { it.value <= n } // 5 = seg a sex, 6 = seg a sáb
                        val q1 = contar(ym, 1, 15, ok)
                        val q2 = contar(ym, 16, fim, ok)
                        listOf(
                            Pagamento("1ª quinzena • $q1 dias", 1, a.valor * q1),
                            Pagamento("2ª quinzena • $q2 dias", 16, a.valor * q2),
                        )
                    }
                }
            }
        }
    }

    /** CLT: as horas extras de um dia entram no salário do mês seguinte. */
    fun proximoSalario(p: Perfil, dia: java.time.LocalDate): java.time.LocalDate? {
        if (p.tipo != TipoTrabalho.CLT) return null
        val ym = YearMonth.from(dia).plusMonths(1)
        return ym.atDay(p.clt.diaPagamento.coerceIn(1, ym.lengthOfMonth()))
    }

    /** Índice do pagamento que cobre um dia do mês: o último cujo dia já chegou (antes do 1º, o último do mês). */
    fun indicePorDia(pags: List<Pagamento>, diaDoMes: Int): Int {
        val i = pags.indexOfLast { it.dia <= diaDoMes }
        return if (i >= 0) i else pags.lastIndex
    }
}
