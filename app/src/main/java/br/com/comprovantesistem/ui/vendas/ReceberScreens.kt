@file:OptIn(ExperimentalLayoutApi::class)

package br.com.comprovantesistem.ui.vendas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.hoje.SituacaoVenda
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.CampoData
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.ChipFiltro
import br.com.comprovantesistem.ui.componentes.Etiqueta
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores

/** Receber, passo 1: "Quem está pagando?" — lista de vendas com valor em aberto. */
@Composable
fun ReceberQuemScreen(
    onVoltar: () -> Unit,
    onEscolher: (String) -> Unit,
    vm: VendasViewModel = hiltViewModel(),
) {
    val vendas by vm.vendas.collectAsStateWithLifecycle()
    val situacoes by vm.situacoes.collectAsStateWithLifecycle()
    var busca by remember { mutableStateOf("") }
    var lembrando by remember { mutableStateOf<String?>(null) }
    val abertas = vendas.filter { (it.status == Status.ATIVA || it.status == Status.CONCLUIDA) && it.saldoCent > 0 }
        .filter { busca.isBlank() || it.clienteNome.contains(busca.trim(), ignoreCase = true) }
        .sortedByDescending { situacoes[it.id] == SituacaoVenda.ATRASADA }

    Tela(
        titulo = "Quem está pagando?",
        onVoltar = onVoltar,
        ajuda = "Escolha a venda que o cliente está pagando agora. As atrasadas aparecem primeiro.",
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoTexto(busca, { busca = it }, "Buscar cliente")
            if (abertas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (busca.isBlank()) "Ninguém está devendo no momento. Tudo recebido!" else "Nenhum cliente encontrado.",
                        style = MaterialTheme.typography.bodyLarge, color = Cores.TextoSecundario, modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(abertas, key = { it.id }) { v ->
                        Card(modifier = Modifier.fillMaxWidth().clickable { onEscolher(v.id) }) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(v.clienteNome, style = MaterialTheme.typography.titleSmall)
                                    Text("Venda ${v.numero} · ${Datas.isoParaTela(v.dataVenda)}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                                    val (t, tipo) = rotuloSituacaoVenda(situacoes[v.id])
                                    if (t.isNotEmpty()) Etiqueta(t, tipo)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("falta", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                                    Text(Dinheiro.formatar(v.saldoCent), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            androidx.compose.material3.TextButton(onClick = { lembrando = v.id }) { Text("Lembrar cliente pelo WhatsApp") }
                            }
                        }
                    }
                }
            }
        }
    }
    lembrando?.let { DialogoLembreteCobranca(it, aoFechar = { lembrando = null }) }
}

/** Receber, passo 2: quanto pagou, como pagou, data e conferência do que ainda falta. */
@Composable
fun ReceberRegistrarScreen(
    onVoltar: () -> Unit,
    vm: VendaDetalheViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val formas by vm.formas.collectAsStateWithLifecycle()
    val d = e.detalhe
    val saldo = d?.let { if (it.venda.status == Status.CANCELADA) 0L else maxOf(it.resumo.saldoCent, 0L) } ?: 0L
    var valor by remember(saldo) { mutableStateOf(Dinheiro.paraCampo(saldo)) }
    var data by remember { mutableStateOf(Datas.formatar(Datas.hoje())) }
    var formaEscolhida by remember { mutableStateOf<String?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    val formaId = formaEscolhida ?: formas.firstOrNull()?.id

    Tela(
        titulo = "Registrar recebimento",
        onVoltar = onVoltar,
        ajuda = "Digite quanto o cliente pagou e como pagou. Confira o que ainda falta antes de registrar.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (d == null) {
                Text("Carregando...")
            } else {
                val nome = d.cliente?.nome ?: "O cliente"
                Text("$nome · Venda ${d.venda.numeroOficial ?: d.venda.numeroLocal}", style = MaterialTheme.typography.titleSmall)
                CampoTexto(valor, { valor = it; erro = null }, "Quanto pagou? (R$)", teclado = KeyboardType.Decimal)
                Text("Como pagou?", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    formas.forEach { f -> ChipFiltro(f.nome, formaId == f.id) { formaEscolhida = f.id } }
                }
                CampoData(data, { data = it; erro = null }, "Data do pagamento (DD/MM/AAAA)")
                val pagoAgora = Dinheiro.paraCentavos(valor) ?: 0L
                val ficaDevendo = (saldo - pagoAgora).coerceAtLeast(0)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Confira", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                        Text("Falta receber: ${Dinheiro.formatar(saldo)}")
                        Text("Recebendo agora: ${Dinheiro.formatar(pagoAgora)}")
                        if (ficaDevendo > 0) {
                            Text("$nome ainda deve ${Dinheiro.formatar(ficaDevendo)}", style = MaterialTheme.typography.titleSmall, color = Cores.Ambar)
                        } else {
                            Text("Venda totalmente paga!", style = MaterialTheme.typography.titleSmall, color = Cores.Verde)
                        }
                    }
                }
                erro?.let { Text(it, color = Cores.Vermelho) }
                Button(
                    onClick = { vm.receber(valor, data, formaId, "") { msg -> if (msg == null) onVoltar() else erro = msg } },
                    enabled = !e.processando && saldo > 0,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Registrar recebimento") }
            }
        }
    }
}
