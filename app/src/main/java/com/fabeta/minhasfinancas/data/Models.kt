package com.fabeta.minhasfinancas.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

fun novoId(): String = UUID.randomUUID().toString().substring(0, 12)

enum class Kind { INCOME, EXPENSE }

enum class TipoTrabalho(val label: String) { CLT("CLT (carteira)"), AUTONOMO("Autônomo") }

enum class Frequencia(val label: String, val unidade: String) {
    DIARIO("Diário", "dia"),
    SEMANAL("Semanal", "semana"),
    QUINZENAL("Quinzenal", "quinzena"),
    MENSAL("Mensal", "mês"),
}

enum class ContribuicaoInss(val label: String) {
    NENHUMA("Não contribuo"),
    MEI("MEI (DAS • 5% do mínimo)"),
    SIMPLIFICADO("Plano simplificado (11% do mínimo)"),
    INDIVIDUAL("Contribuinte individual (20%)"),
}

data class ItemValor(val nome: String = "", val valor: Double = 0.0)

data class PerfilClt(
    val bruto: Double = 0.0,
    val jornada: Double = 220.0,
    val he50: Double = 0.0,
    val he100: Double = 0.0,
    val horasNoturnas: Double = 0.0,
    val pctNoturno: Double = 20.0,
    val insalubridade: Int = 0, // 0, 10, 20 ou 40 (% do salário mínimo)
    val periculosidade: Boolean = false,
    val comissao: Double = 0.0,
    val outrosAdicionais: List<ItemValor> = emptyList(),
    val dependentes: Int = 0,
    val pensao: Double = 0.0,
    val valeTransporte: Boolean = false,
    val outrosDescontos: List<ItemValor> = emptyList(),
    val diaPagamento: Int = 5,
    val adiantamento: Boolean = false,
    val diaAdiantamento: Int = 20,
    val pctAdiantamento: Double = 40.0,
    val adiantamentoPorValor: Boolean = false, // true = valor fixo em reais
    val valorAdiantamento: Double = 0.0,
)

data class PerfilAutonomo(
    val valor: Double = 0.0,
    val frequencia: Frequencia = Frequencia.DIARIO,
    val diasPorSemana: Int = 5,
    val diaSemanaPagamento: Int = 5, // 1 = segunda ... 7 = domingo (semanal)
    val diaPagamento: Int = 5, // mensal
    val dia1Quinzena: Int = 15, // quinzenal
    val dia2Quinzena: Int = 30,
    val inss: ContribuicaoInss = ContribuicaoInss.NENHUMA,
    val custosMensais: Double = 0.0,
)

data class Perfil(
    val tipo: TipoTrabalho = TipoTrabalho.CLT,
    val clt: PerfilClt = PerfilClt(),
    val autonomo: PerfilAutonomo = PerfilAutonomo(),
)

enum class TipoConta(val label: String) {
    FIXA("Todo mês"),
    PARCELADA("Parcelada"),
    UNICA("Só uma vez"),
}

/** Conta que entra no planejamento de cada pagamento (o que antes vinha da planilha). */
data class Conta(
    val id: String = novoId(),
    val nome: String = "",
    val valor: Double = 0.0,
    val tipo: TipoConta = TipoConta.FIXA,
    val inicio: YearMonth = YearMonth.now(), // mês da 1ª parcela / do pagamento único / de quando começou
    val parcelas: Int = 1,
    val bloco: Int = 0, // qual pagamento do mês paga esta conta (0 = primeiro)
    val origem: String = "", // cartão ou forma de pagamento, ex.: "Nubank"
    val categoria: String = "",
    val pagos: Set<String> = emptySet(), // meses marcados como pagos ("2026-12")
) {
    /** Número da parcela no mês (1 = primeira), ou null se não há parcela nesse mês. */
    fun parcelaEm(ym: YearMonth): Int? {
        val k = (ym.year - inicio.year) * 12 + (ym.monthValue - inicio.monthValue) + 1
        return when (tipo) {
            TipoConta.FIXA -> if (k >= 1) k else null
            TipoConta.UNICA -> if (k == 1) 1 else null
            TipoConta.PARCELADA -> if (k in 1..parcelas) k else null
        }
    }

    fun valorEm(ym: YearMonth): Double? = parcelaEm(ym)?.let { valor }
    fun ultimoMes(): YearMonth? = when (tipo) {
        TipoConta.FIXA -> null
        TipoConta.UNICA -> inicio
        TipoConta.PARCELADA -> inicio.plusMonths((parcelas - 1).toLong())
    }

    fun pagoEm(ym: YearMonth) = ym.toString() in pagos
}

