package br.com.comprovantesistem.domain.calculo

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CalculoVendaTest {

    @Test
    fun valorBrutoArredondaMeioParaCima() {
        assertEquals(10_000L, CalculoVenda.valorBruto(2_000, 5_000))   // 2 x 50,00
        assertEquals(1_667L, CalculoVenda.valorBruto(500, 3_333))      // 0,5 x 33,33 = 16,665 -> 16,67
        assertEquals(1_666L, CalculoVenda.valorBruto(500, 3_332))      // 16,66 exato
    }

    @Test
    fun descontoPercentualEFixo() {
        assertEquals(1_000L, CalculoVenda.valorDesconto(10_000, Desconto.Percentual(1_000)))
        assertEquals(250L, CalculoVenda.valorDesconto(10_000, Desconto.Fixo(250)))
        assertEquals(0L, CalculoVenda.valorDesconto(10_000, null))
    }

    @Test
    fun descontoMaiorQueABaseEhRejeitado() {
        assertThrows(IllegalArgumentException::class.java) {
            CalculoVenda.valorDesconto(1_000, Desconto.Fixo(1_001))
        }
    }

    @Test
    fun descontoPorItemAntesDoGeral() {
        // Item A: 2 x 50,00 = 100,00 com 10% => 90,00. Item B: 1 x 30,00 sem desconto.
        // Subtotal 120,00; desconto geral de 10% = 12,00 sobre o subtotal já reduzido.
        val r = CalculoVenda.calcular(
            itens = listOf(
                ItemEntrada(2_000, 5_000, Desconto.Percentual(1_000)),
                ItemEntrada(1_000, 3_000),
            ),
            descontoGeral = Desconto.Percentual(1_000),
        )
        assertEquals(12_000L, r.subtotalCent)
        assertEquals(1_200L, r.descontoGeralCent)
        assertEquals(10_800L, r.totalCent)
        // Rateio proporcional: 90/120 de 12,00 = 9,00; 30/120 = 3,00
        assertEquals(900L, r.itens[0].descontoGeralRateadoCent)
        assertEquals(300L, r.itens[1].descontoGeralRateadoCent)
        assertEquals(8_100L, r.itens[0].totalCent)
        assertEquals(2_700L, r.itens[1].totalCent)
    }

    @Test
    fun rateioPreservaOsCentavos() {
        // R$ 1,00 dividido igualmente entre 3 itens: 34 + 33 + 33 (o resto favorece o menor índice).
        assertEquals(listOf(34L, 33L, 33L), CalculoVenda.ratear(100, listOf(10, 10, 10)))
    }

    @Test
    fun rateioComTotalZeroOuSemPesos() {
        assertEquals(listOf(0L, 0L), CalculoVenda.ratear(0, listOf(5, 5)))
        assertEquals(emptyList<Long>(), CalculoVenda.ratear(0, emptyList()))
    }

    @Test
    fun rateioSemPesoPositivoEhRejeitado() {
        assertThrows(IllegalArgumentException::class.java) { CalculoVenda.ratear(10, listOf(0, 0)) }
    }

    @Test
    fun vendaSemItensTemTotalZero() {
        val r = CalculoVenda.calcular(emptyList())
        assertEquals(0L, r.totalCent)
    }

    @Test
    fun propriedade_rateioSempreSomaOTotalEFicaProximoDoExato() {
        val random = Random(42)
        repeat(3_000) {
            val total = random.nextLong(0, 100_000)
            val pesos = List(random.nextInt(1, 9)) { random.nextLong(0, 50_000) }
            if (pesos.sum() == 0L) return@repeat
            val r = CalculoVenda.ratear(total, pesos)
            assertEquals(total, r.sum())
            val soma = pesos.sum()
            r.forEachIndexed { i, q ->
                val piso = total * pesos[i] / soma
                assertEquals(true, q == piso || q == piso + 1)
            }
        }
    }

    @Test
    fun propriedade_totaisDosItensFechamComTotalDaVenda() {
        val random = Random(7)
        repeat(2_000) {
            val itens = List(random.nextInt(1, 7)) {
                val desc = when (random.nextInt(3)) {
                    0 -> null
                    1 -> Desconto.Percentual(random.nextLong(0, 10_001))
                    else -> null
                }
                ItemEntrada(random.nextLong(1, 10_000), random.nextLong(0, 100_000), desc)
            }
            val geral = if (random.nextBoolean()) Desconto.Percentual(random.nextLong(0, 10_001)) else null
            val r = CalculoVenda.calcular(itens, geral)
            assertEquals(r.totalCent, r.itens.sumOf { it.totalCent })
            assertEquals(r.descontoGeralCent, r.itens.sumOf { it.descontoGeralRateadoCent })
            assertEquals(r.subtotalCent - r.descontoGeralCent, r.totalCent)
            assertEquals(true, r.itens.all { it.totalCent >= 0 })
        }
    }
}
