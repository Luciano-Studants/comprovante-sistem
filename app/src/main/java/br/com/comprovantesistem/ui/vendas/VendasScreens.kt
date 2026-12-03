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
import br.com.comprovantesistem.ui.componentes.Etiqueta
import br.com.comprovantesistem.ui.componentes.TipoEtiqueta
import br.com.comprovantesistem.ui.tema.Cores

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
    TipoEstorno.ESTORNO_RECEBIMENTO -> "Recebimento desfeito"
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

    Tela(
        "Detalhe da venda",
        onVoltar,
        ajuda = "Aqui você vê tudo desta venda: o que foi vendido, as parcelas e o que já foi recebido. Use os botões de baixo para receber, enviar o comprovante ou corrigir algo.",
    ) { padding ->
        val d = e.detalhe
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            e.mensagem?.let { Text(it, color = Cores.Verde) }
            when {
                e.carregando -> Text("Carregando...")
                d == null -> Text("Venda não encontrada.")
                else -> {
                    val v = d.venda
                    val r = d.resumo
                    val cancelada = v.status == Status.CANCELADA
                    val saldoAReceber = if (cancelada) 0L else maxOf(r.saldoCent, 0L)
                    val pago = if (cancelada) 0L else (v.totalCent - saldoAReceber).coerceAtLeast(0)
                    val hoje = Datas.hoje().toString()
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Venda ${v.numeroOficial ?: v.numeroLocal}", style = MaterialTheme.typography.titleMedium)
                                when {
                                    cancelada -> Etiqueta("Cancelada", TipoEtiqueta.ATENCAO)
                                    saldoAReceber <= 0 -> Etiqueta("Paga", TipoEtiqueta.OK)
                                    r.temVencidos -> Etiqueta("Atrasada", TipoEtiqueta.ATRASO)
                                    else -> Etiqueta("A receber", TipoEtiqueta.AGUARDA)
                                }
                            }
                            Text("${d.cliente?.nome ?: "—"} · ${Datas.isoParaTela(v.dataVenda)}", color = Cores.TextoSecundario)
                            Text(Dinheiro.formatar(v.totalCent), style = MaterialTheme.typography.headlineSmall)
                            if (cancelada) {
                                Text("Venda cancelada: nada mais a receber.")
                                if (r.recebidoLiquidoCent > 0) {
                                    Text(
                                        "Já entraram ${Dinheiro.formatar(r.recebidoLiquidoCent)} nesta venda. Se for devolver ao cliente, use \"Desfazer um recebimento\".",
                                        color = Cores.Vermelho,
                                    )
                                }
                            } else {
                                Text("Recebido ${Dinheiro.formatar(pago)} · Falta ${Dinheiro.formatar(saldoAReceber)}", color = Cores.TextoSecundario)
                                if (r.temVencidos) {
                                    Text("Atrasado: ${Dinheiro.formatar(r.vencidoCent)} (${r.vencimentosAtrasados} parcela(s), há ${r.maiorAtrasoDias} dia(s))", color = Cores.Vermelho)
                                }
                            }
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Produtos", style = MaterialTheme.typography.titleSmall)
                            d.itens.forEach { i ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${Numeros.milliParaCampo(i.qtdMilli)} × ${i.descricao}", modifier = Modifier.weight(1f))
                                    Text(Dinheiro.formatar(i.totalItemCent), style = MaterialTheme.typography.titleSmall)
                                }
                            }
                            if (v.descontoGeralCent > 0) Text("Desconto: ${Dinheiro.formatar(v.descontoGeralCent)}", color = Cores.Verde)
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Parcelas", style = MaterialTheme.typography.titleSmall)
                            var acumulado = 0L
                            d.vencimentos.forEach { p ->
                                acumulado += p.valorCent
                                val paga = !cancelada && pago >= acumulado
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.numeroParcela}ª · ${Datas.isoParaTela(p.dataPrevista)}")
                                        Text(Dinheiro.formatar(p.valorCent), style = MaterialTheme.typography.titleSmall)
                                    }
                                    when {
                                        cancelada -> Etiqueta("Cancelada", TipoEtiqueta.ATENCAO)
                                        paga -> Etiqueta("Paga", TipoEtiqueta.OK)
                                        p.dataPrevista < hoje -> Etiqueta("Atrasada", TipoEtiqueta.ATRASO)
                                        else -> Etiqueta("A receber", TipoEtiqueta.AGUARDA)
                                    }
                                }
                            }
                        }
                    }
                    if (d.recebimentos.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Recebimentos", style = MaterialTheme.typography.titleSmall)
                                d.recebimentos.forEach { x ->
                                    val estornado = d.estornadoPorRecebimento[x.id] ?: 0L
                                    val restante = x.valorCent - estornado
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${Datas.isoParaTela(x.dataEfetiva)} — ${Dinheiro.formatar(x.valorCent)}")
                                            x.referencia?.let { Text("Ref.: $it", style = MaterialTheme.typography.bodySmall) }
                                            if (estornado > 0) Text("Desfeito: ${Dinheiro.formatar(estornado)}", style = MaterialTheme.typography.bodySmall, color = Cores.Vermelho)
                                        }
                                        TextButton(onClick = { vm.emitirPagamento(x.id, onComprovante) }) { Text("Comprovante") }
                                        if (restante > 0) TextButton(onClick = { recebimentoParaEstornar = x }) { Text("Desfazer") }
                                    }
                                }
                            }
                        }
                    }
                    if (d.estornosEAjustes.isNotEmpty()) {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Correções", style = MaterialTheme.typography.titleSmall)
                                d.estornosEAjustes.forEach { c ->
                                    Text("${Datas.isoParaTela(c.dataOperacao)} — ${rotuloCorrecao(c)}: ${Dinheiro.formatar(c.valorCent)}")
                                    Text("Motivo: ${c.motivo}", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                                }
                            }
                        }
                    }
                    v.observacoes?.let { Text("Observações: $it", color = Cores.TextoSecundario) }

                    if (v.status == Status.ATIVA || v.status == Status.CONCLUIDA) {
                        Button(onClick = { dialogo = DialogoDetalhe.Receber }, enabled = saldoAReceber > 0, modifier = Modifier.fillMaxWidth()) {
                            Text("Receber uma parcela")
                        }
                    }
                    OutlinedButton(onClick = { vm.emitirVenda(onComprovante) }, modifier = Modifier.fillMaxWidth()) { Text("Enviar comprovante") }
                    OutlinedButton(onClick = { mostrarMensagem = true }, modifier = Modifier.fillMaxWidth()) { Text("Mensagem ao cliente") }
                    if (registradas.isNotEmpty()) {
                        registradas.forEach { m ->
                            Text(
                                "${rotuloTipoMensagem(m.tipo)} — ${if (m.estado == "compartilhada") "enviada" else "preparada"}",
                                style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                            )
                        }
                    }
                    if (v.status == Status.ATIVA || v.status == Status.CONCLUIDA) {
                        OutlinedButton(onClick = { dialogo = DialogoDetalhe.Ajuste }, modifier = Modifier.fillMaxWidth()) { Text("Dar desconto ou ajustar") }
                        OutlinedButton(onClick = { dialogo = DialogoDetalhe.Cancelar }, modifier = Modifier.fillMaxWidth()) { Text("Cancelar esta venda") }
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
        title = { Text("Desconto ou ajuste") },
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
        title = { Text("Desfazer recebimento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Recebimento de ${Dinheiro.formatar(recebimento.valorCent)} em ${Datas.isoParaTela(recebimento.dataEfetiva)}. Ainda pode ser desfeito: ${Dinheiro.formatar(restanteCent)}.")
                CampoTexto(valor, { valor = it; erro = null }, "Valor a desfazer (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(motivo, { motivo = it; erro = null }, "Justificativa *", linhas = 2)
                erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processando,
                onClick = { aoConfirmar(recebimento.id, valor, motivo) { msg -> if (msg == null) aoFechar() else erro = msg } },
            ) { Text("Desfazer") }
        },
        dismissButton = { TextButton(onClick = aoFechar) { Text("Cancelar") } },
    )
}
