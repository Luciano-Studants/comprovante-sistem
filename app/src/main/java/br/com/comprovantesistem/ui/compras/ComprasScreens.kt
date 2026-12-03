package br.com.comprovantesistem.ui.compras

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
    vm: ComprasViewModel = hiltViewModel(),
) {
    val compras by vm.compras.collectAsStateWithLifecycle()
    val detalhe by vm.detalhe.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    Tela("Compras de mercadoria", onVoltar) { padding ->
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
                    TextButton(onClick = { vm.cancelar(d.compra.id) }) { Text("Cancelar compra") }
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

    Tela("Registrar compra", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoData(f.data, { v -> vm.alterar { it.copy(data = v) } }, "Data da compra (DD/MM/AAAA)")
            Text("Fornecedor (opcional)", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                fornecedores.forEach { fo ->
                    FilterChip(
                        selected = f.fornecedorId == fo.id,
                        onClick = { vm.alterar { it.copy(fornecedorId = if (it.fornecedorId == fo.id) null else fo.id) } },
                        label = { Text(fo.nome) },
                    )
                }
            }
            OutlinedButton(onClick = { dialogoFornecedor = true }) { Text("Novo fornecedor") }

            Text("Produtos comprados *", style = MaterialTheme.typography.titleSmall)
            f.itens.forEachIndexed { i, item ->
                val calc = e.previa?.itens?.getOrNull(i)
                Column {
                    Text("${Numeros.milliParaCampo(item.qtdMilli)} x ${item.nome} a ${Dinheiro.formatar(item.precoCent)}" +
                        if (item.descontoCent > 0) " (desconto ${Dinheiro.formatar(item.descontoCent)})" else "")
                    calc?.let { Text("Custo real: ${Dinheiro.formatar(it.custoUnitCent)} por unidade", style = MaterialTheme.typography.bodySmall) }
                    TextButton(onClick = { vm.removerItem(item.produtoId) }) { Text("Remover") }
                }
            }
            OutlinedButton(onClick = { dialogoItem = true }) { Text("Adicionar produto") }

            Text("Custos de entrada e descontos", style = MaterialTheme.typography.titleSmall)
            CampoTexto(f.frete, { v -> vm.alterar { it.copy(frete = v) } }, "Frete (R$)", teclado = KeyboardType.Decimal)
            CampoTexto(f.seguro, { v -> vm.alterar { it.copy(seguro = v) } }, "Seguro (R$)", teclado = KeyboardType.Decimal)
            CampoTexto(f.outros, { v -> vm.alterar { it.copy(outros = v) } }, "Impostos e outros custos de entrada (R$)", teclado = KeyboardType.Decimal)
            CampoTexto(f.descontoGeral, { v -> vm.alterar { it.copy(descontoGeral = v) } }, "Desconto geral da compra (R$)", teclado = KeyboardType.Decimal)
            Text("Como ratear estes valores entre os produtos", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CriterioRateio.entries.forEach { c ->
                    FilterChip(selected = f.criterio == c, onClick = { vm.alterar { it.copy(criterio = c) } }, label = { Text(c.rotulo) })
                }
            }

            Text("Lançar também em Gastos?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(null to "Não", SituacaoLancamento.PENDENTE to "Conta a pagar", SituacaoLancamento.PAGA to "Já paga").forEach { (s, rot) ->
                    FilterChip(selected = f.lancarGasto == s, onClick = { vm.alterar { it.copy(lancarGasto = s) } }, label = { Text(rot) })
                }
            }
            CampoTexto(f.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observações", linhas = 2)

            e.previa?.let {
                HorizontalDivider()
                Text("Itens: ${Dinheiro.formatar(it.subtotalLiquidoCent)} + custos de entrada ${Dinheiro.formatar(it.entradaTotalCent)}" +
                    " − desconto ${Dinheiro.formatar(it.descontoGeralCent)}")
                Text("Total da compra: ${Dinheiro.formatar(it.totalCent)}", style = MaterialTheme.typography.titleMedium)
            }
            e.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = vm::salvar, enabled = f.itens.isNotEmpty() && e.previa != null, modifier = Modifier.fillMaxWidth()) {
                Text("Salvar compra")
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
        var escolhido by remember { mutableStateOf<ProdutoEntity?>(null) }
        var qtd by remember { mutableStateOf("1") }
        var preco by remember { mutableStateOf("") }
        var desconto by remember { mutableStateOf("") }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { dialogoItem = false },
            title = { Text("Adicionar produto") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    CampoTexto(termo, { vm.termo.value = it }, "Buscar produto")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        produtos.take(12).forEach { p ->
                            FilterChip(selected = escolhido?.id == p.id, onClick = { escolhido = p }, label = { Text(p.nome) })
                        }
                    }
                    CampoTexto(qtd, { qtd = it }, "Quantidade", teclado = KeyboardType.Decimal)
                    CampoTexto(preco, { preco = it }, "Preço unitário pago (R$)", teclado = KeyboardType.Decimal)
                    CampoTexto(desconto, { desconto = it }, "Desconto neste item (R$, total)", teclado = KeyboardType.Decimal)
                    erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = escolhido
                    if (p == null) erro = "Escolha o produto." else {
                        erro = vm.adicionarItem(p, qtd, preco, desconto)
                        if (erro == null) dialogoItem = false
                    }
                }) { Text("Adicionar") }
            },
            dismissButton = { TextButton(onClick = { dialogoItem = false }) { Text("Cancelar") } },
        )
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
