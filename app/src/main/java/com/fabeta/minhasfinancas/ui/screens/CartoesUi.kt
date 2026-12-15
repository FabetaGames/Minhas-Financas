package com.fabeta.minhasfinancas.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.ResumoCartao
import com.fabeta.minhasfinancas.ui.brl
import com.fabeta.minhasfinancas.ui.components.DayField
import com.fabeta.minhasfinancas.ui.components.MoneyField
import com.fabeta.minhasfinancas.ui.components.ProgressLine
import com.fabeta.minhasfinancas.ui.components.SmallNote
import com.fabeta.minhasfinancas.ui.dataCurta
import com.fabeta.minhasfinancas.ui.monthLabel
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import java.time.LocalDate
import java.time.YearMonth

/** Faixa de cartões no topo de Lançamentos. Tocar filtra a lista; o lápis edita. */
@Composable
fun CartoesRow(
    resumos: List<ResumoCartao>,
    mes: YearMonth,
    selecionado: String?,
    onSelect: (String?) -> Unit,
    onEdit: (Cartao) -> Unit,
    onNovo: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        resumos.forEach { r ->
            CartaoCard(r, mes, r.cartao.nome == selecionado, { onSelect(if (r.cartao.nome == selecionado) null else r.cartao.nome) }) { onEdit(r.cartao) }
        }
        Surface(
            onClick = onNovo,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = Color.Transparent,
            modifier = Modifier.width(if (resumos.isEmpty()) 260.dp else 120.dp).height(132.dp),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (resumos.isEmpty()) "Adicionar cartão de crédito" else "Novo cartão",
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                )
                if (resumos.isEmpty()) {
                    Text(
                        "Veja o limite disponível e a fatura de cada cartão",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CartaoCard(r: ResumoCartao, mes: YearMonth, selected: Boolean, onClick: () -> Unit, onEdit: () -> Unit) {
    val c = r.cartao
    val cores = listOf(Color(0xFF3A3F8F), Color(0xFF6B3FA0))
    Box(
        Modifier.width(250.dp).height(132.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(cores))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    c.nome, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (selected) Text("filtrando", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Filled.Edit, "Editar cartão", tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(18.dp))
                }
            }
            if (r.temLimite) {
                Text("Disponível", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                Text(
                    brl(r.disponivel), color = if (r.disponivel < 0) Color(0xFFFFB4AB) else Color.White,
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                ProgressLine((r.emAberto / c.limite).toFloat(), Color.White)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Usado ${brl(r.emAberto)} de ${brl(c.limite)} • fatura ${monthLabel(mes).substringBefore(' ').take(3).lowercase()}: ${brl(r.fatura)}",
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text("Em aberto", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                Text(brl(r.emAberto), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Fatura de ${monthLabel(mes)}: ${brl(r.fatura)}",
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall,
                )
                Text("Toque no lápis para informar o limite", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Cadastro de cartão: nome, limite (opcional), fechamento e vencimento (opcionais). */
@Composable
fun CartaoDialog(
    inicial: Cartao,
    novo: Boolean,
    nomesUsados: List<String>,
    onSave: (Cartao) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var c by remember { mutableStateOf(inicial) }
    var confirm by remember { mutableStateOf(false) }
    val repetido = nomesUsados.any { it.equals(c.nome.trim(), ignoreCase = true) } && !c.nome.trim().equals(inicial.nome.trim(), ignoreCase = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(if (novo) "Novo cartão" else "Editar cartão") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    c.nome, { c = c.copy(nome = it) }, label = { Text("Nome do cartão") }, singleLine = true,
                    placeholder = { Text("Cartão NuBank") }, isError = repetido,
                    supportingText = if (repetido) ({ Text("Já existe um cartão com esse nome") }) else null,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                MoneyField("Limite total (opcional)", c.limite, { c = c.copy(limite = it) })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayField("Dia que fecha", c.diaFechamento.coerceAtLeast(0), { c = c.copy(diaFechamento = it) }, Modifier.weight(1f), allowEmpty = true)
                    DayField("Dia que vence", c.diaVencimento.coerceAtLeast(0), { c = c.copy(diaVencimento = it) }, Modifier.weight(1f), allowEmpty = true)
                }
                val hoje = LocalDate.now()
                c.vencimentoDaCompra(hoje)?.let {
                    SmallNote("Uma compra feita hoje vence em ${dataCurta(it)}.")
                }
                SmallNote(
                    "Lance as compras normalmente e escolha este cartão em \"Pago com\". " +
                        "Tudo que ainda não venceu (inclusive parcelas futuras) desconta do limite. " +
                        "Contas da aba Info com este nome em \"Cartão ou grupo\" também entram."
                )
                if (!novo) {
                    TextButton(onClick = { if (confirm) onDelete() else confirm = true }) {
                        Text(if (confirm) "Toque de novo para excluir" else "Excluir cartão", color = ExpenseColor)
                    }
                    if (confirm) SmallNote("Os lançamentos continuam salvos; só o cartão sai da lista.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(c.copy(nome = c.nome.trim())) }, enabled = c.nome.isNotBlank() && !repetido) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
