package br.com.comprovantesistem.ui.atualizacao

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.ui.componentes.Tela

@Composable
fun AtualizacaoScreen(
    onVoltar: () -> Unit,
    vm: AtualizacaoViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    Tela("Atualizar o app", onVoltar, ajuda = "Busca uma versão mais nova da Caderneta. Seus dados continuam guardados depois de atualizar.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Versão instalada: ${e.versaoAtual}", style = MaterialTheme.typography.titleMedium)
            Button(onClick = vm::verificar, enabled = !e.verificando && !e.baixando, modifier = Modifier.fillMaxWidth()) {
                Text(if (e.verificando) "Verificando..." else "Verificar atualização")
            }
            e.mensagem?.let { Text(it) }
            e.info?.let { info ->
                Text("Nova versão: ${info.versao}", style = MaterialTheme.typography.titleMedium)
                Text("Novidades", style = MaterialTheme.typography.titleSmall)
                Text(info.notas)
                if (e.baixando) {
                    LinearProgressIndicator(progress = { e.progresso }, modifier = Modifier.fillMaxWidth())
                    Text("Baixando... ${(e.progresso * 100).toInt()}%")
                } else if (e.apk == null) {
                    Button(onClick = vm::baixar, modifier = Modifier.fillMaxWidth()) { Text("Baixar atualização") }
                } else {
                    Button(
                        onClick = { vm.intentInstalacao()?.let { contexto.startActivity(it) } },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Instalar") }
                    Text(
                        "Seus dados ficam no aparelho e são mantidos. Se o Android pedir permissão para instalar, " +
                            "libere para este app e toque em Instalar de novo.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}
