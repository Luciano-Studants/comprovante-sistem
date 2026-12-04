package br.com.comprovantesistem.ui.relatorios

import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import br.com.comprovantesistem.data.ExportadorArquivos
import br.com.comprovantesistem.data.FormatoExportacao
import br.com.comprovantesistem.data.repository.ExportacaoRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.TipoGasto
import br.com.comprovantesistem.data.repository.RelatorioRepository
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.relatorios.CalculoRelatorio
import br.com.comprovantesistem.domain.relatorios.Periodo
import br.com.comprovantesistem.domain.relatorios.Periodos
import br.com.comprovantesistem.domain.relatorios.RelatorioPeriodo
import br.com.comprovantesistem.domain.relatorios.TipoPeriodo
import br.com.comprovantesistem.domain.relatorios.Variacao
import br.com.comprovantesistem.ui.componentes.Tela
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoRelatorio(
    val periodo: Periodo = Periodos.doTipo(TipoPeriodo.MES, Datas.hoje()),
    val atual: RelatorioPeriodo? = null,
    val anterior: RelatorioPeriodo? = null,
    val comparacao: Map<String, Variacao> = emptyMap(),
)

@HiltViewModel
class RelatoriosViewModel @Inject constructor(
    private val repo: RelatorioRepository,
    private val exportacao: ExportacaoRepository,
    private val exportador: ExportadorArquivos,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoRelatorio())
    val estado: StateFlow<EstadoRelatorio> = _estado.asStateFlow()

    init { carregar(_estado.value.periodo) }

    fun tipo(t: TipoPeriodo) = carregar(Periodos.doTipo(t, _estado.value.periodo.fim.coerceAtMost(Datas.hoje())))
    fun anterior() = carregar(_estado.value.periodo.anterior())
    fun proximo() = carregar(_estado.value.periodo.proximo())

    /** Gera o arquivo do período mostrado na tela e entrega a janela de compartilhamento. */
    fun exportar(vendas: Boolean, formato: FormatoExportacao, aoPronto: (Intent) -> Unit, aoFalhar: () -> Unit) {
        val p = _estado.value.periodo
        viewModelScope.launch {
            try {
                val intent = withContext(Dispatchers.IO) {
                    val tabela = if (vendas) exportacao.vendas(p) else exportacao.gastos(p)
                    val nome = (if (vendas) "vendas" else "gastos") + "_" + p.inicio + "_a_" + p.fim
                    exportador.intent(tabela, formato, nome)
                }
                aoPronto(intent)
            } catch (e: Exception) {
                aoFalhar()
            }
        }
    }

    private fun carregar(p: Periodo) {
        viewModelScope.launch {
            val atual = repo.gerar(p)
            val ant = repo.gerar(p.anterior())
            _estado.update { EstadoRelatorio(p, atual, ant, CalculoRelatorio.comparar(atual, ant)) }
        }
    }
}

private fun din(c: Long) = (if (c < 0) "−" else "") + Dinheiro.formatar(kotlin.math.abs(c))

private fun variacaoTexto(v: Variacao?): String {
    if (v == null) return ""
    val pct = v.percentualBp?.let { (if (it > 0) "+" else "") + Numeros.basisPointsParaCampo(it) + "%" } ?: "sem base de comparação"
    return "$pct (antes: ${din(v.anteriorCent)})"
}

