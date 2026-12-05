@file:OptIn(ExperimentalLayoutApi::class)

package br.com.comprovantesistem.ui.vendas

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.CampoData
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import br.com.comprovantesistem.ui.componentes.Segmentado
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones
import kotlinx.coroutines.launch

private const val TOTAL_PASSOS = 5

private fun tituloDoPasso(p: Int) = when (p) {
    1 -> "Quem está comprando?"
    2 -> "O que foi vendido?"
    3 -> "Como vai pagar?"
    4 -> "Confira a venda"
    else -> "Pronto!"
}

/** Assistente de venda em 5 passos: cliente, produtos, pagamento, confira, pronto. */
@Composable
fun VendaFormScreen(
    onVoltar: () -> Unit,
    onDetalhe: (String) -> Unit,
    onNovoCliente: () -> Unit,
    onInicio: () -> Unit,
    vm: VendaFormViewModel = hiltViewModel(),
) {
    val f by vm.form.collectAsStateWithLifecycle()
    val tela by vm.tela.collectAsStateWithLifecycle()
    var passo by rememberSaveable { mutableIntStateOf(1) }
    var sair by remember { mutableStateOf(false) }
    var saindo by remember { mutableStateOf(false) }
    val concluida = tela.finalizadaId != null
    val atual = if (concluida) 5 else passo

    LaunchedEffect(f.cliente?.id) { if (vm.clienteDaPasta && passo == 1 && f.cliente != null) passo = 2 }
    LaunchedEffect(f.id) { if (f.id != null && passo == 1 && f.cliente != null) passo = 2 }
    LaunchedEffect(tela.descartada) { if (tela.descartada) onVoltar() }
    LaunchedEffect(tela.mensagem, tela.erro, saindo) {
        if (saindo && tela.mensagem != null) onVoltar()
        if (saindo && tela.erro != null) saindo = false
    }

    fun voltar() {
        when {
            concluida -> onInicio()
            passo > 1 -> passo -= 1
            f.cliente == null && f.itens.isEmpty() -> onVoltar()
            else -> sair = true
        }
    }
    BackHandler { voltar() }

    Tela(
        titulo = tituloDoPasso(atual),
        onVoltar = if (concluida) null else ::voltar,
        ajuda = "Siga os passos, um de cada vez. Você pode voltar a qualquer momento para mudar alguma coisa.",
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(horizontal = 16.dp)) {
            Cabecalho(atual)
            Column(modifier = Modifier.weight(1f).padding(top = 12.dp)) {
                when (atual) {
                    1 -> PassoCliente(vm, onNovoCliente) { passo = 2 }
                    2 -> PassoProdutos(vm) { passo = 3 }
                    3 -> PassoPagamento(vm) { passo = 4 }
                    4 -> PassoConfira(vm, aoMudar = { passo = it })
                    else -> PassoPronto(vm, onDetalhe, onInicio)
                }
            }
        }
    }

    if (sair) {
        AlertDialog(
            onDismissRequest = { sair = false },
            title = { Text("Sair da venda?") },
            text = { Text("Você pode guardar esta venda como \"venda em andamento\" e continuar depois.") },
            confirmButton = {
                TextButton(onClick = {
                    sair = false
                    if (f.cliente == null) onVoltar() else { saindo = true; vm.salvarRascunho() }
                }) { Text("Guardar e sair") }
            },
            dismissButton = {
                Column {
                    TextButton(onClick = { sair = false; onVoltar() }) { Text("Sair sem guardar") }
                    TextButton(onClick = { sair = false }) { Text("Continuar vendendo") }
                }
            },
        )
    }
}

@Composable
private fun Cabecalho(passo: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Passo $passo de $TOTAL_PASSOS", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..TOTAL_PASSOS) {
                Box(
                    modifier = Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(50))
                        .background(if (i <= passo) Cores.Azul else Cores.ContornoSuave),
                )
            }
        }
    }
}

// ------------------------------------------------------------------ passo 1

