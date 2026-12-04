package br.com.comprovantesistem.ui.historico

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.calculo.IndicadorCliente
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.Etiqueta
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.componentes.TipoEtiqueta
import br.com.comprovantesistem.ui.tema.Cores

fun rotuloIndicador(i: IndicadorCliente) = when (i) {
    IndicadorCliente.EM_DIA -> "Em dia"
    IndicadorCliente.PENDENTE -> "Com saldo a pagar"
    IndicadorCliente.ATRASADO -> "Com parcela atrasada"
    IndicadorCliente.SEM_MOVIMENTACAO -> "Sem compras"
}

private fun tipoIndicador(i: IndicadorCliente) = when (i) {
    IndicadorCliente.EM_DIA -> TipoEtiqueta.OK
    IndicadorCliente.PENDENTE -> TipoEtiqueta.AGUARDA
    IndicadorCliente.ATRASADO -> TipoEtiqueta.ATRASO
    IndicadorCliente.SEM_MOVIMENTACAO -> TipoEtiqueta.ATENCAO
}

/** "Pasta" do cliente: tudo que ele já comprou, pagou e ainda deve. */
@Composable
fun ClienteHistoricoScreen(
    onVoltar: () -> Unit,
    onAbrirVenda: (String) -> Unit,
    onEditar: (String) -> Unit = {},
    onNovaVenda: (String) -> Unit = {},
    vm: ClienteHistoricoViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val h = e.historico
    Tela(
        titulo = h?.cliente?.nome ?: "Pasta do cliente",
        onVoltar = onVoltar,
        ajuda = "Aqui está o histórico completo deste cliente: cada venda com os produtos comprados, o que já foi pago e o que ainda falta. Toque em uma venda para ver os detalhes.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                e.carregando -> Text("Carregando...")
                h == null -> Text("Cliente não encontrado.")
                else -> {
                    val r = h.resumo
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(Telefone.formatar(h.cliente.telefone).ifBlank { "Sem telefone" }, color = Cores.TextoSecundario)
                                Etiqueta(rotuloIndicador(r.indicador), tipoIndicador(r.indicador))
                            }
                            Linha("Comprou no total", Dinheiro.formatar(r.totalVendidoCent), Cores.Texto)
                            Linha("Já pagou", Dinheiro.formatar(r.recebidoCent), Cores.Verde)
                            Linha("Ainda deve", Dinheiro.formatar(r.emAbertoCent), if (r.emAbertoCent > 0) Cores.Ambar else Cores.TextoSecundario)
                            if (r.vencidoCent > 0) Linha("Atrasado", Dinheiro.formatar(r.vencidoCent), Cores.Vermelho)
                            Text(
                                "${r.quantidadeVendas} venda(s)" + if (r.quantidadeCanceladas > 0) " · ${r.quantidadeCanceladas} cancelada(s)" else "",
                                style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                            )
                        }
                    }
                    Button(onClick = { onNovaVenda(h.cliente.id) }, modifier = Modifier.fillMaxWidth()) { Text("Nova venda para este cliente") }
                    OutlinedButton(onClick = { onEditar(h.cliente.id) }, modifier = Modifier.fillMaxWidth()) { Text("Editar dados do cliente") }

                    Text("Compras", style = MaterialTheme.typography.titleMedium)
                    if (h.vendas.isEmpty()) Text("Nenhuma venda concluída ainda.", color = Cores.TextoSecundario)
                    h.vendas.forEach { v ->
                        Card(modifier = Modifier.fillMaxWidth().clickable { onAbrirVenda(v.vendaId) }) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Venda ${v.numero} · ${Datas.isoParaTela(v.dataVenda)}", style = MaterialTheme.typography.titleSmall)
                                    when {
                                        v.cancelada -> Etiqueta("Cancelada", TipoEtiqueta.ATENCAO)
                                        v.saldoCent <= 0 -> Etiqueta("Paga", TipoEtiqueta.OK)
                                        v.resumo.temVencidos -> Etiqueta("Atrasada", TipoEtiqueta.ATRASO)
                                        else -> Etiqueta("A receber", TipoEtiqueta.AGUARDA)
                                    }
                                }
                                v.itens.forEach { i ->
                                    Text("${Numeros.milliParaCampo(i.qtdMilli)} × ${i.descricao}", style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total ${Dinheiro.formatar(v.totalCent)}", style = MaterialTheme.typography.titleSmall)
                                    if (!v.cancelada && v.saldoCent > 0) Text("falta ${Dinheiro.formatar(v.saldoCent)}", color = Cores.Ambar)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Linha(rotulo: String, valor: String, cor: androidx.compose.ui.graphics.Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rotulo, color = Cores.TextoSecundario)
        Text(valor, style = MaterialTheme.typography.titleSmall, color = cor)
    }
}
