package br.com.comprovantesistem.domain.caixa

import br.com.comprovantesistem.domain.hoje.DadosVenda
import br.com.comprovantesistem.domain.hoje.ParcelaPrevista
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculoCaixaTest {
    private val hoje = LocalDate.of(2026, 12, 4)

    @Test fun progressoDaMeta() {
        val p = CalculoCaixa.progresso(1_000_00, 250_00, hoje)
        assertEquals(25, p.percentual)
        assertEquals(750_00, p.faltaCent)
        assertEquals(28, p.diasRestantes) // 4 a 31 de dezembro
        assertEquals(26_786, p.porDiaCent) // 75000 / 28 arredondado para cima
    }

    @Test fun metaBatidaOuSuperada() {
        val p = CalculoCaixa.progresso(1_000_00, 1_500_00, hoje)
        assertEquals(150, p.percentual)
        assertEquals(0, p.faltaCent)
        assertEquals(0, p.porDiaCent)
    }

    @Test fun parcelasPagasAbatemAsMaisAntigas() {
        val venda = DadosVenda("v", "ativa", 300_00, 150_00)
        val ps = listOf(
            ParcelaPrevista("v", 100_00, "2026-12-01"),
            ParcelaPrevista("v", 100_00, "2026-12-15"),
            ParcelaPrevista("v", 100_00, "2027-01-15"),
        )
        val abertas = CalculoCaixa.parcelasEmAberto(venda, ps)
        assertEquals(listOf(50_00L, 100_00L), abertas.map { it.valorCent })
        assertEquals(listOf("2026-12-15", "2027-01-15"), abertas.map { it.data })
    }

    @Test fun vendaCanceladaOuQuitadaNaoTemParcelaEmAberto() {
        val ps = listOf(ParcelaPrevista("v", 100_00, "2026-12-10"))
        assertTrue(CalculoCaixa.parcelasEmAberto(DadosVenda("v", "cancelada", 100_00, 0), ps).isEmpty())
        assertTrue(CalculoCaixa.parcelasEmAberto(DadosVenda("v", "ativa", 100_00, 0), ps).isEmpty())
    }

    @Test fun previsaoSeparaAtrasadoSemanasEForaDoPrazo() {
        val entradas = listOf("2026-12-01" to 100_00L, "2026-12-05" to 200_00L, "2026-12-20" to 50_00L, "2027-02-01" to 999_00L)
        val saidas = listOf("2026-12-10" to 300_00L, "2026-12-04" to 20_00L)
        val p = CalculoCaixa.prever(hoje, entradas, saidas)
        assertEquals(100_00, p.atrasadoReceberCent)
        assertEquals(0, p.atrasadoPagarCent)
        assertEquals(5, p.semanas.size)
        assertEquals(listOf(200_00L, 0L, 50_00L, 0L, 0L), p.semanas.map { it.entradaCent })
        assertEquals(listOf(20_00L, 300_00L, 0L, 0L, 0L), p.semanas.map { it.saidaCent })
        // saldo: +100 (atrasado) +200-20 = 280; -300 = -20; +50 = 30
        assertEquals(listOf(280_00L, -20_00L, 30_00L, 30_00L, 30_00L), p.semanas.map { it.saldoAcumuladoCent })
        assertEquals(30_00, p.saldoFinalCent)
        assertEquals("2026-12-04", p.semanas.first().inicio)
        assertEquals("2027-01-03", p.semanas.last().fim)
    }
}
