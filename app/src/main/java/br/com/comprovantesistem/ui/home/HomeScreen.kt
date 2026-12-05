package br.com.comprovantesistem.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.repository.AlertasRepository
import br.com.comprovantesistem.data.repository.HojeRepository
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.alertas.Alerta
import br.com.comprovantesistem.domain.alertas.Gravidade
import br.com.comprovantesistem.domain.hoje.ResumoHoje
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    hoje: HojeRepository,
    private val alertasRepo: AlertasRepository,
    private val backup: br.com.comprovantesistem.data.backup.BackupRepository,
    prefs: br.com.comprovantesistem.data.PreferenciasApp,
    caixa: br.com.comprovantesistem.data.repository.CaixaRepository,
) : ViewModel() {
    val meta: StateFlow<br.com.comprovantesistem.domain.caixa.ProgressoMeta?> = caixa.progressoDoMes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val temDados = MutableStateFlow(false)
    val lembrarBackup: StateFlow<Boolean> = kotlinx.coroutines.flow.combine(prefs.ultimoBackup, temDados) { ultimo, dados ->
        br.com.comprovantesistem.domain.backup.RegrasBackup.precisaLembrar(ultimo, br.com.comprovantesistem.domain.Datas.hoje(), dados)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val resumo: StateFlow<ResumoHoje> = hoje.resumo()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ResumoHoje())

    private val _avisos = MutableStateFlow<List<Alerta>>(emptyList())
    val avisos: StateFlow<List<Alerta>> = _avisos.asStateFlow()

    init {
        viewModelScope.launch { _avisos.value = alertasRepo.avaliar() }
        viewModelScope.launch { temDados.value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { backup.temDados() } }
    }
}

private fun saudacao(): String {
    val h = LocalTime.now(ZoneId.of("America/Sao_Paulo")).hour
    return when {
        h < 12 -> "Bom dia"
        h < 18 -> "Boa tarde"
        else -> "Boa noite"
    }
}

@Composable
fun HomeScreen(
    onVender: () -> Unit,
    onReceber: () -> Unit,
    onPagarConta: () -> Unit,
    onComprar: () -> Unit,
    onAvisos: () -> Unit,
    onRelatorios: () -> Unit,
    onBackup: () -> Unit = {},
    onMetaCaixa: () -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
) {
    val r by vm.resumo.collectAsStateWithLifecycle()
    val avisos by vm.avisos.collectAsStateWithLifecycle()
    val lembrarBackup by vm.lembrarBackup.collectAsStateWithLifecycle()
    val meta by vm.meta.collectAsStateWithLifecycle()
    Tela(
        titulo = "${saudacao()}! O que você quer fazer?",
        ajuda = "Os quatro botões grandes levam às tarefas do dia a dia. Abaixo você vê o que vence hoje e os avisos do app. Use a barra de baixo para ir às outras áreas.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Atalho("VENDER", Icones.Carrinho, onVender, Modifier.weight(1f))
                Atalho("RECEBER", Icones.Dinheiro, onReceber, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Atalho("PAGAR UMA CONTA", Icones.Recibo, onPagarConta, Modifier.weight(1f))
                Atalho("COMPRAR MERCADORIA", Icones.Caixa, onComprar, Modifier.weight(1f))
            }
            if (lembrarBackup) {
                Card(modifier = Modifier.fillMaxWidth().clickable { onBackup() }) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Faça um backup dos seus dados", style = MaterialTheme.typography.titleMedium, color = Cores.Ambar)
                        Text("Seus dados ficam só neste celular. Toque aqui para guardar uma cópia segura.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hoje", style = MaterialTheme.typography.titleMedium)
                    LinhaHoje("A receber hoje", Dinheiro.formatar(r.aReceberHojeCent), Cores.Verde)
                    LinhaHoje(
                        "Contas a pagar hoje",
                        Dinheiro.formatar(r.aPagarHojeCent),
                        if (r.aPagarHojeCent > 0) Cores.Vermelho else Cores.TextoSecundario,
                    )
                    LinhaHoje(
                        "Parcelas atrasadas",
                        if (r.vendasAtrasadas == 0) "nenhuma" else "${r.vendasAtrasadas} · ${Dinheiro.formatar(r.atrasadoCent)}",
                        if (r.vendasAtrasadas > 0) Cores.Vermelho else Cores.TextoSecundario,
                    )
                }
            }
            Card(modifier = Modifier.fillMaxWidth().clickable { onMetaCaixa() }) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Meta do mês", style = MaterialTheme.typography.titleMedium)
                    val m = meta
                    if (m == null) {
                        Text("Defina quanto quer vender neste mês e acompanhe aqui. Toque para definir e ver a previsão de caixa.", color = Cores.TextoSecundario)
                    } else {
                        Text("${Dinheiro.formatar(m.realizadoCent)} de ${Dinheiro.formatar(m.metaCent)} (${m.percentual}%)")
                        androidx.compose.material3.LinearProgressIndicator(
                            progress = { (m.percentual / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = if (m.faltaCent == 0L) Cores.Verde else Cores.Azul,
                            trackColor = Cores.AzulFundo,
                        )
                        Text(
                            if (m.faltaCent == 0L) "Meta batida! Parabéns." else "Faltam ${Dinheiro.formatar(m.faltaCent)} em ${m.diasRestantes} dias.",
                            color = if (m.faltaCent == 0L) Cores.Verde else Cores.TextoSecundario,
                        )
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Avisos", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onAvisos) { Text("Ver todos") }
                    }
                    if (avisos.isEmpty()) {
                        Text("Tudo certo por aqui. Nenhum aviso no momento.", color = Cores.TextoSecundario)
                    } else {
                        avisos.take(2).forEach { a ->
                            Text(
                                (if (a.gravidade == Gravidade.ALTA) "Atenção: " else "") + a.titulo,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
            OutlinedButton(onClick = onRelatorios, modifier = Modifier.fillMaxWidth()) { Text("Ver relatório do mês") }
        }
    }
}

@Composable
private fun Atalho(texto: String, icone: ImageVector, aoClicar: () -> Unit, modifier: Modifier) {
    Card(modifier = modifier.heightIn(min = 140.dp).clickable { aoClicar() }) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Cores.AzulFundo),
                contentAlignment = Alignment.Center,
            ) { Icon(icone, contentDescription = null, tint = Cores.Azul, modifier = Modifier.size(28.dp)) }
            Text(texto, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun LinhaHoje(rotulo: String, valor: String, cor: androidx.compose.ui.graphics.Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(rotulo, style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSecundario)
        Text(valor, style = MaterialTheme.typography.titleSmall, color = cor)
    }
}
