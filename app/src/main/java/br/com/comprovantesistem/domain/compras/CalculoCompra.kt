package br.com.comprovantesistem.domain.compras

import br.com.comprovantesistem.domain.calculo.CalculoVenda

enum class CriterioRateio(val codigo: String, val rotulo: String) {
    VALOR("valor", "Proporcional ao valor"),
    QUANTIDADE("quantidade", "Proporcional à quantidade");

    companion object {
        fun deCodigo(codigo: String) = entries.firstOrNull { it.codigo == codigo } ?: VALOR
    }
}

data class ItemCompraEntrada(
    val qtdMilli: Long,
    val precoUnitCent: Long,
    /** Desconto total do item, em centavos. */
    val descontoItemCent: Long = 0,
)

data class ItemCompraCalculado(
    val brutoCent: Long,
    val liquidoCent: Long,
    val entradaRateadaCent: Long,
    val descontoGeralRateadoCent: Long,
    val custoTotalCent: Long,
    /** Custo real por unidade (arredondado ao centavo). */
    val custoUnitCent: Long,
)

data class CompraCalculada(
    val itens: List<ItemCompraCalculado>,
    val subtotalLiquidoCent: Long,
    val entradaTotalCent: Long,
    val descontoGeralCent: Long,
    /** Quanto a compra custa no total (itens + custos de entrada − desconto geral). */
    val totalCent: Long,
)

object CalculoCompra {

    /**
     * Custo real de cada item: valor do item (já sem o desconto do item) + parte dos custos de entrada
     * (frete, seguro, impostos e outros) − parte do desconto geral. O rateio usa o método do maior resto,
     * então a soma dos itens fecha exatamente com o total da compra.
     */
    fun calcular(
        itens: List<ItemCompraEntrada>,
        freteCent: Long = 0,
        seguroCent: Long = 0,
        outrosCent: Long = 0,
        descontoGeralCent: Long = 0,
        criterio: CriterioRateio = CriterioRateio.VALOR,
    ): CompraCalculada {
        require(itens.isNotEmpty()) { "A compra precisa ter ao menos um item." }
        require(freteCent >= 0 && seguroCent >= 0 && outrosCent >= 0 && descontoGeralCent >= 0) { "Valores não podem ser negativos." }
        val brutos = itens.map {
            require(it.qtdMilli > 0) { "Quantidade deve ser maior que zero." }
            require(it.precoUnitCent >= 0 && it.descontoItemCent >= 0) { "Valores não podem ser negativos." }
            CalculoVenda.valorBruto(it.qtdMilli, it.precoUnitCent)
        }
        val liquidos = itens.indices.map { i ->
            require(itens[i].descontoItemCent <= brutos[i]) { "Desconto do item maior que o valor do item." }
            brutos[i] - itens[i].descontoItemCent
        }
        val subtotal = liquidos.sum()
        require(descontoGeralCent <= subtotal) { "Desconto geral maior que o valor dos itens." }

        val pesos = when {
            criterio == CriterioRateio.VALOR && subtotal > 0 -> liquidos
            else -> itens.map { it.qtdMilli }
        }
        val entradaTotal = freteCent + seguroCent + outrosCent
        val entrada = CalculoVenda.ratear(entradaTotal, pesos)
        val descGeral = CalculoVenda.ratear(descontoGeralCent, pesos)

        val calculados = itens.indices.map { i ->
            val total = liquidos[i] + entrada[i] - descGeral[i]
            ItemCompraCalculado(
                brutoCent = brutos[i],
                liquidoCent = liquidos[i],
                entradaRateadaCent = entrada[i],
                descontoGeralRateadoCent = descGeral[i],
                custoTotalCent = total,
                custoUnitCent = CalculoVenda.dividirArredondando(Math.multiplyExact(total, 1_000L), itens[i].qtdMilli),
            )
        }
        return CompraCalculada(calculados, subtotal, entradaTotal, descontoGeralCent, calculados.sumOf { it.custoTotalCent })
    }
}

/** Variação entre o custo anterior e o novo de um produto. */
data class VariacaoCusto(val anteriorCent: Long, val novoCent: Long) {
    val diferencaCent: Long get() = novoCent - anteriorCent

    /** Variação em basis points (1% = 100); null se não havia custo anterior. */
    val basisPoints: Long?
        get() = if (anteriorCent <= 0) null else Math.round(diferencaCent * 10_000.0 / anteriorCent)

    val aumentou: Boolean get() = diferencaCent > 0
}

object CustoMedio {
    /** Custo médio ponderado pela quantidade; null sem compras. */
    fun ponderado(compras: List<Pair<Long, Long>>): Long? {
        val qtd = compras.sumOf { it.first }
        if (qtd <= 0) return null
        return CalculoVenda.dividirArredondando(Math.multiplyExact(compras.sumOf { it.second }, 1_000L), qtd)
    }
}
