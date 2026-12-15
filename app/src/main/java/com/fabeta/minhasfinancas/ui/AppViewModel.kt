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
import kotlinx.coroutines.Dispatchers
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
        }
    }

    private fun edit(block: (AppData) -> AppData) {
        _state.update { it.copy(data = block(it.data)) }
        val snapshot = _state.value.data
        viewModelScope.launch(Dispatchers.IO) { storage.save(snapshot) }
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

    fun selectPeriod(p: Int) = _state.update { it.copy(period = p) }
    fun setCategoryFilter(cat: String?) = _state.update { it.copy(categoryFilter = cat) }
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
                edit { d }
                _state.update { it.copy(message = "Backup restaurado: ${d.contas.size} contas e ${d.lancamentos.size} lançamentos.") }
            }
        }
    }

    fun apagarTudo() = edit { AppData() }
}
