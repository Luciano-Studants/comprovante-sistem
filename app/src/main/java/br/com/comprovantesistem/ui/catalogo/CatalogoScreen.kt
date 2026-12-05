package br.com.comprovantesistem.ui.catalogo

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.catalogo.CatalogoArquivos
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.repository.LojaPerfilRepository
import br.com.comprovantesistem.data.repository.ProdutoRepository
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.produtos.MiniaturaProduto
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.vendas.textoEstoque
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CatalogoViewModel @Inject constructor(
    produtos: ProdutoRepository,
    private val loja: LojaPerfilRepository,
    private val arquivos: CatalogoArquivos,
) : ViewModel() {
    val produtos: StateFlow<List<ProdutoEntity>> = produtos.ativos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun gerar(escolhidos: List<ProdutoEntity>, aoPronto: (android.content.Intent?) -> Unit) {
        viewModelScope.launch {
            val nome = loja.atual().first()?.nome?.takeIf { it.isNotBlank() } ?: "Minha loja"
            val intent = withContext(Dispatchers.Default) {
                runCatching { arquivos.intentCompartilhar(nome, escolhidos) }.getOrNull()
            }
            aoPronto(intent)
        }
    }
}

@Composable
fun CatalogoScreen(onVoltar: () -> Unit, vm: CatalogoViewModel = hiltViewModel()) {
    val todos by vm.produtos.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    var soComEstoque by remember { mutableStateOf(false) }
    var desmarcados by remember { mutableStateOf(setOf<String>()) }
    var gerando by remember { mutableStateOf(false) }
    val visiveis = todos.filter { !soComEstoque || !it.controlaEstoque || it.estoqueMilli > 0 }
    val escolhidos = visiveis.filter { it.id !in desmarcados }

    Tela(
        "Catálogo de produtos", onVoltar,
        ajuda = "Monta um PDF com a foto, o nome (com tamanho e cor) e o preço dos produtos que você marcar, usando a logo e a cor do seu comprovante. Depois é só enviar pelo WhatsApp. Coloque as fotos na ficha de cada produto.",
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(checked = soComEstoque, onCheckedChange = { soComEstoque = it })
                Text("Só o que tem em estoque", modifier = Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${escolhidos.size} de ${visiveis.size} marcados", modifier = Modifier.weight(1f), color = Cores.TextoSecundario)
                TextButton(onClick = { desmarcados = emptySet() }) { Text("Marcar todos") }
                TextButton(onClick = { desmarcados = visiveis.map { it.id }.toSet() }) { Text("Nenhum") }
            }
            if (todos.isEmpty()) {
                Text("Nenhum produto cadastrado ainda. Cadastre em Vendas > Produtos.", color = Cores.TextoSecundario)
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visiveis, key = { it.id }) { p ->
                    val marcado = p.id !in desmarcados
                    Card(modifier = Modifier.fillMaxWidth().clickable { desmarcados = if (marcado) desmarcados + p.id else desmarcados - p.id }) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = marcado, onCheckedChange = { desmarcados = if (it) desmarcados - p.id else desmarcados + p.id })
                            MiniaturaProduto(p.fotoArquivo, 48.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.nomeCompleto(), style = MaterialTheme.typography.titleSmall)
                                Text(Dinheiro.formatar(p.precoCent) + textoEstoque(p), style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                            }
                        }
                    }
                }
            }
            Button(
                onClick = {
                    gerando = true
                    vm.gerar(escolhidos) { intent ->
                        gerando = false
                        if (intent != null) contexto.startActivity(intent)
                        else Toast.makeText(contexto, "Não consegui montar o catálogo. Tente de novo.", Toast.LENGTH_LONG).show()
                    }
                },
                enabled = escolhidos.isNotEmpty() && !gerando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (gerando) "Montando..." else "Montar e enviar catálogo (PDF)") }
        }
    }
}
