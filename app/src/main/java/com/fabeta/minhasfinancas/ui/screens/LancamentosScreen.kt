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
import com.fabeta.minhasfinancas.data.Kind
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.gerarParcelas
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
) {
    var query by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableIntStateOf(0) } // 0 todos, 1 receitas, 2 despesas
    var onlyMonth by rememberSaveable { mutableStateOf(true) }
    val month = st.month
    val all = st.data.lancamentos
    val cat = st.categoryFilter

    val list = remember(all, query, kindFilter, onlyMonth, month, cat) {
        val q = norm(query)
        all.filter { t ->
            (!onlyMonth || YearMonth.from(t.quando) == month) &&
                (kindFilter == 0 || (kindFilter == 1 && t.kind == Kind.INCOME) || (kindFilter == 2 && t.kind == Kind.EXPENSE)) &&
                (cat == null || t.categoria == cat) &&
                (q.isEmpty() || norm(t.descricao + " " + t.categoria + " " + t.conta).contains(q))
        }.sortedWith(compareByDescending<Lancamento> { it.quando }.thenByDescending { it.id })
    }
    val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.valor }
    val expense = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.valor }
    val groups = remember(list) { list.groupBy { it.quando } }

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
                        if (t.parcelado) "Parcela ${t.parcela}/${t.parcelas}" else null,
                        if (t.vencimento != null && t.vencimento != t.data) "compra em ${dataCurta(t.data)}" else null,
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
    onSave: (List<Lancamento>) -> Unit,
    onDelete: () -> Unit,
    onDeleteGrupo: () -> Unit,
    onDismiss: () -> Unit,
) {
    var l by remember { mutableStateOf(inicial) }
    var pickDate by remember { mutableStateOf<Int?>(null) } // 0 = data, 1 = vencimento
    var confirmDelete by remember { mutableStateOf(0) } // 1 = esta, 2 = todas
    // Só para novos lançamentos:
    var parcelar by remember { mutableStateOf(false) }
    var nParcelas by remember { mutableIntStateOf(2) }
    var valorTotal by remember { mutableStateOf(true) }
    var temVencimento by remember { mutableStateOf(false) }
    var diaVenc by remember { mutableIntStateOf(10) }

    pickDate?.let { alvo ->
        val atual = if (alvo == 1) l.quando else l.data
        val state = rememberDatePickerState(initialSelectedDateMillis = atual.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = null },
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
    val gerar: () -> List<Lancamento> = {
        val base = l.copy(descricao = l.descricao.trim(), categoria = l.categoria.trim(), conta = l.conta.trim())
        if (!novo) listOf(base)
        else {
            val n = if (despesa && parcelar) nParcelas.coerceIn(2, 120) else 1
            gerarParcelas(
                base.copy(vencimento = null), n,
                total = if (n > 1 && valorTotal) base.valor else null,
                diaVencimento = if (despesa && temVencimento) diaVenc else null,
            )
        }
    }
    val previa = if (novo && l.valor > 0) gerar() else emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (novo) "Novo lançamento" else if (l.parcelado) "Parcela ${l.parcela} de ${l.parcelas}" else "Editar lançamento") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = l.kind == Kind.EXPENSE, onClick = { l = l.copy(kind = Kind.EXPENSE) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2), label = { Text("Despesa") },
                    )
                    SegmentedButton(
                        selected = l.kind == Kind.INCOME, onClick = { l = l.copy(kind = Kind.INCOME) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2), label = { Text("Receita") },
                    )
                }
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

                if (novo && despesa) {
                    SwitchRow("Parcelado", parcelar, { parcelar = it })
                    if (parcelar) {
                        NumberField("Número de parcelas", nParcelas.toDouble(), { nParcelas = it.toInt().coerceIn(1, 120) }, suffix = "x")
                        ChoiceChips(listOf(true, false), valorTotal, { if (it) "Informei o total" else "Informei a parcela" }) { valorTotal = it }
                    }
                    SwitchRow("Tem dia de vencimento", temVencimento, { temVencimento = it }, "Ex.: fatura do cartão, boleto")
                    if (temVencimento) {
                        DayField("Dia do vencimento", diaVenc, { diaVenc = it })
                    }
                    if (previa.isNotEmpty() && (parcelar || temVencimento)) {
                        val p1 = previa.first()
                        SmallNote(
                            (if (previa.size > 1) "${previa.size}x de ${brl(p1.valor)}" +
                                (if (previa.last().valor != p1.valor) " (última ${brl(previa.last().valor)})" else "") + " • "
                            else "") +
                                "1ª vence em ${dataCurta(p1.quando)}" +
                                (if (previa.size > 1) " • última em ${dataCurta(previa.last().quando)}" else "")
                        )
                    }
                } else if (!novo && despesa) {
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
                OutlinedTextField(
                    l.conta, { l = l.copy(conta = it) }, label = { Text(if (despesa) "Pago com (opcional)" else "Recebido em (opcional)") },
                    singleLine = true, placeholder = { Text("Pix, dinheiro, NuBank…") },
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                )
                if (sugestoesConta.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        sugestoesConta.take(6).forEach { c ->
                            FilterChip(selected = l.conta == c, onClick = { l = l.copy(conta = if (l.conta == c) "" else c) }, label = { Text(c) })
                        }
                    }
                }
                if (!novo) {
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { if (confirmDelete == 1) onDelete() else confirmDelete = 1 }) {
                        Text(
                            if (confirmDelete == 1) "Toque de novo para excluir"
                            else if (l.parcelado) "Excluir só esta parcela" else "Excluir lançamento",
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
            TextButton(onClick = { onSave(gerar()) }, enabled = l.valor > 0) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

fun novoLancamento(month: YearMonth): Lancamento {
    val hoje = LocalDate.now()
    return Lancamento(data = if (YearMonth.from(hoje) == month) hoje else month.atDay(1))
}
