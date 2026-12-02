package br.com.comprovantesistem.ui.historico

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.ClienteHistoricoRepository
import br.com.comprovantesistem.data.repository.HistoricoCliente
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class EstadoHistorico(val carregando: Boolean = true, val historico: HistoricoCliente? = null)

@HiltViewModel
class ClienteHistoricoViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: ClienteHistoricoRepository,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoHistorico())
    val estado: StateFlow<EstadoHistorico> = _estado.asStateFlow()

    init {
        val id = checkNotNull(savedStateHandle.get<String>("id"))
        viewModelScope.launch { _estado.value = EstadoHistorico(false, repo.historico(id)) }
    }
}
