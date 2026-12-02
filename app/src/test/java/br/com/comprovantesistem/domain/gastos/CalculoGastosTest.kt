package br.com.comprovantesistem.domain.gastos

import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.local.entity.TipoGasto
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoGastosTest {
    private val hoje = LocalDate.of(2026, 12, 10)
    private fun g(v: Long, tipo: String, s: String, venc: LocalDate = hoje) = GastoCalc(v, tipo, s, venc)

    @Test
    fun resumoSeparaPagoPendentePrevistoEIgnoraCancelados() {
        val r = CalculoGastos.resumir(
            listOf(
                g(100_000, TipoGasto.FIXA, SituacaoLancamento.PAGA),
                g(50_000, TipoGasto.FIXA, SituacaoLancamento.PENDENTE, hoje.minusDays(2)),
                g(30_000, TipoGasto.VARIAVEL, SituacaoLancamento.PENDENTE, hoje.plusDays(5)),
                g(20_000, TipoGasto.INVESTIMENTO, SituacaoLancamento.PREVISTA),
                g(99_999, TipoGasto.FIXA, SituacaoLancamento.CANCELADA),
            ),
            hoje,
        )
        assertEquals(200_000L, r.totalCent)
        assertEquals(100_000L, r.pagoCent)
        assertEquals(80_000L, r.pendenteCent)
        assertEquals(20_000L, r.previstoCent)
        assertEquals(50_000L, r.vencidoCent)
        assertEquals(150_000L, r.porTipoCent[TipoGasto.FIXA])
        assertEquals(20_000L, r.porTipoCent[TipoGasto.INVESTIMENTO])
    }

    @Test
    fun vencidoSoParaPendente() {
        assertTrue(CalculoGastos.vencido(SituacaoLancamento.PENDENTE, hoje.minusDays(1), hoje))
        assertFalse(CalculoGastos.vencido(SituacaoLancamento.PENDENTE, hoje, hoje))
        assertFalse(CalculoGastos.vencido(SituacaoLancamento.PAGA, hoje.minusDays(1), hoje))
        assertFalse(CalculoGastos.vencido(SituacaoLancamento.PREVISTA, hoje.minusDays(1), hoje))
    }

    @Test
    fun recorrenciaMensalPreservaODiaOriginalNoFimDoMes() {
        val d = Recorrencia.mensal(LocalDate.of(2027, 1, 31), 4)
        assertEquals(
            listOf(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 28), LocalDate.of(2027, 3, 31), LocalDate.of(2027, 4, 30)),
            d,
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun recorrenciaForaDoLimiteEhRecusada() {
        Recorrencia.mensal(hoje, 0)
    }

    @Test
    fun limitesDoMes() {
        assertEquals("2028-02-01" to "2028-02-29", CalculoGastos.limitesDoMes(YearMonth.of(2028, 2)))
    }
}
