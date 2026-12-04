package br.com.comprovantesistem.ui.backup

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.PreferenciasApp
import br.com.comprovantesistem.data.backup.BackupRepository
import br.com.comprovantesistem.data.backup.ResultadoPreparo
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.backup.ManifestoBackup
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EstadoBackup(
    val ocupado: Boolean = false,
    val envio: Intent? = null,
    val erro: String? = null,
    val paraRestaurar: ManifestoBackup? = null,
    val restauracaoConfirmada: Boolean = false,
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val repo: BackupRepository,
    prefs: PreferenciasApp,
) : ViewModel() {
    val ultimoBackup: StateFlow<String?> = prefs.ultimoBackup
    private val _estado = MutableStateFlow(EstadoBackup())
    val estado: StateFlow<EstadoBackup> = _estado.asStateFlow()

    fun fazerBackup() {
        _estado.update { it.copy(ocupado = true, erro = null) }
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { repo.intentCompartilhar(repo.criar()) } }
                .onSuccess { i -> _estado.update { it.copy(ocupado = false, envio = i) } }
                .onFailure { _estado.update { it.copy(ocupado = false, erro = "Não foi possível criar o backup. Tente de novo.") } }
        }
    }

    fun envioFeito() = _estado.update { it.copy(envio = null) }

    fun escolherArquivo(uri: Uri) {
        _estado.update { it.copy(ocupado = true, erro = null) }
        viewModelScope.launch {
            when (val r = withContext(Dispatchers.IO) { repo.preparar(uri) }) {
                is ResultadoPreparo.Pronto -> _estado.update { it.copy(ocupado = false, paraRestaurar = r.manifesto) }
                is ResultadoPreparo.Erro -> _estado.update { it.copy(ocupado = false, erro = r.motivo) }
            }
        }
    }

    fun confirmarRestauracao() {
        repo.confirmarRestauracao()
        _estado.update { it.copy(paraRestaurar = null, restauracaoConfirmada = true) }
    }

    fun desistirDaRestauracao() {
        repo.cancelarRestauracao()
        _estado.update { it.copy(paraRestaurar = null) }
    }
}

private fun dataBonita(iso: String?): String =
    iso?.let { runCatching { Datas.formatar(LocalDate.parse(it.take(10))) }.getOrNull() } ?: "nunca"

@Composable
fun BackupScreen(onVoltar: () -> Unit, vm: BackupViewModel = hiltViewModel()) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val ultimo by vm.ultimoBackup.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.escolherArquivo(uri) }

    LaunchedEffect(e.envio) {
        e.envio?.let { contexto.startActivity(it); vm.envioFeito() }
    }

    Tela(
        "Backup e restauração", onVoltar,
        ajuda = "O backup é uma cópia de tudo da sua loja (vendas, clientes, produtos, contas, logo). Guarde o arquivo no Google Drive ou mande para você mesma no WhatsApp. Se trocar de celular ou perder o aparelho, é só restaurar.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Guardar uma cópia", style = MaterialTheme.typography.titleMedium)
                    Text("Seus dados ficam só neste celular. Se ele quebrar ou for perdido, sem backup tudo se perde.", style = MaterialTheme.typography.bodyMedium)
                    Text("Último backup: ${dataBonita(ultimo)}", style = MaterialTheme.typography.bodyMedium, color = Cores.TextoSecundario)
                    Button(onClick = vm::fazerBackup, enabled = !e.ocupado, modifier = Modifier.fillMaxWidth()) {
                        Text(if (e.ocupado) "Aguarde..." else "Fazer backup agora")
                    }
                    Text("Depois de criado, escolha onde guardar: Drive, WhatsApp, e-mail ou o próprio celular.", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restaurar de um backup", style = MaterialTheme.typography.titleMedium)
                    Text("Use quando trocar de celular ou reinstalar o app. Os dados atuais serão substituídos pelos do backup.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { escolher.launch("*/*") }, enabled = !e.ocupado, modifier = Modifier.fillMaxWidth()) {
                        Text("Escolher o arquivo de backup")
                    }
                }
            }
            e.erro?.let { Text(it, color = Cores.Vermelho, style = MaterialTheme.typography.bodyMedium) }
        }
    }

    e.paraRestaurar?.let { m ->
        AlertDialog(
            onDismissRequest = vm::desistirDaRestauracao,
            title = { Text("Restaurar este backup?") },
            text = {
                Text(
                    "Backup de ${dataBonita(m.criadoEm)}: ${m.vendas} venda(s) e ${m.clientes} cliente(s).\n\n" +
                        "Tudo o que está agora neste celular será substituído por esses dados. " +
                        "O app vai fechar e, ao abrir de novo, já estará com o backup.",
                )
            },
            confirmButton = { TextButton(onClick = vm::confirmarRestauracao) { Text("Sim, restaurar") } },
            dismissButton = { TextButton(onClick = vm::desistirDaRestauracao) { Text("Cancelar") } },
        )
    }
    if (e.restauracaoConfirmada) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Quase pronto") },
            text = { Text("Vou fechar a Caderneta. Abra o app de novo para ver os dados restaurados.") },
            confirmButton = { TextButton(onClick = { android.os.Process.killProcess(android.os.Process.myPid()) }) { Text("Fechar o app") } },
        )
    }
}
