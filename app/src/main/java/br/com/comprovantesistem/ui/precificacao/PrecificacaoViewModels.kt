package br.com.comprovantesistem.ui.precificacao

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.ParametrosPrecificacaoEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.repository.GastosRepository
import br.com.comprovantesistem.data.repository.ParametrosPrecificacaoRepository
import br.com.comprovantesistem.data.repository.ProdutoRepository
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.precificacao.AnaliseProduto
import br.com.comprovantesistem.domain.precificacao.EntradaPreco
import br.com.comprovantesistem.domain.precificacao.Precificacao
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Premissas editáveis desta simulação (texto, como digitado). Começam iguais aos parâmetros da loja. */
data class PremissasTexto(
    val custo: String = "",
    val embalagem: String = "",
    val taxaFixa: String = "",
    val impostos: String = "",
    val comissao: String = "",
    val taxaPagamento: String = "",
)

data class EstadoPrecificacao(
    val produto: ProdutoEntity? = null,
    val premissas: PremissasTexto = PremissasTexto(),
    val margem: String = "",
    val precoDesejado: String = "",
    val precosCenario: String = "30, 35, 40, 45",
    val qtdCenario: String = "10",
    val parametros: ParametrosPrecificacaoEntity? = null,
    val fixasMensaisCent: Long = 0,
    val fixasOrigem: String = "",
    val fixaPorUnidadeCent: Long = 0,
    val analise: AnaliseProduto? = null,
    val erro: String? = null,
)

@HiltViewModel
class PrecificacaoViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val produtosRepo: ProdutoRepository,
    private val parametrosRepo: ParametrosPrecificacaoRepository,
    private val gastos: GastosRepository,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoPrecificacao())
    val estado: StateFlow<EstadoPrecificacao> = _estado.asStateFlow()
    val termo = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val produtos: StateFlow<List<ProdutoEntity>> = termo
        .flatMapLatest { produtosRepo.buscar(it.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val p = parametrosRepo.atual().first()
            val fixasMes = gastos.fixasDoMes(YearMonth.from(br.com.comprovantesistem.domain.Datas.hoje()))
            val fixas = p.fixasMensaisCent ?: fixasMes
            _estado.update {
                it.copy(
                    parametros = p,
                    margem = Numeros.basisPointsParaCampo(p.margemDesejadaBp),
                    fixasMensaisCent = fixas,
                    fixasOrigem = if (p.fixasMensaisCent != null) "informadas em Parâmetros" else "gastos fixos lançados neste mês",
                    fixaPorUnidadeCent = Precificacao.fixaPorUnidade(fixas, p.volumePrevistoMilli),
                ).recalculado()
            }
            savedStateHandle.get<String>("id")?.let { id -> produtosRepo.obter(id)?.let { escolher(it) } }
        }
    }

    fun escolher(p: ProdutoEntity) {
        _estado.update { e ->
            val par = e.parametros
            e.copy(
                produto = p,
                premissas = PremissasTexto(
                    custo = Dinheiro.paraCampo(p.custoCent),
                    embalagem = Dinheiro.paraCampo(par?.embalagemCent ?: 0),
                    taxaFixa = Dinheiro.paraCampo(par?.taxaFixaCent ?: 0),
                    impostos = Numeros.basisPointsParaCampo(par?.impostosBp ?: 0),
                    comissao = Numeros.basisPointsParaCampo(par?.comissaoBp ?: 0),
                    taxaPagamento = Numeros.basisPointsParaCampo(par?.taxaPagamentoBp ?: 0),
                ),
                precoDesejado = "",
            ).recalculado()
        }
    }

    fun alterar(bloco: (EstadoPrecificacao) -> EstadoPrecificacao) = _estado.update { bloco(it).recalculado() }

    private fun dinheiro(t: String): Long? = if (t.isBlank()) 0L else Dinheiro.paraCentavos(t)
    private fun percentual(t: String): Long? = if (t.isBlank()) 0L else Numeros.paraBasisPoints(t)

    private fun EstadoPrecificacao.recalculado(): EstadoPrecificacao {
        val prod = produto ?: return copy(analise = null, erro = null)
        val custo = dinheiro(premissas.custo); val emb = dinheiro(premissas.embalagem); val taxaFixa = dinheiro(premissas.taxaFixa)
        val imp = percentual(premissas.impostos); val com = percentual(premissas.comissao); val tp = percentual(premissas.taxaPagamento)
        val margem = percentual(margem)
        if (listOf(custo, emb, taxaFixa, imp, com, tp, margem).any { it == null }) return copy(analise = null, erro = "Confira os valores digitados.")
        if (imp!! + com!! + tp!! >= 10_000) return copy(analise = null, erro = "Impostos, comissão e taxas somam 100% ou mais do preço.")
        val desejado = if (precoDesejado.isBlank()) null else Dinheiro.paraCentavos(precoDesejado)
        if (precoDesejado.isNotBlank() && desejado == null) return copy(analise = null, erro = "Preço desejado inválido.")
        val precos = precosCenario.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.map { Dinheiro.paraCentavos(it) }
        if (precos.any { it == null }) return copy(analise = null, erro = "Confira a lista de preços da simulação (ex.: 30, 35, 40).")
        val qtd = Numeros.paraMilli(qtdCenario)?.takeIf { it > 0 } ?: return copy(analise = null, erro = "Quantidade da simulação inválida.")
        val entrada = EntradaPreco(custo!!, emb!!, taxaFixa!!, imp, com, tp, fixaPorUnidadeCent)
        return copy(
            erro = null,
            analise = Precificacao.analisar(entrada, fixasMensaisCent, margem!!, prod.precoCent, desejado, precos.filterNotNull(), qtd),
        )
    }
}

