package br.com.comprovantesistem.domain.precificacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AnalisePrecoTest {
    private val e = EntradaPreco(custoCent = 2_000, impostosBp = 1_000, fixaPorUnidadeCent = 500)

    @Test
    fun fixaPorUnidadeUsaVolumePrevisto() {
        assertEquals(2_000L, Precificacao.fixaPorUnidade(300_000, 150_000))
        assertEquals(0L, Precificacao.fixaPorUnidade(300_000, 0))
        assertEquals(0L, Precificacao.fixaPorUnidade(0, 150_000))
    }

    @Test
    fun analiseCompletaComPrecoAtualEDesejado() {
        val a = Precificacao.analisar(e, 300_000, 2_000, precoAtualCent = 3_000, precoDesejadoCent = 4_000, precosCenarioCent = listOf(3_000, 4_000), qtdCenarioMilli = 1_000)
        assertNotNull(a.precoMinimoCent)
        assertEquals(CalculoPreco.precoParaMargem(e, 2_000), a.precoRecomendadoCent)
        assertEquals(3_000L, a.atual!!.precoCent)
        assertEquals(4_000L, a.desejado!!.precoCent)
        assertEquals(2, a.cenarios.size)
        // referência = preço desejado (4000): contribuição 1600 -> 188 unidades para cobrir 3000,00
        assertEquals(4_000L, a.precoReferenciaCent)
        assertEquals(188L, a.equilibrioNegocio!!.unidades)
    }

    @Test
    fun semPrecosInformadosUsaORecomendadoComoReferencia() {
        val a = Precificacao.analisar(e, 300_000, 2_000, null, null, emptyList(), 1_000)
        assertNull(a.atual)
        assertNull(a.desejado)
        assertEquals(a.precoRecomendadoCent, a.precoReferenciaCent)
        assertEquals(emptyList<CenarioPreco>(), a.cenarios)
    }

    @Test
    fun margemImpossivelNaoQuebraAAnalise() {
        val a = Precificacao.analisar(e, 0, 9_500, 3_000, null, emptyList(), 1_000)
        assertNull(a.precoRecomendadoCent)
        assertEquals(3_000L, a.precoReferenciaCent)
    }
}
