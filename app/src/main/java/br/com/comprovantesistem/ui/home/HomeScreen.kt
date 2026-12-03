package br.com.comprovantesistem.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.ui.componentes.Tela

@Composable
fun HomeScreen(
    onVendas: () -> Unit,
    onClientes: () -> Unit,
    onProdutos: () -> Unit,
    onFormas: () -> Unit,
    onLoja: () -> Unit,
    onGastos: () -> Unit = {},
    onCompras: () -> Unit = {},
    onPrecificacao: () -> Unit = {},
    onRelatorios: () -> Unit = {},
    onAlertas: () -> Unit = {},
    onAtualizacao: () -> Unit = {},
    onBloquear: (() -> Unit)? = null,
) {
    Tela("Caderneta") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(onClick = onVendas, modifier = Modifier.fillMaxWidth()) { Text("Vendas") }
            Button(onClick = onClientes, modifier = Modifier.fillMaxWidth()) { Text("Clientes") }
            Button(onClick = onGastos, modifier = Modifier.fillMaxWidth()) { Text("Gastos") }
            Button(onClick = onCompras, modifier = Modifier.fillMaxWidth()) { Text("Compras de mercadoria") }
            Button(onClick = onPrecificacao, modifier = Modifier.fillMaxWidth()) { Text("Precificação") }
            Button(onClick = onRelatorios, modifier = Modifier.fillMaxWidth()) { Text("Relatórios") }
            Button(onClick = onAlertas, modifier = Modifier.fillMaxWidth()) { Text("Alertas e recomendações") }
            Button(onClick = onProdutos, modifier = Modifier.fillMaxWidth()) { Text("Produtos") }
            Button(onClick = onFormas, modifier = Modifier.fillMaxWidth()) { Text("Formas de pagamento") }
            Button(onClick = onLoja, modifier = Modifier.fillMaxWidth()) { Text("Perfil da loja") }
            OutlinedButton(onClick = onAtualizacao, modifier = Modifier.fillMaxWidth()) { Text("Atualização do app") }
            onBloquear?.let { bloquear ->
                OutlinedButton(onClick = bloquear, modifier = Modifier.fillMaxWidth()) { Text("Bloquear o app") }
            }
        }
    }
}
