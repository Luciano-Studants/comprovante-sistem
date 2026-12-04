package br.com.comprovantesistem.ui.navegacao

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones

enum class Aba(val rota: String, val rotulo: String, val icone: ImageVector) {
    INICIO("home", "Início", Icones.Casa),
    VENDAS("vendas?filtro={filtro}", "Vendas", Icones.Carrinho),
    DINHEIRO("dinheiro", "Dinheiro", Icones.Dinheiro),
    MAIS("mais", "Mais", Icones.Mais),
}

/** Barra flutuante e arredondada, sempre com ícone e palavra. */
@Composable
fun BarraInferior(rotaAtual: String?, aoEscolher: (Aba) -> Unit) {
    Row(
        modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)
            .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Color(0x1F2F5BEA), spotColor = Color(0x1F2F5BEA))
            .clip(RoundedCornerShape(28.dp)).background(Cores.Superficie).padding(6.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Aba.entries.forEach { aba ->
            val ativa = rotaAtual == aba.rota
            Column(
                modifier = Modifier.weight(1f).heightIn(min = 60.dp).clip(RoundedCornerShape(22.dp))
                    .background(if (ativa) Cores.AzulFundo else Color.Transparent)
                    .clickable { aoEscolher(aba) }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                val cor = if (ativa) Cores.Azul else Cores.TextoSecundario
                Icon(aba.icone, contentDescription = null, tint = cor, modifier = Modifier.size(26.dp))
                Text(aba.rotulo, style = MaterialTheme.typography.labelSmall, color = cor)
            }
        }
    }
}