/** Lançamento avulso do dia a dia (gasto ou receita). */
data class Lancamento(
    val id: String = novoId(),
    val data: LocalDate = LocalDate.now(),
    val descricao: String = "",
    val categoria: String = "",
    val conta: String = "",
    val valor: Double = 0.0,
    val kind: Kind = Kind.EXPENSE,
    val vencimento: LocalDate? = null, // quando vence (conta para o mês e a quinzena); null = na data
    val parcela: Int = 1,
    val parcelas: Int = 1,
    val grupo: String = "", // mesmo valor em todas as parcelas de uma compra
    val recorrente: Boolean = false, // repete todo mês a partir de `quando`
    val fim: YearMonth? = null, // último mês da repetição (null = sem data final)
    val pulados: Set<String> = emptySet(), // meses em que não acontece ("2027-03")
    val minutosExtras: Int = 0, // horas extras trabalhadas no dia (em minutos)
    val pctExtra: Double = 0.0, // adicional pago sobre a hora (50 = 50%)
    val valorHora: Double = 0.0, // valor da hora normal usado no cálculo
) {
    val horaExtra: Boolean get() = minutosExtras > 0
    /** Data que vale para o planejamento: o vencimento, ou a data do lançamento. */
    val quando: LocalDate get() = vencimento ?: data
    val parcelado: Boolean get() = parcelas > 1
    val inicioMes: YearMonth get() = YearMonth.from(quando)

    /** Número da repetição no mês (1 = primeiro mês). */
    fun repeticaoEm(ym: YearMonth): Int = (ym.year - inicioMes.year) * 12 + ym.monthValue - inicioMes.monthValue + 1
    val totalRepeticoes: Int? get() = fim?.let { repeticaoEm(it) }

    /** Como o lançamento aparece num mês (para os que repetem, uma cópia com a data daquele mês), ou null. */
    fun em(ym: YearMonth): Lancamento? {
        if (!recorrente) return if (inicioMes == ym) this else null
        if (ym < inicioMes || (fim != null && ym > fim) || ym.toString() in pulados) return null
        val dia = ym.atDay(quando.dayOfMonth.coerceAtMost(ym.lengthOfMonth()))
        return copy(vencimento = if (vencimento != null) dia else null, data = if (vencimento != null) data else dia)
    }
    val titulo: String get() = descricao.ifBlank { if (horaExtra) "Horas extras" else null } ?: descricao.ifBlank { categoria.ifBlank { if (kind == Kind.INCOME) "Receita" else "Despesa" } }
}

/** Cartão de crédito: as compras "pagas com" ele (pelo nome) usam o limite até vencerem. */
data class Cartao(
    val id: String = novoId(),
    val nome: String = "",
    val limite: Double = 0.0, // 0 = não informado
    val diaFechamento: Int = 0, // 0 = não informado
    val diaVencimento: Int = 0,
) {
    fun eh(nomeConta: String) = nomeConta.trim().equals(nome.trim(), ignoreCase = true) && nome.isNotBlank()

    /** Vencimento da fatura em que cai uma compra feita em `compra`, ou null se o dia não foi informado. */
    fun vencimentoDaCompra(compra: LocalDate): LocalDate? {
        if (diaVencimento !in 1..31) return null
        val ym = YearMonth.from(compra)
        if (diaFechamento !in 1..31) {
            // Sem fechamento: vence no próximo dia de vencimento a partir da compra.
            val v = ym.atDay(diaVencimento.coerceAtMost(ym.lengthOfMonth()))
            return if (!v.isBefore(compra)) v else ym.plusMonths(1).let { it.atDay(diaVencimento.coerceAtMost(it.lengthOfMonth())) }
        }
        val fechaEm = if (compra.dayOfMonth <= diaFechamento.coerceAtMost(ym.lengthOfMonth())) ym else ym.plusMonths(1)
        val venceEm = if (diaVencimento > diaFechamento) fechaEm else fechaEm.plusMonths(1)
        return venceEm.atDay(diaVencimento.coerceAtMost(venceEm.lengthOfMonth()))
    }
}

