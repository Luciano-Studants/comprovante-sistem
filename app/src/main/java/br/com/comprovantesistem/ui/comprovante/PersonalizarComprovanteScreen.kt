package br.com.comprovantesistem.ui.comprovante

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.PersonalizacaoComprovante
import br.com.comprovantesistem.domain.comprovante.CorComprovante
import br.com.comprovantesistem.domain.comprovante.PaletaComprovante
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Icones
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class PersonalizarComprovanteViewModel @Inject constructor(
    private val personalizacao: PersonalizacaoComprovante,
) : ViewModel() {
    val cor = personalizacao.cor
    val versaoLogo = personalizacao.versaoLogo

    fun escolherCor(id: String) = personalizacao.definirCor(id)
    fun removerLogo() = personalizacao.removerLogo()

    suspend fun carregarLogo(): Bitmap? = withContext(Dispatchers.IO) { personalizacao.carregarLogo() }

    fun usarLogo(uri: Uri, aoTerminar: (Boolean) -> Unit) {
        viewModelScope.launch { aoTerminar(withContext(Dispatchers.IO) { personalizacao.salvarLogo(uri) }) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalizarComprovanteScreen(onVoltar: () -> Unit, vm: PersonalizarComprovanteViewModel = hiltViewModel()) {
    val cor by vm.cor.collectAsStateWithLifecycle()
    val versao by vm.versaoLogo.collectAsStateWithLifecycle()
    val logo by produceState<Bitmap?>(null, versao) { value = if (versao > 0) vm.carregarLogo() else null }
    val contexto = LocalContext.current
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.usarLogo(uri) { ok ->
            if (!ok) Toast.makeText(contexto, "Não consegui usar essa imagem. Escolha outra foto.", Toast.LENGTH_LONG).show()
        }
    }

    Tela("Personalizar comprovante", onVoltar, ajuda = "Coloque a logo da sua loja e escolha uma cor suave para o fundo. Os comprovantes que você enviar daqui para frente já saem com o seu estilo. Os dados (nome, telefone, rodapé) são os de \"Dados da loja\".") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Assim fica o seu comprovante", style = MaterialTheme.typography.titleSmall)
            PreviaComprovante(cor, logo)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Logo da loja", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (logo == null) "Você ainda não escolheu uma logo. Ela aparece no alto do comprovante." else "Sua logo já aparece no alto do comprovante.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = { escolher.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (logo == null) "Escolher a logo" else "Trocar a logo")
                    }
                    if (logo != null) {
                        OutlinedButton(onClick = vm::removerLogo, modifier = Modifier.fillMaxWidth()) { Text("Tirar a logo") }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cor de fundo", style = MaterialTheme.typography.titleSmall)
                    Text("Escolha uma cor suave. O nome da loja e os títulos usam a cor combinada.", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PaletaComprovante.CORES.forEach { c ->
                            OpcaoCor(c, selecionada = c.id == cor.id) { vm.escolherCor(c.id) }
                        }
                    }
                }
            }
            Text(
                "Os comprovantes já enviados não mudam. Ao reenviar um comprovante, ele sai com o estilo atual.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun OpcaoCor(c: CorComprovante, selecionada: Boolean, aoClicar: () -> Unit) {
    Column(
        modifier = Modifier.width(76.dp).clickable(onClick = aoClicar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(Color(c.fundo), CircleShape)
                .border(if (selecionada) 3.dp else 1.dp, if (selecionada) Color(c.destaque) else Color(0xFFD5DAE5), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selecionada) Icon(Icones.Confirmar, contentDescription = "Escolhida", tint = Color(c.destaque), modifier = Modifier.size(26.dp))
        }
        Text(c.nome, style = MaterialTheme.typography.bodySmall, fontWeight = if (selecionada) FontWeight.SemiBold else FontWeight.Normal)
    }
}

/** Miniatura de como o comprovante vai ficar, com a logo e a cor escolhidas. */
@Composable
private fun PreviaComprovante(cor: CorComprovante, logo: Bitmap?) {
    val destaque = Color(cor.destaque)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(cor.fundo), RoundedCornerShape(18.dp))
            .border(BorderStroke(1.dp, Color(0xFFD5DAE5)), RoundedCornerShape(18.dp))
            .padding(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (logo != null) {
                Image(logo.asImageBitmap(), contentDescription = "Logo da loja", modifier = Modifier.heightIn(max = 64.dp))
            }
            Text("Nome da sua loja", color = destaque, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            HorizontalDivider(color = destaque.copy(alpha = 0.4f))
            Text("COMPROVANTE DE VENDA", color = destaque, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("1 x Vestido · Tam. M", style = MaterialTheme.typography.bodyMedium, color = Color.Black)
                Text("R$ 120,00", style = MaterialTheme.typography.bodyMedium, color = Color.Black)
            }
            HorizontalDivider(color = destaque.copy(alpha = 0.4f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", style = MaterialTheme.typography.titleSmall, color = Color.Black)
                Text("R$ 120,00", style = MaterialTheme.typography.titleSmall, color = Color.Black)
            }
        }
    }
}
