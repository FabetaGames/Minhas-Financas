package com.fabeta.minhasfinancas

import com.fabeta.minhasfinancas.data.AppData
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.Cartoes
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.Frequencia
import com.fabeta.minhasfinancas.data.Kind
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.Pagamentos
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.data.PerfilAutonomo
import com.fabeta.minhasfinancas.data.PerfilClt
import com.fabeta.minhasfinancas.data.Plano
import com.fabeta.minhasfinancas.data.Salario
import com.fabeta.minhasfinancas.data.TipoConta
import com.fabeta.minhasfinancas.data.TipoTrabalho
import com.fabeta.minhasfinancas.data.gerarParcelas
import com.fabeta.minhasfinancas.data.gerarRecorrente
import com.fabeta.minhasfinancas.data.valorHorasExtras
import com.fabeta.minhasfinancas.data.horasTexto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalculosTest {
    private val e = 0.01

    @Test fun inss2026() {
        assertEquals(121.57, Salario.inss(1621.0), e)
        assertEquals(988.09, Salario.inss(8475.55), e)
        assertEquals(988.09, Salario.inss(10000.0), e) // teto
    }

    @Test fun irComReducao() {
        // Exemplo da Receita: rendimento de R$ 6.300 tem redução de R$ 139,81
        val inss = Salario.inss(6300.0)
        val r = Salario.ir(6300.0, inss, 0, 0.0)
        assertEquals(139.81, r.reducao, e)
        assertEquals(496.00, r.ir, e)
        assertEquals(0.0, Salario.ir(5000.0, Salario.inss(5000.0), 0, 0.0).ir, e) // isento até 5 mil
    }

    @Test fun cltComoNaPlanilha() {
        // Aba "info": bruto R$ 2.410,83, periculosidade R$ 723,25, adiantamento de 40% no dia 15.
        val c = PerfilClt(bruto = 2410.83, periculosidade = true, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15, pctAdiantamento = 40.0)
        val h = Salario.clt(c)
        assertEquals(723.25, h.adicionais.first { it.first.startsWith("Periculosidade") }.second, e)
        assertEquals(264.69, h.inss, e)
        assertEquals(0.0, h.ir.ir, e)
        val pags = Pagamentos.doMes(Perfil(clt = c), YearMonth.of(2026, 12))
        assertEquals(listOf(1, 15), pags.map { it.dia })
        assertEquals(964.33, pags[1].valor, e)
        assertEquals(h.liquido - 964.33, pags[0].valor, e)
    }

    @Test fun autonomoDiarioContaDiasUteis() {
        // Dezembro de 2026 começa numa terça: 11 dias úteis até o dia 15 e 12 depois.
        val p = Perfil(tipo = TipoTrabalho.AUTONOMO, autonomo = PerfilAutonomo(valor = 150.0, frequencia = Frequencia.DIARIO, diasPorSemana = 5))
        val pags = Pagamentos.doMes(p, YearMonth.of(2026, 12))
        assertEquals(1650.0, pags[0].valor, e)
        assertEquals(1800.0, pags[1].valor, e)
    }

    @Test fun autonomoSemanalNaSexta() {
        // Sextas de dezembro de 2026: 4, 11 | 18, 25
        val p = Perfil(tipo = TipoTrabalho.AUTONOMO, autonomo = PerfilAutonomo(valor = 700.0, frequencia = Frequencia.SEMANAL, diaSemanaPagamento = 5))
        val pags = Pagamentos.doMes(p, YearMonth.of(2026, 12))
        assertEquals(1400.0, pags[0].valor, e)
        assertEquals(1400.0, pags[1].valor, e)
    }

    @Test fun parcelas() {
        val c = Conta(nome = "Celular", valor = 100.0, tipo = TipoConta.PARCELADA, inicio = YearMonth.of(2026, 7), parcelas = 11)
        assertEquals(6, c.parcelaEm(YearMonth.of(2026, 12)))
        assertEquals(11, c.parcelaEm(YearMonth.of(2027, 5)))
        assertNull(c.parcelaEm(YearMonth.of(2027, 6)))
        assertNull(c.parcelaEm(YearMonth.of(2026, 6)))
    }

    @Test fun blocosDoMes() {
        val ym = YearMonth.of(2026, 12)
        val d = AppData(
            perfil = Perfil(clt = PerfilClt(bruto = 3000.0, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15)),
            contas = listOf(
                Conta(nome = "Aluguel", valor = 900.0, bloco = 0, inicio = YearMonth.of(2026, 1)),
                Conta(nome = "NuBank", valor = 400.0, bloco = 1, tipo = TipoConta.PARCELADA, inicio = ym, parcelas = 3),
            ),
            lancamentos = listOf(
                Lancamento(data = LocalDate.of(2026, 12, 3), categoria = "Mercado", valor = 200.0),
                Lancamento(data = LocalDate.of(2026, 12, 20), categoria = "Mercado", valor = 50.0),
                Lancamento(data = LocalDate.of(2026, 12, 21), valor = 300.0, kind = Kind.INCOME),
            ),
            configurado = true,
        )
        val b = Plano.blocos(d, ym)
        assertEquals(2, b.size)
        assertEquals(1100.0, b[0].total, e) // aluguel + mercado do dia 3
        assertEquals(450.0, b[1].total, e) // NuBank + mercado do dia 20
        assertEquals(1200.0 + 300.0, b[1].entrada, e) // adiantamento 40% + receita do dia 21
    }

    @Test fun valePorValorFixo() {
        val c = PerfilClt(bruto = 3000.0, diaPagamento = 5, adiantamento = true, diaAdiantamento = 20, adiantamentoPorValor = true, valorAdiantamento = 1000.0)
        val pags = Pagamentos.doMes(Perfil(clt = c), YearMonth.of(2026, 12))
        assertEquals(listOf(5, 20), pags.map { it.dia })
        assertEquals(1000.0, pags[1].valor, e)
        assertEquals(Salario.clt(c).liquido - 1000.0, pags[0].valor, e)
    }

    @Test fun parcelamentoComVencimento() {
        // Compra de R$ 1.000 em 3x no dia 20/12, vencimento dia 10: a 1ª vence em 10/01 (o dia 10 de dezembro já passou).
        val base = Lancamento(data = LocalDate.of(2026, 12, 20), descricao = "Geladeira", valor = 1000.0)
        val p = gerarParcelas(base, 3, total = 1000.0, diaVencimento = 10)
        assertEquals(3, p.size)
        assertEquals(listOf(LocalDate.of(2027, 1, 10), LocalDate.of(2027, 2, 10), LocalDate.of(2027, 3, 10)), p.map { it.quando })
        assertEquals(333.33, p[0].valor, e)
        assertEquals(333.34, p[2].valor, e)
        assertEquals(1000.0, p.sumOf { it.valor }, e)
        assertEquals(1, p.map { it.grupo }.toSet().size)
        assertEquals(listOf(1, 2, 3), p.map { it.parcela })
    }

    @Test fun parcelaPorValorEVencimentoNoMesmoMes() {
        val base = Lancamento(data = LocalDate.of(2026, 12, 3), valor = 150.0)
        val p = gerarParcelas(base, 4, total = null, diaVencimento = 31)
        assertEquals(LocalDate.of(2026, 12, 31), p[0].quando)
        assertEquals(LocalDate.of(2027, 2, 28), p[2].quando) // fevereiro não tem dia 31
        p.forEach { assertEquals(150.0, it.valor, e) }
        // Sem parcelar e sem vencimento: um lançamento só, na data da compra
        val um = gerarParcelas(base, 1, null, null)
        assertEquals(1, um.size)
        assertNull(um[0].vencimento)
    }

    @Test fun vencimentoDefineQuinzena() {
        val ym = YearMonth.of(2027, 1)
        val compra = gerarParcelas(Lancamento(data = LocalDate.of(2026, 12, 20), descricao = "TV", valor = 600.0), 2, 600.0, 18)
        val d = AppData(
            perfil = Perfil(clt = PerfilClt(bruto = 3000.0, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15)),
            lancamentos = compra, configurado = true,
        )
        val b = Plano.blocos(d, ym)
        assertEquals(0.0, b[0].total, e)
        assertEquals(300.0, b[1].total, e) // vence dia 18: pago com o adiantamento do dia 15
        assertEquals("Parcela 1 de 2 • vence dia 18", b[1].itens[0].detalhe)
    }

    @Test fun despesaMensalSemFim() {
        val desc = gerarRecorrente(Lancamento(data = LocalDate.of(2026, 12, 14), descricao = "Consignado", valor = 250.0), null, 31)
        assertEquals(YearMonth.of(2026, 12), desc.inicioMes)
        assertNull(desc.fim)
        assertNull(desc.em(YearMonth.of(2026, 11)))
        assertEquals(LocalDate.of(2027, 2, 28), desc.em(YearMonth.of(2027, 2))!!.quando)
        assertEquals(250.0, desc.em(YearMonth.of(2030, 7))!!.valor, e) // continua para sempre
        val pulado = desc.copy(pulados = setOf("2027-03"))
        assertNull(pulado.em(YearMonth.of(2027, 3)))
        assertEquals(250.0, pulado.em(YearMonth.of(2027, 4))!!.valor, e)
    }

    @Test fun receitaPorXMeses() {
        // Receita de R$ 800 todo dia 10, por 3 meses, cadastrada em 20/12: começa em janeiro.
        val r = gerarRecorrente(Lancamento(data = LocalDate.of(2026, 12, 20), valor = 800.0, kind = Kind.INCOME), 3, 10)
        assertEquals(YearMonth.of(2027, 1), r.inicioMes)
        assertEquals(YearMonth.of(2027, 3), r.fim)
        assertEquals(3, r.totalRepeticoes)
        assertEquals(LocalDate.of(2027, 3, 10), r.em(YearMonth.of(2027, 3))!!.quando)
        assertNull(r.em(YearMonth.of(2027, 4)))
        // Sem dia certo: repete no mesmo dia da data
        val s = gerarRecorrente(Lancamento(data = LocalDate.of(2026, 12, 5), valor = 100.0, kind = Kind.INCOME), 2, null)
        assertEquals(LocalDate.of(2027, 1, 5), s.em(YearMonth.of(2027, 1))!!.quando)
        // Entra na entrada do pagamento do mês
        val d = AppData(
            perfil = Perfil(clt = PerfilClt(bruto = 3000.0, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15)),
            lancamentos = listOf(r, desc()), configurado = true,
        )
        val b = Plano.blocos(d, YearMonth.of(2027, 2))
        assertEquals(1200.0 + 800.0 - 0.0, b[0].entrada - (Salario.clt(d.perfil.clt).liquido - 1200.0) + 1200.0, e)
        assertEquals(50.0, b[1].total, e) // despesa mensal que vence dia 20
    }

    private fun desc() = gerarRecorrente(Lancamento(data = LocalDate.of(2026, 12, 1), descricao = "Academia", valor = 50.0), null, 20)

    @Test fun horasExtrasDoDia() {
        // Planilha: bruto 2.410,83 + periculosidade, jornada 220h -> hora de R$ 14,25
        val perfil = Perfil(clt = PerfilClt(bruto = 2410.83, periculosidade = true, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15))
        val hora = Salario.valorHora(perfil)
        assertEquals(14.25, hora, e)
        // 2h30 a 50%
        assertEquals(53.42, valorHorasExtras(150, hora, 50.0), e)
        assertEquals("2h30", horasTexto(150))
        // Feitas em 10/12, entram no salário de 01/01
        val prox = Pagamentos.proximoSalario(perfil, LocalDate.of(2026, 12, 10))
        assertEquals(LocalDate.of(2027, 1, 1), prox)
        val l = Lancamento(data = LocalDate.of(2026, 12, 10), kind = Kind.INCOME, valor = 53.42, minutosExtras = 150, pctExtra = 50.0, valorHora = hora, vencimento = prox)
        val d = AppData(perfil = perfil, lancamentos = listOf(l), configurado = true)
        val jan = Plano.blocos(d, YearMonth.of(2027, 1))
        val semHe = Plano.blocos(d.copy(lancamentos = emptyList()), YearMonth.of(2027, 1))
        assertEquals(53.42, jan[0].entrada - semHe[0].entrada, e)
        assertEquals(semHe[0].entrada, Plano.blocos(d, YearMonth.of(2026, 12)).let { Plano.blocos(d.copy(lancamentos = emptyList()), YearMonth.of(2026, 12))[0].entrada }, e)
        assertEquals("Horas extras", l.titulo)
    }

    @Test fun faturaDoCartao() {
        // Fecha dia 3, vence dia 10
        val c = Cartao(nome = "Cartão NuBank", limite = 2000.0, diaFechamento = 3, diaVencimento = 10)
        assertEquals(LocalDate.of(2027, 1, 10), c.vencimentoDaCompra(LocalDate.of(2027, 1, 2)))
        assertEquals(LocalDate.of(2027, 2, 10), c.vencimentoDaCompra(LocalDate.of(2027, 1, 4))) // depois do fechamento
        // Fecha dia 25, vence dia 5 do mês seguinte
        val m = Cartao(nome = "Mercado Pago", diaFechamento = 25, diaVencimento = 5)
        assertEquals(LocalDate.of(2027, 1, 5), m.vencimentoDaCompra(LocalDate.of(2026, 12, 20)))
        assertEquals(LocalDate.of(2027, 2, 5), m.vencimentoDaCompra(LocalDate.of(2026, 12, 26)))
    }

    @Test fun limiteDisponivel() {
        val hoje = LocalDate.of(2026, 12, 15)
        val c = Cartao(nome = "Cartão NuBank", limite = 2000.0, diaFechamento = 3, diaVencimento = 10)
        // TV de 1.200 em 4x comprada hoje: 1ª vence em 10/01 (fatura de janeiro)
        val tv = gerarParcelas(
            Lancamento(data = hoje, descricao = "TV", valor = 1200.0, conta = "cartão nubank"), 4, 1200.0, null,
            primeiroVencimento = c.vencimentoDaCompra(hoje),
        )
        assertEquals(LocalDate.of(2027, 1, 10), tv[0].quando)
        // Compra antiga já vencida não usa limite
        val velha = Lancamento(data = LocalDate.of(2026, 11, 1), valor = 500.0, conta = "Cartão NuBank", vencimento = LocalDate.of(2026, 12, 10))
        // Assinatura todo mês no cartão
        val stream = gerarRecorrente(Lancamento(data = LocalDate.of(2026, 10, 1), valor = 40.0, conta = "Cartão NuBank"), null, 20)
        // Conta parcelada da aba Info no mesmo cartão: parcela 2 de 3 em dezembro, não paga
        val celular = Conta(nome = "Celular", valor = 100.0, tipo = TipoConta.PARCELADA, inicio = YearMonth.of(2026, 11), parcelas = 3, origem = "Cartão NuBank")
        val d = AppData(lancamentos = tv + velha + stream, contas = listOf(celular), cartoes = listOf(c), configurado = true)
        val r = Cartoes.resumo(d, c, YearMonth.of(2027, 1), hoje)
        assertEquals(1200.0 + 40.0 + 200.0, r.emAberto, e) // TV inteira + assinatura de 20/12 + 2 parcelas do celular
        assertEquals(2000.0 - 1440.0, r.disponivel, e)
        assertEquals(300.0 + 40.0 + 100.0, r.fatura, e) // janeiro: 1ª da TV + assinatura + última do celular
    }
}
