@file:OptIn(ExperimentalLayoutApi::class)

package com.fabeta.minhasfinancas.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fabeta.minhasfinancas.ui.IconStore
import com.fabeta.minhasfinancas.ui.monthLabel
import com.fabeta.minhasfinancas.ui.parseValor
import com.fabeta.minhasfinancas.ui.theme.CategoryPalette
import com.fabeta.minhasfinancas.ui.valorCampo
import java.time.YearMonth

fun categoryColor(name: String): Color = CategoryPalette[Math.floorMod(name.lowercase().hashCode(), CategoryPalette.size)]

@Composable
fun CategoryBadge(name: String, color: Color, onClick: (() -> Unit)? = null) {
    val icon = IconStore.get(name)
    val base = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
    val mod = if (onClick != null) base.clickable(onClick = onClick) else base
    if (icon != null) {
        Image(icon, name, mod.background(Color.White), contentScale = ContentScale.Crop)
    } else {
        Box(mod.background(color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
            Text(name.trim().take(1).uppercase().ifEmpty { "?" }, color = color, fontWeight = FontWeight.Bold)
        }
    }
    Spacer(Modifier.width(12.dp))
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            message, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Campo de valor em reais. Guarda o texto digitado e devolve o número. */
@Composable
fun MoneyField(
    label: String,
    value: Double,
    onChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String = "R$ ",
    placeholder: String = "0,00",
) {
    var text by remember { mutableStateOf(valorCampo(value)) }
    if (parseValor(text) != value && !(text.isEmpty() && value == 0.0)) text = valorCampo(value)
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() || it == ',' || it == '.' }
            text = clean
            onChange(parseValor(clean))
        },
        label = { Text(label) },
        prefix = if (prefix.isNotEmpty()) ({ Text(prefix) }) else null,
        placeholder = { Text(placeholder) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Campo numérico sem "R$" (horas, dias, porcentagem). */
@Composable
fun NumberField(label: String, value: Double, onChange: (Double) -> Unit, modifier: Modifier = Modifier, suffix: String = "") {
    var text by remember { mutableStateOf(valorCampo(value)) }
    if (parseValor(text) != value && !(text.isEmpty() && value == 0.0)) text = valorCampo(value)
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() || it == ',' || it == '.' }
            text = clean
            onChange(parseValor(clean))
        },
        label = { Text(label) },
        suffix = if (suffix.isNotEmpty()) ({ Text(suffix) }) else null,
        placeholder = { Text("0") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun DayField(label: String, value: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, allowEmpty: Boolean = false) {
    var text by remember { mutableStateOf(if (value > 0) value.toString() else "") }
    OutlinedTextField(
        value = text,
        onValueChange = { t ->
            val clean = t.filter { it.isDigit() }.take(2)
            text = clean
            if (clean.isEmpty() && allowEmpty) onChange(0)
            clean.toIntOrNull()?.let { if (it in 1..31) onChange(it) }
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit, hint: String? = null) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (hint != null) Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun <T> ChoiceChips(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            FilterChip(selected = o == selected, onClick = { onSelect(o) }, label = { Text(label(o)) })
        }
    }
}

@Composable
fun MonthStepper(label: String, value: YearMonth, onChange: (YearMonth) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onChange(value.minusMonths(1)) }) { Icon(Icons.Filled.KeyboardArrowLeft, "Mês anterior") }
            Text(monthLabel(value), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { onChange(value.plusMonths(1)) }) { Icon(Icons.Filled.KeyboardArrowRight, "Próximo mês") }
        }
    }
}

@Composable
fun SmallNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
