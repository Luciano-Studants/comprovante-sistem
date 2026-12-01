package br.com.comprovantesistem.ui.clientes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.repository.ClienteForm
import br.com.comprovantesistem.data.repository.ClienteRepository
import br.com.comprovantesistem.data.repository.ResultadoSalvarCliente
import br.com.comprovantesistem.domain.validacao.Telefone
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
class ClientesViewModel @Inject constructor(repo: ClienteRepository) : ViewModel() {
    val termo = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val clientes: StateFlow<List<ClienteEntity>> = termo
        .flatMapLatest { repo.buscar(it.trim()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

data class ClienteFormState(
    val id: String? = null,
    val form: ClienteForm = ClienteForm(),
    val erros: Map<String, String> = emptyMap(),
    val duplicados: List<ClienteEntity> = emptyList(),
    val salvo: Boolean = false,
)

@HiltViewModel
class ClienteFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: ClienteRepository,
) : ViewModel() {
    private val _estado = MutableStateFlow(ClienteFormState())
    val estado: StateFlow<ClienteFormState> = _estado.asStateFlow()

    init {
        val id: String? = savedStateHandle["id"]
        if (id != null) {
            viewModelScope.launch {
                repo.obter(id)?.let { c ->
                    _estado.update {
                        it.copy(
                            id = c.id,
                            form = ClienteForm(
                                id = c.id,
                                nome = c.nome,
                                telefone = Telefone.formatar(c.telefone),
                                email = c.email.orEmpty(),
                                cpf = c.cpf.orEmpty(),
                                endereco = c.endereco.orEmpty(),
                                observacoes = c.observacoes.orEmpty(),
                                ativo = c.ativo,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun alterar(transformar: (ClienteForm) -> ClienteForm) {
        _estado.update { it.copy(form = transformar(it.form), erros = emptyMap()) }
    }

    fun descartarAlerta() {
        _estado.update { it.copy(duplicados = emptyList()) }
    }

    fun salvar(ignorarDuplicidade: Boolean = false) {
        viewModelScope.launch {
            when (val r = repo.salvar(_estado.value.form, ignorarDuplicidade)) {
                is ResultadoSalvarCliente.Sucesso -> _estado.update { it.copy(salvo = true, duplicados = emptyList()) }
                is ResultadoSalvarCliente.Invalido -> _estado.update { it.copy(erros = r.erros, duplicados = emptyList()) }
                is ResultadoSalvarCliente.PossivelDuplicidade -> _estado.update { it.copy(duplicados = r.similares) }
            }
        }
    }
}
