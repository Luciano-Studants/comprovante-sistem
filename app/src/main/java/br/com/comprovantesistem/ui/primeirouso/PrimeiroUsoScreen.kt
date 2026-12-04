package br.com.comprovantesistem.ui.primeirouso

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.LojaPerfilForm
import br.com.comprovantesistem.data.repository.LojaPerfilRepository
import br.com.comprovantesistem.data.repository.ResultadoSalvarPerfil
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.LogoCaderneta
import br.com.comprovantesistem.ui.tema.Cores
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class PrimeiroUsoViewModel @Inject constructor(private val repo: LojaPerfilRepository) : ViewModel() {
    /** Devolve o mapa de erros por campo (vazio = salvou). */
    fun salvar(nome: String, telefone: String, aoConcluir: (Map<String, String>) -> Unit) {
        viewModelScope.launch {
            when (val r = repo.salvar(LojaPerfilForm(nome = nome, telefone = telefone))) {
                is ResultadoSalvarPerfil.Sucesso -> aoConcluir(emptyMap())
                is ResultadoSalvarPerfil.Invalido -> aoConcluir(r.erros)
            }
        }
    }
}

/** Boas-vindas em 3 passos: apresentação, dados da loja, tudo pronto. */
@Composable
fun PrimeiroUsoScreen(onConcluir: () -> Unit, vm: PrimeiroUsoViewModel = hiltViewModel()) {
    var passo by rememberSaveable { mutableIntStateOf(1) }
    var nome by rememberSaveable { mutableStateOf("") }
    var telefone by rememberSaveable { mutableStateOf("") }
    var erros by remember_erros()

    Column(
        modifier = Modifier.fillMaxSize().background(Cores.Fundo).statusBarsPadding().navigationBarsPadding().padding(20.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..3) {
                Box(
                    modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50))
                        .background(if (i <= passo) Cores.Azul else Cores.ContornoSuave),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f).padding(top = 28.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (passo) {
                1 -> {
                    LogoCaderneta(72)
                    Text("Bem-vinda à Caderneta", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Aqui você anota suas vendas, o que tem a receber, as contas a pagar e descobre o preço certo dos seus produtos. " +
                            "Tudo fica guardado no seu celular e funciona sem internet.",
                        style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSecundario,
                    )
                }
                2 -> {
                    Text("Qual é o nome da sua loja?", style = MaterialTheme.typography.headlineSmall)
                    Text("O nome e o telefone aparecem nos comprovantes que você envia aos clientes.", color = Cores.TextoSecundario)
                    CampoTexto(nome, { nome = it; erros = emptyMap() }, "Nome da loja", erros["nome"])
                    CampoTexto(telefone, { telefone = it; erros = emptyMap() }, "Telefone com DDD (opcional)", erros["telefone"], KeyboardType.Phone)
                }
                else -> {
                    LogoCaderneta(72)
                    Text("Tudo pronto!", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Na tela inicial, toque em Vender para fazer sua primeira venda. Em cada tela, o botão \"?\" explica o que fazer. " +
                            "Se quiser a letra maior, vá em Mais > Tamanho da letra.",
                        style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSecundario,
                    )
                }
            }
        }
        when (passo) {
            1 -> {
                Button(onClick = { passo = 2 }, modifier = Modifier.fillMaxWidth()) { Text("Começar") }
                TextButton(onClick = onConcluir, modifier = Modifier.fillMaxWidth()) { Text("Pular") }
            }
            2 -> {
                Button(
                    onClick = {
                        if (nome.isBlank()) passo = 3 else vm.salvar(nome, telefone) { e -> if (e.isEmpty()) passo = 3 else erros = e }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Continuar") }
                TextButton(onClick = { passo = 3 }, modifier = Modifier.fillMaxWidth()) { Text("Preencher depois") }
            }
            else -> Button(onClick = onConcluir, modifier = Modifier.fillMaxWidth()) { Text("Ir para o início") }
        }
    }
}

@Composable
private fun remember_erros() = androidx.compose.runtime.remember { mutableStateOf<Map<String, String>>(emptyMap()) }
