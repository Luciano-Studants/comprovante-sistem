package br.com.comprovantesistem.domain.hoje

import org.junit.Assert.assertEquals
import org.junit.Test

class CalculoHojeTest {
    private val hoje = "2026-12-10"
    private fun venda(total: Long, saldo: Long, status: String = "ativa") = DadosVenda("v1", status, total, saldo)
    private fun parcelas(vararg p: Pair<String, Long>) = p.map { ParcelaPrevista("v1", it.second, it.first) }

    @Test fun vendaPagaFicaPaga() {
        assertEquals(SituacaoVenda.PAGA, CalculoHoje.situacao(venda(10000, 0, "concluida"), emptyList(), hoje))
    }

    @Test fun parcelaVencidaSemPagamentoEstaAtrasada() {
        val ps = parcelas("2026-12-01" to 5000L, "2027-01-01" to 5000L)
        assertEquals(SituacaoVenda.ATRASADA, CalculoHoje.situacao(venda(10000, 10000), ps, hoje))
    }

    @Test fun parcelaVencidaJaPagaNaoEstaAtrasada() {
        val ps = parcelas("2026-12-01" to 5000L, "2027-01-01" to 5000L)
        assertEquals(SituacaoVenda.A_RECEBER, CalculoHoje.situacao(venda(10000, 5000), ps, hoje))
    }

    @Test fun parcelaQueVenceHojeNaoEhAtrasada() {
        val ps = parcelas("2026-12-10" to 10000L)
        assertEquals(SituacaoVenda.A_RECEBER, CalculoHoje.situacao(venda(10000, 10000), ps, hoje))
    }

    @Test fun canceladaERascunho() {
        assertEquals(SituacaoVenda.CANCELADA, CalculoHoje.situacao(venda(10000, 0, "cancelada"), emptyList(), hoje))
        assertEquals(SituacaoVenda.EM_ANDAMENTO, CalculoHoje.situacao(venda(10000, 10000, "rascunho"), emptyList(), hoje))
    }

    @Test fun resumoSeparaAtrasadoDeHoje() {
        val ps = parcelas("2026-12-01" to 3000L, "2026-12-10" to 4000L, "2027-01-10" to 3000L)
        val r = CalculoHoje.resumo(listOf(venda(10000, 10000)), ps, listOf("2026-12-10" to 8000L, "2026-12-20" to 100L), hoje)
        assertEquals(4000L, r.aReceberHojeCent)
        assertEquals(3000L, r.atrasadoCent)
        assertEquals(1, r.vendasAtrasadas)
        assertEquals(8000L, r.aPagarHojeCent)
        assertEquals(1, r.contasHoje)
    }

    @Test fun pagamentoAbateAsParcelasMaisAntigas() {
        val ps = parcelas("2026-12-01" to 3000L, "2026-12-10" to 4000L)
        val r = CalculoHoje.resumo(listOf(venda(7000, 4000)), ps, emptyList(), hoje)
        assertEquals(0L, r.atrasadoCent)
        assertEquals(4000L, r.aReceberHojeCent)
    }
}
