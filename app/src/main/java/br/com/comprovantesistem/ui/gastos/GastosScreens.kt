package br.com.comprovantesistem.ui.gastos

import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.componentes.Segmentado
import br.com.comprovantesistem.ui.componentes.ChipFiltro
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.local.entity.TipoGasto
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.ui.componentes.CampoData
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private fun rotuloMes(m: YearMonth) =
    m.month.getDisplayName(TextStyle.FULL, Locale("pt", "BR")).replaceFirstChar { it.uppercase() } + " de ${m.year}"

private fun rotuloSituacao(s: String, vencido: Boolean) = when (s) {
    SituacaoLancamento.PAGA -> "Paga"
    SituacaoLancamento.PENDENTE -> if (vencido) "Pendente · vencida" else "Pendente"
    SituacaoLancamento.PREVISTA -> "Prevista"
    SituacaoLancamento.CANCELADA -> "Cancelada"
    else -> s
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GastosScreen(
    onVoltar: () -> Unit,
    onNovo: () -> Unit,
    onEditar: (String) -> Unit = {},
    vm: GastosViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val formas by vm.formas.collectAsStateWithLifecycle()
    val mensagem by vm.mensagem.collectAsStateWithLifecycle()
    var filtro by remember { mutableStateOf<String?>(null) }
    var selecionado by remember { mutableStateOf<LinhaGasto?>(null) }
    var pagando by remember { mutableStateOf<LinhaGasto?>(null) }

    Tela("Contas e despesas", onVoltar, ajuda = "Todas as contas que você paga ou vai pagar. Toque em uma conta para marcar como paga ou desfazer.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = vm::mesAnterior) { Text("‹") }
                Text(rotuloMes(e.mes), style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = vm::mesSeguinte) { Text("›") }
            }
            val r = e.resumo
            Text("Total do mês: ${Dinheiro.formatar(r.totalCent)}", style = MaterialTheme.typography.titleLarge)
            Text("Pago: ${Dinheiro.formatar(r.pagoCent)} · A pagar: ${Dinheiro.formatar(r.pendenteCent)} · Previsto: ${Dinheiro.formatar(r.previstoCent)}")
            if (r.vencidoCent > 0) {
                Text("Vencido neste mês: ${Dinheiro.formatar(r.vencidoCent)}", color = MaterialTheme.colorScheme.error)
            }
            if (e.aPagarTotalCent > 0) {
                Text("Contas a pagar em todos os meses: ${Dinheiro.formatar(e.aPagarTotalCent)}" +
                    if (e.aPagarVencidoCent > 0) " (vencidas: ${Dinheiro.formatar(e.aPagarVencidoCent)})" else "")
            }
            if (r.porTipoCent.isNotEmpty()) {
                HorizontalDivider()
                Text("Por tipo", style = MaterialTheme.typography.titleSmall)
                TipoGasto.TODOS.filter { r.porTipoCent.containsKey(it) }.forEach {
                    Text("${TipoGasto.rotulo(it)}: ${Dinheiro.formatar(r.porTipoCent.getValue(it))}")
                }
                Text(
                    "Investimentos e custo de mercadoria aparecem separados das despesas; nenhum valor aqui é lucro ou prejuízo.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Button(onClick = onNovo, modifier = Modifier.fillMaxWidth()) { Text("Novo gasto") }
            mensagem?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            HorizontalDivider()
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filtro == null, onClick = { filtro = null }, label = { Text("Todos") })
                listOf(
                    SituacaoLancamento.PENDENTE to "A pagar",
                    SituacaoLancamento.PAGA to "Pagos",
                    SituacaoLancamento.PREVISTA to "Previstos",
                    SituacaoLancamento.CANCELADA to "Cancelados",
                ).forEach { (s, rot) ->
                    FilterChip(selected = filtro == s, onClick = { filtro = s }, label = { Text(rot) })
                }
            }
            val lista = e.linhas.filter { filtro == null || it.lancamento.situacao == filtro }
            if (lista.isEmpty()) Text("Nenhum lançamento neste período.")
            lista.forEach { linha ->
                val l = linha.lancamento
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    TextButton(onClick = { selecionado = linha }, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("${l.descricao} — ${Dinheiro.formatar(l.valorCent)}", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${linha.categoria} · vence ${Datas.isoParaTela(l.vencimento)} · ${rotuloSituacao(l.situacao, linha.vencido)}" +
                                    (linha.fornecedor?.let { " · $it" } ?: "") +
                                    (l.numeroRecorrencia?.let { " · parcela $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (linha.vencido) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }

    selecionado?.let { linha ->
        val l = linha.lancamento
        AlertDialog(
            onDismissRequest = { selecionado = null },
            title = { Text(l.descricao) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Valor: ${Dinheiro.formatar(l.valorCent)}")
                    Text("Categoria: ${linha.categoria} (${TipoGasto.rotulo(linha.tipo)})")
                    Text("Competência: ${Datas.isoParaTela(l.dataCompetencia)} · Vencimento: ${Datas.isoParaTela(l.vencimento)}")
                    Text("Situação: ${rotuloSituacao(l.situacao, linha.vencido)}")
                    l.dataPagamento?.let { Text("Pago em ${Datas.isoParaTela(it)}") }
                    l.observacoes?.let { Text("Obs.: $it") }
                }
            },
            confirmButton = {
                Column {
                    if (l.situacao == SituacaoLancamento.PENDENTE || l.situacao == SituacaoLancamento.PREVISTA) {
                        TextButton(onClick = { pagando = linha; selecionado = null }) { Text("Marcar como pago") }
                    }
                    if (l.situacao != SituacaoLancamento.CANCELADA) {
                        TextButton(onClick = { selecionado = null; onEditar(l.id) }) { Text("Editar esta conta") }
                    }
                    if (l.situacao == SituacaoLancamento.PREVISTA) {
                        TextButton(onClick = { vm.confirmarPrevisao(l.id); selecionado = null }) { Text("Confirmar como conta a pagar") }
                    }
                    if (l.situacao == SituacaoLancamento.PAGA) {
                        TextButton(onClick = { vm.desfazerPagamento(l.id); selecionado = null }) { Text("Desfazer pagamento") }
                    }
                    if (l.situacao != SituacaoLancamento.PAGA && l.situacao != SituacaoLancamento.CANCELADA) {
                        TextButton(onClick = { vm.cancelar(l.id); selecionado = null }) { Text("Cancelar lançamento") }
                    }
                }
            },
            dismissButton = { TextButton(onClick = { selecionado = null }) { Text("Fechar") } },
        )
    }

    pagando?.let { linha ->
        var data by remember { mutableStateOf(Datas.formatar(Datas.hoje())) }
        var formaId by remember { mutableStateOf<String?>(null) }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { pagando = null },
            title = { Text("Marcar como pago") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${linha.lancamento.descricao} — ${Dinheiro.formatar(linha.lancamento.valorCent)}")
                    CampoData(data, { data = it }, "Data do pagamento (DD/MM/AAAA)", erro)
                    Text("Forma de pagamento (opcional)")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        formas.forEach { f ->
                            FilterChip(selected = formaId == f.id, onClick = { formaId = if (formaId == f.id) null else f.id }, label = { Text(f.nome) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.pagar(linha.lancamento.id, data, formaId) { err -> erro = err; if (err == null) pagando = null } }) {
                    Text("Confirmar")
                }
            },
            dismissButton = { TextButton(onClick = { pagando = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GastoFormScreen(
    onVoltar: () -> Unit,
    vm: GastoFormViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val categorias by vm.categorias.collectAsStateWithLifecycle()
    val fornecedores by vm.fornecedores.collectAsStateWithLifecycle()
    val formas by vm.formas.collectAsStateWithLifecycle()
    var dialogoCategoria by remember { mutableStateOf(false) }
    var dialogoFornecedor by remember { mutableStateOf(false) }
    LaunchedEffect(e.salvo) { if (e.salvo) onVoltar() }
    val f = e.form
    val paga = f.situacao == SituacaoLancamento.PAGA

    val editando = e.editando
    var maisDetalhes by remember { mutableStateOf(editando) }
    LaunchedEffect(editando) { if (editando) maisDetalhes = true }
    val repete = (f.repeticoes.toIntOrNull() ?: 1) > 1
    Tela(
        if (editando) "Editar conta" else "Pagar uma conta",
        onVoltar,
        ajuda = "Anote uma conta que você pagou ou vai pagar: aluguel, luz, internet, fornecedor... Se ela se repete todo mês, ligue \"Repetir todo mês\".",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (e.editandoPaga) {
                Text("Esta conta já foi paga. Aqui você muda só o nome, o fornecedor e as observações. Para mudar o valor ou as datas, volte e use \"Desfazer pagamento\".", style = MaterialTheme.typography.bodyMedium)
            }
            e.erros["geral"]?.let { Text(it, color = Cores.Vermelho) }
            if (!e.editandoPaga) {
            Text("Que conta é essa?", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categorias.filter { it.ativa }.forEach { c ->
                    ChipFiltro(c.nome, f.categoriaId == c.id) { vm.alterar { it.copy(categoriaId = c.id) } }
                }
                ChipFiltro("+ Outra", false) { dialogoCategoria = true }
            }
            e.erros["categoria"]?.let { Text(it, color = Cores.Vermelho) }

            CampoTexto(f.valor, { v -> vm.alterar { it.copy(valor = v) } }, "Valor (R$)", e.erros["valor"], KeyboardType.Decimal)
            if (!editando) Segmentado(listOf("Já paguei", "Vou pagar depois"), if (paga) 0 else 1, { i ->
                vm.alterar { it.copy(situacao = if (i == 0) SituacaoLancamento.PAGA else SituacaoLancamento.PENDENTE) }
            })
            CampoData(
                f.vencimento, { v -> vm.alterar { it.copy(vencimento = v) } },
                if (paga) "Paguei em (DD/MM/AAAA)" else "Vence em (DD/MM/AAAA)", e.erros["vencimento"],
            )
            if (paga) {
                Text("Como pagou?", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    formas.forEach { fp ->
                        ChipFiltro(fp.nome, f.formaId == fp.id) { vm.alterar { it.copy(formaId = if (it.formaId == fp.id) null else fp.id) } }
                    }
                }
            } else if (!editando) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Repetir todo mês", style = MaterialTheme.typography.titleSmall)
                            Text("Para contas fixas, como aluguel e internet", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                        }
                        Switch(checked = repete, onCheckedChange = { on -> vm.alterar { it.copy(repeticoes = if (on) "12" else "1") } })
                    }
                }
                if (repete) {
                    CampoTexto(
                        f.repeticoes, { v -> vm.alterar { it.copy(repeticoes = v) } },
                        "Por quantos meses?", e.erros["repeticoes"], KeyboardType.Number,
                    )
                }
            }
            }
            e.erros["situacao"]?.let { Text(it, color = Cores.Vermelho) }
            e.erros["forma"]?.let { Text(it, color = Cores.Vermelho) }
            e.erros["descricao"]?.let { Text(it, color = Cores.Vermelho) }
            e.erros["competencia"]?.let { Text(it, color = Cores.Vermelho) }

            TextButton(onClick = { maisDetalhes = !maisDetalhes }) { Text(if (maisDetalhes) "Menos detalhes" else "Mais detalhes (nome, fornecedor, observação)") }
            if (maisDetalhes) {
                CampoTexto(f.descricao, { v -> vm.alterar { it.copy(descricao = v) } }, "Nome da conta (opcional)")
                Text("Fornecedor", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    fornecedores.forEach { fo ->
                        ChipFiltro(fo.nome, f.fornecedorId == fo.id) { vm.alterar { it.copy(fornecedorId = if (it.fornecedorId == fo.id) null else fo.id) } }
                    }
                    ChipFiltro("+ Novo", false) { dialogoFornecedor = true }
                }
                CampoTexto(f.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observações", linhas = 2)
            }
            Button(
                onClick = {
                    val nomeCat = categorias.firstOrNull { it.id == f.categoriaId }?.nome
                    vm.alterar { it.copy(descricao = it.descricao.ifBlank { nomeCat.orEmpty() }, competencia = it.vencimento) }
                    vm.salvar()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (editando) "Salvar alterações" else if (paga) "Registrar pagamento" else "Guardar conta") }
        }
    }

    if (dialogoCategoria) {
        var nome by remember { mutableStateOf("") }
        var tipo by remember { mutableStateOf(TipoGasto.FIXA) }
        var erro by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { dialogoCategoria = false },
            title = { Text("Nova categoria") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CampoTexto(nome, { nome = it }, "Nome", erro)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TipoGasto.TODOS.forEach { t ->
                            FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(TipoGasto.rotulo(t)) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.novaCategoria(nome, tipo) { err -> erro = err; if (err == null) dialogoCategoria = false } }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { dialogoCategoria = false }) { Text("Cancelar") } },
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
