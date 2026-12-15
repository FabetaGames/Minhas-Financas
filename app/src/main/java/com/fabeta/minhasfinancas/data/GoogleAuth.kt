package com.fabeta.minhasfinancas.data

import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

/** Login com o Google pedindo só "drive.file": o app vê apenas as planilhas que ele criou. */
object GoogleAuth {
    private val ESCOPO = Scope("https://www.googleapis.com/auth/drive.file")

    fun pedido(): AuthorizationRequest = AuthorizationRequest.builder().setRequestedScopes(listOf(ESCOPO)).build()

    /** Token sem mostrar nada na tela (para o envio automático). Se o Google pedir confirmação, avisa. */
    fun tokenSilencioso(ctx: Context): String {
        val r = try {
            Tasks.await(Identity.getAuthorizationClient(ctx).authorize(pedido()), 30, TimeUnit.SECONDS)
        } catch (e: ExecutionException) {
            throw IOException(explicar(e.cause ?: e))
        }
        if (r.hasResolution()) throw IOException("o Google pediu para confirmar o acesso. Toque em Conectar com o Google de novo.")
        return r.accessToken ?: throw IOException("o Google não devolveu a permissão. Toque em Conectar com o Google de novo.")
    }

    fun explicar(e: Throwable): String {
        val code = (e as? ApiException)?.statusCode
        return when (code) {
            10 -> "o Google não reconheceu o app (erro 10). Confira na credencial Android do Google Cloud o nome do pacote com.fabeta.minhasfinancas e o SHA-1."
            7 -> "sem internet."
            16, 12501 -> "login cancelado."
            null -> e.message ?: "erro no login do Google."
            else -> "erro $code no login do Google" + (e.message?.let { ": $it" } ?: ".")
        }
    }
}