data class AppData(
    val perfil: Perfil = Perfil(),
    val contas: List<Conta> = emptyList(),
    val lancamentos: List<Lancamento> = emptyList(),
    val configurado: Boolean = false,
    val cartoes: List<Cartao> = emptyList(),
    val planilha: PlanilhaConfig = PlanilhaConfig(),
    val instaladoEm: YearMonth? = null, // mês em que o app começou a ser usado
    val historico: List<MesRegistrado> = emptyList(), // meses que já terminaram, como estavam
) {
    /** Lançamentos do mês, incluindo os que se repetem. */
    fun lancamentosDoMes(ym: YearMonth): List<Lancamento> = lancamentos.mapNotNull { it.em(ym) }
}

// ------------------------------------------------------------------ JSON

private fun JSONObject.d(k: String, def: Double = 0.0) = optDouble(k, def).let { if (it.isNaN()) def else it }
private inline fun <reified E : Enum<E>> JSONObject.e(k: String, def: E): E =
    runCatching { enumValueOf<E>(optString(k)) }.getOrDefault(def)

private fun itens(l: List<ItemValor>) = JSONArray().apply { l.forEach { put(JSONObject().put("nome", it.nome).put("valor", it.valor)) } }
private fun itens(a: JSONArray?): List<ItemValor> =
    if (a == null) emptyList() else (0 until a.length()).map { a.getJSONObject(it).let { o -> ItemValor(o.optString("nome"), o.d("valor")) } }