@Composable
private fun Linha(rotulo: String, valor: String, detalhe: String = "") {
    Column {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(rotulo)
            Text(valor, style = MaterialTheme.typography.titleSmall)
        }
        if (detalhe.isNotEmpty()) Text(detalhe, style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelatoriosScreen(onVoltar: () -> Unit, vm: RelatoriosViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val r = e.atual
    val contexto = LocalContext.current
    fun exportar(vendas: Boolean, formato: FormatoExportacao) = vm.exportar(
        vendas, formato,
        aoPronto = { contexto.startActivity(it) },
        aoFalhar = { Toast.makeText(contexto, "Não foi possível gerar o arquivo. Tente de novo.", Toast.LENGTH_LONG).show() },
    )
    Tela("Relatórios", onVoltar, ajuda = "Veja quanto você vendeu, quanto gastou e quanto sobrou na semana, no mês, no semestre ou no ano. Use as setas para trocar de período.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TipoPeriodo.values().forEach { t ->
                    FilterChip(selected = e.periodo.tipo == t, onClick = { vm.tipo(t) }, label = { Text(t.rotulo) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::anterior) { Text("◀ Anterior") }
                OutlinedButton(onClick = vm::proximo) { Text("Próximo ▶") }
            }
            Text("${Datas.formatar(e.periodo.inicio)} a ${Datas.formatar(e.periodo.fim)}", style = MaterialTheme.typography.titleMedium)

            if (r == null) return@Column
            if (r.vendas == 0 && r.despesasCent == 0L && r.comprasMercadoriaCent == 0L && r.investimentosCent == 0L) {
                Text("Nenhum movimento neste período.")
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Vendas e resultado", style = MaterialTheme.typography.titleSmall)
                    Linha("Faturamento (${r.vendas} vendas)", din(r.faturamentoCent), variacaoTexto(e.comparacao["faturamento"]))
                    Linha("Ticket médio", din(r.ticketMedioCent))
                    Linha("Custo das mercadorias vendidas", din(r.custoVendidoCent))
                    Linha("Lucro bruto", din(r.lucroBrutoCent), variacaoTexto(e.comparacao["lucroBruto"]))
                    Linha("Despesas do período", din(r.despesasCent), variacaoTexto(e.comparacao["despesas"]))
                    HorizontalDivider()
                    Linha("Resultado estimado", din(r.resultadoEstimadoCent), variacaoTexto(e.comparacao["resultado"]))
                    if (r.itensSemCusto > 0) {
                        Text("${r.itensSemCusto} item(ns) vendido(s) sem custo informado: o lucro bruto pode estar maior que o real.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Resultado estimado = lucro bruto − despesas fixas, variáveis, operacionais e financeiras (por competência). Não é caixa nem lucro apurado.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Dinheiro e compromissos", style = MaterialTheme.typography.titleSmall)
                    Linha("Recebido de clientes (já descontados os recebimentos desfeitos)", din(r.recebidoLiquidoCent), variacaoTexto(e.comparacao["recebido"]))
                    Linha("Gastos já pagos", din(r.gastosPagosCent))
                    Linha("Gastos ainda em aberto", din(r.gastosEmAbertoCent))
                    Linha("Compras de mercadoria", din(r.comprasMercadoriaCent), "Já refletidas no custo quando a mercadoria é vendida.")
                    Linha("Investimentos", din(r.investimentosCent), "Não entram no resultado estimado.")
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exportar este período", style = MaterialTheme.typography.titleSmall)
                    Text("Gera o arquivo de ${Datas.formatar(e.periodo.inicio)} a ${Datas.formatar(e.periodo.fim)} para enviar pelo WhatsApp, e-mail ou salvar no celular. PDF para ler e imprimir; planilha para abrir no Excel ou Planilhas.", style = MaterialTheme.typography.bodySmall)
                    Text("Vendas", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportar(true, FormatoExportacao.PDF) }) { Text("Vendas em PDF") }
                        OutlinedButton(onClick = { exportar(true, FormatoExportacao.PLANILHA) }) { Text("Vendas em planilha") }
                    }
                    Text("Gastos", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportar(false, FormatoExportacao.PDF) }) { Text("Gastos em PDF") }
                        OutlinedButton(onClick = { exportar(false, FormatoExportacao.PLANILHA) }) { Text("Gastos em planilha") }
                    }
                }
            }
            if (r.gastosPorTipoCent.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Gastos por tipo", style = MaterialTheme.typography.titleSmall)
                        TipoGasto.TODOS.forEach { t ->
                            r.gastosPorTipoCent[t]?.let { Linha(TipoGasto.rotulo(t), din(it)) }
                        }
                    }
                }
            }
        }
    }
}
