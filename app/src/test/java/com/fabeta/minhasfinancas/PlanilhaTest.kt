package com.fabeta.minhasfinancas

import com.fabeta.minhasfinancas.data.AppData
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.Kind
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.data.PerfilClt
import com.fabeta.minhasfinancas.data.Planilha
import com.fabeta.minhasfinancas.data.PlanilhaEnvio
import com.fabeta.minhasfinancas.data.TipoConta
import com.fabeta.minhasfinancas.data.gerarParcelas
import com.fabeta.minhasfinancas.data.gerarRecorrente
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class PlanilhaTest {
    private val hoje = LocalDate.of(2026, 12, 15)
    private val nubank = Cartao(nome = "Cartão NuBank", limite = 2000.0, diaFechamento = 3, diaVencimento = 10)

    private fun dados() = AppData(
        perfil = Perfil(clt = PerfilClt(bruto = 2410.83, periculosidade = true, diaPagamento = 1, adiantamento = true, diaAdiantamento = 15)),
        contas = listOf(
            Conta(nome = "Aluguel", valor = 900.0, bloco = 0, inicio = YearMonth.of(2026, 1)),
            Conta(nome = "Celular", valor = 100.0, bloco = 1, tipo = TipoConta.PARCELADA, inicio = YearMonth.of(2026, 7), parcelas = 11, origem = "Cartão NuBank"),
            Conta(nome = "Empréstimo banco", valor = 250.0, bloco = 0, tipo = TipoConta.PARCELADA, inicio = YearMonth.of(2026, 3), parcelas = 24, origem = "Empréstimo"),
        ),
        lancamentos = gerarParcelas(
            Lancamento(data = hoje, descricao = "TV", valor = 1200.0, conta = "Cartão NuBank"), 4, 1200.0, null,
            primeiroVencimento = nubank.vencimentoDaCompra(hoje),
        ) + listOf(
            Lancamento(data = LocalDate.of(2026, 12, 3), descricao = "Mercado", categoria = "Mercado", valor = 200.0),
            gerarRecorrente(Lancamento(data = LocalDate.of(2026, 12, 1), descricao = "Freela", valor = 500.0, kind = Kind.INCOME), null, 20),
        ),
        cartoes = listOf(nubank),
        configurado = true,
    )

    private fun abas() = Planilha.abas(dados(), hoje, LocalDateTime.of(2026, 12, 15, 9, 0))

    @Test fun nomesDasAbas() {
        assertEquals(listOf("info", "Despesas do Mês", "Cartão NuBank", "Empréstimo", "Lançamentos", "Meses anteriores"), abas().map { it.nome })
    }

    @Test fun a1() {
        assertEquals("A1", Planilha.a1(0, 0))
        assertEquals("B2:F2", Planilha.a1(1, 1, 1, 5))
        assertEquals("AA10", Planilha.a1(9, 26))
    }

    @Test fun despesasNoFormatoDaPlanilha() {
        val a = abas().first { it.nome == "Despesas do Mês" }
        val v = a.valores
        // Bloco 1 em A2, bloco 2 em H2 (como o FBT lê)
        assertEquals(listOf("Salário dia 01", "Despesas", "Parcelas", "Valor", "Próx Mês", "Próx 2 Mês"), v[1].subList(0, 6))
        assertEquals("Salário dia 15", v[1][7])
        val nomes1 = v.drop(2).map { it[1] }
        assertTrue(nomes1.contains("Aluguel"))
        assertTrue(nomes1.contains("Total"))
        assertTrue(nomes1.contains("Sobra / Falta"))
        // Empréstimo de mar/26 em 24x: dezembro é a parcela 10
        val emp = v.first { it[1] == "Empréstimo banco" }
        assertEquals("'10/24", emp[2])
        val total = v.first { it[1] == "Total" }
        assertTrue((total[3] as String).startsWith("=SUM(D3:"))
        // Bloco do dia 15: celular 6/11
        val cel = v.first { it.getOrNull(8) == "Celular" }
        assertEquals("'6/11", cel[9])
        // TV no cartão vence dia 10/01: bloco do dia 01, só a partir de Próx Mês
        val tv = v.first { it.getOrNull(1) == "TV" }
        assertEquals(null, tv[3])
        assertEquals(300.0, tv[4] as Double, 0.01)
    }

    @Test fun abaDoCartao() {
        val a = abas().first { it.nome == "Cartão NuBank" }
        val cab = a.valores.indexOfFirst { it.getOrNull(2) == "Prox. Parcela" }
        assertEquals("Compra", a.valores[cab][1])
        assertEquals("Parcelas", a.valores[cab][3])
        val tv = a.valores.first { it.getOrNull(1) == "TV" }
        assertEquals("'1", tv[2])
        assertEquals(1200.0, tv[6] as Double, 0.01) // restante
        val disp = a.valores.first { it.getOrNull(1) == "Disponível" }
        // limite 2000 - TV 1200 - celular (parcelas 6..11 = 600)
        assertEquals(200.0, disp[2] as Double, 0.01)
    }

    @Test fun infoComSalarios() {
        val a = abas().first { it.nome == "info" }
        val rotulos = a.valores.map { it.getOrNull(1) }
        assertTrue(rotulos.contains("Salário dia 15"))
        assertTrue(rotulos.contains("Adc Periculosidade 30%"))
        assertTrue(rotulos.contains("Salário Liquido"))
        assertTrue(rotulos.contains("Cartão NuBank Saldo"))
    }

    @Test fun exemploDoPayload() {
        // Exemplo do que o app envia, usado para testar o Apps Script fora do Google.
        val json = PlanilhaEnvio.payload(abas(), "TESTE123")
        assertTrue(json.contains("\"Despesas do Mês\""))
        File("build/planilha-exemplo.json").apply { parentFile?.mkdirs() }.writeText(json)
    }
}