object Json {
    fun toJson(d: AppData): String {
        val c = d.perfil.clt
        val a = d.perfil.autonomo
        return JSONObject().apply {
            put("app", "minhas-financas")
            put("versao", 1)
            put("configurado", d.configurado)
            put("perfil", JSONObject().apply {
                put("tipo", d.perfil.tipo.name)
                put("clt", JSONObject().apply {
                    put("bruto", c.bruto); put("jornada", c.jornada); put("he50", c.he50); put("he100", c.he100)
                    put("horasNoturnas", c.horasNoturnas); put("pctNoturno", c.pctNoturno)
                    put("insalubridade", c.insalubridade); put("periculosidade", c.periculosidade)
                    put("comissao", c.comissao); put("outrosAdicionais", itens(c.outrosAdicionais))
                    put("dependentes", c.dependentes); put("pensao", c.pensao); put("valeTransporte", c.valeTransporte)
                    put("outrosDescontos", itens(c.outrosDescontos)); put("diaPagamento", c.diaPagamento)
                    put("adiantamento", c.adiantamento); put("diaAdiantamento", c.diaAdiantamento)
                    put("pctAdiantamento", c.pctAdiantamento)
                    put("adiantamentoPorValor", c.adiantamentoPorValor); put("valorAdiantamento", c.valorAdiantamento)
                })
                put("autonomo", JSONObject().apply {
                    put("valor", a.valor); put("frequencia", a.frequencia.name); put("diasPorSemana", a.diasPorSemana)
                    put("diaSemanaPagamento", a.diaSemanaPagamento); put("diaPagamento", a.diaPagamento)
                    put("dia1Quinzena", a.dia1Quinzena); put("dia2Quinzena", a.dia2Quinzena)
                    put("inss", a.inss.name); put("custosMensais", a.custosMensais)
                })
            })
            put("contas", JSONArray().apply {
                d.contas.forEach { k ->
                    put(JSONObject().apply {
                        put("id", k.id); put("nome", k.nome); put("valor", k.valor); put("tipo", k.tipo.name)
                        put("inicio", k.inicio.toString()); put("parcelas", k.parcelas); put("bloco", k.bloco)
                        put("origem", k.origem); put("categoria", k.categoria); put("pagos", JSONArray(k.pagos.toList()))
                    })
                }
            })
            put("cartoes", JSONArray().apply {
                d.cartoes.forEach { c ->
                    put(JSONObject().put("id", c.id).put("nome", c.nome).put("limite", c.limite)
                        .put("diaFechamento", c.diaFechamento).put("diaVencimento", c.diaVencimento))
                }
            })
            d.instaladoEm?.let { put("instaladoEm", it.toString()) }
            put("historico", Historico.toJson(d.historico))
            put("planilha", JSONObject().apply {
                put("url", d.planilha.url); put("token", d.planilha.token); put("ultimoEnvio", d.planilha.ultimoEnvio)
                put("erro", d.planilha.erro); put("pendente", d.planilha.pendente)
                put("modo", d.planilha.modo); put("planilhaId", d.planilha.planilhaId); put("planilhaUrl", d.planilha.planilhaUrl)
                put("abasGoogle", JSONArray(d.planilha.abasGoogle))
            })
            put("lancamentos", JSONArray().apply {
                d.lancamentos.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id); put("data", l.data.toString()); put("descricao", l.descricao)
                        put("categoria", l.categoria); put("conta", l.conta); put("valor", l.valor); put("kind", l.kind.name)
                        l.vencimento?.let { put("vencimento", it.toString()) }
                        put("parcela", l.parcela); put("parcelas", l.parcelas); put("grupo", l.grupo)
                        put("recorrente", l.recorrente); l.fim?.let { put("fim", it.toString()) }
                        put("pulados", JSONArray(l.pulados.toList()))
                        put("minutosExtras", l.minutosExtras); put("pctExtra", l.pctExtra); put("valorHora", l.valorHora)
                    })
                }
            })
        }.toString()
    }

    fun fromJson(s: String): AppData {
        val o = JSONObject(s)
        val p = o.optJSONObject("perfil") ?: JSONObject()
        val c = p.optJSONObject("clt") ?: JSONObject()
        val a = p.optJSONObject("autonomo") ?: JSONObject()
        val dc = PerfilClt()
        val da = PerfilAutonomo()
        val perfil = Perfil(
            tipo = p.e("tipo", TipoTrabalho.CLT),
            clt = PerfilClt(
                bruto = c.d("bruto"), jornada = c.d("jornada", dc.jornada), he50 = c.d("he50"), he100 = c.d("he100"),
                horasNoturnas = c.d("horasNoturnas"), pctNoturno = c.d("pctNoturno", dc.pctNoturno),
                insalubridade = c.optInt("insalubridade", 0), periculosidade = c.optBoolean("periculosidade"),
                comissao = c.d("comissao"), outrosAdicionais = itens(c.optJSONArray("outrosAdicionais")),
                dependentes = c.optInt("dependentes", 0), pensao = c.d("pensao"),
                valeTransporte = c.optBoolean("valeTransporte"), outrosDescontos = itens(c.optJSONArray("outrosDescontos")),
                diaPagamento = c.optInt("diaPagamento", dc.diaPagamento), adiantamento = c.optBoolean("adiantamento"),
                diaAdiantamento = c.optInt("diaAdiantamento", dc.diaAdiantamento),
                pctAdiantamento = c.d("pctAdiantamento", dc.pctAdiantamento),
                adiantamentoPorValor = c.optBoolean("adiantamentoPorValor"), valorAdiantamento = c.d("valorAdiantamento"),
            ),
            autonomo = PerfilAutonomo(
                valor = a.d("valor"), frequencia = a.e("frequencia", da.frequencia),
                diasPorSemana = a.optInt("diasPorSemana", da.diasPorSemana),
                diaSemanaPagamento = a.optInt("diaSemanaPagamento", da.diaSemanaPagamento),
                diaPagamento = a.optInt("diaPagamento", da.diaPagamento),
                dia1Quinzena = a.optInt("dia1Quinzena", da.dia1Quinzena), dia2Quinzena = a.optInt("dia2Quinzena", da.dia2Quinzena),
                inss = a.e("inss", da.inss), custosMensais = a.d("custosMensais"),
            ),
        )
        val contas = o.optJSONArray("contas")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                runCatching {
                    val k = arr.getJSONObject(i)
                    val pg = k.optJSONArray("pagos")
                    Conta(
                        id = k.optString("id").ifBlank { novoId() }, nome = k.optString("nome"), valor = k.d("valor"),
                        tipo = k.e("tipo", TipoConta.FIXA), inicio = YearMonth.parse(k.optString("inicio")),
                        parcelas = k.optInt("parcelas", 1).coerceAtLeast(1), bloco = k.optInt("bloco", 0),
                        origem = k.optString("origem"), categoria = k.optString("categoria"),
                        pagos = if (pg == null) emptySet() else (0 until pg.length()).map { pg.getString(it) }.toSet(),
                    )
                }.getOrNull()
            }
        } ?: emptyList()
        val lanc = o.optJSONArray("lancamentos")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                runCatching {
                    val l = arr.getJSONObject(i)
                    Lancamento(
                        id = l.optString("id").ifBlank { novoId() }, data = LocalDate.parse(l.optString("data")),
                        descricao = l.optString("descricao"), categoria = l.optString("categoria"),
                        conta = l.optString("conta"), valor = l.d("valor"), kind = l.e("kind", Kind.EXPENSE),
                        vencimento = l.optString("vencimento").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) },
                        parcela = l.optInt("parcela", 1), parcelas = l.optInt("parcelas", 1).coerceAtLeast(1),
                        grupo = l.optString("grupo"),
                        recorrente = l.optBoolean("recorrente"),
                        fim = l.optString("fim").takeIf { it.isNotBlank() }?.let { YearMonth.parse(it) },
                        pulados = l.optJSONArray("pulados")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
                        minutosExtras = l.optInt("minutosExtras", 0), pctExtra = l.d("pctExtra"), valorHora = l.d("valorHora"),
                    )
                }.getOrNull()
            }
        } ?: emptyList()
        val cartoes = o.optJSONArray("cartoes")?.let { arr ->
            (0 until arr.length()).map { i ->
                val c = arr.getJSONObject(i)
                Cartao(c.optString("id").ifBlank { novoId() }, c.optString("nome"), c.d("limite"), c.optInt("diaFechamento"), c.optInt("diaVencimento"))
            }
        } ?: emptyList()
        val pl = o.optJSONObject("planilha")
        val planilha = if (pl == null) PlanilhaConfig() else PlanilhaConfig(
            pl.optString("url"), pl.optString("token"), pl.optString("ultimoEnvio"), pl.optString("erro"), pl.optBoolean("pendente"),
            pl.optString("modo"), pl.optString("planilhaId"), pl.optString("planilhaUrl"),
            pl.optJSONArray("abasGoogle")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
        )
        return AppData(
            perfil, contas, lanc, o.optBoolean("configurado", contas.isNotEmpty() || lanc.isNotEmpty()), cartoes, planilha,
            instaladoEm = o.optString("instaladoEm").takeIf { it.isNotBlank() }?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
            historico = Historico.fromJson(o.optJSONArray("historico")),
        )
    }
}

