package br.com.comprovantesistem.ui.produtos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela


@Composable
fun ProdutoFormScreen(
    onVoltar: () -> Unit,
    onCustos: (String) -> Unit = {},
    onPrecificar: (String) -> Unit = {},
    vm: ProdutoFormViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(e.salvo) { if (e.salvo) onVoltar() }

    Tela(if (e.id == null) "Novo produto" else "Editar produto", onVoltar, ajuda = "Cadastre o nome e o preço de venda do produto. O custo aparece quando você registra uma compra.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoTexto(e.form.nome, { v -> vm.alterar { it.copy(nome = v) } }, "Nome *", e.erros["nome"])
            CampoTexto(e.form.codigo, { v -> vm.alterar { it.copy(codigo = v) } }, "Código", e.erros["codigo"])
            CampoTexto(e.form.categoria, { v -> vm.alterar { it.copy(categoria = v) } }, "Categoria")
            CampoTexto(
                e.form.preco, { v -> vm.alterar { it.copy(preco = v) } }, "Preço de venda (R$) *",
                e.erros["preco"], KeyboardType.Decimal,
            )
            CampoTexto(
                e.form.custo, { v -> vm.alterar { it.copy(custo = v) } }, "Custo de aquisição (R$)",
                e.erros["custo"], KeyboardType.Decimal,
            )
            CampoTexto(e.form.descricao, { v -> vm.alterar { it.copy(descricao = v) } }, "Descrição", linhas = 3)
            if (e.id != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = e.form.ativo, onCheckedChange = { v -> vm.alterar { it.copy(ativo = v) } })
                    Text(if (e.form.ativo) "Produto ativo" else "Produto inativo (histórico preservado)")
                }
            }
            Button(onClick = vm::salvar, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
            e.id?.let { pid ->
                OutlinedButton(onClick = { onCustos(pid) }, modifier = Modifier.fillMaxWidth()) { Text("Histórico de custos") }
                OutlinedButton(onClick = { onPrecificar(pid) }, modifier = Modifier.fillMaxWidth()) { Text("Descobrir o preço de venda") }
            }
        }
    }
}
