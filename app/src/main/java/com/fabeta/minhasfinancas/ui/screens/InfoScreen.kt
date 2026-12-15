@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.fabeta.minhasfinancas.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.fabeta.minhasfinancas.data.AppData
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.ContribuicaoInss
import com.fabeta.minhasfinancas.data.Frequencia
import com.fabeta.minhasfinancas.data.ItemValor
import com.fabeta.minhasfinancas.data.Pagamentos
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.data.PerfilAutonomo
import com.fabeta.minhasfinancas.data.PerfilClt
import com.fabeta.minhasfinancas.data.Salario
import com.fabeta.minhasfinancas.data.TipoConta
import com.fabeta.minhasfinancas.data.TipoTrabalho
import com.fabeta.minhasfinancas.ui.UiState
import com.fabeta.minhasfinancas.ui.brl
import com.fabeta.minhasfinancas.ui.components.CategoryBadge
import com.fabeta.minhasfinancas.ui.components.ChoiceChips
import com.fabeta.minhasfinancas.ui.components.DayField
import com.fabeta.minhasfinancas.ui.components.EmptyState
import com.fabeta.minhasfinancas.ui.components.MonthStepper
import com.fabeta.minhasfinancas.ui.components.MoneyField
import com.fabeta.minhasfinancas.ui.components.NumberField
import com.fabeta.minhasfinancas.ui.components.SectionCard
import com.fabeta.minhasfinancas.ui.components.SmallNote
import com.fabeta.minhasfinancas.ui.components.SwitchRow
import com.fabeta.minhasfinancas.ui.components.categoryColor
import com.fabeta.minhasfinancas.ui.monthLabel
import com.fabeta.minhasfinancas.ui.monthShort
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import com.fabeta.minhasfinancas.ui.theme.IncomeColor
import java.time.YearMonth

/** Aba Info: o que antes ficava na aba "info" da planilha (salário) e nas abas de contas e cartões. */
@Composable
fun InfoScreen(
    st: UiState,
    sub: Int,
    onSub: (Int) -> Unit,
    onPerfil: (Perfil) -> Unit,
    onEditConta: (Conta) -> Unit,
    planilha: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            listOf("Renda", "Contas", "Planilha").forEachIndexed { i, s ->
                SegmentedButton(
                    selected = sub == i, onClick = { onSub(i) },
                    shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(s, maxLines = 1) },
                )
            }
        }
        if (sub == 0) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                RendaForm(st.data.perfil, onPerfil)
                ResumoRenda(st.data.perfil, st.month)
                Spacer(Modifier.height(24.dp))
            }
        } else if (sub == 1) {
            ContasList(st.data, st.month, onEditConta)
        } else {
            planilha()
        }
    }
}

// ---------------------------------------------------------------- renda

