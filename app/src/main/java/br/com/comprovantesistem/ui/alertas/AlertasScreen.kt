package br.com.comprovantesistem.ui.alertas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.material3.MaterialTheme
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.AlertasRepository
import br.com.comprovantesistem.domain.alertas.Alerta
import br.com.comprovantesistem.domain.alertas.Gravidade
import br.com.comprovantesistem.ui.componentes.Tela
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AlertasViewModel @Inject constructor(private val repo: AlertasRepository) : ViewModel() {
    private val _alertas = MutableStateFlow<List<Alerta>?>(null)
    val alertas: StateFlow<List<Alerta>?> = _alertas.asStateFlow()

    init { atualizar() }

    fun atualizar() {
        viewModelScope.launch { _alertas.value = repo.avaliar() }
    }
}

@Composable
fun AlertasScreen(
    onVoltar: () -> Unit,
    onPrecificar: (String) -> Unit,
    vm: AlertasViewModel = hiltViewModel(),
) {
    val lista by vm.alertas.collectAsStateWithLifecycle()
    Tela("Avisos", onVoltar, ajuda = "O app olha seus números e avisa quando algo merece atenção, como custo que subiu ou preço baixo demais. Ele só sugere: nada muda sozinho.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Os avisos só alertam e sugerem. Nada é alterado automaticamente.", style = MaterialTheme.typography.bodySmall)
            when {
                lista == null -> Text("Verificando...")
                lista!!.isEmpty() -> Text("Tudo certo! Nenhum aviso no momento.")
                else -> lista!!.forEach { a ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val (rotulo, cor) = when (a.gravidade) {
                                Gravidade.ALTA -> "ATENÇÃO" to MaterialTheme.colorScheme.error
                                Gravidade.MEDIA -> "REVISAR" to Color(0xFFB26A00)
                                Gravidade.INFO -> "INFORMAÇÃO" to MaterialTheme.colorScheme.primary
                            }
                            Text(rotulo, color = cor, style = MaterialTheme.typography.labelMedium)
                            Text(a.titulo, style = MaterialTheme.typography.titleSmall)
                            Text(a.motivo)
                            Text("Sugestão: ${a.sugestao}", style = MaterialTheme.typography.bodySmall)
                            a.produtoId?.let { id -> OutlinedButton(onClick = { onPrecificar(id) }) { Text("Ver preço de venda") } }
                        }
                    }
                }
            }
            OutlinedButton(onClick = vm::atualizar, modifier = Modifier.fillMaxWidth()) { Text("Atualizar") }
        }
    }
}
