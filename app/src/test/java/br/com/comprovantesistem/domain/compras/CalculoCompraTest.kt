package br.com.comprovantesistem.domain.compras

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoCompraTest {
    private val a = ItemCompraEntrada(qtdMilli = 10_000, precoUnitCent = 1_000) // 10 x R$ 10,00 = 100,00
    private val b = ItemCompraEntrada(qtdMilli = 5_000, precoUnitCent = 2_000)  // 5 x R$ 20,00 = 100,00

    @Test
    fun semCustosExtrasCustoEOPrecoPago() {
        val r = CalculoCompra.calcular(listOf(a))
        assertEquals(10_000L, r.totalCent)
        assertEquals(1_000L, r.itens.single().custoUnitCent)
    }

    @Test
    fun freteRateadoPorValorEntreItens() {
        val r = CalculoCompra.calcular(listOf(a, b), freteCent = 2_000)
        assertEquals(listOf(1_000L, 1_000L), r.itens.map { it.entradaRateadaCent })
        assertEquals(11_000L, r.itens[0].custoTotalCent)
        assertEquals(1_100L, r.itens[0].custoUnitCent)
        assertEquals(2_200L, r.itens[1].custoUnitCent)
        assertEquals(22_000L, r.totalCent)
    }

    @Test
    fun rateioPorQuantidade() {
        val r = CalculoCompra.calcular(listOf(a, b), freteCent = 1_500, criterio = CriterioRateio.QUANTIDADE)
        assertEquals(listOf(1_000L, 500L), r.itens.map { it.entradaRateadaCent })
    }

    @Test
    fun rateioSemPerderCentavosESomaFechaComOTotal() {
        val r = CalculoCompra.calcular(listOf(a, b, a), freteCent = 100, seguroCent = 1, outrosCent = 2)
        assertEquals(103L, r.itens.sumOf { it.entradaRateadaCent })
        assertEquals(30_000L + 103L, r.totalCent)
    }

    @Test
    fun descontosDoItemEGeralReduzemOCusto() {
        val r = CalculoCompra.calcular(
            listOf(a.copy(descontoItemCent = 1_000), b), descontoGeralCent = 1_900,
        )
        assertEquals(9_000L, r.itens[0].liquidoCent)
        assertEquals(19_000L, r.subtotalLiquidoCent)
        assertEquals(1_900L, r.itens.sumOf { it.descontoGeralRateadoCent })
        assertEquals(17_100L, r.totalCent)
    }

    @Test
    fun custoUnitarioArredondaMeioParaCima() {
        // 3 unidades por R$ 10,00 -> 3,333.. -> 3,33 ; 3 unidades por R$ 10,01 -> 3,336.. -> 3,34
        assertEquals(333L, CalculoCompra.calcular(listOf(ItemCompraEntrada(3_000, 333, 0)), freteCent = 1).itens.single().custoUnitCent)
        assertEquals(334L, CalculoCompra.calcular(listOf(ItemCompraEntrada(3_000, 333, 0)), freteCent = 2).itens.single().custoUnitCent)
    }

    @Test
    fun quantidadeFracionada() {
        val r = CalculoCompra.calcular(listOf(ItemCompraEntrada(qtdMilli = 2_500, precoUnitCent = 1_000)))
        assertEquals(2_500L, r.totalCent)
        assertEquals(1_000L, r.itens.single().custoUnitCent)
    }

    @Test
    fun entradasInvalidasSaoRecusadas() {
        listOf<() -> Unit>(
            { CalculoCompra.calcular(emptyList()) },
            { CalculoCompra.calcular(listOf(a.copy(qtdMilli = 0))) },
            { CalculoCompra.calcular(listOf(a.copy(descontoItemCent = 10_001))) },
            { CalculoCompra.calcular(listOf(a), descontoGeralCent = 10_001) },
            { CalculoCompra.calcular(listOf(a), freteCent = -1) },
        ).forEach {
            try { it(); throw AssertionError("deveria recusar") } catch (_: IllegalArgumentException) { }
        }
    }

    @Test
    fun itensGratuitosRateiamPorQuantidade() {
        val r = CalculoCompra.calcular(listOf(a.copy(precoUnitCent = 0), b.copy(precoUnitCent = 0)), freteCent = 150)
        assertEquals(150L, r.totalCent)
    }

    @Test
    fun variacaoECustoMedio() {
        val v = VariacaoCusto(2_000, 2_300)
        assertTrue(v.aumentou)
        assertEquals(300L, v.diferencaCent)
        assertEquals(1_500L, v.basisPoints)
        assertNull(VariacaoCusto(0, 500).basisPoints)
        // 10 un a 10,00 (total 100,00) + 10 un a 12,00 (total 120,00) = 11,00 médio
        assertEquals(1_100L, CustoMedio.ponderado(listOf(10_000L to 10_000L, 10_000L to 12_000L)))
        assertNull(CustoMedio.ponderado(emptyList()))
    }
}
