package br.com.comprovantesistem.domain.precificacao

import br.com.comprovantesistem.domain.calculo.CalculoVenda

/**
 * Premissas de um preço, por unidade vendida. Dinheiro em centavos, percentuais em basis points (1% = 100).
 * Tudo que o resultado depende está aqui: o resultado nunca usa valores escondidos.
 */
data class EntradaPreco(
    /** Custo real do produto (compra + frete e demais custos de entrada). */
    val custoCent: Long,
    /** Embalagem ou outro custo variável fixo por unidade. */
    val embalagemCent: Long = 0,
    /** Taxa fixa por venda (ex.: tarifa por transação). */
    val taxaFixaCent: Long = 0,
    val impostosBp: Long = 0,
    val comissaoBp: Long = 0,
    val taxaPagamentoBp: Long = 0,
    /** Parte das despesas fixas atribuída a uma unidade deste produto (ver [RateioFixas]). */
    val fixaPorUnidadeCent: Long = 0,
) {
    init {
        require(listOf(custoCent, embalagemCent, taxaFixaCent, impostosBp, comissaoBp, taxaPagamentoBp, fixaPorUnidadeCent).all { it >= 0 }) {
            "Valores não podem ser negativos."
        }
    }

    /** Soma dos percentuais que saem do preço de venda. */
    val variaveisBp: Long get() = impostosBp + comissaoBp + taxaPagamentoBp
    val custoBaseCent: Long get() = custoCent + embalagemCent + taxaFixaCent
    val custoComFixasCent: Long get() = custoBaseCent + fixaPorUnidadeCent
}

enum class ClasseResultado { PREJUIZO, EQUILIBRIO, LUCRO }

data class ResultadoPreco(
    val precoCent: Long,
    /** Sobra por unidade depois do custo e dos custos de venda, antes das despesas fixas. */
    val contribuicaoUnitCent: Long,
    /** Sobra por unidade depois também da parte das despesas fixas. */
    val lucroUnitCent: Long,
    val margemContribuicaoBp: Long?,
    val margemLucroBp: Long?,
    val classe: ClasseResultado,
) {
    /** Cobre custo e custos de venda, mas ainda não paga a parte das despesas fixas. */
    val contribuiParaFixas: Boolean get() = contribuicaoUnitCent > 0
}

data class CenarioPreco(
    val resultado: ResultadoPreco,
    val qtdMilli: Long,
    val contribuicaoTotalCent: Long,
    val lucroTotalCent: Long,
)

data class EquilibrioNegocio(val unidades: Long, val receitaCent: Long)

object CalculoPreco {
    private const val BP = 10_000L
    private const val METADE = BP / 2

    private fun ceilDiv(a: Long, b: Long): Long = Math.floorDiv(a + b - 1, b)

    /** Arredonda para o centavo mais próximo (meio para cima), aceitando negativos. */
    private fun arredondar(escalado: Long): Long = Math.floorDiv(escalado + METADE, BP)

    private fun fracaoLiquida(e: EntradaPreco): Long? = (BP - e.variaveisBp).takeIf { it > 0 }

    /** Preço mínimo: cobre custo e custos de venda, sem contar despesas fixas. Null se os percentuais somam 100% ou mais. */
    fun precoMinimo(e: EntradaPreco): Long? =
        fracaoLiquida(e)?.let { ceilDiv(e.custoBaseCent * BP - METADE, it).coerceAtLeast(0) }

    /** Ponto de equilíbrio (zero a zero): o menor preço cujo resultado por unidade, arredondado ao centavo, não é prejuízo. */
    fun precoEquilibrio(e: EntradaPreco): Long? =
        fracaoLiquida(e)?.let { ceilDiv(e.custoComFixasCent * BP - METADE, it).coerceAtLeast(0) }

    /** O menor preço a partir do qual a unidade passa a dar resultado positivo (ao menos 1 centavo). */
    fun precoInicioLucro(e: EntradaPreco): Long? =
        fracaoLiquida(e)?.let { ceilDiv(e.custoComFixasCent * BP + METADE, it) }

    /**
     * Preço para atingir a [margemBp] desejada sobre o preço de venda, já considerando custos de venda e despesas
     * fixas por unidade. Null se a margem pedida somada aos percentuais de venda chega a 100% ou mais (impossível).
     */
    fun precoParaMargem(e: EntradaPreco, margemBp: Long): Long? {
        require(margemBp >= 0) { "Margem não pode ser negativa." }
        val denominador = BP - e.variaveisBp - margemBp
        if (denominador <= 0) return null
        return ceilDiv(e.custoComFixasCent * BP, denominador)
    }

