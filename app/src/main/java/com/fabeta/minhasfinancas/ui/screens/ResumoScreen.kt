@file:OptIn(ExperimentalMaterial3Api::class)

package com.fabeta.minhasfinancas.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import com.fabeta.minhasfinancas.data.Historico
import com.fabeta.minhasfinancas.data.MesRegistrado
import com.fabeta.minhasfinancas.ui.dataCurta
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fabeta.minhasfinancas.data.Bloco
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.ItemBloco
import com.fabeta.minhasfinancas.data.Kind
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.Plano
import com.fabeta.minhasfinancas.data.TipoConta
import com.fabeta.minhasfinancas.ui.UiState
import com.fabeta.minhasfinancas.ui.brl
import com.fabeta.minhasfinancas.ui.components.CategoryBadge
import com.fabeta.minhasfinancas.ui.components.DonutChart
import com.fabeta.minhasfinancas.ui.components.EmptyState
import com.fabeta.minhasfinancas.ui.components.IconPickerDialog
import com.fabeta.minhasfinancas.ui.components.IncomeExpenseBars
import com.fabeta.minhasfinancas.ui.components.LegendRow
import com.fabeta.minhasfinancas.ui.components.ProgressLine
import com.fabeta.minhasfinancas.ui.components.SectionCard
import com.fabeta.minhasfinancas.ui.components.categoryColor
import com.fabeta.minhasfinancas.ui.monthLabel
import com.fabeta.minhasfinancas.ui.monthShort
import com.fabeta.minhasfinancas.ui.theme.CategoryPalette
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import com.fabeta.minhasfinancas.ui.theme.IncomeColor
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

const val PERIODO_MAX = 12