@Composable
private fun PassoCliente(vm: VendaFormViewModel, onNovoCliente: () -> Unit, avancar: () -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val clientes by vm.clientes.collectAsStateWithLifecycle()
    val termo by vm.termoCliente.collectAsStateWithLifecycle()
    var esperandoAvulso by remember { mutableStateOf(false) }
    LaunchedEffect(f.cliente?.id, esperandoAvulso) { if (esperandoAvulso && f.cliente != null) { esperandoAvulso = false; avancar() } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CampoTexto(termo, { vm.termoCliente.value = it }, "Buscar por nome ou telefone")
        f.cliente?.let {
            Text("Escolhido: ${it.nome}", style = MaterialTheme.typography.titleSmall, color = Cores.Azul)
        }
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (clientes.isEmpty()) {
                Text("Nenhum cliente encontrado. Cadastre um novo ou venda para um cliente avulso.", color = Cores.TextoSecundario)
            }
            clientes.filter { it.nome != "Cliente avulso" }.forEach { c ->
                Card(modifier = Modifier.fillMaxWidth().clickable { vm.escolherCliente(c); avancar() }) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(c.nome, style = MaterialTheme.typography.titleSmall)
                        if (c.telefone.isNotBlank()) {
                            Text(Telefone.formatar(c.telefone), style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onNovoCliente, modifier = Modifier.fillMaxWidth()) { Text("Cadastrar novo cliente") }
        OutlinedButton(onClick = { esperandoAvulso = true; vm.usarClienteAvulso() }, modifier = Modifier.fillMaxWidth()) { Text("Cliente avulso") }
        if (f.cliente != null) Button(onClick = avancar, modifier = Modifier.fillMaxWidth()) { Text("Continuar") }
    }
}

// ------------------------------------------------------------------ passo 2

@Composable
private fun Contador(qtd: String, aoMenos: () -> Unit, aoMais: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        BotaoRedondo(Icones.Remover, "Diminuir", aoMenos)
        Text(qtd, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(40.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        BotaoRedondo(Icones.Adicionar, "Aumentar", aoMais)
    }
}

@Composable
private fun BotaoRedondo(icone: ImageVector, descricao: String, aoClicar: () -> Unit) {
    Box(
        modifier = Modifier.size(44.dp).clip(CircleShape).background(Cores.AzulFundo).clickable { aoClicar() },
        contentAlignment = Alignment.Center,
    ) { Icon(icone, contentDescription = descricao, tint = Cores.Azul, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun PassoProdutos(vm: VendaFormViewModel, avancar: () -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val produtos by vm.produtos.collectAsStateWithLifecycle()
    val termo by vm.termoProduto.collectAsStateWithLifecycle()
    var avulso by remember { mutableStateOf(false) }
    var desconto by remember { mutableStateOf(f.descontoGeralTipo != TipoDescontoForm.NENHUM) }
    val previa = f.previa()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CampoTexto(termo, { vm.termoProduto.value = it }, "Buscar produto")
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            f.itens.filter { it.produtoId == null }.forEach { item ->
                CartaoProduto(item.descricao + " (avulso)", Dinheiro.formatar(Dinheiro.paraCentavos(item.preco) ?: 0), item.qtd,
                    { vm.ajustarItem(item.chave, -1) }, { vm.ajustarItem(item.chave, 1) })
            }
            if (produtos.isEmpty()) Text("Nenhum produto encontrado. Cadastre em Vendas > Produtos ou use um item avulso.", color = Cores.TextoSecundario)
            produtos.forEach { p: ProdutoEntity ->
                val item = f.itens.firstOrNull { it.produtoId == p.id }
                CartaoProduto(p.nomeCompleto(), Dinheiro.formatar(p.precoCent) + " · " + p.unidade + textoEstoque(p), item?.qtd ?: "0",
                    { vm.ajustarProduto(p, -1) }, { vm.ajustarProduto(p, 1) })
            }
            OutlinedButton(onClick = { avulso = true }, modifier = Modifier.fillMaxWidth()) { Text("Item avulso (sem cadastro)") }
            if (!desconto) {
                TextButton(onClick = { desconto = true }) { Text("Dar desconto na venda") }
            } else {
                Text("Desconto na venda", style = MaterialTheme.typography.titleSmall)
                EscolhaDesconto(f.descontoGeralTipo) { t -> vm.alterar { it.copy(descontoGeralTipo = t) } }
                if (f.descontoGeralTipo != TipoDescontoForm.NENHUM) {
                    CampoTexto(
                        f.descontoGeral, { v -> vm.alterar { it.copy(descontoGeral = v) } },
                        if (f.descontoGeralTipo == TipoDescontoForm.PERCENTUAL) "Percentual (%)" else "Valor (R$)",
                        teclado = KeyboardType.Decimal,
                    )
                }
            }
        }
        previa.erroValores?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", style = MaterialTheme.typography.titleMedium)
                Text(Dinheiro.formatar(previa.calculada?.totalCent ?: 0), style = MaterialTheme.typography.titleMedium, color = Cores.Azul)
            }
        }
        Button(onClick = avancar, enabled = f.itens.isNotEmpty() && previa.calculada != null && previa.erroValores == null, modifier = Modifier.fillMaxWidth()) {
            Text("Continuar")
        }
    }
    if (avulso) {
        DialogoItemAvulso(
            aoAdicionar = { d, p -> vm.adicionarAvulso(d, p).also { erro -> if (erro == null) avulso = false } },
            aoFechar = { avulso = false },
        )
    }
}

@Composable
private fun CartaoProduto(nome: String, preco: String, qtd: String, aoMenos: () -> Unit, aoMais: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(nome, style = MaterialTheme.typography.titleSmall)
                Text(preco, style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
            }
            Contador(qtd, aoMenos, aoMais)
        }
    }
}

