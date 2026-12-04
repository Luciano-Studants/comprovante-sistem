package br.com.comprovantesistem.ui.vendas

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.dao.LojaPerfilDao
import br.com.comprovantesistem.data.local.entity.EstadoMensagem
import br.com.comprovantesistem.data.repository.MensagemRepository
import br.com.comprovantesistem.data.repository.VendaRepository
import br.com.comprovantesistem.domain.mensagens.ContextoMensagem
import br.com.comprovantesistem.domain.mensagens.MensagensCliente
import br.com.comprovantesistem.domain.mensagens.TipoMensagem
import br.com.comprovantesistem.ui.componentes.CampoTexto
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class PreparoLembrete(val texto: String, val telefone: String?, val clienteNome: String)

@HiltViewModel
class LembreteCobrancaViewModel @Inject constructor(
    private val vendas: VendaRepository,
    private val perfilDao: LojaPerfilDao,
    private val mensagens: MensagemRepository,
) : ViewModel() {
    private var clienteId: String? = null
    private var vendaId: String? = null

    suspend fun preparar(id: String): PreparoLembrete? {
        val d = vendas.detalhe(id) ?: return null
        clienteId = d.venda.clienteId; vendaId = d.venda.id
        val loja = perfilDao.atual().first()?.nome ?: "nossa loja"
        val r = d.resumo
        val texto = MensagensCliente.cobrancaGentil(
            ContextoMensagem(
                lojaNome = loja, clienteNome = d.cliente?.nome ?: "",
                vendaNumero = d.venda.numeroOficial?.toString() ?: d.venda.numeroLocal,
                totalCent = d.venda.totalCent, recebidoCent = r.recebidoLiquidoCent, saldoCent = r.saldoCent,
                proximoVencimento = r.proximoVencimento, vencidoCent = r.vencidoCent,
                parcelasAtrasadas = r.vencimentosAtrasados, maiorAtrasoDias = r.maiorAtrasoDias,
            ),
        )
        return PreparoLembrete(texto, d.cliente?.telefone, d.cliente?.nome ?: "")
    }

    fun registrar(texto: String, enviada: Boolean) {
        val c = clienteId ?: return
        viewModelScope.launch {
            mensagens.registrar(c, vendaId, TipoMensagem.COBRANCA.name, texto, if (enviada) EstadoMensagem.COMPARTILHADA else EstadoMensagem.PREPARADA)
        }
    }
}

/** "Lembrar cliente": mensagem pronta e educada, que a empresária revisa e manda pelo WhatsApp (nada é enviado sozinho). */
@Composable
fun DialogoLembreteCobranca(vendaId: String, aoFechar: () -> Unit, vm: LembreteCobrancaViewModel = hiltViewModel()) {
    val contexto = LocalContext.current
    var preparo by remember { mutableStateOf<PreparoLembrete?>(null) }
    var texto by remember { mutableStateOf("") }
    LaunchedEffect(vendaId) { vm.preparar(vendaId)?.let { preparo = it; texto = it.texto } }

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(preparo?.clienteNome?.takeIf { it.isNotBlank() }?.let { "Lembrar $it" } ?: "Lembrar cliente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto(texto, { texto = it }, "Mensagem (você pode mudar)", linhas = 6, modifier = Modifier.fillMaxWidth())
                Text(
                    if (preparo?.telefone != null) "Vai abrir o WhatsApp com a conversa deste cliente. Você revisa e toca em enviar."
                    else "Este cliente não tem telefone cadastrado. Você escolhe para quem enviar.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = texto.isNotBlank(),
                onClick = {
                    val digitos = preparo?.telefone?.filter { it.isDigit() }.orEmpty()
                    val intent = if (digitos.length >= 12) {
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digitos?text=" + Uri.encode(texto)))
                    } else {
                        Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, texto) }, "Enviar lembrete")
                    }
                    runCatching { contexto.startActivity(intent) }
                    vm.registrar(texto, true)
                    aoFechar()
                },
            ) { Text("Abrir no WhatsApp") }
        },
        dismissButton = {
            Column {
                TextButton(
                    enabled = texto.isNotBlank(),
                    onClick = {
                        (contexto.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("mensagem", texto))
                        vm.registrar(texto, false)
                        aoFechar()
                    },
                ) { Text("Copiar") }
                TextButton(onClick = aoFechar) { Text("Fechar") }
            }
        },
    )
}
