package br.com.comprovantesistem.domain.calculo

import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoParcelasTest {

    @Test
    fun valorNaoDivisivelNaoGeraResiduo() {
        val p = CalculoParcelas.dividir(10_000, 3, LocalDate.of(2026, 12, 10))
        assertEquals(listOf(3_334L, 3_333L, 3_333L), p.map { it.valorCent })
        assertEquals(10_000L, p.sumOf { it.valorCent })
    }

    @Test
    fun valorDivisivelFicaIgual() {
        val p = CalculoParcelas.dividir(9_000, 3, LocalDate.of(2026, 12, 10))
        assertEquals(listOf(3_000L, 3_000L, 3_000L), p.map { it.valorCent })
    }

    @Test
    fun datasMensaisSemDerraparODia() {
        val p = CalculoParcelas.dividir(30_000, 4, LocalDate.of(2026, 1, 31))
        assertEquals(
            listOf(
                LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28),
                LocalDate.of(2026, 3, 31),
                LocalDate.of(2026, 4, 30),
            ),
            p.map { it.dataPrevista },
        )
        assertEquals(listOf(1, 2, 3, 4), p.map { it.numero })
    }

    @Test
    fun entradasInvalidasSaoRejeitadas() {
        val d = LocalDate.of(2026, 12, 1)
        assertThrows(IllegalArgumentException::class.java) { CalculoParcelas.dividir(100, 0, d) }
        assertThrows(IllegalArgumentException::class.java) { CalculoParcelas.dividir(0, 2, d) }
        assertThrows(IllegalArgumentException::class.java) { CalculoParcelas.dividir(2, 3, d) }
    }

    @Test
    fun validacaoDeParcelasPersonalizadas() {
        assertTrue(CalculoParcelas.somaConfere(10_000, listOf(4_000, 6_000)))
        assertFalse(CalculoParcelas.somaConfere(10_000, listOf(4_000, 5_999)))
        assertFalse(CalculoParcelas.somaConfere(10_000, listOf(10_001, -1)))
        assertFalse(CalculoParcelas.somaConfere(0, emptyList()))
    }

    @Test
    fun propriedade_somaSempreConfereEDiferencaMaximaDeUmCentavo() {
        val random = Random(1)
        repeat(3_000) {
            val n = random.nextInt(1, 25)
            val total = random.nextLong(n.toLong(), 5_000_000)
            val valores = CalculoParcelas.dividir(total, n, LocalDate.of(2026, 12, 1)).map { it.valorCent }
            assertEquals(total, valores.sum())
            assertTrue(valores.max() - valores.min() <= 1)
        }
    }

    @Test
    fun viradaDeAnoMantemOAnoCerto() {
        val datas = CalculoParcelas.dividir(30_000, 4, LocalDate.of(2026, 11, 30)).map { it.dataPrevista }
        assertEquals(
            listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 30), LocalDate.of(2027, 2, 28)),
            datas,
        )
    }

    @Test
    fun primeiraEmPrimeiroDeJaneiroSegueMesAMes() {
        val datas = CalculoParcelas.dividir(12_000, 3, LocalDate.of(2027, 1, 1)).map { it.dataPrevista }
        assertEquals(listOf(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1), LocalDate.of(2027, 3, 1)), datas)
    }

    @Test
    fun anoBissextoEIntervaloMaior() {
        val datas = CalculoParcelas.dividir(9_000, 3, LocalDate.of(2027, 12, 31), intervaloMeses = 2).map { it.dataPrevista }
        assertEquals(listOf(LocalDate.of(2027, 12, 31), LocalDate.of(2028, 2, 29), LocalDate.of(2028, 4, 30)), datas)
    }
}
