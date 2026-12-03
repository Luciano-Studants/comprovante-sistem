package br.com.comprovantesistem.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NumerosDatasTest {

    @Test
    fun quantidadeEmMilesimos() {
        assertEquals(2_000L, Numeros.paraMilli("2"))
        assertEquals(1_500L, Numeros.paraMilli("1,5"))
        assertEquals(1_500L, Numeros.paraMilli("1.5"))
        assertEquals(250L, Numeros.paraMilli("0,25"))
        assertNull(Numeros.paraMilli(""))
        assertNull(Numeros.paraMilli("-1"))
        assertNull(Numeros.paraMilli("1,2345"))
        assertNull(Numeros.paraMilli("abc"))
    }

    @Test
    fun percentualEmBasisPoints() {
        assertEquals(1_000L, Numeros.paraBasisPoints("10"))
        assertEquals(1_050L, Numeros.paraBasisPoints("10,5"))
        assertEquals(10_000L, Numeros.paraBasisPoints("100"))
        assertNull(Numeros.paraBasisPoints("10,555"))
    }

    @Test
    fun formatacaoParaCampos() {
        assertEquals("2", Numeros.milliParaCampo(2_000))
        assertEquals("1,5", Numeros.milliParaCampo(1_500))
        assertEquals("0,025", Numeros.milliParaCampo(25))
        assertEquals("10", Numeros.basisPointsParaCampo(1_000))
        assertEquals("10,5", Numeros.basisPointsParaCampo(1_050))
        assertEquals("0,05", Numeros.basisPointsParaCampo(5))
    }

    @Test
    fun datasNoPadraoBrasileiro() {
        assertEquals(LocalDate.of(2026, 12, 1), Datas.parse("01/12/2026"))
        assertEquals("01/12/2026", Datas.formatar(LocalDate.of(2026, 12, 1)))
        assertEquals("15/03/2026", Datas.isoParaTela("2026-03-15"))
        assertNull(Datas.parse("31/02/2026"))
        assertNull(Datas.parse("2026-12-01"))
        assertNull(Datas.parse(""))
    }

    @Test
    fun mascaraInsereBarrasAoDigitar() {
        assertEquals("", Datas.mascarar(""))
        assertEquals("01", Datas.mascarar("01"))
        assertEquals("01/0", Datas.mascarar("010"))
        assertEquals("01/01/2027", Datas.mascarar("01012027"))
        assertEquals("01/01/2027", Datas.mascarar("01/01/2027"))
        assertEquals("01/01/2027", Datas.mascarar("010120279999"))
        assertEquals("01/02", Datas.mascarar("01/02"))
    }

    @Test
    fun dataMascaradaEhInterpretada() {
        assertEquals(LocalDate.of(2027, 2, 1), Datas.parse(Datas.mascarar("01022027")))
    }
}
