package br.com.comprovantesistem.domain.calculo

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoFinanceiroTest {

    private val hoje = LocalDate.of(2026, 12, 15)

    private fun venc(n: Int, valor: Long, data: String) = VencimentoEntrada(n, valor, LocalDate.parse(data))

    @Test
    fun semRecebimentoAguardando() {
        val r = CalculoFinanceiro.resumir(10_000, 0, 0, listOf(venc(1, 10_000, "2026-12-20")), hoje)
        assertEquals(SituacaoFinanceira.AGUARDANDO, r.situacao)
        assertEquals(10_000L, r.saldoCent)
        assertFalse(r.temVencidos)
        assertEquals(LocalDate.parse("2026-12-20"), r.proximoVencimento)
    }

    @Test
    fun pagamentoParcialMantemSaldo() {
        val r = CalculoFinanceiro.resumir(10_000, 4_000, 0, listOf(venc(1, 10_000, "2026-12-20")), hoje)
        assertEquals(SituacaoFinanceira.PARCIAL, r.situacao)
        assertEquals(6_000L, r.saldoCent)
    }

    @Test
    fun quitacaoZeraSaldo() {
        val r = CalculoFinanceiro.resumir(10_000, 10_000, 0, listOf(venc(1, 10_000, "2026-12-01")), hoje)
        assertEquals(SituacaoFinanceira.PAGA, r.situacao)
        assertEquals(0L, r.saldoCent)
        assertFalse(r.temVencidos)
        assertNull(r.proximoVencimento)
    }

    @Test
    fun abatimentoSozinhoNaoEhPagamento() {
        val r = CalculoFinanceiro.resumir(10_000, 0, 500, listOf(venc(1, 10_000, "2026-12-20")), hoje)
        assertEquals(SituacaoFinanceira.AGUARDANDO, r.situacao)
        assertEquals(9_500L, r.saldoCent)
    }

    @Test
    fun abatimentoQueQuitaMarcaComoPaga() {
        val r = CalculoFinanceiro.resumir(10_000, 9_500, 500, emptyList(), hoje)
        assertEquals(SituacaoFinanceira.PAGA, r.situacao)
    }

    @Test
    fun vencimentoEmAbertoComDataPassadaEstaVencido() {
        val r = CalculoFinanceiro.resumir(
            10_000, 0, 0,
            listOf(venc(1, 5_000, "2026-12-05"), venc(2, 5_000, "2026-12-30")),
            hoje,
        )
        assertTrue(r.temVencidos)
        assertEquals(1, r.vencimentosAtrasados)
        assertEquals(5_000L, r.vencidoCent)
        assertEquals(10L, r.maiorAtrasoDias)
        assertEquals(LocalDate.parse("2026-12-30"), r.proximoVencimento)
        assertEquals(SituacaoFinanceira.AGUARDANDO, r.situacao) // vencido não substitui a situação
    }

    @Test
    fun pagamentoCobreOsVencimentosEmOrdemCronologica() {
        // R$ 50,00 pagos quitam a 1ª parcela; a 2ª (vencida) segue em aberto.
        val r = CalculoFinanceiro.resumir(
            10_000, 5_000, 0,
            listOf(venc(2, 5_000, "2026-12-10"), venc(1, 5_000, "2026-11-10")),
            hoje,
        )
        assertEquals(SituacaoFinanceira.PARCIAL, r.situacao)
        assertEquals(1, r.vencimentosAtrasados)
        assertEquals(5_000L, r.vencidoCent)
        assertEquals(5L, r.maiorAtrasoDias)
    }

    @Test
    fun pagamentoParcialDeUmaParcelaReduzOValorVencido() {
        val r = CalculoFinanceiro.resumir(10_000, 3_000, 0, listOf(venc(1, 10_000, "2026-12-01")), hoje)
        assertEquals(7_000L, r.vencidoCent)
        assertEquals(1, r.vencimentosAtrasados)
    }

    @Test
    fun recebimentoAcimaDoSaldoNaoEhPermitido() {
        assertTrue(CalculoFinanceiro.recebimentoPermitido(5_000, 5_000))
        assertFalse(CalculoFinanceiro.recebimentoPermitido(5_000, 5_001))
        assertFalse(CalculoFinanceiro.recebimentoPermitido(5_000, 0))
    }
}
