package br.com.comprovantesistem.ui.loja

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.LojaPerfilForm
import br.com.comprovantesistem.data.repository.LojaPerfilRepository
import br.com.comprovantesistem.data.repository.ResultadoSalvarPerfil
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LojaPerfilState(
    val form: LojaPerfilForm = LojaPerfilForm(),
    val versao: Int = 0,
    val erros: Map<String, String> = emptyMap(),
    val mensagem: String? = null,
)

@HiltViewModel
class LojaPerfilViewModel @Inject constructor(
    private val repo: LojaPerfilRepository,
) : ViewModel() {
    private val _estado = MutableStateFlow(LojaPerfilState())
    val estado: StateFlow<LojaPerfilState> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            repo.atual().first()?.let { p ->
                _estado.update {
                    it.copy(
                        versao = p.versao,
                        form = LojaPerfilForm(
                            nome = p.nome,
                            proprietario = p.proprietario.orEmpty(),
                            documento = p.documento.orEmpty(),
                            endereco = p.endereco.orEmpty(),
                            telefone = p.telefone?.let { t -> Telefone.formatar(t) }.orEmpty(),
                            email = p.email.orEmpty(),
                            rodape = p.rodape.orEmpty(),
                        ),
                    )
                }
            }
        }
    }

    fun alterar(transformar: (LojaPerfilForm) -> LojaPerfilForm) {
        _estado.update { it.copy(form = transformar(it.form), erros = emptyMap(), mensagem = null) }
    }

    fun salvar() {
        viewModelScope.launch {
            when (val r = repo.salvar(_estado.value.form)) {
                is ResultadoSalvarPerfil.Sucesso ->
                    _estado.update { it.copy(versao = r.versao, mensagem = "Perfil salvo (versão ${r.versao}).") }
                is ResultadoSalvarPerfil.Invalido -> _estado.update { it.copy(erros = r.erros) }
            }
        }
    }
}

@Composable
fun LojaPerfilScreen(
    onVoltar: () -> Unit,
    vm: LojaPerfilViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    Tela("Dados da loja", onVoltar, ajuda = "O nome, o telefone e o logotipo da sua loja aparecem nos comprovantes que você envia aos clientes.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoTexto(e.form.nome, { v -> vm.alterar { it.copy(nome = v) } }, "Nome / razão social *", e.erros["nome"])
            CampoTexto(e.form.proprietario, { v -> vm.alterar { it.copy(proprietario = v) } }, "Proprietário")
            CampoTexto(
                e.form.documento, { v -> vm.alterar { it.copy(documento = v) } }, "CPF/CNPJ",
                e.erros["documento"], KeyboardType.Number,
            )
            CampoTexto(e.form.endereco, { v -> vm.alterar { it.copy(endereco = v) } }, "Endereço", linhas = 2)
            CampoTexto(
                e.form.telefone, { v -> vm.alterar { it.copy(telefone = v) } }, "Telefone",
                e.erros["telefone"], KeyboardType.Phone,
            )
            CampoTexto(
                e.form.email, { v -> vm.alterar { it.copy(email = v) } }, "E-mail",
                e.erros["email"], KeyboardType.Email,
            )
            CampoTexto(e.form.rodape, { v -> vm.alterar { it.copy(rodape = v) } }, "Rodapé dos comprovantes", linhas = 3)
            Text("Comprovantes comerciais não substituem nota fiscal.")
            if (e.versao > 0) Text("Versão atual do perfil: ${e.versao}")
            e.mensagem?.let { Text(it) }
            Button(onClick = vm::salvar, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
        }
    }
}
