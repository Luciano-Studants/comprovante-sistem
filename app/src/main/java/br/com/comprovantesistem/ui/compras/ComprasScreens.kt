package br.com.comprovantesistem.ui.compras

import br.com.comprovantesistem.ui.componentes.Segmentado
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.componentes.ChipFiltro
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import br.com.comprovantesistem.ui.componentes.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoCompra
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.compras.CriterioRateio
import br.com.comprovantesistem.ui.componentes.CampoData
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela

private fun textoVariacao(anterior: Long, novo: Long, bp: Long?): String {
    val sinal = if (novo >= anterior) "subiu" else "caiu"
    val pct = bp?.let { " (${Numeros.basisPointsParaCampo(kotlin.math.abs(it))}%)" }.orEmpty()
    return "$sinal de ${Dinheiro.formatar(anterior)} para ${Dinheiro.formatar(novo)}$pct"
}

@Composable
fun ComprasScreen(
    onVoltar: () -> Unit,
    onNova: () -> Unit,
    onCorrigir: (String) -> Unit = {},
    vm: ComprasViewModel = hiltViewModel(),
) {
    val compras by vm.compras.collectAsStateWithLifecycle()
    val detalhe by vm.detalhe.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    Tela("Compras", onVoltar, ajuda = "As mercadorias que você comprou e quanto custou cada compra. Toque em uma compra para ver o custo real de cada produto.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(onClick = onNova, modifier = Modifier.fillMaxWidth()) { Text("Registrar compra") }
            mensagem?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (compras.isEmpty()) Text("Nenhuma compra registrada.")
            compras.forEach { l ->
                TextButton(onClick = { vm.abrir(l) }, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("${Datas.isoParaTela(l.compra.dataCompra)} — ${Dinheiro.formatar(l.compra.totalCent)}", style = MaterialTheme.typography.titleSmall)
                        Text(
                            (l.fornecedor ?: "Sem fornecedor") + if (l.compra.situacao == SituacaoCompra.CANCELADA) " · cancelada" else "",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
    detalhe?.let { d ->
        AlertDialog(
            onDismissRequest = vm::fechar,
            title = { Text("Compra de ${Datas.isoParaTela(d.compra.dataCompra)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(d.fornecedor ?: "Sem fornecedor")
                    d.itens.forEach {
                        Text("${Numeros.milliParaCampo(it.item.qtdMilli)} x ${it.produto}: custo real ${Dinheiro.formatar(it.item.custoUnitCent)} /un (total ${Dinheiro.formatar(it.item.custoTotalCent)})")
                    }
                    HorizontalDivider()
                    Text("Frete ${Dinheiro.formatar(d.compra.freteCent)} · Seguro ${Dinheiro.formatar(d.compra.seguroCent)} · Outros ${Dinheiro.formatar(d.compra.outrosCent)}")
                    if (d.compra.descontoGeralCent > 0) Text("Desconto geral: ${Dinheiro.formatar(d.compra.descontoGeralCent)}")
                    Text("Total da compra: ${Dinheiro.formatar(d.compra.totalCent)}", style = MaterialTheme.typography.titleSmall)
                    if (d.compra.lancamentoId != null) Text("Gasto vinculado em Gastos.")
                }
            },
            confirmButton = {
                if (d.compra.situacao == SituacaoCompra.ATIVA) {
                    Column {
                        TextButton(onClick = { vm.fechar(); onCorrigir(d.compra.id) }) { Text("Corrigir esta compra") }
                        TextButton(onClick = { vm.cancelar(d.compra.id) }) { Text("Cancelar compra") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = vm::fechar) { Text("Fechar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompraFormScreen(
    onVoltar: () -> Unit,
    vm: CompraFormViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val fornecedores by vm.fornecedores.collectAsStateWithLifecycle()
    val produtos by vm.produtos.collectAsStateWithLifecycle()
    val termo by vm.termo.collectAsStateWithLifecycle()
    var dialogoItem by remember { mutableStateOf(false) }
    var dialogoFornecedor by remember { mutableStateOf(false) }
    val f = e.form

    if (e.salvo && e.variacoes.isEmpty()) LaunchedEffect(Unit) { onVoltar() }

    var maisCustos by remember { mutableStateOf(false) }
    LaunchedEffect(e.corrigindo) { if (e.corrigindo) maisCustos = true }
    Tela(
        if (e.corrigindo) "Corrigir compra" else "Comprar mercadoria",
        onVoltar,
        ajuda = "Registre o que você comprou para revender. O app soma frete e descontos e mostra o custo real de cada produto, para você saber o preço certo de venda.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("De quem comprou?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fornecedores.forEach { fo ->
                    ChipFiltro(fo.nome, f.fornecedorId == fo.id) { vm.alterar { it.copy(fornecedorId = if (it.fornecedorId == fo.id) null else fo.id) } }
                }
                ChipFiltro("+ Novo", false) { dialogoFornecedor = true }
            }
            CampoData(f.data, { v -> vm.alterar { it.copy(data = v) } }, "Data da compra (DD/MM/AAAA)")

            Text("O que comprou?", style = MaterialTheme.typography.titleSmall)
            f.itens.forEachIndexed { i, item ->
                val calc = e.previa?.itens?.getOrNull(i)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.nome, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${Numeros.milliParaCampo(item.qtdMilli)} × ${Dinheiro.formatar(item.precoCent)}" +
                                    if (item.descontoCent > 0) " (desconto ${Dinheiro.formatar(item.descontoCent)})" else "",
                                style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                            )
                            calc?.let { Text("Custo real: ${Dinheiro.formatar(it.custoUnitCent)} cada", style = MaterialTheme.typography.bodySmall, color = Cores.Azul) }
                        }
                        TextButton(onClick = { vm.removerItem(item.produtoId) }) { Text("Tirar") }
                    }
                }
            }
            OutlinedButton(onClick = { dialogoItem = true }, modifier = Modifier.fillMaxWidth()) { Text("Adicionar produto") }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Frete e desconto", style = MaterialTheme.typography.titleSmall)
                    CampoTexto(f.frete, { v -> vm.alterar { it.copy(frete = v) } }, "Frete (R$)", teclado = KeyboardType.Decimal)
                    CampoTexto(f.descontoGeral, { v -> vm.alterar { it.copy(descontoGeral = v) } }, "Desconto na compra (R$)", teclado = KeyboardType.Decimal)
                    TextButton(onClick = { maisCustos = !maisCustos }) { Text(if (maisCustos) "Menos opções" else "Mais custos (seguro, impostos, rateio)") }
                    if (maisCustos) {
                        CampoTexto(f.seguro, { v -> vm.alterar { it.copy(seguro = v) } }, "Seguro (R$)", teclado = KeyboardType.Decimal)
                        CampoTexto(f.outros, { v -> vm.alterar { it.copy(outros = v) } }, "Impostos e outros custos (R$)", teclado = KeyboardType.Decimal)
                        Text("Como dividir frete e desconto entre os produtos", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CriterioRateio.entries.forEach { c -> ChipFiltro(c.rotulo, f.criterio == c) { vm.alterar { it.copy(criterio = c) } } }
                        }
                    }
                }
            }

            Text("Essa compra já foi paga?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SituacaoLancamento.PAGA to "Já paguei", SituacaoLancamento.PENDENTE to "Vou pagar depois", null to "Não registrar como conta").forEach { (sit, rot) ->
                    ChipFiltro(rot, f.lancarGasto == sit) { vm.alterar { it.copy(lancarGasto = sit) } }
                }
            }
            CampoTexto(f.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observações (opcional)", linhas = 2)

            e.previa?.let {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Custo real da compra", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                        Text("Produtos ${Dinheiro.formatar(it.subtotalLiquidoCent)} + frete e custos ${Dinheiro.formatar(it.entradaTotalCent)} − desconto ${Dinheiro.formatar(it.descontoGeralCent)}", style = MaterialTheme.typography.bodySmall)
                        Text(Dinheiro.formatar(it.totalCent), style = MaterialTheme.typography.headlineSmall, color = Cores.Azul)
                    }
                }
            }
            e.erro?.let { Text(it, color = Cores.Vermelho) }
            Button(onClick = vm::salvar, enabled = f.itens.isNotEmpty() && e.previa != null, modifier = Modifier.fillMaxWidth()) {
                Text(if (e.corrigindo) "Salvar correção" else "Guardar compra")
            }
        }
    }

    if (e.salvo && e.variacoes.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = onVoltar,
            title = { Text("Compra registrada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("O custo de referência dos produtos foi atualizado. Vendas anteriores não mudam.")
                    e.variacoes.forEach {
                        Text("${it.produtoNome}: ${textoVariacao(it.variacao.anteriorCent, it.variacao.novoCent, it.variacao.basisPoints)}")
                    }
                    Text("Revise os preços de venda dos produtos que ficaram mais caros.")
                }
            },
            confirmButton = { TextButton(onClick = onVoltar) { Text("Ok") } },
        )
    }

    if (dialogoItem) {
        DialogoItemCompra(vm, produtos, termo) { dialogoItem = false }
    }
    if (dialogoFornecedor) {
        var nome by remember { mutableStateOf("") }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { dialogoFornecedor = false },
            title = { Text("Novo fornecedor") },
            text = { CampoTexto(nome, { nome = it }, "Nome", erro) },
            confirmButton = {
                TextButton(onClick = { vm.novoFornecedor(nome) { err -> erro = err; if (err == null) dialogoFornecedor = false } }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { dialogoFornecedor = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun ProdutoCustosScreen(
    onVoltar: () -> Unit,
    vm: ProdutoCustosViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    Tela("Histórico de custos", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            e.produto?.let {
                Text(it.nome, style = MaterialTheme.typography.titleLarge)
                Text("Custo de referência atual: ${Dinheiro.formatar(it.custoCent)}")
                Text("Preço de venda: ${Dinheiro.formatar(it.precoCent)}")
            }
            e.medioCent?.let { Text("Custo médio ponderado das compras: ${Dinheiro.formatar(it)}") }
            e.variacao?.let {
                Text(
                    "Última compra ${textoVariacao(it.anteriorCent, it.novoCent, it.basisPoints)}",
                    color = if (it.aumentou) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider()
            Text("Compras (custo real por unidade)", style = MaterialTheme.typography.titleSmall)
            if (e.historico.isEmpty()) Text("Nenhuma compra registrada para este produto.")
            e.historico.forEach {
                Text("${Datas.isoParaTela(it.dataVigencia)} — ${Dinheiro.formatar(it.custoUnitCent)}")
            }
            Text(
                "O custo mostrado vem das compras; vendas já feitas mantêm o custo que tinham no momento da venda.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}


/** Adicionar item à compra: escolher um produto já cadastrado ou cadastrar um novo (já fica em Produtos). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DialogoItemCompra(
    vm: CompraFormViewModel,
    produtos: List<ProdutoEntity>,
    termo: String,
    aoFechar: () -> Unit,
) {
    var novo by remember { mutableStateOf(produtos.isEmpty()) }
    var escolhido by remember { mutableStateOf<ProdutoEntity?>(null) }
    var nome by remember { mutableStateOf("") }
    var tamanho by remember { mutableStateOf("") }
    var cor by remember { mutableStateOf("") }
    var unidade by remember { mutableStateOf("un") }
    var qtd by remember { mutableStateOf("1") }
    var custo by remember { mutableStateOf("") }
    var precoVenda by remember { mutableStateOf("") }
    var desconto by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var trabalhando by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Adicionar produto à compra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Segmentado(listOf("Já cadastrado", "Produto novo"), if (novo) 1 else 0, { novo = it == 1; erro = null })
                if (!novo) {
                    CampoTexto(termo, { vm.termo.value = it }, "Buscar produto")
                    if (produtos.isEmpty()) Text("Nenhum produto encontrado. Use \"Produto novo\".", color = Cores.TextoSecundario)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        produtos.take(20).forEach { p ->
                            ChipFiltro(p.nomeCompleto(), escolhido?.id == p.id) { escolhido = p; if (custo.isBlank() && p.custoCent > 0) custo = Dinheiro.paraCampo(p.custoCent) }
                        }
                    }
                } else {
                    CampoTexto(nome, { nome = it }, "Nome do produto (ex.: Vestido floral)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PP", "P", "M", "G", "GG", "Único").forEach { t -> ChipFiltro(t, tamanho == t) { tamanho = if (tamanho == t) "" else t } }
                    }
                    CampoTexto(tamanho, { tamanho = it }, "Tamanho (ex.: M, 38)")
                    CampoTexto(cor, { cor = it }, "Cor (ex.: Rosa)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("un", "peça", "par", "conjunto", "kit", "metro").forEach { u -> ChipFiltro(u, unidade == u) { unidade = u } }
                    }
                    CampoTexto(precoVenda, { precoVenda = it }, "Preço de venda (R$)", teclado = KeyboardType.Decimal)
                }
                CampoTexto(qtd, { qtd = it }, "Quantidade comprada", teclado = KeyboardType.Decimal)
                CampoTexto(custo, { custo = it }, "Quanto pagou em cada unidade (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(desconto, { desconto = it }, "Desconto neste item (R$, total)", teclado = KeyboardType.Decimal)
                Text("O frete e os descontos da compra são divididos entre os produtos para chegar ao custo real.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                erro?.let { Text(it, color = Cores.Vermelho) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !trabalhando,
                onClick = {
                    if (!novo) {
                        val p = escolhido
                        if (p == null) erro = "Escolha o produto." else {
                            erro = vm.adicionarItem(p, qtd, custo, desconto)
                            if (erro == null) aoFechar()
                        }
                    } else {
                        trabalhando = true
                        vm.adicionarNovoProduto(nome, tamanho, cor, unidade, qtd, custo, precoVenda, desconto) { err ->
                            trabalhando = false
                            erro = err
                            if (err == null) aoFechar()
                        }
                    }
                },
            ) { Text("Adicionar") }
        },
        dismissButton = {
            Column {
                if (novo) {
                    TextButton(
                        enabled = !trabalhando,
                        onClick = {
                            trabalhando = true
                            vm.adicionarNovoProduto(nome, tamanho, cor, unidade, qtd, custo, precoVenda, desconto) { err ->
                                trabalhando = false
                                erro = err
                                if (err == null) { tamanho = ""; cor = ""; qtd = "1" }
                            }
                        },
                    ) { Text("Adicionar e fazer outro tamanho/cor") }
                }
                TextButton(onClick = aoFechar) { Text("Cancelar") }
            }
        },
    )
}
