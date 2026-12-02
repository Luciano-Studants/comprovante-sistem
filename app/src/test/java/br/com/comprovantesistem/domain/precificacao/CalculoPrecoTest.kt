package br.com.comprovantesistem.domain.precificacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoPrecoTest {
    // Custo R$ 20,00; 10% de custos de venda; R$ 5,00 de fixas por unidade.
    private val e = EntradaPreco(custoCent = 2_000, impostosBp = 600, taxaPagamentoBp = 400, fixaPorUnidadeCent = 500)

    @Test
    fun precoMinimoCobreCustoESemFixas() {
        // 2000 / 0,90 = 2222,22 -> 22,22
        assertEquals(2_222L, CalculoPreco.precoMinimo(e))
        assertTrue(CalculoPreco.resultado(e, 2_222).contribuicaoUnitCent >= 0)
        assertTrue(CalculoPreco.resultado(e, 2_221).contribuicaoUnitCent < 0 || CalculoPreco.resultado(e, 2_221).contribuicaoUnitCent == 0L)
    }

    @Test
    fun equilibrioEInicioDoLucroSaoOsLimitesDasClasses() {
        val eq = CalculoPreco.precoEquilibrio(e)!!
        val inicio = CalculoPreco.precoInicioLucro(e)!!
        assertEquals(ClasseResultado.EQUILIBRIO, CalculoPreco.resultado(e, eq).classe)
        assertEquals(ClasseResultado.PREJUIZO, CalculoPreco.resultado(e, eq - 1).classe)
        assertEquals(ClasseResultado.LUCRO, CalculoPreco.resultado(e, inicio).classe)
        assertTrue(CalculoPreco.resultado(e, inicio - 1).classe != ClasseResultado.LUCRO)
        assertTrue(inicio > eq)
        // 2500/0,9 = 2777,7 -> equilíbrio perto de R$ 27,78
        assertTrue(eq in 2_777L..2_778L)
    }

    @Test
    fun precoMuitoBaixoDaPrejuizoMesmoSemFixas() {
        val r = CalculoPreco.resultado(e, 1_500)
        assertEquals(ClasseResultado.PREJUIZO, r.classe)
        assertFalse(r.contribuiParaFixas)
        assertTrue(r.lucroUnitCent < 0)
    }

    @Test
    fun precoQueCobreCustoMasNaoAsFixasContribuiMasDaPrejuizo() {
        val r = CalculoPreco.resultado(e, 2_500)
        assertTrue(r.contribuiParaFixas)
        assertEquals(ClasseResultado.PREJUIZO, r.classe)
    }

    @Test
    fun precoRecomendadoAtingeAMargemDesejada() {
        val p = CalculoPreco.precoParaMargem(e, 2_000)!! // 20% sobre o preço
        val r = CalculoPreco.resultado(e, p)
        assertTrue("margem ${r.margemLucroBp}", r.margemLucroBp!! >= 1_990)
        // um centavo a menos fica abaixo da margem
        assertTrue(CalculoPreco.resultado(e, p - 1).margemLucroBp!! < 2_000)
        // 2500 / (1 - 0,10 - 0,20) = 3571,4 -> 35,72
        assertEquals(3_572L, p)
    }

    @Test
    fun margemImpossivelRetornaNull() {
        assertNull(CalculoPreco.precoParaMargem(e, 9_000)) // 10% + 90% = 100%
        assertNull(CalculoPreco.precoMinimo(EntradaPreco(100, impostosBp = 10_000)))
        assertNull(CalculoPreco.precoEquilibrio(EntradaPreco(100, comissaoBp = 6_000, impostosBp = 4_000)))
    }

    @Test
    fun semCustosDeVendaPrecoMinimoEhOCusto() {
        val s = EntradaPreco(custoCent = 1_000)
        assertEquals(1_000L, CalculoPreco.precoMinimo(s))
        assertEquals(1_000L, CalculoPreco.precoEquilibrio(s))
        assertEquals(1_001L, CalculoPreco.precoInicioLucro(s))
        assertEquals(ClasseResultado.EQUILIBRIO, CalculoPreco.resultado(s, 1_000).classe)
    }

    @Test
    fun taxaFixaEEmbalagemEntramNoCusto() {
        val s = EntradaPreco(custoCent = 1_000, embalagemCent = 100, taxaFixaCent = 50)
        assertEquals(1_150L, CalculoPreco.precoMinimo(s))
        assertEquals(850L, CalculoPreco.resultado(s, 2_000).contribuicaoUnitCent)
    }

    @Test
    fun simulaVariosPrecosEQuantidades() {
        val s = EntradaPreco(custoCent = 2_000, impostosBp = 1_000)
        val c = CalculoPreco.simular(s, listOf(3_000, 3_500, 4_000, 4_500), qtdMilli = 10_000)
        // contribuição: preço*0,9 - 2000 = 700 / 1150 / 1600 / 2050
        assertEquals(listOf(700L, 1_150L, 1_600L, 2_050L), c.map { it.resultado.contribuicaoUnitCent })
        assertEquals(7_000L, c[0].contribuicaoTotalCent)
        assertEquals(20_500L, c[3].contribuicaoTotalCent)
        assertTrue(c.zipWithNext().all { (a, b) -> b.lucroTotalCent > a.lucroTotalCent })
    }

    @Test
    fun equilibrioDoNegocioComFixasDe3000() {
        val s = EntradaPreco(custoCent = 2_000, impostosBp = 1_000)
        val contrib = CalculoPreco.resultado(s, 4_000).contribuicaoUnitCent // 1600
        val r = CalculoPreco.equilibrioDoNegocio(300_000, contrib, 4_000)!!
        assertEquals(188L, r.unidades) // 300000/1600 = 187,5
        assertEquals(188L * 4_000, r.receitaCent)
        assertNull(CalculoPreco.equilibrioDoNegocio(300_000, 0, 4_000))
        assertEquals(750_000L, CalculoPreco.receitaParaCobrirFixas(300_000, 4_000)) // 40% -> R$ 7.500
        assertNull(CalculoPreco.receitaParaCobrirFixas(300_000, 0))
    }

    @Test
    fun rejeitaEntradasInvalidas() {
        listOf<() -> Unit>(
            { EntradaPreco(custoCent = -1) },
            { CalculoPreco.resultado(e, -1) },
            { CalculoPreco.simular(e, listOf(100), 0) },
            { CalculoPreco.precoParaMargem(e, -1) },
        ).forEach { try { it(); throw AssertionError("deveria recusar") } catch (_: IllegalArgumentException) { } }
    }

    @Test
    fun rateioPorVolumeDivideIgualPorUnidade() {
        val ps = listOf(ProdutoRateioFixas(100_000, 5_000, 2_000), ProdutoRateioFixas(50_000, 9_000, 4_000))
        // fixas R$ 3.000 / 150 unidades = R$ 20,00 por unidade
        assertEquals(listOf(2_000L, 2_000L), RateioFixas.porUnidade(300_000, ps, CriterioFixas.VOLUME))
    }

    @Test
    fun rateioPorFaturamentoEPorContribuicaoNaoSaoIguaisPorProduto() {
        val ps = listOf(ProdutoRateioFixas(100_000, 5_000, 2_000), ProdutoRateioFixas(50_000, 9_000, 4_000))
        // faturamento: 500.000 e 450.000 -> fixas 300.000 repartidas 157.894 / 142.105
        val fat = RateioFixas.porUnidade(300_000, ps, CriterioFixas.FATURAMENTO)
        assertEquals(1_579L, fat[0]); assertEquals(2_842L, fat[1])
        // contribuição: 200.000 e 200.000 -> 150.000 cada
        val con = RateioFixas.porUnidade(300_000, ps, CriterioFixas.CONTRIBUICAO)
        assertEquals(1_500L, con[0]); assertEquals(3_000L, con[1])
        // o total rateado equivale às fixas (dentro do arredondamento)
        val total = (0..1).sumOf { con[it] * ps[it].volumeMilli / 1_000 }
        assertEquals(300_000L, total)
    }

    @Test
    fun rateioSemPesoVoltaParaVolumeESemFixasEhZero() {
        val ps = listOf(ProdutoRateioFixas(10_000, 1_000, -50), ProdutoRateioFixas(10_000, 1_000, -10))
        assertEquals(listOf(500L, 500L), RateioFixas.porUnidade(10_000, ps, CriterioFixas.CONTRIBUICAO))
        assertEquals(listOf(0L, 0L), RateioFixas.porUnidade(0, ps, CriterioFixas.FATURAMENTO))
        assertEquals(emptyList<Long>(), RateioFixas.porUnidade(1_000, emptyList(), CriterioFixas.VOLUME))
    }

    @Test
    fun volumeZeroEhRecusado() {
        try {
            RateioFixas.porUnidade(1_000, listOf(ProdutoRateioFixas(0, 100, 10)), CriterioFixas.VOLUME)
            throw AssertionError("deveria recusar")
        } catch (_: IllegalArgumentException) { }
    }
}
