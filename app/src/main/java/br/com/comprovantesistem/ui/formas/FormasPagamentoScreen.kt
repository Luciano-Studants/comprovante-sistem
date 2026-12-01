package br.com.comprovantesistem.ui.formas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.repository.FormaPagamentoRepository
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FormasPagamentoViewModel @Inject constructor(
    private val repo: FormaPagamentoRepository,
) : ViewModel() {
    val formas: StateFlow<List<FormaPagamentoEntity>> = repo.listarTodas()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Chama [aoConcluir] com a mensagem de erro (ou null se deu certo). */
    fun criar(nome: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(repo.criar(nome)) }
    }

    fun renomear(forma: FormaPagamentoEntity, nome: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(repo.renomear(forma, nome)) }
    }

    fun definirAtiva(forma: FormaPagamentoEntity, ativa: Boolean) {
        viewModelScope.launch { repo.definirAtiva(forma, ativa) }
    }
}

@Composable
fun FormasPagamentoScreen(
    onVoltar: () -> Unit,
    vm: FormasPagamentoViewModel = hiltViewModel(),
) {
    val formas by vm.formas.collectAsStateWithLifecycle()
    var dialogo by remember { mutableStateOf<DialogoForma?>(null) }

    Tela(
        titulo = "Formas de pagamento",
        onVoltar = onVoltar,
        acoes = { TextButton(onClick = { dialogo = DialogoForma(null) }) { Text("Nova") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            LazyColumn {
                items(formas, key = { it.id }) { f ->
                    ListItem(
                        headlineContent = { Text(f.nome) },
                        supportingContent = { Text(if (f.ativa) "Ativa" else "Inativa") },
                        trailingContent = {
                            Switch(checked = f.ativa, onCheckedChange = { vm.definirAtiva(f, it) })
                        },
                        modifier = Modifier.clickable { dialogo = DialogoForma(f) },
                    )
                    HorizontalDivider()
                }
            }
            Text(
                "Alterar o nome ou desativar uma forma não modifica os registros históricos.",
                modifier = Modifier.padding(16.dp),
            )
        }
    }

    dialogo?.let { d ->
        var nome by remember(d) { mutableStateOf(d.forma?.nome.orEmpty()) }
        var erro by remember(d) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text(if (d.forma == null) "Nova forma de pagamento" else "Renomear forma") },
            text = { CampoTexto(nome, { nome = it; erro = null }, "Nome", erro) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val aoConcluir: (String?) -> Unit = { msg -> if (msg == null) dialogo = null else erro = msg }
                        if (d.forma == null) vm.criar(nome, aoConcluir) else vm.renomear(d.forma, nome, aoConcluir)
                    },
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { dialogo = null }) { Text("Cancelar") } },
        )
    }
}

/** forma == null significa "criar nova". */
private data class DialogoForma(val forma: FormaPagamentoEntity?)
