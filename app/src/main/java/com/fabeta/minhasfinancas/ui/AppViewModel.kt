package com.fabeta.minhasfinancas.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fabeta.minhasfinancas.data.AppData
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.Json
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.Perfil
import com.fabeta.minhasfinancas.data.Storage
import com.fabeta.minhasfinancas.data.Planilha
import com.fabeta.minhasfinancas.data.PlanilhaConfig
import com.fabeta.minhasfinancas.data.PlanilhaEnvio
import com.fabeta.minhasfinancas.data.GoogleAuth
import com.fabeta.minhasfinancas.data.GoogleApiException
import com.fabeta.minhasfinancas.data.GoogleSheets
import com.fabeta.minhasfinancas.data.Historico
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.SecureRandom
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

data class UiState(
    val data: AppData = AppData(),
    val loaded: Boolean = false,
    val period: Int = 0, // meses a partir do atual (negativo = passado)
    val categoryFilter: String? = null,
    val message: String? = null,
    val enviando: Boolean = false,
) {
    val month: YearMonth get() = YearMonth.now().plusMonths(period.toLong())
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = Storage(app)
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) { storage.load() }
            _state.update { it.copy(data = d, loaded = true) }
            registrarMeses()
            // Ficou algo sem enviar para a planilha (ex.: sem internet)? Tenta ao abrir o app.
            if (d.planilha.conectada && d.planilha.pendente) agendarEnvio(1000)
        }
    }

    /** Toda mudança nos dados salva no celular e, se houver planilha conectada, atualiza a planilha. */
    private fun edit(block: (AppData) -> AppData) {
        editSemEnvio(block)
        if (_state.value.data.planilha.conectada) {
            editSemEnvio { it.copy(planilha = it.planilha.copy(pendente = true)) }
            agendarEnvio()
        }
    }

    private fun editSemEnvio(block: (AppData) -> AppData) {
        _state.update { it.copy(data = block(it.data)) }
        val snapshot = _state.value.data
        viewModelScope.launch(Dispatchers.IO) { storage.save(snapshot) }
    }

    // ---------------------------------------------------------------- planilha (opcional)

    private var envioJob: Job? = null
    private val envioMutex = Mutex()

    /** Espera um instante (para juntar várias mudanças seguidas) e envia. */
    private fun agendarEnvio(espera: Long = 2000) {
        envioJob?.cancel()
        envioJob = viewModelScope.launch {
            delay(espera)
            enviarPlanilha(manual = false)
        }
    }

    fun enviarAgora() {
        envioJob?.cancel()
        viewModelScope.launch { enviarPlanilha(manual = true) }
    }

    private suspend fun enviarPlanilha(manual: Boolean) {
        envioMutex.withLock {
            val cfg = _state.value.data.planilha
            if (!cfg.conectada) return
            _state.update { it.copy(enviando = true) }
            val d = _state.value.data
            var abasEnviadas: List<String>? = null
            var novaPlanilha: GoogleSheets.Criada? = null
            val resultado = withContext(Dispatchers.IO) {
                runCatching {
                    val abas = Planilha.abas(d)
                    if (cfg.google) {
                        val token = tokenGoogle ?: GoogleAuth.tokenSilencioso(getApplication())
                        tokenGoogle = null
                        try {
                            GoogleSheets.escrever(token, cfg.planilhaId, abas, cfg.abasGoogle)
                        } catch (e: GoogleApiException) {
                            if (e.code != 404) throw e
                            // A planilha foi apagada: cria outra e escreve nela.
                            val nova = GoogleSheets.criar(token)
                            novaPlanilha = nova
                            GoogleSheets.escrever(token, nova.id, abas, emptyList())
                        }
                        abasEnviadas = abas.map { it.nome }
                    } else {
                        val corpo = PlanilhaEnvio.payload(abas, cfg.token)
                        val r = PlanilhaEnvio.enviar(cfg.url, corpo)
                        if (!r.optBoolean("ok")) throw IOException(r.optString("error").ifBlank { "A planilha recusou os dados." })
                    }
                }
            }
            val agora = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm"))
            // Se algo mudou durante o envio, continua pendente (o próximo envio já está agendado).
            val mudouNoMeio = _state.value.data !== d && _state.value.data.copy(planilha = d.planilha) != d
            editSemEnvio {
                it.copy(
                    planilha = it.planilha.copy(
                        ultimoEnvio = if (resultado.isSuccess) agora else it.planilha.ultimoEnvio,
                        erro = resultado.exceptionOrNull()?.let { e -> mensagemErro(e) } ?: "",
                        pendente = resultado.isFailure || mudouNoMeio,
                        abasGoogle = abasEnviadas ?: it.planilha.abasGoogle,
                        planilhaId = novaPlanilha?.id ?: it.planilha.planilhaId,
                        planilhaUrl = novaPlanilha?.url ?: it.planilha.planilhaUrl,
                    )
                )
            }
            _state.update { it.copy(enviando = false) }
            if (manual) {
                _state.update {
                    it.copy(message = if (resultado.isSuccess) "Planilha atualizada." else "Não deu para atualizar: " + mensagemErro(resultado.exceptionOrNull()!!))
                }
            }
        }
    }

    private fun mensagemErro(e: Throwable): String = when (e) {
        is UnknownHostException -> "sem internet. O app tenta de novo na próxima mudança ou ao abrir."
        is SocketTimeoutException -> "a planilha demorou para responder. Tente de novo."
        else -> e.message ?: "erro desconhecido."
    }

    // ---- Conectar com o Google

    private var tokenGoogle: String? = null

    /** Chamado depois que a pessoa autorizou na tela do Google. Cria a planilha (na 1ª vez) e envia. */
    fun googleAutorizado(token: String) {
        viewModelScope.launch {
            val cfg = _state.value.data.planilha
            if (cfg.modo == "google" && cfg.planilhaId.isNotBlank()) {
                tokenGoogle = token
                enviarPlanilha(manual = true)
                return@launch
            }
            _state.update { it.copy(enviando = true) }
            val criada = withContext(Dispatchers.IO) { runCatching { GoogleSheets.criar(token) } }
            _state.update { it.copy(enviando = false) }
            criada.onSuccess { c ->
                editSemEnvio { it.copy(planilha = it.planilha.copy(modo = "google", planilhaId = c.id, planilhaUrl = c.url, abasGoogle = emptyList(), erro = "")) }
                tokenGoogle = token
                enviarPlanilha(manual = true)
            }.onFailure { e ->
                _state.update { it.copy(message = "Não deu para criar a planilha: " + (e.message ?: "erro")) }
            }
        }
    }

    fun erroGoogle(e: Throwable) = _state.update { it.copy(message = "Não conectou: " + GoogleAuth.explicar(e)) }

    fun desconectarGoogle() = editSemEnvio { it.copy(planilha = it.planilha.copy(modo = "", planilhaId = "", planilhaUrl = "", abasGoogle = emptyList(), erro = "", pendente = false)) }

    fun setPlanilhaUrl(url: String) = editSemEnvio { it.copy(planilha = it.planilha.copy(url = url.trim(), erro = "", modo = "")) }

    /** Gera a senha que vai dentro do script (uma vez só). */
    fun garantirToken() {
        if (_state.value.data.planilha.token.isNotBlank()) return
        val abc = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val rnd = SecureRandom()
        val t = (1..24).map { abc[rnd.nextInt(abc.length)] }.joinToString("")
        editSemEnvio { it.copy(planilha = it.planilha.copy(token = t)) }
    }

    fun desconectarPlanilha() = editSemEnvio { it.copy(planilha = it.planilha.copy(url = "", erro = "", pendente = false)) }

    fun testarPlanilha() {
        val cfg = _state.value.data.planilha
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { PlanilhaEnvio.testar(cfg.url, cfg.token) } }
            val msg = r.fold(
                { j -> if (j.optBoolean("ok")) "Conectado à planilha \"${j.optString("planilha")}\"." else "A planilha respondeu: " + j.optString("error") },
                { e -> "Não conectou: " + mensagemErro(e) },
            )
            _state.update { it.copy(message = msg) }
            if (r.getOrNull()?.optBoolean("ok") == true) enviarPlanilha(manual = true)
        }
    }

    fun setPerfil(p: Perfil) = edit { it.copy(perfil = p) }
    fun concluirInicio() = edit { it.copy(configurado = true) }

    fun salvarConta(c: Conta) = edit { d ->
        val i = d.contas.indexOfFirst { it.id == c.id }
        d.copy(contas = if (i >= 0) d.contas.toMutableList().also { it[i] = c } else d.contas + c)
    }

    fun excluirConta(id: String) = edit { d -> d.copy(contas = d.contas.filterNot { it.id == id }) }

    fun alternarPago(c: Conta, ym: YearMonth) = edit { d ->
        val k = ym.toString()
        d.copy(contas = d.contas.map { if (it.id == c.id) it.copy(pagos = if (k in it.pagos) it.pagos - k else it.pagos + k) else it })
    }

    fun salvarLancamento(l: Lancamento) = edit { d ->
        val i = d.lancamentos.indexOfFirst { it.id == l.id }
        d.copy(lancamentos = if (i >= 0) d.lancamentos.toMutableList().also { it[i] = l } else d.lancamentos + l)
    }

    fun excluirLancamento(id: String) = edit { d -> d.copy(lancamentos = d.lancamentos.filterNot { it.id == id }) }

    /** Salva uma compra parcelada: todas as parcelas de uma vez. */
    fun salvarLancamentos(lista: List<Lancamento>) = edit { d ->
        val ids = lista.map { it.id }.toSet()
        d.copy(lancamentos = d.lancamentos.filterNot { it.id in ids } + lista)
    }

    /** Lançamento que repete: não acontece só neste mês. */
    fun pularMes(id: String, ym: YearMonth) = edit { d ->
        d.copy(lancamentos = d.lancamentos.map { if (it.id == id) it.copy(pulados = it.pulados + ym.toString()) else it })
    }

    /** Lançamento que repete: para de acontecer a partir deste mês (some de tudo se ainda nem começou). */
    fun encerrarEm(id: String, ym: YearMonth) = edit { d ->
        d.copy(lancamentos = d.lancamentos.mapNotNull {
            if (it.id != id) it else if (ym <= it.inicioMes) null else it.copy(fim = ym.minusMonths(1))
        })
    }

    /** Salva o cartão. Se o nome mudou, atualiza os lançamentos e contas que usavam o nome antigo. */
    fun salvarCartao(c: Cartao) = edit { d ->
        val antigo = d.cartoes.firstOrNull { it.id == c.id }
        val renomear: (String) -> String = { n -> if (antigo != null && antigo.eh(n) && antigo.nome != c.nome) c.nome else n }
        d.copy(
            cartoes = if (antigo != null) d.cartoes.map { if (it.id == c.id) c else it } else d.cartoes + c,
            lancamentos = d.lancamentos.map { it.copy(conta = renomear(it.conta)) },
            contas = d.contas.map { it.copy(origem = renomear(it.origem)) },
        )
    }

    fun excluirCartao(id: String) = edit { d -> d.copy(cartoes = d.cartoes.filterNot { it.id == id }) }

    fun excluirGrupo(grupo: String) = edit { d -> d.copy(lancamentos = d.lancamentos.filterNot { it.grupo == grupo }) }

    fun selectPeriod(p: Int) {
        _state.update { it.copy(period = p) }
        registrarMeses()
    }

    /** Guarda os meses que terminaram (desde a instalação). Roda ao abrir o app e ao trocar de mês. */
    fun registrarMeses() {
        val d = _state.value.data
        val novo = Historico.registrar(d)
        if (novo !== d) edit { Historico.registrar(it) }
    }

    /** Refaz o registro de um mês fechado com os dados de agora (ex.: corrigiu um lançamento antigo). */
    fun recalcularMes(m: YearMonth) = edit { d ->
        d.copy(historico = (d.historico.filterNot { it.mes == m } + Historico.foto(d, m)).sortedBy { it.mes })
    }
    fun setCategoryFilter(cat: String?) = _state.update { it.copy(categoryFilter = cat) }
    fun aviso(m: String) = _state.update { it.copy(message = m) }
    fun dismissMessage() = _state.update { it.copy(message = null) }

    fun exportar(uri: Uri) {
        val json = Json.toJson(_state.value.data)
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) }
                }.isSuccess
            }
            _state.update { it.copy(message = if (ok) "Backup salvo." else "Não foi possível salvar o backup.") }
        }
    }

    fun importar(uri: Uri) {
        viewModelScope.launch {
            val d = withContext(Dispatchers.IO) {
                runCatching {
                    val txt = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
                    Json.fromJson(txt).copy(configurado = true)
                }.getOrNull()
            }
            if (d == null) {
                _state.update { it.copy(message = "Esse arquivo não é um backup do Minhas Finanças.") }
            } else {
                edit { atual -> d.copy(planilha = if (d.planilha.conectada) d.planilha else atual.planilha) }
                _state.update { it.copy(message = "Backup restaurado: ${d.contas.size} contas e ${d.lancamentos.size} lançamentos.") }
            }
        }
    }

    fun apagarTudo() = edit { AppData(planilha = it.planilha) }
}
