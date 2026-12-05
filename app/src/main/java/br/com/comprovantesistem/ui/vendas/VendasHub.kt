package br.com.comprovantesistem.ui.vendas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.VendaListagem
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.hoje.SituacaoVenda
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.clientes.ClientesViewModel
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.ChipFiltro
import br.com.comprovantesistem.ui.componentes.Etiqueta
import br.com.comprovantesistem.ui.componentes.Segmentado
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.componentes.TipoEtiqueta
import br.com.comprovantesistem.ui.produtos.ProdutosViewModel
import br.com.comprovantesistem.ui.tema.Cores

fun rotuloSituacaoVenda(s: SituacaoVenda?): Pair<String, TipoEtiqueta> = when (s) {
    SituacaoVenda.PAGA -> "Paga" to TipoEtiqueta.OK
    SituacaoVenda.A_RECEBER -> "A receber" to TipoEtiqueta.AGUARDA
    SituacaoVenda.ATRASADA -> "Atrasada" to TipoEtiqueta.ATRASO
    SituacaoVenda.CANCELADA -> "Cancelada" to TipoEtiqueta.ATENCAO
    SituacaoVenda.EM_ANDAMENTO -> "Em andamento" to TipoEtiqueta.ATENCAO
    null -> "" to TipoEtiqueta.AGUARDA
}

/** Tela "Vendas": abas Vendas | Clientes | Produtos, com busca, filtros e botão grande de ação. */
@Composable
fun VendasHubScreen(
    filtroInicial: String,
    onNovaVenda: () -> Unit,
    onAbrirRascunho: (String) -> Unit,
    onAbrirDetalhe: (String) -> Unit,
    onNovoCliente: () -> Unit,
    onAbrirCliente: (String) -> Unit,
    onNovoProduto: () -> Unit,
    onAbrirProduto: (String) -> Unit,
    vm: VendasViewModel = hiltViewModel(),
    clientesVm: ClientesViewModel = hiltViewModel(),
    produtosVm: ProdutosViewModel = hiltViewModel(),
) {
    var aba by remember { mutableIntStateOf(0) }
    var filtro by remember(filtroInicial) { mutableStateOf(filtroInicial) }
    var busca by remember { mutableStateOf("") }
    val vendas by vm.vendas.collectAsStateWithLifecycle()
    val situacoes by vm.situacoes.collectAsStateWithLifecycle()
    val termoCliente by clientesVm.termo.collectAsStateWithLifecycle()
    val clientes by clientesVm.clientes.collectAsStateWithLifecycle()
    val termoProduto by produtosVm.termo.collectAsStateWithLifecycle()
    val produtos by produtosVm.produtos.collectAsStateWithLifecycle()

    Tela(
        titulo = "Vendas",
        ajuda = "Aqui ficam suas vendas, seus clientes e seus produtos. Toque em uma venda para ver as parcelas, receber ou enviar o comprovante.",
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Segmentado(listOf("Vendas", "Clientes", "Produtos"), aba, { aba = it })
            when (aba) {
                0 -> {
                    CampoTexto(busca, { busca = it }, "Buscar venda ou cliente")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipFiltro("Todas", filtro == "todas") { filtro = "todas" }
                        ChipFiltro("A receber", filtro == "receber") { filtro = "receber" }
                        ChipFiltro("Atrasadas", filtro == "atrasadas") { filtro = "atrasadas" }
                    }
                    val lista = vendas.filter { v ->
                        val s = situacoes[v.id]
                        val okFiltro = when (filtro) {
                            "receber" -> s == SituacaoVenda.A_RECEBER || s == SituacaoVenda.ATRASADA
                            "atrasadas" -> s == SituacaoVenda.ATRASADA
                            else -> true
                        }
                        val t = busca.trim()
                        okFiltro && (t.isEmpty() || v.clienteNome.contains(t, ignoreCase = true) || v.numero.contains(t))
                    }
                    ListaOuVazio(
                        vazio = lista.isEmpty(),
                        mensagem = if (vendas.isEmpty()) "Você ainda não fez nenhuma venda. Toque em \"Nova venda\" para começar." else "Nenhuma venda encontrada.",
                        modifier = Modifier.weight(1f),
                    ) {
                        items(lista, key = { it.id }) { v ->
                            LinhaVenda(v, situacoes[v.id]) {
                                if (v.status == Status.RASCUNHO) onAbrirRascunho(v.id) else onAbrirDetalhe(v.id)
                            }
                        }
                    }
                    Button(onNovaVenda, Modifier.fillMaxWidth()) { Text("Nova venda") }
                }
                1 -> {
                    CampoTexto(termoCliente, { clientesVm.termo.value = it }, "Buscar por nome ou telefone")
                    ListaOuVazio(
                        vazio = clientes.isEmpty(),
                        mensagem = "Nenhum cliente encontrado. Toque em \"Novo cliente\" para cadastrar.",
                        modifier = Modifier.weight(1f),
                    ) {
                        items(clientes, key = { it.id }) { c ->
                            LinhaSimples(c.nome, Telefone.formatar(c.telefone) + if (c.ativo) "" else " · inativo") { onAbrirCliente(c.id) }
                        }
                    }
                    Button(onNovoCliente, Modifier.fillMaxWidth()) { Text("Novo cliente") }
                }
                else -> {
                    CampoTexto(termoProduto, { produtosVm.termo.value = it }, "Buscar por nome ou código")
                    ListaOuVazio(
                        vazio = produtos.isEmpty(),
                        mensagem = "Nenhum produto encontrado. Toque em \"Novo produto\" para cadastrar.",
                        modifier = Modifier.weight(1f),
                    ) {
                        items(produtos, key = { it.id }) { p ->
                            LinhaSimples(
                                p.nomeCompleto(),
                                "Vende por ${Dinheiro.formatar(p.precoCent)}" + (if (p.custoCent > 0) " · custo ${Dinheiro.formatar(p.custoCent)}" else "") + " · ${p.unidade}" + textoEstoque(p) + if (p.ativo) "" else " · inativo",
                                leading = { br.com.comprovantesistem.ui.produtos.MiniaturaProduto(p.fotoArquivo, 48.dp) },
                            ) { onAbrirProduto(p.id) }
                        }
                    }
                    Button(onNovoProduto, Modifier.fillMaxWidth()) { Text("Novo produto") }
                }
            }
        }
    }
}

@Composable
private fun ListaOuVazio(
    vazio: Boolean,
    mensagem: String,
    modifier: Modifier,
    itens: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    if (vazio) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(mensagem, style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSecundario, modifier = Modifier.padding(24.dp))
        }
    } else {
        LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) { itens() }
    }
}

@Composable
private fun LinhaVenda(v: VendaListagem, s: SituacaoVenda?, aoClicar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { aoClicar() }) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(v.clienteNome, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(Dinheiro.formatar(v.totalCent), style = MaterialTheme.typography.titleSmall)
            }
            Text("Venda ${v.numero} · ${Datas.isoParaTela(v.dataVenda)}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
            val (texto, tipo) = rotuloSituacaoVenda(s)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (texto.isNotEmpty()) Etiqueta(texto, tipo)
                if (v.status != Status.RASCUNHO && v.status != Status.CANCELADA && v.saldoCent > 0) {
                    Text("falta ${Dinheiro.formatar(v.saldoCent)}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                }
            }
        }
    }
}

@Composable
private fun LinhaSimples(titulo: String, detalhe: String, leading: (@Composable () -> Unit)? = null, aoClicar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { aoClicar() }) {
        Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleSmall)
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
            }
        }
    }
}
