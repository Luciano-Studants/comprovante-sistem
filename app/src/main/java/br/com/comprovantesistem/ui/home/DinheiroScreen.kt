package br.com.comprovantesistem.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones

@Composable
fun DinheiroScreen(
    onAReceber: () -> Unit,
    onAPagar: () -> Unit,
    onCompras: () -> Unit,
    onPrecoDeVenda: () -> Unit,
    onMetaCaixa: () -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
) {
    val r by vm.resumo.collectAsStateWithLifecycle()
    Tela(
        titulo = "Dinheiro",
        ajuda = "Aqui você acompanha o que tem a receber, o que tem a pagar, as compras de mercadoria e descobre o preço certo para vender.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CartaoGrande(Icones.Dinheiro, "A receber", Dinheiro.formatar(r.totalAReceberCent) + " esperados dos clientes", onAReceber)
            CartaoGrande(Icones.Recibo, "A pagar", Dinheiro.formatar(r.totalAPagarCent) + " em contas abertas", onAPagar)
            CartaoGrande(Icones.Caixa, "Compras", "Mercadorias que você comprou e quanto custou cada uma", onCompras)
            CartaoGrande(Icones.Etiqueta, "Preço de venda", "Descubra por quanto vender sem ter prejuízo", onPrecoDeVenda)
            CartaoGrande(Icones.Grafico, "Meta e caixa", "Quanto falta para a meta do mês e o que entra e sai nos próximos 30 dias", onMetaCaixa)
        }
    }
}

@Composable
private fun CartaoGrande(icone: ImageVector, titulo: String, detalhe: String, aoClicar: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { aoClicar() }) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Cores.AzulFundo),
                contentAlignment = Alignment.Center,
            ) { Icon(icone, contentDescription = null, tint = Cores.Azul, modifier = Modifier.size(28.dp)) }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                Text(detalhe, style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
            }
            Icon(Icones.Avancar, contentDescription = null, tint = Cores.TextoSecundario, modifier = Modifier.size(20.dp))
        }
    }
}
