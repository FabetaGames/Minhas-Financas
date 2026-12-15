package com.fabeta.minhasfinancas.ui.components

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fabeta.minhasfinancas.ui.IconStore
import kotlinx.coroutines.launch

/** Janela para trocar a imagem de uma conta: galeria, Google (copiar e colar) ou logo do site. */
@Composable
fun IconPickerDialog(name: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var site by remember { mutableStateOf("") }
    val current = IconStore.get(name)

    fun load(block: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                block()
                onDismiss()
            } catch (e: Exception) {
                error = e.message ?: "Não foi possível usar essa imagem."
            } finally {
                busy = false
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) load { IconStore.fromUri(context, name, uri) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, maxLines = 1) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (current != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            current, null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Imagem atual", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Button(
                    onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !busy, modifier = Modifier.fillMaxWidth(),
                ) { Text("Escolher da galeria") }

                HorizontalDivider()
                Text("Buscar no Google", fontWeight = FontWeight.SemiBold)
                Text(
                    "Toque e segure na imagem que gostar, escolha \"Copiar imagem\" (ou \"Copiar endereço da imagem\"), volte aqui e toque em Colar.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(IconStore.googleImagesUrl(name)))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }.onFailure { error = "Nenhum navegador encontrado." }
                        },
                        enabled = !busy, modifier = Modifier.weight(1f),
                    ) { Text("Abrir Google") }
                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val item = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
                            val uri = item?.uri
                            val text = item?.text?.toString()?.trim().orEmpty()
                            when {
                                uri != null -> load { IconStore.fromUri(context, name, uri) }
                                text.startsWith("http") -> load { IconStore.fromUrl(name, text) }
                                else -> error = "Nada para colar. Copie uma imagem ou o endereço dela primeiro."
                            }
                        },
                        enabled = !busy, modifier = Modifier.weight(1f),
                    ) { Text("Colar") }
                }

                HorizontalDivider()
                Text("Logo pelo site", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    site, { site = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ex.: nubank.com.br") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedButton(
                    onClick = { load { IconStore.fromUrl(name, IconStore.siteLogoUrl(site)) } },
                    enabled = !busy && site.contains('.'), modifier = Modifier.fillMaxWidth(),
                ) { Text("Buscar logo") }

                if (busy) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(28.dp)) }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } },
        dismissButton = {
            if (current != null) {
                TextButton(onClick = { IconStore.remove(name); onDismiss() }) { Text("Remover imagem") }
            }
        },
    )
}