/**
 * Gera as parcelas de uma compra. `total` = valor da compra (dividido entre as parcelas) ou null
 * quando `base.valor` já é o valor de cada parcela. Com `diaVencimento`, a 1ª parcela vence nesse dia
 * no mês da compra (ou no mês seguinte, se o dia já passou) e as outras nos meses seguintes.
 */
fun gerarParcelas(base: Lancamento, n: Int, total: Double?, diaVencimento: Int?, primeiroVencimento: LocalDate? = null): List<Lancamento> {
    val qtd = n.coerceAtLeast(1)
    val porParcela = if (total != null) Math.floor(total / qtd * 100) / 100 else base.valor
    val ultima = if (total != null) Math.round((total - porParcela * (qtd - 1)) * 100) / 100.0 else base.valor
    val grupo = if (qtd > 1) novoId() else ""
    val primeiro: YearMonth? = diaVencimento?.let {
        val ym = YearMonth.from(base.data)
        if (it >= base.data.dayOfMonth) ym else ym.plusMonths(1)
    }
    return (0 until qtd).map { k ->
        val venc = when {
            primeiroVencimento != null -> YearMonth.from(primeiroVencimento).plusMonths(k.toLong())
                .let { ym -> ym.atDay(primeiroVencimento.dayOfMonth.coerceAtMost(ym.lengthOfMonth())) }
            primeiro != null -> primeiro.plusMonths(k.toLong()).let { ym -> ym.atDay(diaVencimento!!.coerceAtMost(ym.lengthOfMonth())) }
            qtd > 1 -> base.data.plusMonths(k.toLong())
            else -> null
        }
        base.copy(
            id = if (k == 0 && qtd == 1) base.id else novoId(),
            valor = if (k == qtd - 1) ultima else porParcela,
            vencimento = venc, parcela = k + 1, parcelas = qtd, grupo = grupo,
        )
    }
}

/** Cria um lançamento que se repete todo mês (por `meses` meses, ou sem fim se null). */
fun gerarRecorrente(base: Lancamento, meses: Int?, diaVencimento: Int?): Lancamento {
    val primeiro = gerarParcelas(base.copy(recorrente = false, fim = null), 1, null, diaVencimento).first()
    val inicio = YearMonth.from(primeiro.quando)
    return primeiro.copy(
        recorrente = true,
        fim = meses?.let { inicio.plusMonths((it.coerceAtLeast(1) - 1).toLong()) },
        parcela = 1, parcelas = 1, grupo = "",
    )
}

fun horasTexto(minutos: Int): String = "%dh%02d".format(minutos / 60, minutos % 60)

/** Valor bruto das horas extras: horas × valor da hora × (1 + adicional). */
fun valorHorasExtras(minutos: Int, valorHora: Double, pct: Double): Double =
    Math.round(minutos / 60.0 * valorHora * (1 + pct / 100.0) * 100) / 100.0
