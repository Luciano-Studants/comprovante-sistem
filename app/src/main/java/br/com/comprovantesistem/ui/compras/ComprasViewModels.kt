package br.com.comprovantesistem.ui.compras

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.CompraEntity
import br.com.comprovantesistem.data.local.entity.CompraItemEntity
import br.com.comprovantesistem.data.local.entity.CustoProdutoHistoricoEntity
import br.com.comprovantesistem.data.local.entity.FornecedorEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.repository.CompraParaSalvar
import br.com.comprovantesistem.data.repository.CompraRepository
import br.com.comprovantesistem.data.repository.GastosRepository
import br.com.comprovantesistem.data.repository.ItemCompraParaSalvar
import br.com.comprovantesistem.data.repository.ProdutoRepository
import br.com.comprovantesistem.data.repository.ResultadoCompra
import br.com.comprovantesistem.data.repository.VariacaoProduto
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.compras.CalculoCompra
import br.com.comprovantesistem.domain.compras.CompraCalculada
import br.com.comprovantesistem.domain.compras.CriterioRateio
import br.com.comprovantesistem.domain.compras.CustoMedio
import br.com.comprovantesistem.domain.compras.ItemCompraEntrada
import br.com.comprovantesistem.domain.compras.VariacaoCusto
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LinhaCompra(val compra: CompraEntity, val fornecedor: String?)

data class ItemDetalheCompra(val produto: String, val item: CompraItemEntity)

data class DetalheCompra(val compra: CompraEntity, val fornecedor: String?, val itens: List<ItemDetalheCompra>)