// ------------------------------------------------------------------ passo 3

@Composable
private fun PassoPagamento(vm: VendaFormViewModel, avancar: () -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val previa = f.previa()
    val opcoes = listOf("À vista", "Parcelado", "Combinar valores")
    val indice = when (f.modo) {
        ModoPagamento.A_VISTA -> 0
        ModoPagamento.PARCELADO -> 1
        ModoPagamento.PERSONALIZADO -> 2
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Segmentado(opcoes, indice, { i ->
            vm.alterar { it.copy(modo = when (i) { 0 -> ModoPagamento.A_VISTA; 1 -> ModoPagamento.PARCELADO; else -> ModoPagamento.PERSONALIZADO }) }
        })
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (f.modo) {
                ModoPagamento.A_VISTA -> {
                    Text("O cliente paga o valor total de uma vez.", color = Cores.TextoSecundario)
                    CampoData(f.dataVenda, { v -> vm.alterar { it.copy(dataVenda = v) } }, "Data da venda (DD/MM/AAAA)")
                }
                ModoPagamento.PARCELADO -> {
                    val n = f.qtdParcelas.toIntOrNull() ?: 2
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Quantas parcelas?", style = MaterialTheme.typography.titleSmall)
                        Contador(
                            "${n}x",
                            { vm.alterar { it.copy(qtdParcelas = (n - 1).coerceAtLeast(2).toString()) } },
                            { vm.alterar { it.copy(qtdParcelas = (n + 1).coerceAtMost(36).toString()) } },
                        )
                    }
                    CampoData(f.primeiraParcela, { v -> vm.alterar { it.copy(primeiraParcela = v) } }, "Vencimento da 1ª parcela (DD/MM/AAAA)")
                    CampoData(f.dataVenda, { v -> vm.alterar { it.copy(dataVenda = v) } }, "Data da venda (DD/MM/AAAA)")
                }
                ModoPagamento.PERSONALIZADO -> {
                    f.vencimentos.forEachIndexed { i, v ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Parte ${i + 1}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { vm.removerParcela(v.chave) }) { Text("Tirar") }
                                }
                                CampoTexto(v.valor, { x -> vm.alterarParcela(v.chave) { it.copy(valor = x) } }, "Valor (R$)", teclado = KeyboardType.Decimal)
                                CampoData(v.data, { x -> vm.alterarParcela(v.chave) { it.copy(data = x) } }, "Data (DD/MM/AAAA)")
                            }
                        }
                    }
                    OutlinedButton(onClick = vm::adicionarParcelaPersonalizada, modifier = Modifier.fillMaxWidth()) { Text("Adicionar parte") }
                }
            }
            previa.vencimentos?.let { lista ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Como ficam as parcelas", style = MaterialTheme.typography.titleSmall)
                        lista.forEachIndexed { i, p ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${i + 1}ª · ${Datas.formatar(p.dataPrevista)}")
                                Text(Dinheiro.formatar(p.valorCent), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }
            previa.erroPagamento?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Button(onClick = avancar, enabled = previa.vencimentos != null && previa.erroPagamento == null, modifier = Modifier.fillMaxWidth()) {
            Text("Continuar")
        }
    }
}

// ------------------------------------------------------------------ passo 4

