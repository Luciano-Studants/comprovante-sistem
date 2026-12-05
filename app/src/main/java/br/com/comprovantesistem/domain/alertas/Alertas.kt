package br.com.comprovantesistem.domain.alertas

import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.precificacao.CalculoPreco
import br.com.comprovantesistem.domain.precificacao.EntradaPreco

enum class Gravidade { ALTA, MEDIA, INFO }

/** Só informa e recomenda: nada aqui altera preço, custo ou lançamento. */
data class Alerta(
    val codigo: String,
    val gravidade: Gravidade,
    val titulo: String,
    val motivo: String,
    val sugestao: String,
    val produtoId: String? = null,
)

data class CustoHistorico(val custoUnitCent: Long, val data: String)

data class ProdutoAlerta(
    val id: String,
    val nome: String,
    val precoCent: Long,
    /** Premissas atuais do produto (custo, taxas, fixa por unidade). */
    val entrada: EntradaPreco,
    /** Custos de compra, do mais recente para o mais antigo. */
    val historicoCustos: List<CustoHistorico>,
)

data class CompraFrete(val freteCent: Long, val totalCent: Long)

data class EstoqueBaixoAlerta(val id: String, val nome: String, val estoqueMilli: Long, val minimoMilli: Long)

data class DadosAlertas(
    val produtos: List<ProdutoAlerta>,
    /** Compras ativas, da mais recente para a mais antiga. */
    val compras: List<CompraFrete>,
    val margemDesejadaBp: Long,
    val fixasMesAtualCent: Long,
    val fixasMesAnteriorCent: Long,
    val mesAnteriorVendas: Int,
    val mesAnteriorResultadoCent: Long,
    val mesAnteriorTeveLancamentos: Boolean,
    /** Produtos com estoque controlado que estão zerados, negativos ou abaixo do mínimo. */
    val estoqueBaixo: List<EstoqueBaixoAlerta> = emptyList(),
)

object RegrasAlertas {
    const val AUMENTO_CUSTO_BP = 500L // 5%
    const val FIXAS_CRESCENDO_BP = 1_000L // 10%
    const val FRETE_MULTIPLO_BP = 12_500L // 1,25× a média
    const val FRETE_DIFERENCA_MIN_BP = 100L // e pelo menos 1 ponto percentual
    const val FRETE_MIN_COMPRAS = 3

    private fun din(c: Long) = (if (c < 0) "−" else "") + Dinheiro.formatar(kotlin.math.abs(c))
    private fun pct(bp: Long) = Numeros.basisPointsParaCampo(bp) + "%"

    fun avaliar(d: DadosAlertas): List<Alerta> =
        (custoSubiu(d) + freteAlto(d) + precos(d) + fixasCrescendo(d) + resultadoAnterior(d) + estoque(d))
            .sortedWith(compareBy({ it.gravidade }, { it.titulo }))

    private fun estoque(d: DadosAlertas) = d.estoqueBaixo.map { p ->
        val qtd = Numeros.milliParaCampo(maxOf(p.estoqueMilli, 0L))
        if (p.estoqueMilli <= 0) {
            Alerta(
                "ESTOQUE_ZERADO_${p.id}", Gravidade.ALTA, "Sem estoque: ${p.nome}",
                "O estoque deste produto acabou.", "Veja se é hora de comprar mais ou corrija a contagem no cadastro do produto.", p.id,
            )
        } else {
            Alerta(
                "ESTOQUE_BAIXO_${p.id}", Gravidade.MEDIA, "Acabando: ${p.nome}",
                "Restam $qtd, abaixo do mínimo de ${Numeros.milliParaCampo(p.minimoMilli)}.", "Considere repor antes que acabe.", p.id,
            )
        }
    }

    private fun custoSubiu(d: DadosAlertas) = d.produtos.mapNotNull { p ->
        val atual = p.historicoCustos.getOrNull(0)?.custoUnitCent ?: return@mapNotNull null
        val antes = p.historicoCustos.getOrNull(1)?.custoUnitCent ?: return@mapNotNull null
        if (antes <= 0 || atual <= antes) return@mapNotNull null
        val bp = Math.round((atual - antes).toDouble() * 10_000 / antes)
        if (bp < AUMENTO_CUSTO_BP) return@mapNotNull null
        val recomendado = CalculoPreco.precoParaMargem(p.entrada.copy(custoCent = atual), d.margemDesejadaBp)
        Alerta(
            "custo_subiu", Gravidade.MEDIA, "Custo subiu: ${p.nome}",
            "O custo por unidade foi de ${din(antes)} para ${din(atual)} (+${pct(bp)}). Cada venda passa a render ${din(atual - antes)} a menos.",
            recomendado?.let { "Para manter a margem desejada de ${pct(d.margemDesejadaBp)}, o preço seria ${din(it)} (hoje ${din(p.precoCent)}). A decisão é sua." }
                ?: "Reveja o preço de venda.",
            p.id,
        )
    }