@HiltViewModel
class ComprasViewModel @Inject constructor(
    private val repo: CompraRepository,
    gastos: GastosRepository,
    private val produtos: ProdutoRepository,
) : ViewModel() {
    val compras: StateFlow<List<LinhaCompra>> = combine(repo.listar(), gastos.fornecedores()) { cs, fs ->
        val nomes = fs.associate { it.id to it.nome }
        cs.map { LinhaCompra(it, it.fornecedorId?.let { id -> nomes[id] }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val detalhe = MutableStateFlow<DetalheCompra?>(null)
    val mensagem = MutableStateFlow<String?>(null)

    fun abrir(linha: LinhaCompra) {
        viewModelScope.launch {
            val itens = repo.itens(linha.compra.id).map { ItemDetalheCompra(produtos.obter(it.produtoId)?.nomeCompleto() ?: "—", it) }
            detalhe.value = DetalheCompra(linha.compra, linha.fornecedor, itens)
        }
    }

    fun fechar() { detalhe.value = null }

    fun cancelar(id: String) {
        viewModelScope.launch {
            mensagem.value = repo.cancelar(id) ?: "Compra cancelada; o custo dos produtos foi recalculado."
            detalhe.value = null
        }
    }
}

data class ItemForm(val produtoId: String, val nome: String, val qtdMilli: Long, val precoCent: Long, val descontoCent: Long)

data class CompraForm(
    val fornecedorId: String? = null,
    val data: String = Datas.formatar(Datas.hoje()),
    val frete: String = "",
    val seguro: String = "",
    val outros: String = "",
    val descontoGeral: String = "",
    val criterio: CriterioRateio = CriterioRateio.VALOR,
    val lancarGasto: String? = null,
    val observacoes: String = "",
    val itens: List<ItemForm> = emptyList(),
)

data class EstadoCompraForm(
    val form: CompraForm = CompraForm(),
    val previa: CompraCalculada? = null,
    val erro: String? = null,
    val salvo: Boolean = false,
    val variacoes: List<VariacaoProduto> = emptyList(),
    /** true quando está corrigindo uma compra já salva. */
    val corrigindo: Boolean = false,
)

@HiltViewModel
class CompraFormViewModel @Inject constructor(
    private val repo: CompraRepository,
    private val gastos: GastosRepository,
    private val produtosRepo: ProdutoRepository,
    estadoSalvo: SavedStateHandle,
) : ViewModel() {
    private val idCorrigido: String? = estadoSalvo.get<String>("corrigir")?.takeIf { it.isNotBlank() }
    private val _estado = MutableStateFlow(EstadoCompraForm(corrigindo = idCorrigido != null))

    init {
        idCorrigido?.let { id ->
            viewModelScope.launch {
                val c = repo.obter(id) ?: return@launch
                val itens = repo.itens(id).map { i ->
                    ItemForm(i.produtoId, produtosRepo.obter(i.produtoId)?.nomeCompleto() ?: "—", i.qtdMilli, i.precoUnitCent, i.descontoItemCent)
                }
                val lancamento = c.lancamentoId?.let { gastos.obter(it) }
                val criterio = CriterioRateio.deCodigo(c.criterioRateio)
                fun campo(v: Long) = if (v > 0) Dinheiro.paraCampo(v) else ""
                alterar {
                    CompraForm(
                        fornecedorId = c.fornecedorId, data = Datas.isoParaTela(c.dataCompra),
                        frete = campo(c.freteCent), seguro = campo(c.seguroCent), outros = campo(c.outrosCent),
                        descontoGeral = campo(c.descontoGeralCent), criterio = criterio,
                        lancarGasto = lancamento?.let { SituacaoLancamento.PENDENTE }, observacoes = c.observacoes.orEmpty(), itens = itens,
                    )
                }
            }
        }
    }
    val estado: StateFlow<EstadoCompraForm> = _estado.asStateFlow()

    val fornecedores: StateFlow<List<FornecedorEntity>> = gastos.fornecedores()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val termo = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val produtos: StateFlow<List<ProdutoEntity>> = termo
        .flatMapLatest { produtosRepo.buscar(it.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun centavos(texto: String): Long? = if (texto.isBlank()) 0L else Dinheiro.paraCentavos(texto)

    private fun recalcular(f: CompraForm): EstadoCompraForm {
        val frete = centavos(f.frete); val seguro = centavos(f.seguro)
        val outros = centavos(f.outros); val desc = centavos(f.descontoGeral)
        if (f.itens.isEmpty() || frete == null || seguro == null || outros == null || desc == null) {
            return _estado.value.copy(form = f, previa = null, erro = if (frete == null || seguro == null || outros == null || desc == null) "Confira os valores digitados." else null)
        }
        return try {
            val calc = CalculoCompra.calcular(
                f.itens.map { ItemCompraEntrada(it.qtdMilli, it.precoCent, it.descontoCent) }, frete, seguro, outros, desc, f.criterio,
            )
            _estado.value.copy(form = f, previa = calc, erro = null)
        } catch (e: IllegalArgumentException) {
            _estado.value.copy(form = f, previa = null, erro = e.message)
        }
    }

    fun alterar(bloco: (CompraForm) -> CompraForm) = _estado.update { recalcular(bloco(it.form)) }

    fun adicionarItem(produto: ProdutoEntity, qtd: String, preco: String, desconto: String): String? {
        val q = Numeros.paraMilli(qtd)?.takeIf { it > 0 } ?: return "Quantidade inválida."
        val p = Dinheiro.paraCentavos(preco) ?: return "Preço inválido."
        val d = if (desconto.isBlank()) 0L else Dinheiro.paraCentavos(desconto) ?: return "Desconto inválido."
        if (_estado.value.form.itens.any { it.produtoId == produto.id }) return "Este produto já está na compra."
        alterar { it.copy(itens = it.itens + ItemForm(produto.id, produto.nomeCompleto(), q, p, d)) }
        return null
    }

    /** Cadastra o produto em Produtos (com o fornecedor da compra) e já o coloca na compra. */
    fun adicionarNovoProduto(
        nome: String, tamanho: String, cor: String, unidade: String,
        qtd: String, custoUnit: String, precoVenda: String, desconto: String,
        aoConcluir: (String?) -> Unit,
    ) {
        viewModelScope.launch {
            val r = produtosRepo.salvar(
                br.com.comprovantesistem.data.repository.ProdutoForm(
                    nome = nome, tamanho = tamanho, cor = cor, unidade = unidade,
                    preco = precoVenda, custo = custoUnit, fornecedorId = _estado.value.form.fornecedorId,
                ),
            )
            when (r) {
                is br.com.comprovantesistem.data.repository.ResultadoSalvarProduto.Sucesso -> {
                    val p = produtosRepo.obter(r.id)
                    aoConcluir(if (p == null) "Não foi possível cadastrar o produto." else adicionarItem(p, qtd, custoUnit, desconto))
                }
                is br.com.comprovantesistem.data.repository.ResultadoSalvarProduto.Invalido ->
                    aoConcluir(r.erros.values.firstOrNull() ?: "Confira os dados do produto.")
            }
        }
    }

    fun removerItem(produtoId: String) = alterar { it.copy(itens = it.itens.filterNot { i -> i.produtoId == produtoId }) }

    fun novoFornecedor(nome: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(gastos.criarFornecedor(nome)) }
    }

    fun salvar() {
        val f = _estado.value.form
        val data = Datas.parse(f.data) ?: return _estado.update { it.copy(erro = "Data inválida (DD/MM/AAAA).") }
        val frete = centavos(f.frete); val seguro = centavos(f.seguro)
        val outros = centavos(f.outros); val desc = centavos(f.descontoGeral)
        if (frete == null || seguro == null || outros == null || desc == null) {
            return _estado.update { it.copy(erro = "Confira os valores digitados.") }
        }
        viewModelScope.launch {
            val dados = CompraParaSalvar(
                f.fornecedorId, data, f.itens.map { ItemCompraParaSalvar(it.produtoId, it.qtdMilli, it.precoCent, it.descontoCent) },
                frete, seguro, outros, desc, f.criterio, f.lancarGasto, f.observacoes,
            )
            val r = if (idCorrigido != null) repo.corrigir(idCorrigido, dados) else repo.registrar(dados)
            when (r) {
                is ResultadoCompra.Sucesso -> _estado.update { it.copy(salvo = true, variacoes = r.variacoes, erro = null) }
                is ResultadoCompra.Invalido -> _estado.update { it.copy(erro = r.mensagem) }
            }
        }
    }
}

data class EstadoCustos(
    val produto: ProdutoEntity? = null,
    val historico: List<CustoProdutoHistoricoEntity> = emptyList(),
    val medioCent: Long? = null,
    val variacao: VariacaoCusto? = null,
)

@HiltViewModel
class ProdutoCustosViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repo: CompraRepository,
    private val produtos: ProdutoRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle.get<String>("id"))

    val estado: StateFlow<EstadoCustos> = combine(repo.historico(id), repo.itensAtivosDoProduto(id)) { hist, itens ->
        EstadoCustos(
            produto = produtos.obter(id),
            historico = hist,
            medioCent = CustoMedio.ponderado(itens.map { it.qtdMilli to it.custoTotalCent }),
            variacao = if (hist.size >= 2) VariacaoCusto(hist[1].custoUnitCent, hist[0].custoUnitCent) else null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstadoCustos())
}
