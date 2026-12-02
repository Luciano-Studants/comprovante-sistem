package br.com.comprovantesistem.ui.historico

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.calculo.IndicadorCliente
import br.com.comprovantesistem.ui.componentes.Tela

fun rotuloIndicador(i: IndicadorCliente) = when (i) {
    IndicadorCliente.EM_DIA -> "Em dia"
    IndicadorCliente.PENDENTE -> "Com saldo pendente"
    IndicadorCliente.ATRASADO -> "Com parcelas vencidas"
    IndicadorCliente.SEM_MOVIMENTACAO -> "Sem movimentação"
}

@Composable
fun ClienteHistoricoScreen(
    onVoltar: () -> Unit,
    onAbrirVenda: (String) -> Unit,
    vm: ClienteHistoricoViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    Tela("Histórico do cliente", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val h = e.historico
            when {
                e.carregando -> Text("Carregando...")
                h == null -> Text("Cliente não encontrado.")
                else -> {
                    val r = h.resumo
                    Text(h.cliente.nome, style = MaterialTheme.typography.titleLarge)
                    Text(h.cliente.telefone)
                    Text("Situação: ${rotuloIndicador(r.indicador)}", style = MaterialTheme.typography.titleMedium)
                    Text("Vendas: ${r.quantidadeVendas}" + if (r.quantidadeCanceladas > 0) " (${r.quantidadeCanceladas} cancelada(s))" else "")
                    Text("Total vendido (sem canceladas): ${Dinheiro.formatar(r.totalVendidoCent)}")
                    Text("Recebido: ${Dinheiro.formatar(r.recebidoCent)}")
                    Text("Em aberto: ${Dinheiro.formatar(r.emAbertoCent)}")
                    if (r.vencidoCent > 0) {
                        Text("Vencido: ${Dinheiro.formatar(r.vencidoCent)}", color = MaterialTheme.colorScheme.error)
                    }
                    HorizontalDivider()
                    Text("Vendas", style = MaterialTheme.typography.titleMedium)
                    if (h.vendas.isEmpty()) Text("Nenhuma venda finalizada.")
                    h.vendas.forEach { v ->
                        Column(modifier = Modifier.fillMaxWidth().clickable { onAbrirVenda(v.vendaId) }.padding(vertical = 6.dp)) {
                            Text("${v.numero} · ${Datas.isoParaTela(v.dataVenda)}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Total ${Dinheiro.formatar(v.totalCent)} · " +
                                    if (v.cancelada) "cancelada" else "saldo ${Dinheiro.formatar(v.saldoCent)}" +
                                    if (v.resumo.temVencidos) " · vencida" else "",
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
