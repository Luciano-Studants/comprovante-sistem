package br.com.comprovantesistem.domain.relatorios

import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.local.entity.TipoGasto
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalculoRelatorioTest {
    @Test fun semanaVaiDeSegundaADomingo() {
        val p = Periodos.doTipo(TipoPeriodo.SEMANA, LocalDate.of(2026, 12, 2)) // quarta
        assertEquals(LocalDate.of(2026, 11, 30), p.inicio)
        assertEquals(LocalDate.of(2026, 12, 6), p.fim)
    }

    @Test fun mesSemestreEAno() {
        val m = Periodos.doTipo(TipoPeriodo.MES, LocalDate.of(2028, 2, 10))
        assertEquals(LocalDate.of(2028, 2, 29), m.fim)
        val s1 = Periodos.doTipo(TipoPeriodo.SEMESTRE, LocalDate.of(2026, 6, 30))
        assertEquals(LocalDate.of(2026, 1, 1), s1.inicio); assertEquals(LocalDate.of(2026, 6, 30), s1.fim)
        val s2 = Periodos.doTipo(TipoPeriodo.SEMESTRE, LocalDate.of(2026, 7, 1))
        assertEquals(LocalDate.of(2026, 12, 31), s2.fim)
        val a = Periodos.doTipo(TipoPeriodo.ANO, LocalDate.of(2026, 5, 5))
        assertEquals(LocalDate.of(2026, 1, 1), a.inicio); assertEquals(LocalDate.of(2026, 12, 31), a.fim)
    }

    @Test fun anteriorEProximoSaoContiguos() {
        for (t in TipoPeriodo.values()) {
            val p = Periodos.doTipo(t, LocalDate.of(2026, 3, 15))
            assertEquals(p.inicio.minusDays(1), p.anterior().fim)
            assertEquals(p.fim.plusDays(1), p.proximo().inicio)
            assertEquals(p, p.proximo().anterior())
        }
    }

    @Test fun calculaResultadoSemMisturarMercadoriaEInvestimento() {
        val r = CalculoRelatorio.calcular(
            DadosPeriodo(
                totaisVendasCent = listOf(10_000, 5_000),
                itens = listOf(ItemRelatorio(2_000, 1_500), ItemRelatorio(1_000, 1_000), ItemRelatorio(1_000, null)),
                gastos = listOf(
                    GastoRelatorio(2_000, TipoGasto.FIXA, SituacaoLancamento.PAGA),
                    GastoRelatorio(500, TipoGasto.VARIAVEL, SituacaoLancamento.PENDENTE),
                    GastoRelatorio(9_000, TipoGasto.MERCADORIA, SituacaoLancamento.PAGA),
                    GastoRelatorio(3_000, TipoGasto.INVESTIMENTO, SituacaoLancamento.PAGA),
                    GastoRelatorio(700, TipoGasto.FIXA, SituacaoLancamento.CANCELADA),
                ),
                recebidoBrutoCent = 12_000,
                estornadoCent = 2_000,
            ),
        )
        assertEquals(2, r.vendas)
        assertEquals(15_000, r.faturamentoCent)
        assertEquals(7_500, r.ticketMedioCent)
        assertEquals(4_000, r.custoVendidoCent) // 2×1500 + 1×1000
        assertEquals(1, r.itensSemCusto)
        assertEquals(11_000, r.lucroBrutoCent)
        assertEquals(2_500, r.despesasCent)
        assertEquals(8_500, r.resultadoEstimadoCent)
        assertEquals(9_000, r.comprasMercadoriaCent)
        assertEquals(3_000, r.investimentosCent)
        assertEquals(10_000, r.recebidoLiquidoCent)
        assertEquals(14_000, r.gastosPagosCent)
        assertEquals(500, r.gastosEmAbertoCent)
    }

    @Test fun periodoVazioNaoQuebra() {
        val r = CalculoRelatorio.calcular(DadosPeriodo(emptyList(), emptyList(), emptyList(), 0, 0))
        assertEquals(0, r.ticketMedioCent); assertEquals(0, r.resultadoEstimadoCent)
    }

    @Test fun variacao() {
        assertEquals(2_500L, Variacao(12_500, 10_000).percentualBp)
        assertEquals(-5_000L, Variacao(5_000, 10_000).percentualBp)
        assertEquals(2_000L, Variacao(-8_000, -10_000).percentualBp) // prejuízo diminuiu 20%
        assertNull(Variacao(1_000, 0).percentualBp)
    }

    @Test fun custoDoItemArredondaMeioCentavoParaCima() {
        assertEquals(3, CalculoRelatorio.custoDoItem(500, 5)) // 2,5 centavos → 3
        assertEquals(2, CalculoRelatorio.custoDoItem(500, 4)) // 2,0 → 2
    }
}
