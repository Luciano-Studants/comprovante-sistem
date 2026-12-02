@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package br.com.comprovantesistem.ui.vendas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.TipoEstorno
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.ui.comprovante.DialogoMensagem
import br.com.comprovantesistem.ui.comprovante.rotuloTipoMensagem
import br.com.comprovantesistem.domain.calculo.SituacaoFinanceira
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela

private fun rotuloStatus(status: String) = when (status) {
    Status.RASCUNHO -> "Rascunho"
    Status.ATIVA -> "Ativa"
    Status.CONCLUIDA -> "Concluída"
    Status.CANCELADA -> "Cancelada"
    else -> status
}

private fun rotuloSituacao(s: SituacaoFinanceira) = when (s) {
    SituacaoFinanceira.AGUARDANDO -> "Aguardando pagamento"
    SituacaoFinanceira.PARCIAL -> "Parcialmente paga"
    SituacaoFinanceira.PAGA -> "Paga"
}

// ---------------------------------------------------------------- lista

@Composable
fun VendasScreen(
    onVoltar: () -> Unit,
    onNova: () -> Unit,
    onAbrirRascunho: (String) -> Unit,
    onAbrirDetalhe: (String) -> Unit,
    vm: VendasViewModel = hiltViewModel(),
) {
    val vendas by vm.vendas.collectAsStateWithLifecycle()
    Tela(
        titulo = "Vendas",
        onVoltar = onVoltar,
        acoes = { TextButton(onClick = onNova) { Text("Nova") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (vendas.isEmpty()) Text("Nenhuma venda registrada.", modifier = Modifier.padding(16.dp))
            LazyColumn {
                items(vendas, key = { it.id }) { v ->
                    ListItem(
                        headlineContent = { Text("${v.numero} · ${v.clienteNome}") },
                        supportingContent = {
                            val saldo = if (v.status == Status.RASCUNHO) "" else " · saldo ${Dinheiro.formatar(v.saldoCent)}"
                            Text(
                                Datas.isoParaTela(v.dataVenda) + " · " + Dinheiro.formatar(v.totalCent) +
                                    " · " + rotuloStatus(v.status) + saldo,
                            )
                        },
                        modifier = Modifier.clickable {
                            if (v.status == Status.RASCUNHO) onAbrirRascunho(v.id) else onAbrirDetalhe(v.id)
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

// ---------------------------------------------------------------- formulário

@Composable
fun VendaFormScreen(
    onVoltar: () -> Unit,
    onFinalizada: (String) -> Unit,
    vm: VendaFormViewModel = hiltViewModel(),
) {
    val f by vm.form.collectAsStateWithLifecycle()
    val tela by vm.tela.collectAsStateWithLifecycle()
    val clientes by vm.clientes.collectAsStateWithLifecycle()
    val produtos by vm.produtos.collectAsStateWithLifecycle()
    val termoCliente by vm.termoCliente.collectAsStateWithLifecycle()
    val termoProduto by vm.termoProduto.collectAsStateWithLifecycle()
    val previa = f.previa()

    var dialogo by remember { mutableStateOf<DialogoVenda?>(null) }

    LaunchedEffect(tela.finalizadaId) { tela.finalizadaId?.let(onFinalizada) }
    LaunchedEffect(tela.descartada) { if (tela.descartada) onVoltar() }

    Tela(if (f.id == null) "Nova venda" else "Editar rascunho", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Cliente e data
            Text("Cliente", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(f.cliente?.nome ?: "Nenhum cliente selecionado", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { dialogo = DialogoVenda.Cliente }) {
                    Text(if (f.cliente == null) "Selecionar" else "Trocar")
                }
            }
            CampoTexto(f.dataVenda, { v -> vm.alterar { it.copy(dataVenda = v) } }, "Data da venda (DD/MM/AAAA)", teclado = KeyboardType.Number)

            // Itens
            Text("Itens", style = MaterialTheme.typography.titleMedium)
            f.itens.forEachIndexed { i, item ->
                CartaoItem(
                    indice = i + 1,
                    item = item,
                    totalItem = previa.calculada?.itens?.getOrNull(i)?.totalCent,
                    aoMudar = { transformar -> vm.alterarItem(item.chave, transformar) },
                    aoRemover = { vm.removerItem(item.chave) },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { dialogo = DialogoVenda.Produto }) { Text("Do catálogo") }
                OutlinedButton(onClick = { dialogo = DialogoVenda.Avulso }) { Text("Item avulso") }
            }

            // Desconto geral
            Text("Desconto geral", style = MaterialTheme.typography.titleMedium)
            EscolhaDesconto(f.descontoGeralTipo) { t -> vm.alterar { it.copy(descontoGeralTipo = t) } }
            if (f.descontoGeralTipo != TipoDescontoForm.NENHUM) {
                CampoTexto(
                    f.descontoGeral, { v -> vm.alterar { it.copy(descontoGeral = v) } },
                    if (f.descontoGeralTipo == TipoDescontoForm.PERCENTUAL) "Percentual (%)" else "Valor (R$)",
                    teclado = KeyboardType.Decimal,
                )
            }

            // Totais
            previa.calculada?.let { c ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Subtotal: ${Dinheiro.formatar(c.subtotalCent)}")
                        Text("Desconto geral: ${Dinheiro.formatar(c.descontoGeralCent)}")
                        Text("Total: ${Dinheiro.formatar(c.totalCent)}", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            previa.erroValores?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            // Pagamento
            Text("Condição de pagamento", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModoPagamento.entries.forEach { m ->
                    FilterChip(
                        selected = f.modo == m,
                        onClick = { vm.alterar { it.copy(modo = m) } },
                        label = {
                            Text(
                                when (m) {
                                    ModoPagamento.A_VISTA -> "À vista"
                                    ModoPagamento.PARCELADO -> "Parcelado"
                                    ModoPagamento.PERSONALIZADO -> "Personalizado"
                                },
                            )
                        },
                    )
                }
            }
            when (f.modo) {
                ModoPagamento.A_VISTA -> Text("Vencimento único na data da venda. O recebimento é registrado depois.")
                ModoPagamento.PARCELADO -> {
                    CampoTexto(f.qtdParcelas, { v -> vm.alterar { it.copy(qtdParcelas = v) } }, "Quantidade de parcelas", teclado = KeyboardType.Number)
                    CampoTexto(f.primeiraParcela, { v -> vm.alterar { it.copy(primeiraParcela = v) } }, "Vencimento da 1ª parcela (DD/MM/AAAA)", teclado = KeyboardType.Number)
                }
                ModoPagamento.PERSONALIZADO -> {
                    f.vencimentos.forEachIndexed { i, v ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CampoTexto(v.valor, { x -> vm.alterarParcela(v.chave) { it.copy(valor = x) } }, "Valor ${i + 1} (R$)", teclado = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                            CampoTexto(v.data, { x -> vm.alterarParcela(v.chave) { it.copy(data = x) } }, "Data", teclado = KeyboardType.Number, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.removerParcela(v.chave) }) { Text("Remover") }
                        }
                    }
                    OutlinedButton(onClick = vm::adicionarParcelaPersonalizada) { Text("Adicionar parcela") }
                }
            }
            previa.vencimentos?.let { lista ->
                Text("Parcelas previstas:", style = MaterialTheme.typography.labelLarge)
                lista.forEachIndexed { i, p ->
                    Text("${i + 1}. ${Datas.formatar(p.dataPrevista)} — ${Dinheiro.formatar(p.valorCent)}")
                }
            }
            previa.erroPagamento?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            CampoTexto(f.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observações", linhas = 2)

            tela.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            tela.mensagem?.let { Text(it) }

            Button(
                onClick = vm::salvarRascunho,
                enabled = !tela.carregando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salvar rascunho") }
            Button(
                onClick = { dialogo = DialogoVenda.ConfirmarFinalizacao },
                enabled = !tela.carregando,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Finalizar venda") }
            if (f.id != null) {
                TextButton(onClick = { dialogo = DialogoVenda.ConfirmarDescarte }, modifier = Modifier.fillMaxWidth()) {
                    Text("Descartar rascunho")
                }
            }
        }
    }

    when (dialogo) {
        DialogoVenda.Cliente -> SeletorCliente(
            clientes = clientes,
            termo = termoCliente,
            aoBuscar = { vm.termoCliente.value = it },
            aoEscolher = { c -> vm.alterar { it.copy(cliente = c) }; dialogo = null },
            aoFechar = { dialogo = null },
        )
        DialogoVenda.Produto -> SeletorProduto(
            produtos = produtos,
            termo = termoProduto,
            aoBuscar = { vm.termoProduto.value = it },
            aoEscolher = { p -> vm.adicionarProduto(p); dialogo = null },
            aoFechar = { dialogo = null },
        )
        DialogoVenda.Avulso -> DialogoItemAvulso(
            aoAdicionar = { d, p -> vm.adicionarAvulso(d, p).also { erro -> if (erro == null) dialogo = null } },
            aoFechar = { dialogo = null },
        )
        DialogoVenda.ConfirmarFinalizacao -> AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Finalizar venda?") },
            text = { Text("Depois de finalizada, a venda não poderá ser editada nem apagada. Correções serão feitas por cancelamento, estorno ou ajuste.") },
            confirmButton = { TextButton(onClick = { dialogo = null; vm.finalizar() }) { Text("Finalizar") } },
            dismissButton = { TextButton(onClick = { dialogo = null }) { Text("Voltar") } },
        )
        DialogoVenda.ConfirmarDescarte -> AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text("Descartar rascunho?") },
            text = { Text("O rascunho será apagado. Esta ação não pode ser desfeita.") },
            confirmButton = { TextButton(onClick = { dialogo = null; vm.descartar() }) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { dialogo = null }) { Text("Cancelar") } },
        )
        null -> Unit
    }
}

private enum class DialogoVenda { Cliente, Produto, Avulso, ConfirmarFinalizacao, ConfirmarDescarte }

@Composable
private fun EscolhaDesconto(atual: TipoDescontoForm, aoEscolher: (TipoDescontoForm) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TipoDescontoForm.entries.forEach { t ->
            FilterChip(
                selected = atual == t,
                onClick = { aoEscolher(t) },
                label = {
                    Text(
                        when (t) {
                            TipoDescontoForm.NENHUM -> "Sem desconto"
                            TipoDescontoForm.PERCENTUAL -> "Percentual"
                            TipoDescontoForm.FIXO -> "Valor fixo"
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun CartaoItem(
    indice: Int,
    item: ItemForm,
    totalItem: Long?,
    aoMudar: ((ItemForm) -> ItemForm) -> Unit,
    aoRemover: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$indice. ${item.descricao}" + if (item.produtoId == null) " (avulso)" else "",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(onClick = aoRemover) { Text("Remover") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto(item.qtd, { v -> aoMudar { it.copy(qtd = v) } }, "Quantidade", teclado = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                CampoTexto(item.preco, { v -> aoMudar { it.copy(preco = v) } }, "Preço unit. (R$)", teclado = KeyboardType.Decimal, modifier = Modifier.weight(1f))
            }
            EscolhaDesconto(item.tipoDesconto) { t -> aoMudar { it.copy(tipoDesconto = t) } }
            if (item.tipoDesconto != TipoDescontoForm.NENHUM) {
                CampoTexto(
                    item.valorDesconto, { v -> aoMudar { it.copy(valorDesconto = v) } },
                    if (item.tipoDesconto == TipoDescontoForm.PERCENTUAL) "Desconto (%)" else "Desconto (R$)",
                    teclado = KeyboardType.Decimal,
                )
            }
            totalItem?.let { Text("Total do item: ${Dinheiro.formatar(it)}") }
        }
    }
}

@Composable
private fun SeletorCliente(
    clientes: List<ClienteEntity>,
    termo: String,
    aoBuscar: (String) -> Unit,
    aoEscolher: (ClienteEntity) -> Unit,
    aoFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Selecionar cliente") },
        text = {
            Column {
                CampoTexto(termo, aoBuscar, "Buscar por nome ou telefone")
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(clientes, key = { it.id }) { c ->
                        ListItem(
                            headlineContent = { Text(c.nome) },
                            supportingContent = { Text(Telefone.formatar(c.telefone)) },
                            modifier = Modifier.clickable { aoEscolher(c) },
                        )
                    }
                }
                if (clientes.isEmpty()) Text("Nenhum cliente ativo encontrado. Cadastre em Clientes.")
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

@Composable
private fun SeletorProduto(
    produtos: List<ProdutoEntity>,
    termo: String,
    aoBuscar: (String) -> Unit,
    aoEscolher: (ProdutoEntity) -> Unit,
    aoFechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Produto do catálogo") },
        text = {
            Column {
                CampoTexto(termo, aoBuscar, "Buscar por nome ou código")
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(produtos, key = { it.id }) { p ->
                        ListItem(
                            headlineContent = { Text(p.nome) },
                            supportingContent = { Text(Dinheiro.formatar(p.precoCent)) },
                            modifier = Modifier.clickable { aoEscolher(p) },
                        )
                    }
                }
                if (produtos.isEmpty()) Text("Nenhum produto ativo encontrado.")
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

@Composable
private fun DialogoItemAvulso(
    aoAdicionar: (String, String) -> String?,
    aoFechar: () -> Unit,
) {
    var descricao by remember { mutableStateOf("") }
    var preco by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Item avulso") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoTexto(descricao, { descricao = it; erro = null }, "Descrição")
                CampoTexto(preco, { preco = it; erro = null }, "Preço unitário (R$)", erro, KeyboardType.Decimal)
                Text("Item avulso não é cadastrado no catálogo e não movimenta estoque.")
            }
        },
        confirmButton = { TextButton(onClick = { erro = aoAdicionar(descricao, preco) }) { Text("Adicionar") } },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

// ---------------------------------------------------------------- detalhe

private enum class DialogoDetalhe { Receber, Ajuste, Cancelar }

private fun rotuloCorrecao(e: EstornoAjusteEntity) = when (e.tipo) {
    TipoEstorno.CANCELAMENTO_VENDA -> "Cancelamento da venda"
    TipoEstorno.ESTORNO_RECEBIMENTO -> "Estorno de recebimento"
    TipoEstorno.ABATIMENTO -> "Abatimento"
    TipoEstorno.AJUSTE -> if (e.sentido == "debito") "Ajuste a débito (aumenta o saldo)" else "Ajuste a crédito (reduz o saldo)"
    else -> e.tipo
}

@Composable
fun VendaDetalheScreen(
    onVoltar: () -> Unit,
    onComprovante: (String) -> Unit = {},
    vm: VendaDetalheViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val formas by vm.formas.collectAsStateWithLifecycle()
    var dialogo by remember { mutableStateOf<DialogoDetalhe?>(null) }
    var mostrarMensagem by remember { mutableStateOf(false) }
    val registradas by vm.mensagensRegistradas.collectAsStateWithLifecycle()
    var recebimentoParaEstornar by remember { mutableStateOf<RecebimentoEntity?>(null) }

    Tela("Detalhe da venda", onVoltar) { padding ->
        val d = e.detalhe
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            e.mensagem?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            when {
                e.carregando -> Text("Carregando...")
                d == null -> Text("Venda não encontrada.")
                else -> {
                    val v = d.venda
                    val r = d.resumo
                    val cancelada = v.status == Status.CANCELADA
                    val saldoAReceber = if (cancelada) 0L else maxOf(r.saldoCent, 0L)
                    Text("Venda ${v.numeroOficial ?: v.numeroLocal}", style = MaterialTheme.typography.titleLarge)
                    Text("Cliente: ${d.cliente?.nome ?: "—"}")
                    Text("Data: ${Datas.isoParaTela(v.dataVenda)}")
                    Text("Status da venda: ${rotuloStatus(v.status)}")
                    HorizontalDivider()
                    Text("Itens", style = MaterialTheme.typography.titleMedium)
                    d.itens.forEach { i ->
                        Text(
                            "${Numeros.milliParaCampo(i.qtdMilli)} x ${i.descricao} — ${Dinheiro.formatar(i.totalItemCent)}" +
                                if (i.descontoItemCent > 0) " (desc. item ${Dinheiro.formatar(i.descontoItemCent)})" else "",
                        )
                    }
                    HorizontalDivider()
                    Text("Subtotal: ${Dinheiro.formatar(v.subtotalCent)}")
                    Text("Desconto geral: ${Dinheiro.formatar(v.descontoGeralCent)}")
                    Text("Total: ${Dinheiro.formatar(v.totalCent)}", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider()
                    Text("Financeiro", style = MaterialTheme.typography.titleMedium)
                    if (cancelada) {
                        Text("Venda cancelada: nada mais a receber.")
                        Text("Recebido (líquido de estornos): ${Dinheiro.formatar(r.recebidoLiquidoCent)}")
                        if (r.recebidoLiquidoCent > 0) {
                            Text(
                                "Há valores recebidos nesta venda. Se for devolver ao cliente, registre o estorno do recebimento.",
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        Text("Situação: ${rotuloSituacao(r.situacao)}" + if (r.temVencidos) " · com vencidos" else "")
                        Text("Recebido: ${Dinheiro.formatar(r.recebidoLiquidoCent)}")
                        if (r.ajustesLiquidosCent != 0L) Text("Abatimentos/ajustes: ${Dinheiro.formatar(r.ajustesLiquidosCent)}")
                        Text("Saldo: ${Dinheiro.formatar(saldoAReceber)}", style = MaterialTheme.typography.titleSmall)
                        if (r.temVencidos) {
                            Text("Vencido: ${Dinheiro.formatar(r.vencidoCent)} (${r.vencimentosAtrasados} parcela(s), maior atraso ${r.maiorAtrasoDias} dia(s))")
                        }
                    }
                    Text("Parcelas", style = MaterialTheme.typography.titleSmall)
                    d.vencimentos.forEach { p ->
                        Text("${p.numeroParcela}. ${Datas.isoParaTela(p.dataPrevista)} — ${Dinheiro.formatar(p.valorCent)}")
                    }

                    if (d.recebimentos.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Recebimentos", style = MaterialTheme.typography.titleMedium)
                        d.recebimentos.forEach { x ->
                            val estornado = d.estornadoPorRecebimento[x.id] ?: 0L
                            val restante = x.valorCent - estornado
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${Datas.isoParaTela(x.dataEfetiva)} — ${Dinheiro.formatar(x.valorCent)}")
                                    x.referencia?.let { Text("Ref.: $it", style = MaterialTheme.typography.bodySmall) }
                                    if (estornado > 0) {
                                        Text("Estornado: ${Dinheiro.formatar(estornado)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                TextButton(onClick = { vm.emitirPagamento(x.id, onComprovante) }) { Text("Comprovante") }
                                if (restante > 0) {
                                    TextButton(onClick = { recebimentoParaEstornar = x }) { Text("Estornar") }
                                }
                            }
                        }
                    }
                    if (d.estornosEAjustes.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Correções", style = MaterialTheme.typography.titleMedium)
                        d.estornosEAjustes.forEach { c ->
                            Text("${Datas.isoParaTela(c.dataOperacao)} — ${rotuloCorrecao(c)}: ${Dinheiro.formatar(c.valorCent)}")
                            Text("Motivo: ${c.motivo}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    v.observacoes?.let { Text("Observações: $it") }

                    HorizontalDivider()
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.emitirVenda(onComprovante) }) { Text("Comprovante de venda") }
                        OutlinedButton(onClick = { mostrarMensagem = true }) { Text("Mensagem ao cliente") }
                    }
                    if (registradas.isNotEmpty()) {
                        Text("Mensagens preparadas", style = MaterialTheme.typography.titleSmall)
                        registradas.forEach { m ->
                            Text(
                                "${rotuloTipoMensagem(m.tipo)} — ${if (m.estado == "compartilhada") "compartilhada" else "preparada"}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }

                    if (v.status == Status.ATIVA || v.status == Status.CONCLUIDA) {
                        HorizontalDivider()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { dialogo = DialogoDetalhe.Receber }, enabled = saldoAReceber > 0) {
                                Text("Registrar recebimento")
                            }
                            OutlinedButton(onClick = { dialogo = DialogoDetalhe.Ajuste }) { Text("Abatimento / ajuste") }
                            OutlinedButton(onClick = { dialogo = DialogoDetalhe.Cancelar }) { Text("Cancelar venda") }
                        }
                    }
                }
            }
        }
        val saldoAtual = e.detalhe?.let { if (it.venda.status == Status.CANCELADA) 0L else maxOf(it.resumo.saldoCent, 0L) } ?: 0L
        when (dialogo) {
            DialogoDetalhe.Receber -> DialogoRecebimento(saldoAtual, formas, e.processando, vm::receber) { dialogo = null }
            DialogoDetalhe.Ajuste -> DialogoAjuste(e.processando, vm::ajustar) { dialogo = null }
            DialogoDetalhe.Cancelar -> DialogoCancelamento(e.processando, vm::cancelar) { dialogo = null }
            null -> Unit
        }
        if (mostrarMensagem) {
            DialogoMensagem(
                sugerir = vm::sugerirMensagem,
                telefone = vm.telefoneCliente(),
                registrar = vm::registrarMensagem,
                aoFechar = { mostrarMensagem = false },
            )
        }
        recebimentoParaEstornar?.let { rec ->
            val estornado = e.detalhe?.estornadoPorRecebimento?.get(rec.id) ?: 0L
            DialogoEstorno(rec, rec.valorCent - estornado, e.processando, vm::estornar) { recebimentoParaEstornar = null }
        }
    }
}

@Composable
private fun DialogoRecebimento(
    saldoCent: Long,
    formas: List<FormaPagamentoEntity>,
    processando: Boolean,
    aoConfirmar: (String, String, String?, String, (String?) -> Unit) -> Unit,
    aoFechar: () -> Unit,
) {
    var valor by remember { mutableStateOf(Dinheiro.paraCampo(saldoCent)) }
    var data by remember { mutableStateOf(Datas.formatar(Datas.hoje())) }
    var formaEscolhida by remember { mutableStateOf<String?>(null) }
    var referencia by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    val formaId = formaEscolhida ?: formas.firstOrNull()?.id

    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Registrar recebimento") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Saldo em aberto: ${Dinheiro.formatar(saldoCent)}")
                CampoTexto(valor, { valor = it; erro = null }, "Valor recebido (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(data, { data = it; erro = null }, "Data do recebimento (DD/MM/AAAA)", teclado = KeyboardType.Number)
                Text("Forma de pagamento")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    formas.forEach { f ->
                        FilterChip(selected = formaId == f.id, onClick = { formaEscolhida = f.id }, label = { Text(f.nome) })
                    }
                }
                CampoTexto(referencia, { referencia = it }, "Referência (ex.: código PIX) — opcional")
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processando,
                onClick = {
                    aoConfirmar(valor, data, formaId, referencia) { msg -> if (msg == null) aoFechar() else erro = msg }
                },
            ) { Text("Registrar") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

@Composable
private fun DialogoAjuste(
    processando: Boolean,
    aoConfirmar: (OpcaoAjuste, String, String, (String?) -> Unit) -> Unit,
    aoFechar: () -> Unit,
) {
    var opcao by remember { mutableStateOf(OpcaoAjuste.ABATIMENTO) }
    var valor by remember { mutableStateOf("") }
    var motivo by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Abatimento / ajuste") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(opcao == OpcaoAjuste.ABATIMENTO, { opcao = OpcaoAjuste.ABATIMENTO }, { Text("Abatimento") })
                    FilterChip(opcao == OpcaoAjuste.AJUSTE_CREDITO, { opcao = OpcaoAjuste.AJUSTE_CREDITO }, { Text("Ajuste a crédito") })
                    FilterChip(opcao == OpcaoAjuste.AJUSTE_DEBITO, { opcao = OpcaoAjuste.AJUSTE_DEBITO }, { Text("Ajuste a débito") })
                }
                Text(
                    if (opcao == OpcaoAjuste.AJUSTE_DEBITO) "Débito aumenta o valor devido pelo cliente."
                    else "Crédito reduz o valor devido pelo cliente.",
                )
                CampoTexto(valor, { valor = it; erro = null }, "Valor (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(motivo, { motivo = it; erro = null }, "Justificativa *", linhas = 2)
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processando,
                onClick = { aoConfirmar(opcao, valor, motivo) { msg -> if (msg == null) aoFechar() else erro = msg } },
            ) { Text("Registrar") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}

@Composable
private fun DialogoCancelamento(
    processando: Boolean,
    aoConfirmar: (String, (String?) -> Unit) -> Unit,
    aoFechar: () -> Unit,
) {
    var motivo by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Cancelar venda?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("A venda continua no histórico e os recebimentos já registrados não são apagados. Esta ação não pode ser desfeita.")
                CampoTexto(motivo, { motivo = it; erro = null }, "Justificativa *", linhas = 2)
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processando,
                onClick = { aoConfirmar(motivo) { msg -> if (msg == null) aoFechar() else erro = msg } },
            ) { Text("Cancelar venda") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Voltar") } },
    )
}

@Composable
private fun DialogoEstorno(
    recebimento: RecebimentoEntity,
    restanteCent: Long,
    processando: Boolean,
    aoConfirmar: (String, String, String, (String?) -> Unit) -> Unit,
    aoFechar: () -> Unit,
) {
    var valor by remember(recebimento.id) { mutableStateOf(Dinheiro.paraCampo(restanteCent)) }
    var motivo by remember(recebimento.id) { mutableStateOf("") }
    var erro by remember(recebimento.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text("Estornar recebimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recebimento de ${Dinheiro.formatar(recebimento.valorCent)} em ${Datas.isoParaTela(recebimento.dataEfetiva)}. Ainda estornável: ${Dinheiro.formatar(restanteCent)}.")
                CampoTexto(valor, { valor = it; erro = null }, "Valor a estornar (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(motivo, { motivo = it; erro = null }, "Justificativa *", linhas = 2)
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processando,
                onClick = { aoConfirmar(recebimento.id, valor, motivo) { msg -> if (msg == null) aoFechar() else erro = msg } },
            ) { Text("Estornar") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}
