package com.fabeta.minhasfinancas

import com.fabeta.minhasfinancas.data.AppData
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.Historico
import com.fabeta.minhasfinancas.data.Json
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.data.PerfilClt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HistoricoTest {
    private val base = AppData(
        perfil = Perfil(clt = PerfilClt(bruto = 3000.0, diaPagamento = 1)),
        contas = listOf(Conta(id = "aluguel", nome = "Aluguel", valor = 900.0, inicio = YearMonth.of(2026, 1))),
        configurado = true,
    )

    @Test fun marcaAInstalacaoSemRegistrarOMesAtual() {
        val d = Historico.registrar(base, LocalDate.of(2026, 12, 15))
        assertEquals(YearMonth.of(2026, 12), d.instaladoEm)
        assertEquals(0, d.historico.size)
        // Rodar de novo no mesmo mês não muda nada
        assertSame(d, Historico.registrar(d, LocalDate.of(2026, 12, 20)))
    }

    @Test fun mesFechadoFicaComoEstava() {
        val dez = Historico.registrar(base, LocalDate.of(2026, 12, 15))
        // Em janeiro, dezembro é registrado
        val jan = Historico.registrar(dez, LocalDate.of(2027, 1, 2))
        assertEquals(listOf(YearMonth.of(2026, 12)), jan.historico.map { it.mes })
        assertEquals(900.0, jan.historico[0].contas, 0.01)
        // O aluguel sobe para 1.000: dezembro registrado continua com 900, janeiro já usa 1.000
        val reajuste = jan.copy(contas = jan.contas.map { it.copy(valor = 1000.0) })
        assertEquals(900.0, Historico.totais(reajuste, YearMonth.of(2026, 12)).expense, 0.01)
        assertEquals(1000.0, Historico.totais(reajuste, YearMonth.of(2027, 1)).expense, 0.01)
        // Pulou meses sem abrir o app: registra todos os que faltam
        val abr = Historico.registrar(reajuste, LocalDate.of(2027, 4, 10))
        assertEquals(listOf("2026-12", "2027-01", "2027-02", "2027-03"), abr.historico.map { it.mes.toString() })
    }

    @Test fun salvaECarregaOHistorico() {
        val d = Historico.registrar(Historico.registrar(base, LocalDate.of(2026, 12, 15)), LocalDate.of(2027, 1, 2))
        val volta = Json.fromJson(Json.toJson(d))
        assertEquals(d.instaladoEm, volta.instaladoEm)
        assertEquals(d.historico.map { it.mes }, volta.historico.map { it.mes })
        assertEquals(d.historico[0].sobra, volta.historico[0].sobra, 0.01)
        assertEquals("Aluguel", volta.historico[0].blocos[0].itens[0].nome)
    }
}