@Composable
private fun PassoConfira(vm: VendaFormViewModel, aoMudar: (Int) -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val avisosEstoque by vm.avisosEstoque.collectAsStateWithLifecycle()
    val tela by vm.tela.collectAsStateWithLifecycle()
    val previa = f.previa()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Cliente", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                    Text(f.cliente?.nome ?: "—", style = MaterialTheme.typography.titleSmall)
                    f.cliente?.telefone?.takeIf { it.isNotBlank() }?.let { Text(Telefone.formatar(it), style = MaterialTheme.typography.bodySmall) }
                }
            }
            if (avisosEstoque.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Atenção ao estoque", style = MaterialTheme.typography.titleSmall, color = Cores.Ambar)
                        avisosEstoque.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        Text("Você pode concluir a venda mesmo assim; o estoque ficará negativo até a próxima compra ou correção.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Produtos", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                    f.itens.forEachIndexed { i, it ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${it.qtd} × ${it.descricao}", modifier = Modifier.weight(1f))
                            Text(Dinheiro.formatar(previa.calculada?.itens?.getOrNull(i)?.totalCent ?: 0), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    previa.calculada?.let { c ->
                        if (c.descontoGeralCent > 0) Text("Desconto: ${Dinheiro.formatar(c.descontoGeralCent)}", color = Cores.Verde)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total", style = MaterialTheme.typography.titleMedium)
                            Text(Dinheiro.formatar(c.totalCent), style = MaterialTheme.typography.titleMedium, color = Cores.Azul)
                        }
                    }
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Pagamento", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                    val lista = previa.vencimentos.orEmpty()
                    Text(
                        when {
                            lista.size <= 1 -> "À vista"
                            else -> "Parcelado em ${lista.size}x"
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                    lista.forEachIndexed { i, p -> Text("${i + 1}ª · ${Datas.formatar(p.dataPrevista)} · ${Dinheiro.formatar(p.valorCent)}", style = MaterialTheme.typography.bodySmall) }
                }
            }
            CampoTexto(f.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observação (opcional)", linhas = 2)
            tela.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        Button(onClick = vm::finalizar, enabled = !tela.carregando, modifier = Modifier.fillMaxWidth()) {
            Text(if (tela.carregando) "Salvando..." else "Concluir venda")
        }
        OutlinedButton(onClick = { aoMudar(3) }, modifier = Modifier.fillMaxWidth()) { Text("Voltar e mudar") }
    }
}

// ------------------------------------------------------------------ passo 5

@Composable
private fun PassoPronto(vm: VendaFormViewModel, onDetalhe: (String) -> Unit, onInicio: () -> Unit) {
    val f by vm.form.collectAsStateWithLifecycle()
    val tela by vm.tela.collectAsStateWithLifecycle()
    val contexto = LocalContext.current
    val escopo = rememberCoroutineScope()
    val salvarPdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { vm.salvarPdf(it) }
    var aviso by remember { mutableStateOf<String?>(null) }
    val total = f.previa().calculada?.totalCent ?: 0

    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(84.dp).clip(CircleShape).background(Cores.VerdeFundo),
            contentAlignment = Alignment.Center,
        ) { Icon(Icones.Confirmar, contentDescription = null, tint = Cores.Verde, modifier = Modifier.size(44.dp)) }
        Text("Venda concluída!", style = MaterialTheme.typography.titleLarge)
        Text(
            "${f.cliente?.nome ?: ""} · ${Dinheiro.formatar(total)}",
            style = MaterialTheme.typography.bodyLarge,
            color = Cores.TextoSecundario,
        )
        Button(
            onClick = {
                escopo.launch {
                    val intent = vm.intentComprovante(whatsapp = true)
                    if (intent == null) {
                        aviso = "Não foi possível preparar o comprovante."
                    } else {
                        try {
                            contexto.startActivity(intent)
                        } catch (e: ActivityNotFoundException) {
                            aviso = "O WhatsApp não está instalado. Use \"Salvar em PDF\" e envie por outro app."
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Enviar comprovante pelo WhatsApp") }
        OutlinedButton(
            onClick = { escopo.launch { salvarPdf.launch(vm.nomePdf()) } },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Salvar em PDF") }
        OutlinedButton(onClick = { vm.reiniciar() }, modifier = Modifier.fillMaxWidth()) { Text("Fazer outra venda") }
        OutlinedButton(onClick = onInicio, modifier = Modifier.fillMaxWidth()) { Text("Voltar ao início") }
        TextButton(onClick = { tela.finalizadaId?.let(onDetalhe) }) { Text("Ver detalhes da venda") }
        (aviso ?: tela.mensagem)?.let { Text(it, color = Cores.TextoSecundario, style = MaterialTheme.typography.bodySmall) }
    }
}

/** " · 3 em estoque" / " · sem estoque" para produtos que controlam estoque; vazio para os demais. */
internal fun textoEstoque(p: ProdutoEntity): String = when {
    !p.controlaEstoque -> ""
    p.estoqueMilli <= 0 -> " · sem estoque"
    p.estoqueBaixo() -> " · acabando (" + br.com.comprovantesistem.domain.Numeros.milliParaCampo(p.estoqueMilli) + ")"
    else -> " · " + br.com.comprovantesistem.domain.Numeros.milliParaCampo(p.estoqueMilli) + " em estoque"
}