    private fun freteAlto(d: DadosAlertas): List<Alerta> {
        val comFrete = d.compras.filter { it.totalCent > 0 }
        if (comFrete.size < FRETE_MIN_COMPRAS) return emptyList()
        fun bp(c: CompraFrete) = c.freteCent * 10_000 / c.totalCent
        val ultima = bp(comFrete.first())
        val media = comFrete.drop(1).map { bp(it) }.average()
        if (media <= 0 || ultima < media * FRETE_MULTIPLO_BP / 10_000 || ultima - media < FRETE_DIFERENCA_MIN_BP) return emptyList()
        return listOf(
            Alerta(
                "frete_alto", Gravidade.MEDIA, "Frete acima do habitual",
                "O frete da última compra foi ${din(comFrete.first().freteCent)} (${pct(ultima)} do total); nas anteriores a média foi ${pct(Math.round(media))}.",
                "Compare com outros fornecedores ou junte pedidos. O frete maior já está no custo dos produtos dessa compra.",
            ),
        )
    }

    private fun precos(d: DadosAlertas) = d.produtos.mapNotNull { p ->
        if (p.precoCent <= 0 || p.entrada.custoCent <= 0) return@mapNotNull null
        val minimo = CalculoPreco.precoMinimo(p.entrada)
        val equilibrio = CalculoPreco.precoEquilibrio(p.entrada)
        val recomendado = CalculoPreco.precoParaMargem(p.entrada, d.margemDesejadaBp)
        val r = CalculoPreco.resultado(p.entrada, p.precoCent)
        val dica = recomendado?.let { " Para a margem desejada de ${pct(d.margemDesejadaBp)}: ${din(it)}." } ?: ""
        when {
            minimo == null || p.precoCent < minimo -> Alerta(
                "venda_abaixo_minimo", Gravidade.ALTA, "Preço abaixo do mínimo: ${p.nome}",
                "Vendido a ${din(p.precoCent)}, sobra ${din(r.contribuicaoUnitCent)} por unidade depois do custo e das taxas: cada venda perde dinheiro" + (minimo?.let { " (mínimo: ${din(it)})" } ?: "") + ".",
                "Reveja o preço ou o custo deste produto.$dica", p.id,
            )
            equilibrio != null && p.precoCent < equilibrio -> Alerta(
                "prejuizo_com_fixas", Gravidade.MEDIA, "Não cobre as despesas fixas: ${p.nome}",
                "A ${din(p.precoCent)} cobre custo e taxas (sobra ${din(r.contribuicaoUnitCent)}), mas não a parte das despesas fixas. Equilíbrio: ${din(equilibrio)}.",
                "Considere ajustar o preço ou aumentar o volume vendido.$dica", p.id,
            )
            (r.margemLucroBp ?: 0) < d.margemDesejadaBp && recomendado != null -> Alerta(
                "margem_baixa", Gravidade.INFO, "Margem abaixo da desejada: ${p.nome}",
                "Margem de lucro atual de ${pct(r.margemLucroBp ?: 0)} contra ${pct(d.margemDesejadaBp)} desejada.",
                "Preço para a margem desejada: ${din(recomendado)}.", p.id,
            )
            else -> null
        }
    }

    private fun fixasCrescendo(d: DadosAlertas): List<Alerta> {
        val ant = d.fixasMesAnteriorCent
        if (ant <= 0 || d.fixasMesAtualCent <= ant) return emptyList()
        val bp = Math.round((d.fixasMesAtualCent - ant).toDouble() * 10_000 / ant)
        if (bp < FIXAS_CRESCENDO_BP) return emptyList()
        return listOf(
            Alerta(
                "fixas_crescendo", Gravidade.MEDIA, "Despesas fixas aumentaram",
                "Neste mês as despesas fixas lançadas somam ${din(d.fixasMesAtualCent)}, contra ${din(ant)} no mês anterior (+${pct(bp)}).",
                "Confira os lançamentos fixos e, se o aumento for definitivo, reveja os preços (o volume previsto divide essas despesas).",
            ),
        )
    }

    private fun resultadoAnterior(d: DadosAlertas): List<Alerta> = when {
        !d.mesAnteriorTeveLancamentos && d.mesAnteriorVendas == 0 -> listOf(
            Alerta(
                "sem_dados", Gravidade.INFO, "Mês anterior sem lançamentos",
                "Não há vendas nem gastos no mês anterior; os relatórios e alertas podem não refletir a realidade.",
                "Lance vendas, compras e gastos para ter resultados confiáveis.",
            ),
        )
        d.mesAnteriorResultadoCent < 0 -> listOf(
            Alerta(
                "vendas_insuficientes", Gravidade.ALTA, "Vendas não cobriram as despesas no mês anterior",
                "O resultado estimado do mês anterior foi ${din(d.mesAnteriorResultadoCent)} (${d.mesAnteriorVendas} vendas).",
                "Veja os Relatórios e a Precificação para comparar preços, volume e despesas.",
            ),
        )
        else -> emptyList()
    }
}
