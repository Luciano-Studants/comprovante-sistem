package br.com.comprovantesistem.ui.produtos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.repository.ProdutoForm
import br.com.comprovantesistem.data.repository.ProdutoRepository
import br.com.comprovantesistem.data.repository.ResultadoSalvarProduto
import br.com.comprovantesistem.domain.Dinheiro
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProdutosViewModel @Inject constructor(repo: ProdutoRepository) : ViewModel() {
    val termo = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val produtos: StateFlow<List<ProdutoEntity>> = termo
        .flatMapLatest { repo.buscar(it.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

data class ProdutoFormState(
    val id: String? = null,
    val form: ProdutoForm = ProdutoForm(),
    val erros: Map<String, String> = emptyMap(),
    val salvo: Boolean = false,
    /** Saldo gravado e se o produto já controlava estoque ao abrir a tela. */
    val estoqueAtualMilli: Long = 0,
    val jaControlava: Boolean = false,
    /** Foto gravada (nome do arquivo), foto nova ainda não salva e pedido de remoção. */
    val fotoNome: String? = null,
    val fotoNova: android.graphics.Bitmap? = null,
    val removerFoto: Boolean = false,
)

@HiltViewModel
class ProdutoFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: ProdutoRepository,
    private val gastos: br.com.comprovantesistem.data.repository.GastosRepository,
    private val estoque: br.com.comprovantesistem.data.repository.EstoqueRepository,
    private val fotos: br.com.comprovantesistem.data.FotosProduto,
) : ViewModel() {
    private val idDoProduto: String? = savedStateHandle["id"]

    val movimentos: StateFlow<List<br.com.comprovantesistem.data.local.entity.MovimentoEstoqueEntity>> =
        (idDoProduto?.let { estoque.movimentos(it) } ?: kotlinx.coroutines.flow.flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Contagem manual: informa o estoque certo e o motivo. */
    fun ajustarEstoque(novo: String, motivo: String, aoConcluir: (String?) -> Unit) {
        val id = idDoProduto ?: return aoConcluir("Salve o produto antes.")
        val milli = br.com.comprovantesistem.domain.Numeros.paraMilli(novo) ?: return aoConcluir("Quantidade inválida (ex.: 5).")
        viewModelScope.launch {
            val erro = estoque.ajustarPara(id, milli, motivo)
            if (erro == null) {
                repo.obter(id)?.let { p -> _estado.update { it.copy(estoqueAtualMilli = p.estoqueMilli) } }
            }
            aoConcluir(erro)
        }
    }

    val fornecedores: StateFlow<List<br.com.comprovantesistem.data.local.entity.FornecedorEntity>> = gastos.fornecedores()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun novoFornecedor(nome: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(gastos.criarFornecedor(nome)) }
    }

    private val _estado = MutableStateFlow(ProdutoFormState())
    val estado: StateFlow<ProdutoFormState> = _estado.asStateFlow()

    init {
        val id: String? = savedStateHandle["id"]
        if (id != null) {
            viewModelScope.launch {
                repo.obter(id)?.let { p ->
                    _estado.update {
                        it.copy(
                            id = p.id,
                            form = ProdutoForm(
                                id = p.id,
                                codigo = p.codigo.orEmpty(),
                                nome = p.nome,
                                categoria = p.categoria.orEmpty(),
                                descricao = p.descricao.orEmpty(),
                                custo = Dinheiro.paraCampo(p.custoCent),
                                preco = Dinheiro.paraCampo(p.precoCent),
                                ativo = p.ativo,
                                tamanho = p.tamanho.orEmpty(),
                                cor = p.cor.orEmpty(),
                                unidade = p.unidade,
                                fornecedorId = p.fornecedorId,
                                controlaEstoque = p.controlaEstoque,
                                estoque = br.com.comprovantesistem.domain.Numeros.milliParaCampo(p.estoqueMilli),
                                estoqueMinimo = if (p.estoqueMinimoMilli > 0) br.com.comprovantesistem.domain.Numeros.milliParaCampo(p.estoqueMinimoMilli) else "",
                            ),
                            estoqueAtualMilli = p.estoqueMilli,
                            jaControlava = p.controlaEstoque,
                            fotoNome = p.fotoArquivo,
                        )
                    }
                }
            }
        }
    }

    fun alterar(transformar: (ProdutoForm) -> ProdutoForm) {
        _estado.update { it.copy(form = transformar(it.form), erros = emptyMap()) }
    }

    /** Foto escolhida na galeria ou tirada na câmera; só é gravada quando o produto for salvo. */
    fun usarFoto(uri: android.net.Uri, aoConcluir: (Boolean) -> Unit) {
        viewModelScope.launch {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { fotos.reduzir(uri) }
            if (bmp != null) _estado.update { it.copy(fotoNova = bmp, removerFoto = false) }
            aoConcluir(bmp != null)
        }
    }

    fun tirarFoto() {
        _estado.update { it.copy(fotoNova = null, removerFoto = true) }
    }

    fun salvar() {
        viewModelScope.launch {
            when (val r = repo.salvar(_estado.value.form)) {
                is ResultadoSalvarProduto.Sucesso -> {
                    val s = _estado.value
                    if (s.fotoNova != null) {
                        val nome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { fotos.salvar(r.id, s.fotoNova) }
                        fotos.remover(s.fotoNome)
                        repo.definirFoto(r.id, nome)
                    } else if (s.removerFoto && s.fotoNome != null) {
                        fotos.remover(s.fotoNome)
                        repo.definirFoto(r.id, null)
                    }
                    _estado.update { it.copy(salvo = true) }
                }
                is ResultadoSalvarProduto.Invalido -> _estado.update { it.copy(erros = r.erros) }
            }
        }
    }
}