    fun resultado(e: EntradaPreco, precoCent: Long): ResultadoPreco {
        require(precoCent >= 0) { "Preço não pode ser negativo." }
        val liquidoEscalado = precoCent * (BP - e.variaveisBp)
        val contribuicao = arredondar(liquidoEscalado - e.custoBaseCent * BP)
        val lucro = arredondar(liquidoEscalado - e.custoComFixasCent * BP)
        return ResultadoPreco(
            precoCent = precoCent,
            contribuicaoUnitCent = contribuicao,
            lucroUnitCent = lucro,
            margemContribuicaoBp = if (precoCent == 0L) null else Math.round(contribuicao * BP.toDouble() / precoCent),
            margemLucroBp = if (precoCent == 0L) null else Math.round(lucro * BP.toDouble() / precoCent),
            classe = when {
                lucro < 0 -> ClasseResultado.PREJUIZO
                lucro == 0L -> ClasseResultado.EQUILIBRIO
                else -> ClasseResultado.LUCRO
            },
        )
    }

    /** Simula preços e uma quantidade vendida ([qtdMilli], 1000 = 1 unidade). */
    fun simular(e: EntradaPreco, precosCent: List<Long>, qtdMilli: Long): List<CenarioPreco> {
        require(qtdMilli > 0) { "Quantidade deve ser maior que zero." }
        fun total(valor: Long) = Math.floorDiv(valor * qtdMilli + 500, 1_000L)
        return precosCent.map { p ->
            val r = resultado(e, p)
            CenarioPreco(r, qtdMilli, total(r.contribuicaoUnitCent), total(r.lucroUnitCent))
        }
    }

    /** Quanto precisa vender (unidades e receita) para cobrir as despesas fixas, dado o preço e a contribuição por unidade. */
    fun equilibrioDoNegocio(fixasMensaisCent: Long, contribuicaoUnitCent: Long, precoCent: Long): EquilibrioNegocio? {
        require(fixasMensaisCent >= 0) { "Despesas fixas não podem ser negativas." }
        if (contribuicaoUnitCent <= 0) return null
        val unidades = ceilDiv(fixasMensaisCent, contribuicaoUnitCent)
        return EquilibrioNegocio(unidades, unidades * precoCent)
    }

    /** Receita necessária para cobrir as fixas usando uma margem de contribuição média (basis points). */
    fun receitaParaCobrirFixas(fixasMensaisCent: Long, margemContribuicaoBp: Long): Long? {
        if (margemContribuicaoBp <= 0) return null
        return ceilDiv(fixasMensaisCent * BP, margemContribuicaoBp)
    }
}

enum class CriterioFixas(val rotulo: String) {
    VOLUME("Por volume previsto (igual por unidade)"),
    FATURAMENTO("Proporcional ao faturamento previsto"),
    CONTRIBUICAO("Proporcional à contribuição prevista"),
}

data class ProdutoRateioFixas(
    /** Unidades previstas por mês (milésimos; 1000 = 1). */
    val volumeMilli: Long,
    val precoCent: Long,
    val contribuicaoUnitCent: Long,
)

/** Distribui as despesas fixas do mês entre os produtos, devolvendo quanto cada unidade carrega. Nunca é "total ÷ nº de produtos". */
object RateioFixas {
    fun porUnidade(fixasMensaisCent: Long, produtos: List<ProdutoRateioFixas>, criterio: CriterioFixas): List<Long> {
        require(fixasMensaisCent >= 0) { "Despesas fixas não podem ser negativas." }
        require(produtos.all { it.volumeMilli > 0 }) { "O volume previsto de cada produto deve ser maior que zero." }
        if (produtos.isEmpty() || fixasMensaisCent == 0L) return List(produtos.size) { 0L }
        val volumeTotal = produtos.sumOf { it.volumeMilli }
        if (criterio == CriterioFixas.VOLUME) {
            val porUnidade = CalculoVenda.dividirArredondando(fixasMensaisCent * 1_000L, volumeTotal)
            return List(produtos.size) { porUnidade }
        }
        val pesos = produtos.map {
            when (criterio) {
                CriterioFixas.FATURAMENTO -> CalculoVenda.dividirArredondando(it.precoCent * it.volumeMilli, 1_000L)
                else -> CalculoVenda.dividirArredondando(maxOf(it.contribuicaoUnitCent, 0L) * it.volumeMilli, 1_000L)
            }
        }
        // sem peso nenhum (ex.: contribuição negativa em todos), volta ao critério por volume
        if (pesos.sum() == 0L) return porUnidade(fixasMensaisCent, produtos, CriterioFixas.VOLUME)
        val partes = CalculoVenda.ratear(fixasMensaisCent, pesos)
        return produtos.indices.map { CalculoVenda.dividirArredondando(partes[it] * 1_000L, produtos[it].volumeMilli) }
    }
}
