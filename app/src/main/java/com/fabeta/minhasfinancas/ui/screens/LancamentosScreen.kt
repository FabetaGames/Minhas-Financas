@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.fabeta.minhasfinancas.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.Cartoes
import com.fabeta.minhasfinancas.data.Kind
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.gerarParcelas
import com.fabeta.minhasfinancas.data.horasTexto
import com.fabeta.minhasfinancas.data.valorHorasExtras
import com.fabeta.minhasfinancas.ui.valorCampo
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.fabeta.minhasfinancas.data.gerarRecorrente
import com.fabeta.minhasfinancas.ui.components.MonthStepper
import com.fabeta.minhasfinancas.ui.components.ChoiceChips
import com.fabeta.minhasfinancas.ui.components.DayField
import com.fabeta.minhasfinancas.ui.components.NumberField
import com.fabeta.minhasfinancas.ui.components.SmallNote
import com.fabeta.minhasfinancas.ui.components.SwitchRow
import com.fabeta.minhasfinancas.ui.UiState
import com.fabeta.minhasfinancas.ui.brl
import com.fabeta.minhasfinancas.ui.components.CategoryBadge
import com.fabeta.minhasfinancas.ui.components.EmptyState
import com.fabeta.minhasfinancas.ui.components.MoneyField
import com.fabeta.minhasfinancas.ui.components.categoryColor
import com.fabeta.minhasfinancas.ui.dataCurta
import com.fabeta.minhasfinancas.ui.dayLabel
import com.fabeta.minhasfinancas.ui.monthLabel
import com.fabeta.minhasfinancas.ui.monthShort
import com.fabeta.minhasfinancas.ui.norm
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import com.fabeta.minhasfinancas.ui.theme.IncomeColor
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

val CATEGORIAS_PADRAO = listOf(
    "Alimentação", "Mercado", "Transporte", "Combustível", "Moradia", "Saúde",
    "Lazer", "Compras", "Educação", "Contas da casa", "Assinaturas", "Outros",
)
val CATEGORIAS_RECEITA = listOf("Salário", "Freela / bico", "Show / cachê", "Vendas", "Reembolso", "Outros")

