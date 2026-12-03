package br.com.comprovantesistem.ui.comprovante

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.comprovante.FormatoArquivo
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.ui.componentes.Tela
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComprovanteScreen(
    onVoltar: () -> Unit,
    vm: ComprovanteViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val salvarPng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { vm.salvar(FormatoArquivo.PNG, it) }
    val salvarPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { vm.salvar(FormatoArquivo.PDF, it) }

    Tela("Comprovante", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            e.mensagem?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (e.carregando) Text("Carregando...")
            if (e.versoes.size > 1) {
                Text("Versões", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    e.versoes.forEach { v ->
                        FilterChip(
                            selected = v.id == e.atual?.id,
                            onClick = { vm.abrirVersao(v.id) },
                            label = { Text("v${v.versao} · ${rotuloData(v.geradoEm)}") },
                        )
                    }
                }
            }
            e.imagem?.let {
                Image(
                    bitmap = it.asImageBitmap(),
                    contentDescription = "Comprovante",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (e.dados != null) {
                Text("Compartilhar", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        escopo.launch { vm.prepararCompartilhar(FormatoArquivo.PDF)?.let { contexto.startActivity(it) } }
                    }) { Text("PDF") }
                    Button(onClick = {
                        escopo.launch { vm.prepararCompartilhar(FormatoArquivo.PNG)?.let { contexto.startActivity(it) } }
                    }) { Text("Imagem (PNG)") }
                }
                Text("Salvar no aparelho", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { salvarPdf.launch(vm.nomeSugerido(FormatoArquivo.PDF)) }) { Text("Salvar PDF") }
                    OutlinedButton(onClick = { salvarPng.launch(vm.nomeSugerido(FormatoArquivo.PNG)) }) { Text("Salvar PNG") }
                }
                Text(
                    "Ao compartilhar, o aplicativo escolhido recebe o arquivo; este sistema não confirma entrega nem leitura.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

private fun rotuloData(iso: String): String = runCatching {
    Datas.formatar(Instant.parse(iso).atZone(ZoneId.of("America/Sao_Paulo")).toLocalDate())
}.getOrDefault(iso)
