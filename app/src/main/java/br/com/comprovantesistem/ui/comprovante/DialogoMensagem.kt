package br.com.comprovantesistem.ui.comprovante

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.domain.mensagens.TipoMensagem
import br.com.comprovantesistem.ui.componentes.CampoTexto

fun rotuloTipoMensagem(nome: String): String =
    TipoMensagem.entries.firstOrNull { it.name == nome }?.rotulo ?: nome

/**
 * Mensagem manual ao cliente (DEC014): o sistema sugere um texto, o proprietário revisa/edita,
 * copia ou compartilha por conta própria. Nada é enviado automaticamente.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoMensagem(
    sugerir: suspend (TipoMensagem) -> String,
    telefone: String?,
    registrar: (TipoMensagem, String, Boolean) -> Unit,
    aoFechar: () -> Unit,
) {
    val contexto = LocalContext.current
    var tipo by remember { mutableStateOf(TipoMensagem.LEMBRETE) }
    var texto by remember { mutableStateOf("") }
    LaunchedEffect(tipo) { texto = sugerir(tipo) }

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Mensagem ao cliente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoMensagem.entries.forEach { t ->
                        FilterChip(selected = t == tipo, onClick = { tipo = t }, label = { Text(t.rotulo) })
                    }
                }
                CampoTexto(texto, { texto = it }, "Texto (editável)", linhas = 6, modifier = Modifier.fillMaxWidth())
                Text("Você revisa e envia por conta própria; o sistema não envia nem confirma leitura.")
                telefone?.let { Text("Telefone do cliente: $it") }
            }
        },
        confirmButton = {
            TextButton(
                enabled = texto.isNotBlank(),
                onClick = {
                    val envio = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, texto)
                    }
                    contexto.startActivity(Intent.createChooser(envio, "Compartilhar mensagem"))
                    registrar(tipo, texto, true)
                    aoFechar()
                },
            ) { Text("Compartilhar") }
        },
        dismissButton = {
            Column {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = {
                        val cm = contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("mensagem", texto))
                        registrar(tipo, texto, false)
                        aoFechar()
                    },
                ) { Text("Copiar") }
                TextButton(onClick = aoFechar) { Text("Fechar") }
            }
        },
    )
}