@HiltViewModel
class ParametrosPrecificacaoViewModel @Inject constructor(
    private val repo: ParametrosPrecificacaoRepository,
    private val gastos: GastosRepository,
) : ViewModel() {
    data class Estado(
        val impostos: String = "", val comissao: String = "", val taxaPagamento: String = "",
        val taxaFixa: String = "", val embalagem: String = "", val margem: String = "",
        val volume: String = "", val fixas: String = "", val fixasDoMesCent: Long = 0,
        val erro: String? = null, val salvo: Boolean = false,
    )

    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            val p = repo.atual().first()
            _estado.value = Estado(
                impostos = Numeros.basisPointsParaCampo(p.impostosBp),
                comissao = Numeros.basisPointsParaCampo(p.comissaoBp),
                taxaPagamento = Numeros.basisPointsParaCampo(p.taxaPagamentoBp),
                taxaFixa = Dinheiro.paraCampo(p.taxaFixaCent),
                embalagem = Dinheiro.paraCampo(p.embalagemCent),
                margem = Numeros.basisPointsParaCampo(p.margemDesejadaBp),
                volume = Numeros.milliParaCampo(p.volumePrevistoMilli),
                fixas = p.fixasMensaisCent?.let { Dinheiro.paraCampo(it) }.orEmpty(),
                fixasDoMesCent = gastos.fixasDoMes(YearMonth.from(br.com.comprovantesistem.domain.Datas.hoje())),
            )
        }
    }

    fun alterar(bloco: (Estado) -> Estado) = _estado.update { bloco(it).copy(erro = null) }

    fun salvar() {
        val e = _estado.value
        fun din(t: String) = if (t.isBlank()) 0L else Dinheiro.paraCentavos(t)
        fun pct(t: String) = if (t.isBlank()) 0L else Numeros.paraBasisPoints(t)
        val fixas = if (e.fixas.isBlank()) null else Dinheiro.paraCentavos(e.fixas)
        val vols = if (e.volume.isBlank()) 0L else Numeros.paraMilli(e.volume)
        val valores = listOf(din(e.taxaFixa), din(e.embalagem), pct(e.impostos), pct(e.comissao), pct(e.taxaPagamento), pct(e.margem), vols)
        if (valores.any { it == null } || (e.fixas.isNotBlank() && fixas == null)) {
            _estado.update { it.copy(erro = "Confira os valores digitados.") }
            return
        }
        viewModelScope.launch {
            val erro = repo.salvar(
                ParametrosPrecificacaoEntity(
                    impostosBp = pct(e.impostos)!!, comissaoBp = pct(e.comissao)!!, taxaPagamentoBp = pct(e.taxaPagamento)!!,
                    taxaFixaCent = din(e.taxaFixa)!!, embalagemCent = din(e.embalagem)!!, margemDesejadaBp = pct(e.margem)!!,
                    volumePrevistoMilli = vols!!, fixasMensaisCent = fixas, atualizadoEm = "",
                ),
            )
            _estado.update { it.copy(erro = erro, salvo = erro == null) }
        }
    }
}
