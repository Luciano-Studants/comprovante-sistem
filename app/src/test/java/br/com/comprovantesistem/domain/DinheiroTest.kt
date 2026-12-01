package br.com.comprovantesistem.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DinheiroTest {

    @Test
    fun converteTextoParaCentavos() {
        assertEquals(123_456L, Dinheiro.paraCentavos("1.234,56"))
        assertEquals(123_456L, Dinheiro.paraCentavos("1234,56"))
        assertEquals(123_456L, Dinheiro.paraCentavos("1234.56"))
        assertEquals(1_200L, Dinheiro.paraCentavos("12"))
        assertEquals(1_250L, Dinheiro.paraCentavos("12,5"))
        assertEquals(1_000L, Dinheiro.paraCentavos("R$ 10,00"))
        assertEquals(0L, Dinheiro.paraCentavos("0"))
        assertEquals(123_400_000L, Dinheiro.paraCentavos("1.234.000"))
    }

    @Test
    fun rejeitaValoresInvalidos() {
        assertNull(Dinheiro.paraCentavos(""))
        assertNull(Dinheiro.paraCentavos("abc"))
        assertNull(Dinheiro.paraCentavos("-5,00"))
        assertNull(Dinheiro.paraCentavos("1,999"))
    }

    @Test
    fun formataCentavos() {
        assertEquals("R$ 1.234,56", Dinheiro.formatar(123_456))
        assertEquals("R$ 0,05", Dinheiro.formatar(5))
        assertEquals("R$ 1.000.000,00", Dinheiro.formatar(100_000_000))
        assertEquals("12,50", Dinheiro.paraCampo(1_250))
    }
}
