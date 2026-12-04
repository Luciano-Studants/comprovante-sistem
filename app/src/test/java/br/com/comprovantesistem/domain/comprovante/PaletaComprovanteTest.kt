package br.com.comprovantesistem.domain.comprovante

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletaComprovanteTest {
    @Test fun idsSaoUnicosEDesconhecidoVoltaAoPadrao() {
        assertEquals(PaletaComprovante.CORES.size, PaletaComprovante.CORES.map { it.id }.toSet().size)
        assertEquals("branco", PaletaComprovante.porId("inexistente").id)
        assertEquals("rosa", PaletaComprovante.porId("rosa").id)
    }

    @Test fun destaqueSempreLegivelSobreOFundo() {
        PaletaComprovante.CORES.forEach {
            assertTrue("${it.id} contraste baixo", PaletaComprovante.contraste(it.fundo, it.destaque) >= 4.5)
        }
    }

    @Test fun fundosSaoClaros() {
        PaletaComprovante.CORES.forEach {
            // texto preto precisa ficar bem legível sobre o fundo
            assertTrue("${it.id} escuro", PaletaComprovante.contraste(it.fundo, 0xFF000000.toInt()) >= 15.0)
        }
    }
}
