package br.com.comprovantesistem.domain.calculo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculoClienteTest {
    private val hoje = LocalDate.of(2026, 12, 1)

    private fun venda(total: Long, recebido: Long, vencimento: LocalDate, cancelada: Boolean = false) = VendaCliente(
        cancelada, total,
        CalculoFinanceiro.resumir(total, recebido, 0, listOf(VencimentoEntrada(1, total, vencimento)), hoje),
    )

    @Test
    fun semVendasEhSemMovimentacao() {
        assertEquals(IndicadorCliente.SEM_MOVIMENTACAO, CalculoCliente.resumir(emptyList()).indicador)
    }

    @Test
    fun somenteCanceladasEhSemMovimentacao() {
        val r = CalculoCliente.resumir(listOf(venda(10_000, 0, hoje.plusDays(5), cancelada = true)))
        assertEquals(IndicadorCliente.SEM_MOVIMENTACAO, r.indicador)
        assertEquals(0L, r.totalVendidoCent)
        assertEquals(1, r.quantidadeCanceladas)
    }

    @Test
    fun quitadaEstaEmDia() {
        val r = CalculoCliente.resumir(listOf(venda(10_000, 10_000, hoje.minusDays(3))))
        assertEquals(IndicadorCliente.EM_DIA, r.indicador)
        assertEquals(10_000L, r.recebidoCent)
    }

    @Test
    fun saldoNoPrazoEhPendenteEVencidoEhAtrasado() {
        val pendente = CalculoCliente.resumir(listOf(venda(10_000, 2_000, hoje.plusDays(5))))
        assertEquals(IndicadorCliente.PENDENTE, pendente.indicador)
        assertEquals(8_000L, pendente.emAbertoCent)

        val atrasado = CalculoCliente.resumir(
            listOf(venda(10_000, 2_000, hoje.minusDays(5)), venda(5_000, 0, hoje.plusDays(5))),
        )
        assertEquals(IndicadorCliente.ATRASADO, atrasado.indicador)
        assertEquals(8_000L, atrasado.vencidoCent)
        assertEquals(13_000L, atrasado.emAbertoCent)
        assertEquals(15_000L, atrasado.totalVendidoCent)
    }

    @Test
    fun canceladaNaoContaComoPendenciaMasRecebidoContinuaContando() {
        val r = CalculoCliente.resumir(
            listOf(venda(10_000, 3_000, hoje.minusDays(5), cancelada = true), venda(2_000, 2_000, hoje)),
        )
        assertEquals(IndicadorCliente.EM_DIA, r.indicador)
        assertEquals(5_000L, r.recebidoCent)
        assertEquals(0L, r.emAbertoCent)
    }
}
