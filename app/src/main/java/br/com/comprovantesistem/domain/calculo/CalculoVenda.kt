package br.com.comprovantesistem.domain.calculo

/**
 * Cálculo de totais e descontos de uma venda (DEC031). Kotlin puro, sem Android.
 * Dinheiro em centavos; quantidade em milésimos (1000 = 1 unidade); percentual em basis points (1000 = 10,00%).
 * Ordem: desconto por item primeiro; depois o desconto geral sobre o subtotal já reduzido,
 * rateado entre os itens pelo método do maior resto (a soma fecha ao centavo).
 */
sealed interface Desconto {
    data class Percentual(val basisPoints: Long) : Desconto {
        init {
            require(basisPoints in 0..10_000) { "Percentual deve estar entre 0% e 100%." }
        }
    }

    data class Fixo(val centavos: Long) : Desconto {
        init {
            require(centavos >= 0) { "Desconto fixo não pode ser negativo." }
        }
    }
}

data class ItemEntrada(
    val qtdMilli: Long,
    val precoUnitCent: Long,
    val desconto: Desconto? = null,
) {
    init {
        require(qtdMilli > 0) { "Quantidade deve ser maior que zero." }
        require(precoUnitCent >= 0) { "Preço não pode ser negativo." }
    }
}

data class ItemCalculado(
    val brutoCent: Long,
    val descontoItemCent: Long,
    /** Valor após o desconto por item e antes do desconto geral. */
    val liquidoCent: Long,
    val descontoGeralRateadoCent: Long,
    /** Valor final do item (liquido - desconto geral rateado). */
    val totalCent: Long,
)

data class VendaCalculada(
    val itens: List<ItemCalculado>,
    val subtotalCent: Long,
    val descontoGeralCent: Long,
    val totalCent: Long,
)

object CalculoVenda {

    /** Divisão inteira com arredondamento "meio para cima" (valores não negativos). */
    internal fun dividirArredondando(numerador: Long, denominador: Long): Long {
        require(numerador >= 0 && denominador > 0)
        return Math.addExact(Math.multiplyExact(numerador, 2L), denominador) / Math.multiplyExact(denominador, 2L)
    }

    /** Valor bruto de um item: quantidade x preço unitário, arredondado ao centavo. */
    fun valorBruto(qtdMilli: Long, precoUnitCent: Long): Long =
        dividirArredondando(Math.multiplyExact(qtdMilli, precoUnitCent), 1_000)

    /** Valor em centavos de um desconto aplicado sobre [base]. Nunca excede a base. */
    fun valorDesconto(base: Long, desconto: Desconto?): Long {
        val valor = when (desconto) {
            null -> 0L
            is Desconto.Percentual -> dividirArredondando(Math.multiplyExact(base, desconto.basisPoints), 10_000)
            is Desconto.Fixo -> desconto.centavos
        }
        require(valor <= base) { "Desconto maior que o valor sobre o qual é aplicado." }
        return valor
    }

    /**
     * Rateia [total] proporcionalmente a [pesos] pelo método do maior resto.
     * A soma do resultado é sempre exatamente [total]. Empates no resto favorecem o menor índice.
     */
    fun ratear(total: Long, pesos: List<Long>): List<Long> {
        require(total >= 0) { "Total a ratear não pode ser negativo." }
        require(pesos.all { it >= 0 }) { "Pesos não podem ser negativos." }
        if (total == 0L || pesos.isEmpty()) return List(pesos.size) { 0L }
        val somaPesos = pesos.fold(0L) { acc, p -> Math.addExact(acc, p) }
        require(somaPesos > 0) { "A soma dos pesos deve ser maior que zero para ratear um valor." }

        val base = LongArray(pesos.size)
        val resto = LongArray(pesos.size)
        pesos.forEachIndexed { i, peso ->
            val numerador = Math.multiplyExact(total, peso)
            base[i] = numerador / somaPesos
            resto[i] = numerador % somaPesos
        }
        var faltam = total - base.sum()
        val ordem = pesos.indices.sortedWith(compareByDescending<Int> { resto[it] }.thenBy { it })
        for (i in ordem) {
            if (faltam == 0L) break
            base[i] += 1
            faltam -= 1
        }
        return base.toList()
    }

    fun calcular(itens: List<ItemEntrada>, descontoGeral: Desconto? = null): VendaCalculada {
        val parciais = itens.map { item ->
            val bruto = valorBruto(item.qtdMilli, item.precoUnitCent)
            val descItem = valorDesconto(bruto, item.desconto)
            Triple(bruto, descItem, bruto - descItem)
        }
        val subtotal = parciais.sumOf { it.third }
        val descGeral = valorDesconto(subtotal, descontoGeral)
        val rateios = ratear(descGeral, parciais.map { it.third })

        val calculados = parciais.mapIndexed { i, (bruto, descItem, liquido) ->
            ItemCalculado(
                brutoCent = bruto,
                descontoItemCent = descItem,
                liquidoCent = liquido,
                descontoGeralRateadoCent = rateios[i],
                totalCent = liquido - rateios[i],
            )
        }
        return VendaCalculada(
            itens = calculados,
            subtotalCent = subtotal,
            descontoGeralCent = descGeral,
            totalCent = subtotal - descGeral,
        )
    }
}
