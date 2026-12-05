package br.com.comprovantesistem.ui.caixa

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.CaixaRepository
import br.com.comprovantesistem.data.repository.EstadoCaixa
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MetaCaixaViewModel @Inject constructor(private val repo: CaixaRepository) : ViewModel() {
    val estado: StateFlow<EstadoCaixa?> = repo.estado()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val metaAtual: StateFlow<Long?> = repo.metaAtualCent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun salvarMeta(valorCent: Long, aoConcluir: () -> Unit) {
        viewModelScope.launch {
            repo.definirMeta(valorCent)
            aoConcluir()
        }
    }
}

private fun dia(iso: String): String = Datas.isoParaTela(iso).take(5)

@Composable
fun MetaCaixaScreen(onVoltar: () -> Unit, vm: MetaCaixaViewModel = hiltViewModel()) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val metaAtual by vm.metaAtual.collectAsStateWithLifecycle()
    var campo by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var salvou by remember { mutableStateOf(false) }
    LaunchedEffect(metaAtual) {
        val m = metaAtual
        if (m != null && campo.isEmpty() && m > 0) campo = Dinheiro.paraCampo(m)
    }
    Tela(
        "Meta e caixa", onVoltar,
        ajuda = "A meta é quanto você quer vender no mês. A previsão mostra o que deve entrar (parcelas de clientes) e sair (contas a pagar) nos próximos 30 dias, semana a semana.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Meta de vendas do mês", style = MaterialTheme.typography.titleMedium)
                    val m = estado?.meta
                    if (m != null) {
                        Text("Vendido: ${Dinheiro.formatar(m.realizadoCent)} de ${Dinheiro.formatar(m.metaCent)} (${m.percentual}%)")
                        LinearProgressIndicator(
                            progress = { (m.percentual / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (m.faltaCent == 0L) Cores.Verde else Cores.Azul,
                            trackColor = Cores.AzulFundo,
                        )
                        if (m.faltaCent == 0L) {
                            Text("Meta batida! Parabéns.", color = Cores.Verde)
                        } else {
                            Text("Faltam ${Dinheiro.formatar(m.faltaCent)} em ${m.diasRestantes} dias — cerca de ${Dinheiro.formatar(m.porDiaCent)} por dia.", color = Cores.TextoSecundario)
                        }
                    } else {
                        Text("Você ainda não definiu uma meta. Digite um valor abaixo.", color = Cores.TextoSecundario)
                    }
                    CampoTexto(
                        valor = campo,
                        aoMudar = { campo = it; erro = null; salvou = false },
                        rotulo = "Quanto quer vender neste mês (R$)",
                        erro = erro,
                        teclado = KeyboardType.Decimal,
                    )
                    Text("A meta vale também para os próximos meses, até você mudar. Deixe vazio para tirar.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                    Button(
                        onClick = {
                            val texto = campo.trim()
                            val cent = if (texto.isEmpty()) 0L else Dinheiro.paraCentavos(texto)
                            if (cent == null || cent < 0) erro = "Digite um valor válido, como 5000,00" else vm.salvarMeta(cent) { salvou = true }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (salvou) "Meta salva" else "Salvar meta") }
                }
            }

            val p = estado?.previsao
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Previsão dos próximos 30 dias", style = MaterialTheme.typography.titleMedium)
                    if (p == null) {
                        Text("Calculando...")
                    } else {
                        Text(
                            "Entra: ${Dinheiro.formatar(p.totalEntradaCent)}  ·  Sai: ${Dinheiro.formatar(p.totalSaidaCent)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (p.atrasadoReceberCent > 0 || p.atrasadoPagarCent > 0) {
                            Text(
                                "Já vencido e ainda aberto: a receber ${Dinheiro.formatar(p.atrasadoReceberCent)}, a pagar ${Dinheiro.formatar(p.atrasadoPagarCent)}. Isso entra na conta abaixo.",
                                style = MaterialTheme.typography.bodySmall, color = Cores.Ambar,
                            )
                        }
                        p.semanas.forEach { s ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${dia(s.inicio)} a ${dia(s.fim)}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        Dinheiro.formatar(s.saldoAcumuladoCent),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (s.saldoAcumuladoCent < 0) Cores.Vermelho else Cores.Verde,
                                    )
                                }
                                Text(
                                    "Entra ${Dinheiro.formatar(s.entradaCent)} · Sai ${Dinheiro.formatar(s.saidaCent)}",
                                    style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                                )
                            }
                        }
                        Text(
                            "O valor à direita é o saldo acumulado até o fim da semana: tudo que entra menos tudo que sai. Não inclui o dinheiro que você já tem em caixa.",
                            style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                        )
                        if (p.semanas.any { it.saldoAcumuladoCent < 0 }) {
                            Text("Atenção: em alguma semana as contas passam do que deve entrar. Veja se dá para cobrar antes ou adiar uma compra.", color = Cores.Vermelho, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