@Composable
fun RendaForm(perfil: Perfil, onPerfil: (Perfil) -> Unit) {
    SectionCard("Como você recebe") {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            TipoTrabalho.entries.forEachIndexed { i, t ->
                SegmentedButton(
                    selected = perfil.tipo == t, onClick = { onPerfil(perfil.copy(tipo = t)) },
                    shape = SegmentedButtonDefaults.itemShape(i, TipoTrabalho.entries.size), label = { Text(t.label) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        SmallNote(
            if (perfil.tipo == TipoTrabalho.CLT) "Digite o salário bruto da carteira e os adicionais. INSS e IR saem sozinhos."
            else "Para quem recebe por dia, semana, quinzena ou mês, sem carteira assinada."
        )
    }
    if (perfil.tipo == TipoTrabalho.CLT) CltForm(perfil.clt) { onPerfil(perfil.copy(clt = it)) }
    else AutonomoForm(perfil.autonomo) { onPerfil(perfil.copy(autonomo = it)) }
}

@Composable
private fun CltForm(c: PerfilClt, on: (PerfilClt) -> Unit) {
    SectionCard("Salário") {
        MoneyField("Salário bruto", c.bruto, { on(c.copy(bruto = it)) })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Jornada mensal", c.jornada, { on(c.copy(jornada = it)) }, Modifier.weight(1f), "h")
            NumberField("Dependentes (IR)", c.dependentes.toDouble(), { on(c.copy(dependentes = it.toInt())) }, Modifier.weight(1f))
        }
    }
    SectionCard("Adicionais") {
        SwitchRow("Periculosidade (30%)", c.periculosidade, { on(c.copy(periculosidade = it)) })
        Text("Insalubridade (sobre o salário mínimo)", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        ChoiceChips(listOf(0, 10, 20, 40), c.insalubridade, { if (it == 0) "Não" else "$it%" }) { on(c.copy(insalubridade = it)) }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Horas extras 50%", c.he50, { on(c.copy(he50 = it)) }, Modifier.weight(1f), "h")
            NumberField("Horas extras 100%", c.he100, { on(c.copy(he100 = it)) }, Modifier.weight(1f), "h")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Horas noturnas", c.horasNoturnas, { on(c.copy(horasNoturnas = it)) }, Modifier.weight(1f), "h")
            NumberField("Adicional noturno", c.pctNoturno, { on(c.copy(pctNoturno = it)) }, Modifier.weight(1f), "%")
        }
        MoneyField("Comissões / bônus", c.comissao, { on(c.copy(comissao = it)) })
        ItemList("Outro adicional", c.outrosAdicionais) { on(c.copy(outrosAdicionais = it)) }
    }
    SectionCard("Descontos") {
        SwitchRow("Vale-transporte (6%)", c.valeTransporte, { on(c.copy(valeTransporte = it)) })
        MoneyField("Pensão alimentícia", c.pensao, { on(c.copy(pensao = it)) })
        ItemList("Outro desconto (plano de saúde, VR, consignado…)", c.outrosDescontos) { on(c.copy(outrosDescontos = it)) }
        Spacer(Modifier.height(6.dp))
        SmallNote("INSS e IRRF seguem as tabelas de 2026, com a isenção de IR para quem ganha até R$ 5.000.")
    }
    SectionCard("Dias de pagamento") {
        DayField("Dia do salário", c.diaPagamento, { on(c.copy(diaPagamento = it)) })
        SwitchRow("Recebo adiantamento (vale)", c.adiantamento, { on(c.copy(adiantamento = it)) }, "Divide o mês em duas quinzenas")
        if (c.adiantamento) {
            DayField("Dia do adiantamento", c.diaAdiantamento, { on(c.copy(diaAdiantamento = it)) })
            Spacer(Modifier.height(8.dp))
            Text("Valor do adiantamento", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            ChoiceChips(listOf(false, true), c.adiantamentoPorValor, { if (it) "Valor fixo (R$)" else "Porcentagem (%)" }) {
                on(c.copy(adiantamentoPorValor = it))
            }
            if (c.adiantamentoPorValor) {
                MoneyField("Valor do adiantamento", c.valorAdiantamento, { on(c.copy(valorAdiantamento = it)) })
            } else {
                NumberField("Porcentagem do salário bruto", c.pctAdiantamento, { on(c.copy(pctAdiantamento = it)) }, suffix = "%")
                if (c.bruto > 0) SmallNote("= " + brl(c.bruto * c.pctAdiantamento / 100.0))
            }
            SmallNote("O resto do líquido cai no dia do salário.")
        }
    }
}

@Composable
private fun AutonomoForm(a: PerfilAutonomo, on: (PerfilAutonomo) -> Unit) {
    SectionCard("Quanto você recebe") {
        Text("Recebo por", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        ChoiceChips(Frequencia.entries, a.frequencia, { it.label }) { on(a.copy(frequencia = it)) }
        Spacer(Modifier.height(8.dp))
        MoneyField("Valor por ${a.frequencia.unidade}", a.valor, { on(a.copy(valor = it)) })
        when (a.frequencia) {
            Frequencia.DIARIO -> {
                Spacer(Modifier.height(8.dp))
                Text("Dias trabalhados", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                ChoiceChips(listOf(5, 6, 7), a.diasPorSemana, {
                    when (it) { 5 -> "Seg a sex"; 6 -> "Seg a sáb"; else -> "Todos os dias" }
                }) { on(a.copy(diasPorSemana = it)) }
            }
            Frequencia.SEMANAL -> {
                Spacer(Modifier.height(8.dp))
                Text("Dia em que recebe", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(4.dp))
                ChoiceChips((1..7).toList(), a.diaSemanaPagamento, { Pagamentos.nomeDia(it) }) { on(a.copy(diaSemanaPagamento = it)) }
            }
            Frequencia.QUINZENAL -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DayField("1º pagamento (dia)", a.dia1Quinzena, { on(a.copy(dia1Quinzena = it)) }, Modifier.weight(1f))
                DayField("2º pagamento (dia)", a.dia2Quinzena, { on(a.copy(dia2Quinzena = it)) }, Modifier.weight(1f))
            }
            Frequencia.MENSAL -> DayField("Dia do pagamento", a.diaPagamento, { on(a.copy(diaPagamento = it)) })
        }
    }
    SectionCard("Custos e contribuição") {
        MoneyField("Custos mensais do trabalho", a.custosMensais, { on(a.copy(custosMensais = it)) })
        Spacer(Modifier.height(8.dp))
        Text("Contribuição ao INSS", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        ChoiceChips(ContribuicaoInss.entries, a.inss, { it.label }) { on(a.copy(inss = it)) }
    }
}

@Composable
private fun ItemList(label: String, items: List<ItemValor>, on: (List<ItemValor>) -> Unit) {
    items.forEachIndexed { i, it ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                it.nome, { n -> on(items.toMutableList().also { l -> l[i] = l[i].copy(nome = n) }) },
                label = { Text("Nome") }, singleLine = true, modifier = Modifier.weight(1.2f), shape = RoundedCornerShape(12.dp),
            )
            MoneyField("Valor", it.valor, { v -> on(items.toMutableList().also { l -> l[i] = l[i].copy(valor = v) }) }, Modifier.weight(1f), prefix = "")
            IconButton(onClick = { on(items.toMutableList().also { l -> l.removeAt(i) }) }) { Icon(Icons.Filled.Close, "Remover") }
        }
    }
    TextButton(onClick = { on(items + ItemValor()) }) { Text("+ $label") }
}

/** Equivale à aba "info" da planilha: quanto cai em cada pagamento, líquido e bruto. */
@Composable
private fun ResumoRenda(perfil: Perfil, ym: YearMonth) {
    val pags = Pagamentos.doMes(perfil, ym)
    if (perfil.tipo == TipoTrabalho.CLT) {
        val h = Salario.clt(perfil.clt)
        SectionCard("Holerite estimado") {
            pags.forEach { Linha(it.titulo, brl(it.valor), bold = true) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Linha("Salário bruto", brl(h.bruto))
            h.adicionais.forEach { Linha(it.first, "+ " + brl(it.second), IncomeColor) }
            h.descontos.forEach { Linha(it.first, "− " + brl(it.second), ExpenseColor) }
            if (h.ir.ir == 0.0 && h.ir.imposto > 0) Linha("IRRF (isento pela redução 2026)", brl(0.0))
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Linha("Salário líquido", brl(h.liquido), MaterialTheme.colorScheme.primary, bold = true)
            if (h.bruto > 0) {
                Spacer(Modifier.height(6.dp))
                SmallNote(
                    "Valor da hora: ${brl(h.valorHora)} • base do IR: ${brl(h.ir.base)} " +
                        "(${if (h.ir.simplificado) "desconto simplificado" else "deduções legais"}). " +
                        "É uma estimativa: confira com o holerite da empresa."
                )
            }
        }
    } else {
        val r = Salario.autonomo(perfil.autonomo)
        SectionCard("Renda estimada • ${monthLabel(ym)}") {
            pags.forEach { Linha(it.titulo, brl(it.valor), bold = true) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Linha("Média por semana", brl(r.porSemana))
            Linha("Média por mês", brl(r.porMes))
            if (r.inss > 0) Linha(r.inssLabel, "− " + brl(r.inss), ExpenseColor)
            if (r.custos > 0) Linha("Custos do trabalho", "− " + brl(r.custos), ExpenseColor)
            Linha("Líquido médio por mês", brl(r.liquido), MaterialTheme.colorScheme.primary, bold = true)
            Spacer(Modifier.height(6.dp))
            SmallNote(
                when (perfil.autonomo.frequencia) {
                    Frequencia.DIARIO -> "Os pagamentos acima contam os dias úteis de cada quinzena deste mês."
                    Frequencia.SEMANAL -> "Os pagamentos acima contam quantas ${Pagamentos.nomeDia(perfil.autonomo.diaSemanaPagamento)}s caem em cada quinzena deste mês."
                    else -> "O INSS e os custos entram como contas no primeiro pagamento do mês."
                }
            )
        }
    }
}

@Composable
private fun Linha(label: String, value: String, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.SemiBold else null)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}

// ---------------------------------------------------------------- contas

@Composable
private fun ContasList(d: AppData, ym: YearMonth, onEdit: (Conta) -> Unit) {
    if (d.contas.isEmpty()) {
        EmptyState(
            "Nenhuma conta cadastrada",
            "Toque em + para cadastrar aluguel, cartões, parcelas, empréstimos e assinaturas. " +
                "Elas aparecem no Resumo, no pagamento que você escolher.",
        )
        return
    }
    var verEncerradas by rememberSaveable { mutableStateOf(false) }
    val ativas = d.contas.filter { c -> c.ultimoMes()?.let { it >= ym } ?: true }
    val encerradas = d.contas - ativas.toSet()
    val grupos = ativas.groupBy { it.origem.ifBlank { "Outras despesas" } }.toSortedMap(compareBy { if (it == "Outras despesas") "zzz" else it.lowercase() })

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionCard("Saldo em ${monthLabel(ym)}") {
            grupos.forEach { (g, l) ->
                val v = l.sumOf { it.valorEm(ym) ?: 0.0 }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(g, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(brl(v), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth()) {
                Text("Total do mês", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(brl(ativas.sumOf { it.valorEm(ym) ?: 0.0 }), fontWeight = FontWeight.Bold, color = ExpenseColor)
            }
        }
        grupos.forEach { (g, l) ->
            SectionCard(g) {
                l.sortedBy { it.nome.lowercase() }.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ContaRow(c, ym, onEdit)
                }
            }
        }
        if (encerradas.isNotEmpty()) {
            OutlinedButton(onClick = { verEncerradas = !verEncerradas }, Modifier.fillMaxWidth()) {
                Text(if (verEncerradas) "Esconder encerradas" else "Ver ${encerradas.size} encerradas")
            }
            if (verEncerradas) {
                SectionCard("Encerradas") {
                    encerradas.forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ContaRow(c, ym, onEdit)
                    }
                }
            }
        }
        Spacer(Modifier.height(88.dp))
    }
}

@Composable
private fun ContaRow(c: Conta, ym: YearMonth, onEdit: (Conta) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onEdit(c) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        CategoryBadge(c.nome, categoryColor(c.nome))
        Column(Modifier.weight(1f)) {
            Text(c.nome, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val k = c.parcelaEm(ym)
            val txt = when (c.tipo) {
                TipoConta.FIXA -> if (k == null) "Começa em ${monthLabel(c.inicio)}" else "Todo mês"
                TipoConta.UNICA -> monthLabel(c.inicio)
                TipoConta.PARCELADA -> {
                    val fim = c.inicio.plusMonths((c.parcelas - 1).toLong())
                    (if (k != null) "Parcela $k de ${c.parcelas}" else "${c.parcelas} parcelas") +
                        " • até ${monthShort(fim)}/${fim.year % 100}"
                }
            }
            Text(txt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(brl(c.valor), fontWeight = FontWeight.SemiBold)
    }
}

/** Janela para cadastrar ou editar uma conta (fixa, parcelada ou única). */
@Composable
fun ContaDialog(
    inicial: Conta,
    novo: Boolean,
    pagamentos: List<String>,
    origens: List<String>,
    onSave: (Conta) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var c by remember { mutableStateOf(inicial) }
    val agora = YearMonth.now()
    // Para parceladas, o usuário informa a parcela deste mês (como "6/11" na planilha).
    var parcelaAtual by remember {
        mutableIntStateOf(
            if (inicial.tipo == TipoConta.PARCELADA)
                ((agora.year - inicial.inicio.year) * 12 + agora.monthValue - inicial.inicio.monthValue + 1).coerceAtLeast(1)
            else 1
        )
    }
    var confirmDelete by remember { mutableStateOf(false) }

    fun final(): Conta = if (c.tipo == TipoConta.PARCELADA)
        c.copy(inicio = agora.minusMonths((parcelaAtual - 1).toLong()), parcelas = c.parcelas.coerceAtLeast(parcelaAtual))
    else c

    AlertDialog(
        onDismissRequest = onDismiss,
        // Só fecha por Cancelar, Salvar ou pelo botão voltar: tocar fora não perde o que foi digitado.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (novo) "Nova conta" else "Editar conta") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    c.nome, { c = c.copy(nome = it) }, label = { Text("Nome") }, singleLine = true,
                    placeholder = { Text("Aluguel, Internet, Celular…") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                MoneyField(if (c.tipo == TipoConta.PARCELADA) "Valor da parcela" else "Valor", c.valor, { c = c.copy(valor = it) })
                ChoiceChips(TipoConta.entries, c.tipo, { it.label }) { c = c.copy(tipo = it) }
                when (c.tipo) {
                    TipoConta.PARCELADA -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Parcela deste mês", parcelaAtual.toDouble(), { parcelaAtual = it.toInt().coerceAtLeast(1) }, Modifier.weight(1f))
                        NumberField("Total de parcelas", c.parcelas.toDouble(), { c = c.copy(parcelas = it.toInt().coerceAtLeast(1)) }, Modifier.weight(1f))
                    }
                    TipoConta.FIXA -> MonthStepper("A partir de", c.inicio) { c = c.copy(inicio = it) }
                    TipoConta.UNICA -> MonthStepper("Mês", c.inicio) { c = c.copy(inicio = it) }
                }
                if (c.tipo == TipoConta.PARCELADA && c.parcelas >= parcelaAtual) {
                    val fim = agora.plusMonths((c.parcelas - parcelaAtual).toLong())
                    SmallNote("$parcelaAtual/${c.parcelas} em ${monthLabel(agora)} • última parcela em ${monthLabel(fim)}")
                }
                if (pagamentos.size > 1) {
                    Text("Pago com qual pagamento?", style = MaterialTheme.typography.labelMedium)
                    ChoiceChips(pagamentos.indices.toList(), c.bloco.coerceIn(0, pagamentos.lastIndex), { pagamentos[it] }) { c = c.copy(bloco = it) }
                }
                OutlinedTextField(
                    c.origem, { c = c.copy(origem = it) }, label = { Text("Cartão ou grupo (opcional)") }, singleLine = true,
                    placeholder = { Text("Cartão NuBank, Empréstimo…") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                if (origens.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        origens.take(8).forEach { o ->
                            FilterChip(selected = c.origem == o, onClick = { c = c.copy(origem = if (c.origem == o) "" else o) }, label = { Text(o) })
                        }
                    }
                }
                OutlinedTextField(
                    c.categoria, { c = c.copy(categoria = it) }, label = { Text("Categoria no gráfico (opcional)") }, singleLine = true,
                    placeholder = { Text("Moradia, Transporte…") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                )
                if (!novo) {
                    TextButton(onClick = { if (confirmDelete) onDelete() else confirmDelete = true }) {
                        Text(if (confirmDelete) "Toque de novo para excluir" else "Excluir conta", color = ExpenseColor)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(final().let { it.copy(nome = it.nome.trim(), origem = it.origem.trim(), categoria = it.categoria.trim()) }) },
                enabled = c.nome.isNotBlank() && c.valor > 0,
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
