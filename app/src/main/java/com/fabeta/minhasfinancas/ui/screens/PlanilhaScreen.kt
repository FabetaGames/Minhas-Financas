package com.fabeta.minhasfinancas.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.fabeta.minhasfinancas.data.GoogleAuth
import com.google.android.gms.auth.api.identity.Identity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fabeta.minhasfinancas.data.PlanilhaConfig
import com.fabeta.minhasfinancas.ui.components.SectionCard
import com.fabeta.minhasfinancas.ui.components.SmallNote
import com.fabeta.minhasfinancas.ui.theme.ExpenseColor
import com.fabeta.minhasfinancas.ui.theme.IncomeColor

/** Planilha do Google (opcional): o app escreve nela sozinho a cada mudança. */
@Composable
fun PlanilhaScreen(
    cfg: PlanilhaConfig,
    enviando: Boolean,
    onGarantirToken: () -> Unit,
    onUrl: (String) -> Unit,
    onTestar: () -> Unit,
    onEnviar: () -> Unit,
    onDesconectar: () -> Unit,
    onAviso: (String) -> Unit,
    onGoogleToken: (String) -> Unit,
    onGoogleErro: (Throwable) -> Unit,
    onDesconectarGoogle: () -> Unit,
) {
    LaunchedEffect(Unit) { onGarantirToken() }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var url by remember { mutableStateOf(cfg.url) }
    var confirmar by remember { mutableStateOf(false) }
    var confirmarGoogle by remember { mutableStateOf(false) }
    var verScript by remember { mutableStateOf(cfg.modo != "google" && cfg.scriptValido) }

    // Tela de permissão do Google (aparece só na primeira vez ou se a permissão foi retirada).
    val autorizar = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            runCatching { Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(res.data) }
                .onSuccess { r -> r.accessToken?.let(onGoogleToken) ?: onAviso("O Google não devolveu a permissão.") }
                .onFailure(onGoogleErro)
        } else {
            onAviso("Conexão cancelada.")
        }
    }
    val conectarGoogle: () -> Unit = {
        Identity.getAuthorizationClient(ctx).authorize(GoogleAuth.pedido())
            .addOnSuccessListener { r ->
                val pi = r.pendingIntent
                if (r.hasResolution() && pi != null) autorizar.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                else r.accessToken?.let(onGoogleToken) ?: onAviso("O Google não devolveu a permissão.")
            }
            .addOnFailureListener(onGoogleErro)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (cfg.google) {
            SectionCard("Planilha no seu Google Drive") {
                Status(cfg, enviando)
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val link = cfg.planilhaUrl.ifBlank { "https://docs.google.com/spreadsheets/d/${cfg.planilhaId}/edit" }
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Abrir planilha") }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = conectarGoogle, enabled = !enviando, modifier = Modifier.fillMaxWidth()) { Text("Atualizar agora") }
                Spacer(Modifier.height(6.dp))
                SmallNote("A planilha se chama \"Minhas Finanças\" e se atualiza sozinha alguns segundos depois de cada mudança no app. Sem internet, ela fica pendente e vai assim que der.")
                TextButton(onClick = { if (confirmarGoogle) { onDesconectarGoogle(); confirmarGoogle = false } else confirmarGoogle = true }) {
                    Text(if (confirmarGoogle) "Toque de novo para desconectar" else "Desconectar", color = ExpenseColor)
                }
                if (confirmarGoogle) SmallNote("A planilha continua no seu Drive; o app só para de atualizá-la.")
            }
        } else {
            SectionCard("Planilha do Google (opcional)") {
                Text(
                    "Toque em Conectar, escolha sua conta Google e pronto: o app cria a planilha \"Minhas Finanças\" no seu Drive " +
                        "e mantém atualizadas as abas info, Despesas do Mês, uma aba por cartão e Lançamentos.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = conectarGoogle, enabled = !enviando, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    if (enviando) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Conectar com o Google")
                }
                Spacer(Modifier.height(6.dp))
                SmallNote("O app só consegue ver e mexer nas planilhas que ele mesmo criar, nunca no resto do seu Drive. Não precisa: o app funciona igual sem planilha.")
            }
        }

        if (!cfg.google && !verScript) {
            TextButton(onClick = { verScript = true }) { Text("Outro jeito: conectar com Apps Script") }
        }
        if (!cfg.google && verScript && cfg.conectada) {
            SectionCard("Planilha conectada (Apps Script)") {
                Status(cfg, enviando)
                Spacer(Modifier.height(6.dp))
                SmallNote("A planilha se atualiza sozinha alguns segundos depois de cada mudança no app. Sem internet, ela fica pendente e vai assim que der.")
                Spacer(Modifier.height(10.dp))
                Button(onClick = onEnviar, enabled = !enviando, modifier = Modifier.fillMaxWidth()) { Text("Atualizar agora") }
            }
        }

        if (!cfg.google && verScript) SectionCard(if (cfg.conectada) "Como foi conectada (Apps Script)" else "Conectar com Apps Script") {
            Passo("1", "Crie uma planilha em branco no Google Planilhas (é mais fácil no computador).")
            Passo("2", "Nela, abra Extensões → Apps Script, apague o que estiver escrito e cole o script do app.")
            OutlinedButton(
                onClick = {
                    val script = runCatching { ctx.assets.open("Planilha.gs").bufferedReader().readText() }.getOrDefault("")
                    if (script.isBlank() || cfg.token.isBlank()) {
                        onAviso("Não consegui preparar o script. Tente de novo.")
                    } else {
                        clipboard.setText(AnnotatedString(script.replace("__TOKEN__", cfg.token)))
                        onAviso("Script copiado, já com a sua senha. Cole no Apps Script.")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Copiar script") }
            Passo("3", "Salve. Toque em Implantar → Nova implantação → tipo \"App da Web\". Executar como: Eu. Quem pode acessar: Qualquer pessoa.")
            Passo("4", "Autorize. O Google avisa que o app não foi verificado: é o seu próprio script. Toque em Avançado → Acessar.")
            Passo("5", "Copie a URL do app da Web (termina em /exec), cole abaixo e toque em Conectar.")
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                url, { url = it.trim() }, label = { Text("URL do Apps Script (/exec)") }, singleLine = true,
                placeholder = { Text("https://script.google.com/macros/s/…/exec") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                isError = url.isNotBlank() && !PlanilhaConfig(url = url).scriptValido,
                supportingText = if (url.isNotBlank() && !PlanilhaConfig(url = url).scriptValido) ({ Text("A URL precisa começar com https://script.google.com/ e terminar em /exec") }) else null,
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { onUrl(url); onTestar() },
                enabled = PlanilhaConfig(url = url).scriptValido && !enviando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (cfg.conectada && url == cfg.url) "Testar e atualizar" else "Conectar") }
            Spacer(Modifier.height(6.dp))
            SmallNote(
                "O script só consegue mexer na planilha onde foi colado, e só aceita dados com a sua senha. " +
                    "Abas que você criar à mão nessa planilha não são alteradas."
            )
            if (cfg.conectada) {
                TextButton(onClick = { if (confirmar) { onDesconectar(); url = ""; confirmar = false } else confirmar = true }) {
                    Text(if (confirmar) "Toque de novo para desconectar" else "Desconectar planilha", color = ExpenseColor)
                }
                if (confirmar) SmallNote("A planilha fica como está; o app só para de atualizá-la.")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Passo(n: String, texto: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text("$n.", Modifier.padding(end = 8.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Status(cfg: PlanilhaConfig, enviando: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (enviando) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
            Text("Atualizando a planilha…", style = MaterialTheme.typography.bodyMedium)
        } else {
            val txt = when {
                cfg.erro.isNotBlank() -> "Não atualizou: ${cfg.erro}"
                cfg.pendente -> "Mudanças esperando para enviar…"
                cfg.ultimoEnvio.isNotBlank() -> "Atualizada em ${cfg.ultimoEnvio}"
                else -> "Ainda não enviada"
            }
            Text(
                txt, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
                color = if (cfg.erro.isNotBlank()) ExpenseColor else if (cfg.pendente) MaterialTheme.colorScheme.onSurface else IncomeColor,
            )
        }
    }
}
