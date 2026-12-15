@file:OptIn(ExperimentalMaterial3Api::class)

package com.fabeta.minhasfinancas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fabeta.minhasfinancas.data.Cartao
import com.fabeta.minhasfinancas.data.Conta
import com.fabeta.minhasfinancas.data.Lancamento
import com.fabeta.minhasfinancas.data.Pagamentos
import com.fabeta.minhasfinancas.data.Salario
import com.fabeta.minhasfinancas.data.TipoTrabalho
import com.fabeta.minhasfinancas.ui.AppViewModel
import com.fabeta.minhasfinancas.ui.IconStore
import com.fabeta.minhasfinancas.ui.brl
import com.fabeta.minhasfinancas.ui.screens.AjustesScreen
import com.fabeta.minhasfinancas.ui.screens.CartaoDialog
import com.fabeta.minhasfinancas.ui.screens.ContaDialog
import com.fabeta.minhasfinancas.ui.screens.InfoScreen
import com.fabeta.minhasfinancas.ui.screens.InicioScreen
import com.fabeta.minhasfinancas.ui.screens.LancamentoDialog
import com.fabeta.minhasfinancas.ui.screens.LancamentosScreen
import com.fabeta.minhasfinancas.ui.screens.PlanilhaScreen
import com.fabeta.minhasfinancas.ui.screens.ResumoScreen
import com.fabeta.minhasfinancas.ui.screens.novoLancamento
import com.fabeta.minhasfinancas.ui.theme.FinancasTheme
import java.time.YearMonth

enum class Tab(val label: String, val icon: ImageVector) {
    SUMMARY("Resumo", Icons.Filled.Home),
    LEDGER("Lançamentos", Icons.Filled.List),
    INFO("Info", Icons.Filled.Info),
    SETTINGS("Ajustes", Icons.Filled.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        IconStore.init(applicationContext)
        setContent {
            FinancasTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val st by vm.state.collectAsState()
    if (!st.loaded) return

    if (!st.data.configurado) {
        InicioScreen(st.data.perfil, vm::setPerfil, vm::concluirInicio, vm::importar)
        return
    }

    var tabName by rememberSaveable { mutableStateOf(Tab.SUMMARY.name) }
    val tab = Tab.valueOf(tabName)
    var infoSub by rememberSaveable { mutableIntStateOf(0) }
    var editConta by remember { mutableStateOf<Pair<Conta, Boolean>?>(null) }
    // lançamento em edição, se é novo, e o mês da ocorrência tocada (para os que repetem)
    var editLanc by remember { mutableStateOf<Triple<Lancamento, Boolean, YearMonth?>?>(null) }
    // Uma ocorrência de lançamento que repete é uma cópia: edita sempre o original.
    val abrirLanc: (Lancamento) -> Unit = { l ->
        val orig = st.data.lancamentos.firstOrNull { it.id == l.id } ?: l
        editLanc = Triple(orig, false, YearMonth.from(l.quando))
    }
    val snackbar = remember { SnackbarHostState() }
    var editCartao by remember { mutableStateOf<Pair<Cartao, Boolean>?>(null) }

    LaunchedEffect(st.message) {
        st.message?.let {
            snackbar.showSnackbar(it)
            vm.dismissMessage()
        }
    }

    val d = st.data
    editConta?.let { (c, novo) ->
        ContaDialog(
            inicial = c, novo = novo,
            pagamentos = Pagamentos.doMes(d.perfil, YearMonth.now()).map { it.titulo },
            origens = d.contas.map { it.origem }.filter { it.isNotBlank() }.distinct().sorted(),
            onSave = { vm.salvarConta(it); editConta = null },
            onDelete = { vm.excluirConta(c.id); editConta = null },
            onDismiss = { editConta = null },
        )
    }
    editCartao?.let { (c, novo) ->
        CartaoDialog(
            inicial = c, novo = novo,
            nomesUsados = st.data.cartoes.map { it.nome },
            onSave = { vm.salvarCartao(it); editCartao = null },
            onDelete = { vm.excluirCartao(c.id); editCartao = null },
            onDismiss = { editCartao = null },
        )
    }
    editLanc?.let { (l, novo, mes) ->
        LancamentoDialog(
            inicial = l, novo = novo, mes = mes,
            valorHoraPadrao = Salario.valorHora(d.perfil),
            cartoes = d.cartoes,
            proximoSalario = { Pagamentos.proximoSalario(d.perfil, it) },
            sugestoesConta = (d.lancamentos.map { it.conta } + d.contas.map { it.origem })
                .filter { it.isNotBlank() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key },
            onSave = { vm.salvarLancamentos(it); editLanc = null },
            onDelete = { vm.excluirLancamento(l.id); editLanc = null },
            onDeleteGrupo = { vm.excluirGrupo(l.grupo); editLanc = null },
            onPularMes = { mes?.let { vm.pularMes(l.id, it) }; editLanc = null },
            onEncerrar = { mes?.let { vm.encerrarEm(l.id, it) }; editLanc = null },
            onDismiss = { editLanc = null },
        )
    }

    val subtitle = when (d.perfil.tipo) {
        TipoTrabalho.CLT -> "CLT • líquido " + brl(Salario.clt(d.perfil.clt).liquido)
        TipoTrabalho.AUTONOMO -> "Autônomo • média " + brl(Salario.autonomo(d.perfil.autonomo).liquido) + "/mês"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Minhas Finanças", fontWeight = FontWeight.SemiBold)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            when {
                tab == Tab.SUMMARY || tab == Tab.LEDGER -> FloatingActionButton(onClick = { editLanc = Triple(novoLancamento(st.month), true, null) }) {
                    Icon(Icons.Filled.Add, "Novo lançamento")
                }
                tab == Tab.INFO && infoSub == 1 -> FloatingActionButton(onClick = { editConta = Conta(inicio = st.month) to true }) {
                    Icon(Icons.Filled.Add, "Nova conta")
                }
                else -> {}
            }
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tabName = t.name },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.SUMMARY -> ResumoScreen(
                    st,
                    onPeriod = vm::selectPeriod,
                    onTogglePago = vm::alternarPago,
                    onEditConta = { editConta = it to false },
                    onEditLancamento = abrirLanc,
                    onAbrirInfo = { tabName = Tab.INFO.name; infoSub = 0 },
                    onRecalcular = vm::recalcularMes,
                )
                Tab.LEDGER -> LancamentosScreen(st, onCategoryFilter = vm::setCategoryFilter, onEdit = abrirLanc, onEditCartao = { editCartao = (it ?: Cartao()) to (it == null) })
                Tab.INFO -> InfoScreen(st, infoSub, { infoSub = it }, vm::setPerfil, { editConta = it to false }) {
                    PlanilhaScreen(
                        cfg = st.data.planilha, enviando = st.enviando,
                        onGarantirToken = vm::garantirToken, onUrl = vm::setPlanilhaUrl, onTestar = vm::testarPlanilha,
                        onEnviar = vm::enviarAgora, onDesconectar = vm::desconectarPlanilha, onAviso = vm::aviso,
                        onGoogleToken = vm::googleAutorizado, onGoogleErro = vm::erroGoogle, onDesconectarGoogle = vm::desconectarGoogle,
                    )
                }
                Tab.SETTINGS -> AjustesScreen(st, vm::exportar, vm::importar, vm::apagarTudo)
            }
        }
    }
}
