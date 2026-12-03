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
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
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
import br.com.comprovantesistem.ui.componentes.CampoData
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
internal fun EscolhaDesconto(atual: TipoDescontoForm, aoEscolher: (TipoDescontoForm) -> Unit) {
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
internal fun DialogoItemAvulso(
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
                CampoData(data, { data = it; erro = null }, "Data do recebimento (DD/MM/AAAA)")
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