/** Gastos e receitas do dia a dia. Entram no pagamento que cobre a data. */
@Composable
fun LancamentosScreen(
    st: UiState,
    onCategoryFilter: (String?) -> Unit,
    onEdit: (Lancamento) -> Unit,
    onEditCartao: (Cartao?) -> Unit,
) {
    var cartaoSel by rememberSaveable { mutableStateOf<String?>(null) }
    val resumos = remember(st.data, st.month) { st.data.cartoes.map { Cartoes.resumo(st.data, it, st.month) } }
    var query by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableIntStateOf(0) } // 0 todos, 1 receitas, 2 despesas
    var onlyMonth by rememberSaveable { mutableStateOf(true) }
    val month = st.month
    val all = st.data.lancamentos
    val cat = st.categoryFilter

    val list = remember(all, query, kindFilter, onlyMonth, month, cat, cartaoSel) {
        val q = norm(query)
        // Horas extras aparecem no dia trabalhado; o resto, na data em que vence.
        (if (onlyMonth) st.data.lancamentosDoMes(month).filterNot { it.horaExtra } + all.filter { it.horaExtra && YearMonth.from(it.data) == month }
        else all).filter { t ->
                (kindFilter == 0 || (kindFilter == 1 && t.kind == Kind.INCOME) || (kindFilter == 2 && t.kind == Kind.EXPENSE)) &&
                (cat == null || t.categoria == cat) &&
                (cartaoSel == null || t.conta.trim().equals(cartaoSel!!.trim(), ignoreCase = true)) &&
                (q.isEmpty() || norm(t.descricao + " " + t.categoria + " " + t.conta).contains(q))
        }.sortedWith(compareByDescending<Lancamento> { diaDaLista(it) }.thenByDescending { it.id })
    }
    val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.valor }
    val expense = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.valor }
    val groups = remember(list) { list.groupBy { diaDaLista(it) } }
    val horasMes = list.filter { it.horaExtra }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Buscar descrição, categoria ou conta") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Limpar") }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
        )
        CartoesRow(resumos, month, cartaoSel, { cartaoSel = it }, { onEditCartao(it) }, { onEditCartao(null) })
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(selected = onlyMonth, onClick = { onlyMonth = !onlyMonth }, label = {
                Text(if (onlyMonth) monthLabel(month) else "Todos os meses")
            })
            FilterChip(selected = kindFilter == 1, onClick = { kindFilter = if (kindFilter == 1) 0 else 1 }, label = { Text("Receitas") })
            FilterChip(selected = kindFilter == 2, onClick = { kindFilter = if (kindFilter == 2) 0 else 2 }, label = { Text("Despesas") })
            if (cat != null) {
                FilterChip(
                    selected = true, onClick = { onCategoryFilter(null) }, label = { Text(cat) },
                    trailingIcon = { Icon(Icons.Filled.Clear, "Remover filtro", Modifier.size(16.dp)) },
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                "${list.size} lançamentos", Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("+" + brl(income), color = IncomeColor, style = MaterialTheme.typography.labelMedium)
            Text("   −" + brl(expense), color = ExpenseColor, style = MaterialTheme.typography.labelMedium)
        }

        if (horasMes.isNotEmpty()) {
            Text(
                "Horas extras: ${horasTexto(horasMes.sumOf { it.minutosExtras })} • ${brl(horasMes.sumOf { it.valor })} (bruto)",
                Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp),
                style = MaterialTheme.typography.labelMedium, color = IncomeColor,
            )
        }

        if (list.isEmpty()) {
            EmptyState(
                if (all.isEmpty()) "Nenhum lançamento ainda" else "Nada por aqui",
                if (all.isEmpty()) "Toque em + para anotar um gasto ou uma receita. Ele entra no pagamento da quinzena certa."
                else "Nenhum lançamento corresponde aos filtros escolhidos.",
            )
            return@Column
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            groups.forEach { (date, items) ->
                item {
                    Text(
                        dayLabel(date),
                        Modifier.padding(top = 8.dp, start = 4.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                item {
                    ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                        Column {
                            items.forEachIndexed { i, t ->
                                if (i > 0) HorizontalDivider(Modifier.padding(start = 68.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                TransactionRow(t) { onEdit(t) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(t: Lancamento, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val c = t.categoria.ifBlank { t.titulo }
        CategoryBadge(c, categoryColor(c))
        Column(Modifier.weight(1f)) {
            Text(t.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            val sub = (
                listOf(t.categoria, t.conta).filter { it.isNotBlank() && it != t.titulo } +
                    listOfNotNull(
                        if (t.horaExtra) "${horasTexto(t.minutosExtras)} a ${valorCampo(t.pctExtra)}% • dia ${dataCurta(t.data)}" else null,
                        if (t.parcelado) "Parcela ${t.parcela}/${t.parcelas}" else null,
                        if (t.recorrente) (t.fim?.let { "até ${monthShort(it)}/${it.year % 100}" } ?: "todo mês") else null,
                        if (!t.horaExtra && t.vencimento != null && t.vencimento != t.data) "compra em ${dataCurta(t.data)}" else null,
                    )
                ).joinToString(" • ")
            if (sub.isNotEmpty()) {
                Text(
                    sub, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val income = t.kind == Kind.INCOME
        Text(
            (if (income) "+" else "−") + brl(t.valor),
            color = if (income) IncomeColor else ExpenseColor,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Janela para criar ou editar um lançamento, com parcelamento e dia de vencimento. */
@Composable
fun LancamentoDialog(
    inicial: Lancamento,
    novo: Boolean,
    sugestoesConta: List<String>,
    mes: YearMonth?, // mês da ocorrência tocada (para os que repetem)
    valorHoraPadrao: Double,
    cartoes: List<Cartao>,
    proximoSalario: (LocalDate) -> LocalDate?,
    onSave: (List<Lancamento>) -> Unit,
    onDelete: () -> Unit,
    onDeleteGrupo: () -> Unit,
    onPularMes: () -> Unit,
    onEncerrar: () -> Unit,
    onDismiss: () -> Unit,
) {
    var l by remember { mutableStateOf(inicial) }
    var pickDate by remember { mutableStateOf<Int?>(null) } // 0 = data, 1 = vencimento
    var confirmDelete by remember { mutableStateOf(0) } // 1 = esta, 2 = todas
    // Só para novos lançamentos:
    var repeticao by remember { mutableIntStateOf(0) } // 0 não repete, 1 parcelado, 2 por X meses, 3 todo mês sem fim
    val parcelar = repeticao == 1
    var nParcelas by remember { mutableStateOf<Int?>(null) } // vazio até a pessoa digitar
    var nMeses by remember { mutableStateOf<Int?>(null) }
    var confirmSerie by remember { mutableIntStateOf(0) } // 1 pular, 2 encerrar
    var valorTotal by remember { mutableStateOf(true) }
    var temVencimento by remember { mutableStateOf(false) }
    var diaVenc by remember { mutableIntStateOf(10) }
    // Hora extra
    var he by remember { mutableStateOf(inicial.horaExtra) }
    var heHoras by remember { mutableIntStateOf(inicial.minutosExtras / 60) }
    var heMin by remember { mutableIntStateOf(inicial.minutosExtras % 60) }
    var hePct by remember { mutableStateOf(if (inicial.horaExtra) inicial.pctExtra else 50.0) }
    var heHora by remember { mutableStateOf(if (inicial.horaExtra) inicial.valorHora else valorHoraPadrao) }
    var heProximo by remember { mutableStateOf(if (inicial.horaExtra) inicial.vencimento != null else proximoSalario(inicial.data) != null) }
    val heMinutos = heHoras * 60 + heMin
    val heValor = valorHorasExtras(heMinutos, heHora, hePct)
    val heLanc: () -> Lancamento = {
        l.copy(
            kind = Kind.INCOME, valor = heValor, descricao = l.descricao.trim(), categoria = "Horas extras", conta = l.conta.trim(),
            minutosExtras = heMinutos, pctExtra = hePct, valorHora = heHora,
            vencimento = if (heProximo) proximoSalario(l.data) else null,
            recorrente = false, fim = null, parcela = 1, parcelas = 1, grupo = "",
        )
    }

    pickDate?.let { alvo ->
        val atual = if (alvo == 1) l.quando else l.data
        val state = rememberDatePickerState(initialSelectedDateMillis = atual.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        val d = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        l = if (alvo == 1) l.copy(vencimento = d) else l.copy(data = d)
                    }
                    pickDate = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = null }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }

    val despesa = l.kind == Kind.EXPENSE
    val cartao = if (despesa) cartoes.firstOrNull { it.eh(l.conta) } else null
    val vencCartao = cartao?.vencimentoDaCompra(l.data)
    val gerar: () -> List<Lancamento> = {
        val base = l.copy(descricao = l.descricao.trim(), categoria = l.categoria.trim(), conta = l.conta.trim())
        val venc = if (vencCartao != null) vencCartao.dayOfMonth else if (temVencimento) diaVenc else null
        if (!novo) listOf(base)
        else if (repeticao == 2 || repeticao == 3) {
            listOf(gerarRecorrente(base.copy(vencimento = null), if (repeticao == 2) (nMeses ?: 1).coerceAtLeast(1) else null, venc))
        } else {
            val n = if (despesa && parcelar) (nParcelas ?: 1).coerceIn(1, 120) else 1
            gerarParcelas(
                base.copy(vencimento = null), n,
                total = if (n > 1 && valorTotal) base.valor else null,
                diaVencimento = venc,
                primeiroVencimento = vencCartao, // compra no cartão: vence com a fatura
            )
        }
    }
    // Não salva parcelado sem parcelas (2+) nem "por X meses" sem os meses.
    val repeticaoOk = !novo || when (repeticao) {
        1 -> !despesa || (nParcelas ?: 0) >= 2
        2 -> (nMeses ?: 0) >= 1
        else -> true
    }
    val previa = if (novo && l.valor > 0 && repeticaoOk) gerar() else emptyList()

    val pagoCom: @Composable () -> Unit = {
                OutlinedTextField(
                    l.conta, { l = l.copy(conta = it) }, label = { Text(if (despesa) "Pago com (opcional)" else "Recebido em (opcional)") },
                    singleLine = true, placeholder = { Text("Pix, dinheiro, NuBank…") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                )
                val opcoesPagamento = (if (despesa) cartoes.map { it.nome } else emptyList()) +
                    sugestoesConta.filter { s -> cartoes.none { it.eh(s) } }.take(6)
                if (opcoesPagamento.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        opcoesPagamento.forEach { c ->
                            FilterChip(selected = l.conta == c, onClick = { l = l.copy(conta = if (l.conta == c) "" else c) }, label = { Text(c) })
                        }
                    }
                }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        // Só fecha por Cancelar, Salvar ou pelo botão voltar: tocar fora não perde o que foi digitado.
        properties = DialogProperties(dismissOnClickOutside = false),
        title = {
            Text(
                when {
                    novo -> "Novo lançamento"
                    l.parcelado -> "Parcela ${l.parcela} de ${l.parcelas}"
                    he -> if (novo) "Horas extras" else "Editar horas extras"
                    l.recorrente -> if (despesa) "Despesa mensal" else "Receita mensal"
                    else -> "Editar lançamento"
                }
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (novo || !l.recorrente) SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !he && l.kind == Kind.EXPENSE, onClick = { he = false; l = l.copy(kind = Kind.EXPENSE) },
                        shape = SegmentedButtonDefaults.itemShape(0, 3), label = { Text("Despesa", maxLines = 1) },
                    )
                    SegmentedButton(
                        selected = !he && l.kind == Kind.INCOME, onClick = { he = false; l = l.copy(kind = Kind.INCOME) },
                        shape = SegmentedButtonDefaults.itemShape(1, 3), label = { Text("Receita", maxLines = 1) },
                    )
                    SegmentedButton(
                        selected = he, onClick = { he = true },
                        shape = SegmentedButtonDefaults.itemShape(2, 3), label = { Text("Hora extra", maxLines = 1) },
                    )
                }
                if (he) {
                    AssistChip(
                        onClick = { pickDate = 0 },
                        label = { Text("Dia trabalhado: " + dataCurta(l.data)) },
                        leadingIcon = { Icon(Icons.Filled.DateRange, null) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField("Horas", heHoras.toDouble(), { heHoras = it.toInt().coerceIn(0, 24) }, Modifier.weight(1f), "h")
                        NumberField("Minutos", heMin.toDouble(), { heMin = it.toInt().coerceIn(0, 59) }, Modifier.weight(1f), "min")
                    }
                    Text("Adicional pago", style = MaterialTheme.typography.labelMedium)
                    val pcts = listOf(50.0, 60.0, 70.0, 75.0, 100.0)
                    ChoiceChips(pcts + (-1.0), if (hePct in pcts) hePct else -1.0, { if (it < 0) "Outro" else "${it.toInt()}%" }) {
                        hePct = if (it < 0) (if (hePct in pcts) 80.0 else hePct) else it
                    }
                    if (hePct !in pcts) {
                        NumberField("Adicional", hePct, { hePct = it.coerceIn(0.0, 500.0) }, suffix = "%")
                    }
                    MoneyField("Valor da hora normal", heHora, { heHora = it })
                    if (valorHoraPadrao > 0 && heHora != valorHoraPadrao) {
                        TextButton(onClick = { heHora = valorHoraPadrao }) { Text("Usar o do meu salário: " + brl(valorHoraPadrao)) }
                    } else if (valorHoraPadrao <= 0) {
                        SmallNote("Informe o valor da sua hora. Se for CLT, preencha o salário na aba Info que ele sai sozinho.")
                    }
                    proximoSalario(l.data)?.let { prox ->
                        SwitchRow("Recebo no salário seguinte", heProximo, { heProximo = it }, "Entra no pagamento de ${dataCurta(prox)}")
                    }
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)
                    ) {
                        Text(
                            "${horasTexto(heMinutos)} × ${brl(heHora)} + ${valorCampo(hePct)}%",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(brl(heValor), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = IncomeColor)
                        SmallNote("Valor bruto, antes de INSS e IR.")
                    }
                    OutlinedTextField(
                        l.descricao, { l = l.copy(descricao = it) }, label = { Text("Observação (opcional)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    )
                } else {
                MoneyField(
                    if (novo && despesa && parcelar) (if (valorTotal) "Valor total da compra" else "Valor de cada parcela")
                    else if (l.parcelado) "Valor desta parcela" else "Valor",
                    l.valor, { l = l.copy(valor = it) },
                )
                OutlinedTextField(
                    l.descricao, { l = l.copy(descricao = it) }, label = { Text("Descrição") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                AssistChip(
                    onClick = { pickDate = 0 },
                    label = { Text((if (despesa) "Data da compra: " else "Data: ") + dataCurta(l.data)) },
                    leadingIcon = { Icon(Icons.Filled.DateRange, null) },
                )

                if (novo) {
                    Text("Repetir", style = MaterialTheme.typography.labelMedium)
                    val opcoes = if (despesa) listOf(0, 1, 2, 3) else listOf(0, 2, 3)
                    if (repeticao !in opcoes) repeticao = 0
                    ChoiceChips(opcoes, repeticao, {
                        when (it) { 0 -> "Não repete"; 1 -> "Parcelado"; 2 -> "Por X meses"; else -> "Todo mês (sem fim)" }
                    }) { repeticao = it }
                    if (parcelar) {
                        NumberField(
                            "Número de parcelas", (nParcelas ?: 0).toDouble(),
                            { nParcelas = it.toInt().takeIf { n -> n > 0 }?.coerceAtMost(120) }, suffix = "x",
                        )
                        if ((nParcelas ?: 0) < 2) SmallNote("Informe 2 parcelas ou mais.")
                        ChoiceChips(listOf(true, false), valorTotal, { if (it) "Informei o total" else "Informei a parcela" }) { valorTotal = it }
                    }
                    if (repeticao == 2) {
                        NumberField(
                            "Por quantos meses", (nMeses ?: 0).toDouble(),
                            { nMeses = it.toInt().takeIf { n -> n > 0 }?.coerceAtMost(600) }, suffix = "meses",
                        )
                        if (nMeses == null) SmallNote("Informe por quantos meses.")
                    }
                    if (repeticao == 3) {
                        SmallNote(if (despesa) "Para descontos e gastos que se repetem até você encerrar." else "Para rendas que entram todo mês até você encerrar.")
                    }
                    pagoCom()
                    if (vencCartao != null) {
                        SmallNote("No ${cartao!!.nome}: entra na fatura que vence em ${dataCurta(vencCartao)}.")
                    } else SwitchRow(
                        if (despesa) "Tem dia de vencimento" else "Tem dia certo para receber", temVencimento, { temVencimento = it },
                        if (despesa) "Ex.: fatura do cartão, boleto" else null,
                    )
                    if (temVencimento && vencCartao == null) {
                        DayField(if (despesa) "Dia do vencimento" else "Dia do recebimento", diaVenc, { diaVenc = it })
                    }
                    if (previa.isNotEmpty() && (repeticao != 0 || temVencimento)) {
                        val p1 = previa.first()
                        SmallNote(
                            when {
                                p1.recorrente -> "Todo mês, a partir de ${dataCurta(p1.quando)}" +
                                    (p1.fim?.let { " até ${monthLabel(it)} (${p1.totalRepeticoes} meses)" } ?: ", sem data final")
                                previa.size > 1 -> "${previa.size}x de ${brl(p1.valor)}" +
                                    (if (previa.last().valor != p1.valor) " (última ${brl(previa.last().valor)})" else "") +
                                    " • 1ª vence em ${dataCurta(p1.quando)} • última em ${dataCurta(previa.last().quando)}"
                                else -> "Vence em ${dataCurta(p1.quando)}"
                            }
                        )
                    }
                } else if (l.recorrente) {
                    SmallNote(
                        "Repete todo mês desde ${monthLabel(l.inicioMes)}" +
                            (l.fim?.let { " até ${monthLabel(it)}." } ?: ", sem data final.") +
                            " As alterações valem para todos os meses."
                    )
                    ChoiceChips(listOf(false, true), l.fim != null, { if (it) "Até um mês" else "Sem data final" }) {
                        l = l.copy(fim = if (it) (l.fim ?: l.inicioMes.plusMonths(11)) else null)
                    }
                    l.fim?.let { f -> MonthStepper("Último mês", f) { l = l.copy(fim = if (it < l.inicioMes) l.inicioMes else it) } }
                    if (mes != null) {
                        TextButton(onClick = { if (confirmSerie == 1) onPularMes() else confirmSerie = 1 }) {
                            Text(if (confirmSerie == 1) "Toque de novo para pular ${monthLabel(mes)}" else "Não acontece em ${monthLabel(mes)}")
                        }
                        TextButton(onClick = { if (confirmSerie == 2) onEncerrar() else confirmSerie = 2 }) {
                            Text(
                                if (confirmSerie == 2) "Toque de novo para encerrar" else "Encerrar a partir de ${monthLabel(mes)}",
                                color = ExpenseColor,
                            )
                        }
                    }
                } else if (despesa) {
                    if (l.vencimento != null || l.parcelado) {
                        AssistChip(
                            onClick = { pickDate = 1 },
                            label = { Text("Vencimento: " + dataCurta(l.quando)) },
                            leadingIcon = { Icon(Icons.Filled.DateRange, null) },
                        )
                    } else {
                        TextButton(onClick = { l = l.copy(vencimento = l.data) ; pickDate = 1 }) { Text("+ Definir vencimento") }
                    }
                    if (l.parcelado) SmallNote("As alterações valem só para esta parcela.")
                }

                if (!novo) pagoCom()
                OutlinedTextField(
                    l.categoria, { l = l.copy(categoria = it) }, label = { Text("Categoria") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (if (l.kind == Kind.INCOME) CATEGORIAS_RECEITA else CATEGORIAS_PADRAO).forEach { c ->
                        FilterChip(selected = l.categoria == c, onClick = { l = l.copy(categoria = c) }, label = { Text(c) })
                    }
                }
                }
                if (!novo) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { if (confirmDelete == 1) onDelete() else confirmDelete = 1 }) {
                        Text(
                            if (confirmDelete == 1) "Toque de novo para excluir"
                            else if (l.parcelado) "Excluir só esta parcela"
                            else if (l.recorrente) "Excluir todos os meses" else "Excluir lançamento",
                            color = ExpenseColor,
                        )
                    }
                    if (l.parcelado && l.grupo.isNotBlank()) {
                        TextButton(onClick = { if (confirmDelete == 2) onDeleteGrupo() else confirmDelete = 2 }) {
                            Text(
                                if (confirmDelete == 2) "Toque de novo para excluir as ${l.parcelas} parcelas" else "Excluir todas as parcelas",
                                color = ExpenseColor,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(if (he) listOf(heLanc()) else gerar()) },
                enabled = if (he) heMinutos > 0 && heValor > 0 else l.valor > 0 && repeticaoOk,
            ) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

private fun diaDaLista(l: Lancamento): LocalDate = if (l.horaExtra) l.data else l.quando

fun novoLancamento(month: YearMonth): Lancamento {
    val hoje = LocalDate.now()
    return Lancamento(data = if (YearMonth.from(hoje) == month) hoje else month.atDay(1))
}
