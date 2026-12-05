@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package br.com.comprovantesistem.ui.produtos

import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.componentes.ChipFiltro
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
    val fornecedores by vm.fornecedores.collectAsStateWithLifecycle()
    var dialogoFornecedor by remember { mutableStateOf(false) }
    var ajustando by remember { mutableStateOf(false) }
    val movimentos by vm.movimentos.collectAsStateWithLifecycle()
    LaunchedEffect(e.salvo) { if (e.salvo) onVoltar() }
    val contextoFoto = androidx.compose.ui.platform.LocalContext.current
    val arquivoCamera = remember { java.io.File(java.io.File(contextoFoto.cacheDir, "comprovantes").apply { mkdirs() }, "foto_produto_tmp.jpg") }
    val avisoFoto = { ok: Boolean ->
        if (!ok) android.widget.Toast.makeText(contextoFoto, "Não consegui usar essa imagem. Escolha outra foto.", android.widget.Toast.LENGTH_LONG).show()
    }
    val galeria = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) vm.usarFoto(uri, avisoFoto)
    }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        if (ok) vm.usarFoto(android.net.Uri.fromFile(arquivoCamera), avisoFoto)
    }

    Tela(if (e.id == null) "Novo produto" else "Editar produto", onVoltar, ajuda = "Cadastre o nome e o preço de venda do produto. O custo aparece quando você registra uma compra.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoTexto(e.form.nome, { v -> vm.alterar { it.copy(nome = v) } }, "Nome do produto * (ex.: Vestido floral)", e.erros["nome"])
            Text("Tamanho", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PP", "P", "M", "G", "GG", "Único").forEach { t ->
                    ChipFiltro(t, e.form.tamanho == t) { vm.alterar { it.copy(tamanho = if (it.tamanho == t) "" else t) } }
                }
            }
            CampoTexto(e.form.tamanho, { v -> vm.alterar { it.copy(tamanho = v) } }, "Ou digite o tamanho (ex.: 38, 42)")
            CampoTexto(e.form.cor, { v -> vm.alterar { it.copy(cor = v) } }, "Cor (ex.: Rosa)")
            Text("Vendido por", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("un", "peça", "par", "conjunto", "kit", "metro").forEach { u ->
                    ChipFiltro(u, e.form.unidade == u) { vm.alterar { it.copy(unidade = u) } }
                }
            }
            Text("Fornecedor (de quem você compra)", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fornecedores.forEach { fo ->
                    ChipFiltro(fo.nome, e.form.fornecedorId == fo.id) { vm.alterar { it.copy(fornecedorId = if (it.fornecedorId == fo.id) null else fo.id) } }
                }
                ChipFiltro("+ Novo fornecedor", false) { dialogoFornecedor = true }
            }
            CampoTexto(
                e.form.preco, { v -> vm.alterar { it.copy(preco = v) } }, "Preço de venda (R$) *",
                e.erros["preco"], KeyboardType.Decimal,
            )
            CampoTexto(
                e.form.custo, { v -> vm.alterar { it.copy(custo = v) } }, "Custo (R$) — atualizado sozinho a cada compra",
                e.erros["custo"], KeyboardType.Decimal,
            )
            run {
                val custo = Dinheiro.paraCentavos(e.form.custo) ?: 0L
                val preco = Dinheiro.paraCentavos(e.form.preco) ?: 0L
                if (custo > 0 && preco > 0) {
                    val lucro = preco - custo
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Quanto sobra em cada venda", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                            Text(
                                (if (lucro >= 0) "Sobra " else "Falta ") + Dinheiro.formatar(kotlin.math.abs(lucro)) + " por unidade (antes de taxas e despesas)",
                                style = MaterialTheme.typography.titleSmall, color = if (lucro >= 0) Cores.Verde else Cores.Vermelho,
                            )
                        }
                    }
                }
            }
            CampoTexto(e.form.codigo, { v -> vm.alterar { it.copy(codigo = v) } }, "Código (opcional)", e.erros["codigo"])
            CampoTexto(e.form.categoria, { v -> vm.alterar { it.copy(categoria = v) } }, "Categoria (ex.: Vestidos)")
            CampoTexto(e.form.descricao, { v -> vm.alterar { it.copy(descricao = v) } }, "Observações", linhas = 2)
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    MiniaturaProduto(if (e.removerFoto) null else e.fotoNome, 96.dp, e.fotoNova)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Foto do produto", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { galeria.launch("image/*") }) { Text("Galeria") }
                            OutlinedButton(onClick = { camera.launch(androidx.core.content.FileProvider.getUriForFile(contextoFoto, contextoFoto.packageName + ".fileprovider", arquivoCamera)) }) { Text("Câmera") }
                        }
                        if (e.fotoNova != null || (e.fotoNome != null && !e.removerFoto)) {
                            androidx.compose.material3.TextButton(onClick = { vm.tirarFoto() }) { Text("Tirar a foto") }
                        }
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Controlar estoque", style = MaterialTheme.typography.titleSmall)
                            Text("O app desconta nas vendas e soma nas compras, e avisa quando estiver acabando.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                        }
                        Switch(checked = e.form.controlaEstoque, onCheckedChange = { v -> vm.alterar { it.copy(controlaEstoque = v) } })
                    }
                    if (e.form.controlaEstoque) {
                        if (e.jaControlava) {
                            val qtd = br.com.comprovantesistem.domain.Numeros.milliParaCampo(e.estoqueAtualMilli)
                            Text("Em estoque agora: $qtd ${e.form.unidade}", style = MaterialTheme.typography.titleMedium,
                                color = if (e.estoqueAtualMilli <= 0) Cores.Vermelho else Cores.Texto)
                            OutlinedButton(onClick = { ajustando = true }, modifier = Modifier.fillMaxWidth()) { Text("Contei e quero corrigir o estoque") }
                        } else {
                            CampoTexto(e.form.estoque, { v -> vm.alterar { it.copy(estoque = v) } }, "Quantas você tem agora?", e.erros["estoque"], KeyboardType.Decimal)
                        }
                        CampoTexto(e.form.estoqueMinimo, { v -> vm.alterar { it.copy(estoqueMinimo = v) } }, "Avisar quando sobrar só (opcional)", e.erros["estoqueMinimo"], KeyboardType.Decimal)
                        if (e.jaControlava && movimentos.isNotEmpty()) {
                            Text("Últimas movimentações", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                            movimentos.take(5).forEach { m ->
                                val sinal = if (m.qtdMilli > 0) "+" else ""
                                Text(
                                    br.com.comprovantesistem.data.local.entity.TipoMovimento.rotulo(m.tipo) + (m.motivo?.let { " ($it)" } ?: "") +
                                        ": $sinal" + br.com.comprovantesistem.domain.Numeros.milliParaCampo(m.qtdMilli) +
                                        " → " + br.com.comprovantesistem.domain.Numeros.milliParaCampo(m.saldoAposMilli),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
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

    if (ajustando) {
        var novo by remember { mutableStateOf("") }
        var motivo by remember { mutableStateOf("") }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { ajustando = false },
            title = { Text("Corrigir o estoque") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoTexto(novo, { novo = it }, "Quantas existem de verdade?", erro, KeyboardType.Decimal)
                    Text("Por que está mudando?", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Contagem", "Perda ou defeito", "Doação ou brinde", "Devolução").forEach { m ->
                            ChipFiltro(m, motivo == m) { motivo = m }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.ajustarEstoque(novo, motivo) { err -> erro = err; if (err == null) ajustando = false } }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { ajustando = false }) { Text("Cancelar") } },
        )
    }
    if (dialogoFornecedor) {
        var nome by remember { mutableStateOf("") }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { dialogoFornecedor = false },
            title = { Text("Novo fornecedor") },
            text = { CampoTexto(nome, { nome = it }, "Nome do fornecedor", erro) },
            confirmButton = {
                TextButton(onClick = { vm.novoFornecedor(nome) { err -> erro = err; if (err == null) dialogoFornecedor = false } }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { dialogoFornecedor = false }) { Text("Cancelar") } },
        )
    }
}