/** Tela principal: o planejamento de cada pagamento do mês, como na planilha. */
@Composable
fun ResumoScreen(
    st: UiState,
    onPeriod: (Int) -> Unit,
    onTogglePago: (Conta, YearMonth) -> Unit,
    onEditConta: (Conta) -> Unit,
    onEditLancamento: (Lancamento) -> Unit,
    onAbrirInfo: () -> Unit,
    onRecalcular: (YearMonth) -> Unit,
) {
    val d = st.data
    val p = st.period
    val ym = st.month
    // Mês que já terminou: mostra como ficou registrado. Mês atual e futuros: calculados na hora.
    val registro = d.historico.firstOrNull { it.mes == ym }
    val blocos = remember(d, ym) { Historico.blocos(d, ym) }
    val agora = YearMonth.now()
    val inicio = d.instaladoEm ?: agora
    val periodoMin = minOf(0, (inicio.year - agora.year) * 12 + inicio.monthValue - agora.monthValue)
    var verAnteriores by remember { mutableStateOf(false) }
    if (verAnteriores) {
        MesesAnterioresDialog(d.historico, inicio, onDismiss = { verAnteriores = false }) { m ->
            verAnteriores = false
            onPeriod((m.year - agora.year) * 12 + m.monthValue - agora.monthValue)
        }
    }
    val n = blocos.size
    var q by rememberSaveable { mutableIntStateOf(Plano.blocoAtual(blocos, LocalDate.now().dayOfMonth)) }
    var pickFor by remember { mutableStateOf<String?>(null) }
    pickFor?.let { IconPickerDialog(it) { pickFor = null } }
    val onIcon: (String) -> Unit = { pickFor = it }

    val qi = q.coerceIn(0, if (n > 1) n else 0) // n = "Mês todo"
    val whole = n > 1 && qi == n
    val shown = if (whole || n == 1) blocos else listOf(blocos[qi])
    val title = when {
        n == 1 -> blocos[0].titulo
        whole -> "Mês todo"
        else -> blocos[qi].titulo
    }
    val idx: Int? = if (whole || n == 1) null else qi

    val history = remember(d, ym, idx) { (0 until 6).map { Historico.totais(d, ym.plusMonths(it.toLong()), idx) } }
    val slices = remember(shown) { Plano.topWithOthers(Plano.fatias(shown), 7) }
    val ativas = remember(d, ym, idx) {
        d.contas.filter { (idx == null || it.bloco.coerceIn(0, n - 1) == idx) && it.parcelaEm(ym) != null }
    }
    val parcelados = remember(ativas) {
        ativas.filter { it.tipo == TipoConta.PARCELADA }
            .sortedWith(compareBy({ it.parcelas - (it.parcelaEm(ym) ?: 0) }, { it.nome.lowercase() }))
    }
    val parcLanc = remember(d, ym, idx) {
        d.lancamentosDoMes(ym).filter {
            it.parcelado && it.kind == Kind.EXPENSE &&
                (idx == null || Plano.blocoAtual(blocos, it.quando.dayOfMonth) == idx)
        }.sortedWith(compareBy({ it.parcelas - it.parcela }, { it.titulo.lowercase() }))
    }
    val recorrentes = remember(ativas) { ativas.filter { it.tipo == TipoConta.FIXA }.sortedByDescending { it.valor } }
    val mensais = remember(d, ym, idx) {
        d.lancamentosDoMes(ym).filter {
            it.recorrente && it.kind == Kind.EXPENSE &&
                (idx == null || Plano.blocoAtual(blocos, it.quando.dayOfMonth) == idx)
        }.sortedByDescending { it.valor }
    }

    val chips = rememberLazyListState()
    LaunchedEffect(Unit) { chips.scrollToItem((p - periodoMin).coerceAtLeast(0)) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            LazyRow(state = chips, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AssistChip(
                        onClick = { verAnteriores = true },
                        label = { Text("Meses anteriores") },
                        leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(18.dp)) },
                    )
                }
                items((PERIODO_MAX - periodoMin + 1)) { k ->
                    val i = periodoMin + k
                    FilterChip(
                        selected = i == p,
                        onClick = { onPeriod(i) },
                        label = { Text(monthLabel(YearMonth.now().plusMonths(i.toLong()))) },
                    )
                }
            }
        }

        if (n > 1) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    blocos.forEachIndexed { i, b ->
                        SegmentedButton(
                            selected = i == qi,
                            onClick = { q = i },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = n + 1),
                            label = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${i + 1}ª quinzena", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                                    Text("dia %02d".format(b.dia), style = MaterialTheme.typography.labelSmall)
                                }
                            },
                        )
                    }
                    SegmentedButton(
                        selected = whole,
                        onClick = { q = n },
                        shape = SegmentedButtonDefaults.itemShape(index = n, count = n + 1),
                        label = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Mês todo", maxLines = 1, style = MaterialTheme.typography.labelLarge)
                                Text("$n pagamentos", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                            }
                        },
                    )
                }
            }
        }

        item {
            HeroCard(
                title = "${monthLabel(ym)} • $title",
                balance = shown.sumOf { it.sobra },
                income = shown.sumOf { it.entrada },
                expense = shown.sumOf { it.total },
            )
        }

        if (registro != null) {
            item {
                SectionCard("Mês fechado") {
                    Text(
                        "Este é o resumo de ${monthLabel(ym)} como ficou registrado em ${dataCurta(registro.registradoEm)}. " +
                            "Mudanças feitas depois nas contas não alteram este mês.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    var confirmar by remember(ym) { mutableStateOf(false) }
                    TextButton(onClick = { if (confirmar) { onRecalcular(ym); confirmar = false } else confirmar = true }) {
                        Text(if (confirmar) "Toque de novo para recalcular" else "Recalcular com os dados atuais")
                    }
                    if (confirmar) {
                        Text(
                            "Use se você corrigiu algum lançamento deste mês. O registro antigo é substituído.",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (registro == null && shown.all { it.entrada == 0.0 } && d.contas.isEmpty()) {
            item {
                SectionCard("Comece pela aba Info") {
                    Text(
                        "Informe seu salário (ou quanto recebe como autônomo) e cadastre suas contas fixas e parceladas. " +
                            "O app monta este planejamento sozinho, mês a mês.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = onAbrirInfo) { Text("Abrir Info") }
                }
            }
        }

        shown.forEach { b -> item { BlockCard(b, ym, onIcon, onTogglePago, onEditConta, onEditLancamento) } }

        if (slices.isNotEmpty()) {
            item {
                SectionCard("Para onde vai o dinheiro") {
                    DonutChart(slices, CategoryPalette, Modifier.fillMaxWidth().height(200.dp))
                    Spacer(Modifier.height(12.dp))
                    val total = slices.sumOf { it.second }
                    slices.forEachIndexed { i, (name, v) ->
                        LegendRow(CategoryPalette[i % CategoryPalette.size], name, brl(v), (v / total * 100).roundToInt())
                    }
                }
            }
        }

        item {
            SectionCard("Próximos meses • $title") {
                IncomeExpenseBars(history, IncomeColor, ExpenseColor)
                Spacer(Modifier.height(12.dp))
                history.forEach { mt ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(monthLabel(mt.month), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            (if (mt.balance >= 0) "Sobra " else "Falta ") + brl(abs(mt.balance)),
                            color = if (mt.balance >= 0) IncomeColor else ExpenseColor,
                            fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }

        if (parcelados.isNotEmpty() || parcLanc.isNotEmpty()) {
            item {
                SectionCard("Parcelamentos • " + brl(parcelados.sumOf { it.valor } + parcLanc.sumOf { it.valor }) + "/mês") {
                    parcelados.forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        InstallmentRow(c, ym, onIcon, onEditConta)
                    }
                    parcLanc.forEachIndexed { i, l ->
                        if (i > 0 || parcelados.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        ParcelaLancRow(l, onIcon, onEditLancamento)
                    }
                }
            }
        }

        if (mensais.isNotEmpty()) {
            item {
                SectionCard("Despesas mensais lançadas • " + brl(mensais.sumOf { it.valor }) + "/mês") {
                    mensais.forEachIndexed { i, l ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().clickable { onEditLancamento(l) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryBadge(l.titulo, categoryColor(l.titulo)) { onIcon(l.titulo) }
                            Column(Modifier.weight(1f)) {
                                Text(l.titulo, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    l.fim?.let { "Mês ${l.repeticaoEm(ym)} de ${l.totalRepeticoes} • até ${monthShort(it)}/${it.year % 100}" } ?: "Sem data final",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(brl(l.valor) + "/mês", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (recorrentes.isNotEmpty()) {
            item {
                SectionCard("Sem data final • " + brl(recorrentes.sumOf { it.valor }) + "/mês") {
                    recorrentes.forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().clickable { onEditConta(c) }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryBadge(c.nome, categoryColor(c.nome)) { onIcon(c.nome) }
                            Column(Modifier.weight(1f)) {
                                Text(c.nome, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    c.origem.ifBlank { blocos.getOrNull(c.bloco.coerceIn(0, n - 1))?.titulo ?: "" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(brl(c.valor) + "/mês", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun HeroCard(title: String, balance: Double, income: Double, expense: Double) {
    val gradient = Brush.linearGradient(
        if (balance >= 0) listOf(MaterialTheme.colorScheme.primary, Color(0xFF00A3A3))
        else listOf(Color(0xFFB3261E), Color(0xFFE5484D))
    )
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(gradient).padding(20.dp)) {
        Column {
            Text(
                title + (if (balance >= 0) " • sobra" else " • falta"),
                color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge,
            )
            Text(
                brl(abs(balance)), color = Color.White,
                style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HeroStat("▲ Entrada", income, Modifier.weight(1f))
                HeroStat("▼ Contas", expense, Modifier.weight(1f))
            }
            if (income > 0) {
                Spacer(Modifier.height(14.dp))
                val used = (expense / income).toFloat()
                ProgressLine(used, Color.White)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${(used * 100).roundToInt()}% da entrada comprometida",
                    color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: Double, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)).padding(12.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
        Text(brl(value), color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BlockCard(
    block: Bloco,
    ym: YearMonth,
    onIcon: (String) -> Unit,
    onTogglePago: (Conta, YearMonth) -> Unit,
    onEditConta: (Conta) -> Unit,
    onEditLancamento: (Lancamento) -> Unit,
) {
    SectionCard(block.titulo) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniBox("Entrada", brl(block.entrada), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            MiniBox("Contas", brl(block.total), ExpenseColor, Modifier.weight(1f))
            MiniBox(
                if (block.sobra >= 0) "Sobra" else "Falta", brl(abs(block.sobra)),
                if (block.sobra >= 0) IncomeColor else ExpenseColor, Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(10.dp))
        val pagas = block.itens.filter { it.conta != null && it.pago }.sumOf { it.valor }
        val aPagar = block.itens.filter { it.conta != null && !it.pago }.sumOf { it.valor }
        if (pagas > 0 && aPagar > 0) {
            Text(
                "Pago: ${brl(pagas)} • falta pagar: ${brl(aPagar)}",
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
        }
        if (block.itens.isEmpty()) {
            Text("Nenhuma conta neste pagamento.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        block.itens.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ItemRow(item, ym, onIcon, onTogglePago, onEditConta, onEditLancamento)
        }
    }
}

@Composable
private fun ItemRow(
    item: ItemBloco,
    ym: YearMonth,
    onIcon: (String) -> Unit,
    onTogglePago: (Conta, YearMonth) -> Unit,
    onEditConta: (Conta) -> Unit,
    onEditLancamento: (Lancamento) -> Unit,
) {
    val conta = item.conta
    val lanc = item.lancamento
    Row(
        Modifier.fillMaxWidth()
            .let {
                when {
                    conta != null -> it.clickable { onEditConta(conta) }
                    lanc != null -> it.clickable { onEditLancamento(lanc) }
                    else -> it
                }
            }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(item.nome, categoryColor(item.nome)) { onIcon(item.nome) }
        Column(Modifier.weight(1f)) {
            Text(
                item.nome, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
                textDecoration = if (conta != null && item.pago) TextDecoration.LineThrough else null,
            )
            if (item.detalhe.isNotEmpty()) {
                Text(item.detalhe, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(brl(item.valor), fontWeight = FontWeight.SemiBold)
        if (conta != null) {
            Checkbox(checked = item.pago, onCheckedChange = { onTogglePago(conta, ym) })
        } else {
            Icon(
                Icons.Filled.CheckCircle, null, Modifier.padding(12.dp),
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Composable
private fun MiniBox(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(10.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
    }
}

@Composable
private fun InstallmentRow(c: Conta, ym: YearMonth, onIcon: (String) -> Unit, onEdit: (Conta) -> Unit) {
    val k = c.parcelaEm(ym) ?: return
    val total = c.parcelas
    val left = total - k
    Column(Modifier.clickable { onEdit(c) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(c.nome, categoryColor(c.nome)) { onIcon(c.nome) }
            Column(Modifier.weight(1f)) {
                Text(c.nome, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (c.origem.isNotBlank()) {
                    Text(c.origem, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(brl(c.valor) + "/mês", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        ProgressLine(k.toFloat() / total, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        val end = ym.plusMonths(left.toLong())
        val txt = if (left == 0) "Parcela $k de $total • última parcela"
        else "Parcela $k de $total • faltam $left • termina em ${monthShort(end)}/${end.year % 100}"
        Text(txt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


@Composable
private fun ParcelaLancRow(l: Lancamento, onIcon: (String) -> Unit, onEdit: (Lancamento) -> Unit) {
    val left = l.parcelas - l.parcela
    Column(Modifier.clickable { onEdit(l) }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(l.titulo, categoryColor(l.titulo)) { onIcon(l.titulo) }
            Column(Modifier.weight(1f)) {
                Text(l.titulo, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOf(l.conta, "vence dia %02d".format(l.quando.dayOfMonth)).filter { it.isNotBlank() }.joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(brl(l.valor) + "/mês", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        ProgressLine(l.parcela.toFloat() / l.parcelas, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(4.dp))
        val end = YearMonth.from(l.quando).plusMonths(left.toLong())
        val txt = if (left == 0) "Parcela ${l.parcela} de ${l.parcelas} • última parcela"
        else "Parcela ${l.parcela} de ${l.parcelas} • faltam $left • termina em ${monthShort(end)}/${end.year % 100}"
        Text(txt, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Lista dos meses registrados desde a instalação, com a sobra ou falta de cada um. */
@Composable
private fun MesesAnterioresDialog(
    historico: List<MesRegistrado>,
    inicio: YearMonth,
    onDismiss: () -> Unit,
    onAbrir: (YearMonth) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meses anteriores") },
        text = {
            if (historico.isEmpty()) {
                Text(
                    "Ainda não há meses fechados. A partir de ${monthLabel(inicio)}, cada mês que terminar fica registrado aqui, " +
                        "do jeito que estava.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    historico.sortedByDescending { it.mes }.forEachIndexed { i, r ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            Modifier.fillMaxWidth().clickable { onAbrir(r.mes) }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(monthLabel(r.mes), fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Entrada ${brl(r.entrada)} • contas ${brl(r.contas)}",
                                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                (if (r.sobra >= 0) "Sobra " else "Falta ") + brl(abs(r.sobra)),
                                color = if (r.sobra >= 0) IncomeColor else ExpenseColor,
                                fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
    )
}
