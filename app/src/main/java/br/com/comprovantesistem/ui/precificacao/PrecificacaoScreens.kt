package br.com.comprovantesistem.ui.precificacao

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.precificacao.ClasseResultado
import br.com.comprovantesistem.domain.precificacao.ResultadoPreco
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela

private fun rotuloClasse(c: ClasseResultado) = when (c) {
    ClasseResultado.PREJUIZO -> "PREJUÍZO"
    ClasseResultado.EQUILIBRIO -> "EQUILÍBRIO (zero a zero)"
    ClasseResultado.LUCRO -> "LUCRO"
}

@Composable
private fun corClasse(c: ClasseResultado): Color = when (c) {
    ClasseResultado.PREJUIZO -> MaterialTheme.colorScheme.error
    ClasseResultado.EQUILIBRIO -> Color(0xFFB26A00)
    ClasseResultado.LUCRO -> Color(0xFF2E7D32)
}

private fun dinheiroSinal(c: Long) = (if (c < 0) "−" else "") + Dinheiro.formatar(kotlin.math.abs(c))
private fun pct(bp: Long?) = bp?.let { Numeros.basisPointsParaCampo(it) + "%" } ?: "—"

@Composable
private fun CartaoPreco(titulo: String, preco: Long?, explicacao: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            Text(preco?.let { Dinheiro.formatar(it) } ?: "Impossível com estas premissas", style = MaterialTheme.typography.titleLarge)
            Text(explicacao, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BlocoResultado(titulo: String, r: ResultadoPreco) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$titulo: ${Dinheiro.formatar(r.precoCent)}", style = MaterialTheme.typography.titleSmall)
            Text(rotuloClasse(r.classe), color = corClasse(r.classe), style = MaterialTheme.typography.titleMedium)
            Text("Sobra por unidade antes das despesas fixas: ${dinheiroSinal(r.contribuicaoUnitCent)} (${pct(r.margemContribuicaoBp)})")
            Text("Resultado por unidade após as fixas: ${dinheiroSinal(r.lucroUnitCent)} (margem ${pct(r.margemLucroBp)})")
            if (r.classe == ClasseResultado.PREJUIZO && r.contribuiParaFixas) {
                Text("Cobre o custo e as taxas, mas ainda não paga a parte das despesas fixas.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrecificacaoScreen(
    onVoltar: () -> Unit,
    onParametros: () -> Unit,
    vm: PrecificacaoViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    val produtos by vm.produtos.collectAsStateWithLifecycle()
    val termo by vm.termo.collectAsStateWithLifecycle()
    val a = e.analise

    Tela("Preço de venda", onVoltar, ajuda = "Descubra por quanto vender cada produto: o menor preço sem prejuízo, o preço em que você empata e o preço com lucro. Teste outros preços para ver o resultado.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = onParametros, modifier = Modifier.fillMaxWidth()) { Text("Parâmetros da loja (impostos, taxas, margem)") }
            Text("Produto", style = MaterialTheme.typography.titleSmall)
            CampoTexto(termo, { vm.termo.value = it }, "Buscar produto")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                produtos.take(12).forEach { p ->
                    FilterChip(selected = e.produto?.id == p.id, onClick = { vm.escolher(p) }, label = { Text(p.nomeCompleto()) })
                }
            }
            if (e.produto == null) Text("Escolha um produto para ver o preço mínimo, o ponto de equilíbrio e simular preços.")

            e.produto?.let { prod ->
                HorizontalDivider()
                Text("Premissas desta simulação (você pode ajustar)", style = MaterialTheme.typography.titleSmall)
                CampoTexto(e.premissas.custo, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(custo = v)) } }, "Custo real do produto (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(e.premissas.embalagem, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(embalagem = v)) } }, "Embalagem por unidade (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(e.premissas.taxaFixa, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(taxaFixa = v)) } }, "Taxa fixa por venda (R$)", teclado = KeyboardType.Decimal)
                CampoTexto(e.premissas.impostos, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(impostos = v)) } }, "Impostos sobre a venda (%)", teclado = KeyboardType.Decimal)
                CampoTexto(e.premissas.comissao, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(comissao = v)) } }, "Comissão (%)", teclado = KeyboardType.Decimal)
                CampoTexto(e.premissas.taxaPagamento, { v -> vm.alterar { it.copy(premissas = it.premissas.copy(taxaPagamento = v)) } }, "Taxa de cartão/pagamento (%)", teclado = KeyboardType.Decimal)
                Text(
                    "Despesas fixas por unidade: ${Dinheiro.formatar(e.fixaPorUnidadeCent)} — ${Dinheiro.formatar(e.fixasMensaisCent)} por mês " +
                        "(${e.fixasOrigem}) ÷ volume previsto de ${Numeros.milliParaCampo(e.parametros?.volumePrevistoMilli ?: 0)} unidades/mês.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if ((e.parametros?.volumePrevistoMilli ?: 0) <= 0) {
                    Text("Sem volume previsto nos Parâmetros, as despesas fixas não entram no preço.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                CampoTexto(e.margem, { v -> vm.alterar { it.copy(margem = v) } }, "Margem de lucro desejada (% sobre o preço)", teclado = KeyboardType.Decimal)
                e.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }

            if (a != null) {
                HorizontalDivider()
                CartaoPreco("Preço mínimo", a.precoMinimoCent, "Cobre o custo, a embalagem e as taxas. Abaixo disso, cada venda perde dinheiro antes mesmo das despesas fixas.")
                CartaoPreco("Ponto de equilíbrio (zero a zero)", a.precoEquilibrioCent, "Cobre também a parte das despesas fixas: não dá lucro nem prejuízo.")
                CartaoPreco("Começa a dar lucro a partir de", a.precoInicioLucroCent, "Primeiro preço com resultado positivo por unidade.")
                CartaoPreco("Preço recomendado (margem de ${pct(a.margemDesejadaBp)})", a.precoRecomendadoCent, "Preço para atingir a margem desejada sobre o preço de venda.")
                a.atual?.let { BlocoResultado("Preço atual do produto", it) }

                CampoTexto(e.precoDesejado, { v -> vm.alterar { it.copy(precoDesejado = v) } }, "Testar outro preço (R$)", teclado = KeyboardType.Decimal)
                a.desejado?.let { BlocoResultado("Preço testado", it) }

                HorizontalDivider()
                Text("Simulação por preço e quantidade", style = MaterialTheme.typography.titleSmall)
                CampoTexto(e.precosCenario, { v -> vm.alterar { it.copy(precosCenario = v) } }, "Preços a comparar (separe por vírgula)")
                CampoTexto(e.qtdCenario, { v -> vm.alterar { it.copy(qtdCenario = v) } }, "Quantidade vendida", teclado = KeyboardType.Decimal)
                a.cenarios.forEach { c ->
                    val r = c.resultado
                    Column {
                        Text("${Dinheiro.formatar(r.precoCent)} → ${rotuloClasse(r.classe)}", color = corClasse(r.classe), style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Por unidade: ${dinheiroSinal(r.lucroUnitCent)} (margem ${pct(r.margemLucroBp)}) · " +
                                "Total de ${Numeros.milliParaCampo(c.qtdMilli)} un.: contribui ${dinheiroSinal(c.contribuicaoTotalCent)}, resultado ${dinheiroSinal(c.lucroTotalCent)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                HorizontalDivider()
                Text("Para cobrir as despesas do negócio", style = MaterialTheme.typography.titleSmall)
                val eq = a.equilibrioNegocio
                if (eq == null || a.precoReferenciaCent == null) {
                    Text("Com o preço de referência não sobra nada por unidade para cobrir as despesas fixas.")
                } else {
                    Text("Com despesas fixas de ${Dinheiro.formatar(a.fixasMensaisCent)}/mês e este produto a ${Dinheiro.formatar(a.precoReferenciaCent)}, " +
                        "seria preciso vender ${eq.unidades} unidades (${Dinheiro.formatar(eq.receitaCent)} em vendas) por mês só com ele.")
                }
                Text(
                    "Estimativas a partir das premissas acima; não são lucro apurado nem dinheiro em caixa.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun ParametrosPrecificacaoScreen(
    onVoltar: () -> Unit,
    vm: ParametrosPrecificacaoViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(e.salvo) { if (e.salvo) onVoltar() }
    Tela("Dados para o preço de venda", onVoltar, ajuda = "Informe impostos, taxas e custos que entram na conta do preço. Eles servem de ponto de partida para todos os produtos.") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Valores usados como ponto de partida em toda simulação. Você pode ajustá-los por produto na tela Preço de venda.")
            CampoTexto(e.impostos, { v -> vm.alterar { it.copy(impostos = v) } }, "Impostos sobre a venda (%)", teclado = KeyboardType.Decimal)
            CampoTexto(e.comissao, { v -> vm.alterar { it.copy(comissao = v) } }, "Comissão (%)", teclado = KeyboardType.Decimal)
            CampoTexto(e.taxaPagamento, { v -> vm.alterar { it.copy(taxaPagamento = v) } }, "Taxa média de cartão/pagamento (%)", teclado = KeyboardType.Decimal)
            CampoTexto(e.taxaFixa, { v -> vm.alterar { it.copy(taxaFixa = v) } }, "Taxa fixa por venda (R$)", teclado = KeyboardType.Decimal)
            CampoTexto(e.embalagem, { v -> vm.alterar { it.copy(embalagem = v) } }, "Embalagem por unidade (R$)", teclado = KeyboardType.Decimal)
            CampoTexto(e.margem, { v -> vm.alterar { it.copy(margem = v) } }, "Margem de lucro desejada (% sobre o preço)", teclado = KeyboardType.Decimal)
            CampoTexto(e.volume, { v -> vm.alterar { it.copy(volume = v) } }, "Unidades que pretende vender por mês (todos os produtos)", teclado = KeyboardType.Decimal)
            CampoTexto(e.fixas, { v -> vm.alterar { it.copy(fixas = v) } }, "Despesas fixas mensais (R$) — deixe vazio para usar os gastos fixos do mês", teclado = KeyboardType.Decimal)
            Text("Gastos fixos lançados neste mês: ${Dinheiro.formatar(e.fixasDoMesCent)}", style = MaterialTheme.typography.bodySmall)
            e.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(onClick = vm::salvar, modifier = Modifier.fillMaxWidth()) { Text("Salvar parâmetros") }
        }
    }
}
