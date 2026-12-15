package com.fabeta.minhasfinancas.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.ui.UiState
import com.fabeta.minhasfinancas.ui.components.SectionCard
import com.fabeta.minhasfinancas.ui.components.SmallNote
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import java.time.LocalDate

@Composable
fun AjustesScreen(
    st: UiState,
    onExportar: (android.net.Uri) -> Unit,
    onImportar: (android.net.Uri) -> Unit,
    onApagar: () -> Unit,
) {
    val salvar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportar(uri)
    }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportar(uri)
    }
    var confirm by remember { mutableStateOf(false) }
    val d = st.data

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionCard("Seus dados") {
            Linha("Contas cadastradas", d.contas.size.toString())
            Linha("Lançamentos", d.lancamentos.size.toString())
            Spacer(Modifier.height(6.dp))
            SmallNote(
                "Tudo fica salvo só neste celular, sem planilha e sem internet. " +
                    "Faça um backup de vez em quando: se o app for desinstalado, os dados vão junto."
            )
        }
        SectionCard("Backup") {
            Button(
                onClick = { salvar.launch("minhas-financas-${LocalDate.now()}.json") },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salvar backup") }
            Spacer(Modifier.height(4.dp))
            SmallNote("Escolha onde guardar: Downloads, Google Drive ou outra pasta.")
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Restaurar backup") }
            Spacer(Modifier.height(4.dp))
            SmallNote("Substitui os dados atuais pelos do arquivo.")
        }
        SectionCard("Sobre os cálculos") {
            SmallNote(
                "CLT: INSS progressivo e IRRF de 2026, com a redução que zera o imposto até R$ 5.000 e diminui até R$ 7.350. " +
                    "O app usa a menor base entre as deduções legais e o desconto simplificado (R$ 607,20).\n\n" +
                    "Autônomo: o mês é estimado pelos dias (ou semanas) que caem em cada quinzena do calendário."
            )
        }
        SectionCard("Apagar tudo") {
            OutlinedButton(onClick = { if (confirm) { onApagar(); confirm = false } else confirm = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (confirm) "Toque de novo para apagar tudo" else "Apagar todos os dados", color = ExpenseColor)
            }
            if (confirm) SmallNote("Isso apaga renda, contas e lançamentos deste celular. Não dá para desfazer.")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Linha(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

/** Primeira abertura: escolher CLT ou autônomo e informar a renda (como a aba "info" da planilha). */
@Composable
fun InicioScreen(perfil: Perfil, onPerfil: (Perfil) -> Unit, onComecar: () -> Unit, onImportar: (android.net.Uri) -> Unit) {
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportar(uri)
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Text("Minhas Finanças", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "Organize cada pagamento do mês: quanto entra, quais contas ele paga e quanto sobra. " +
                    "Tudo fica salvo no celular, sem planilha.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RendaForm(perfil, onPerfil)
            Button(
                onClick = onComecar,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
            ) { Text("Começar") }
            OutlinedButton(
                onClick = { abrir.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Restaurar um backup") }
            SmallNote("Dá para mudar tudo depois na aba Info.")
            Spacer(Modifier.height(24.dp))
        }
    }
}
