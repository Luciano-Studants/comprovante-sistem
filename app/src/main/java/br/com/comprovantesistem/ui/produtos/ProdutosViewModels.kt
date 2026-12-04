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
)

@HiltViewModel
class ProdutoFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: ProdutoRepository,
    private val gastos: br.com.comprovantesistem.data.repository.GastosRepository,
) : ViewModel() {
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
                            ),
                        )
                    }
                }
            }
        }
    }

    fun alterar(transformar: (ProdutoForm) -> ProdutoForm) {
        _estado.update { it.copy(form = transformar(it.form), erros = emptyMap()) }
    }

    fun salvar() {
        viewModelScope.launch {
            when (val r = repo.salvar(_estado.value.form)) {
                is ResultadoSalvarProduto.Sucesso -> _estado.update { it.copy(salvo = true) }
                is ResultadoSalvarProduto.Invalido -> _estado.update { it.copy(erros = r.erros) }
            }
        }
    }
}
