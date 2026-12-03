package br.com.comprovantesistem.domain.relatorios

import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.local.entity.TipoGasto
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class TipoPeriodo(val rotulo: String) { SEMANA("Semana"), MES("Mês"), SEMESTRE("Semestre"), ANO("Ano") }

data class Periodo(val tipo: TipoPeriodo, val inicio: LocalDate, val fim: LocalDate) {
    fun anterior(): Periodo = Periodos.doTipo(tipo, inicio.minusDays(1))
    fun proximo(): Periodo = Periodos.doTipo(tipo, fim.plusDays(1))
    fun contem(d: LocalDate) = !d.isBefore(inicio) && !d.isAfter(fim)
}

object Periodos {
    /** Semana de segunda a domingo; semestres: jan–jun e jul–dez. */
    fun doTipo(tipo: TipoPeriodo, ref: LocalDate): Periodo = when (tipo) {
        TipoPeriodo.SEMANA -> Periodo(
            tipo,
            ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
            ref.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)),
        )
        TipoPeriodo.MES -> Periodo(tipo, ref.withDayOfMonth(1), ref.with(TemporalAdjusters.lastDayOfMonth()))
        TipoPeriodo.SEMESTRE -> {
            val primeiro = ref.monthValue <= 6
            Periodo(
                tipo,
                LocalDate.of(ref.year, if (primeiro) 1 else 7, 1),
                LocalDate.of(ref.year, if (primeiro) 6 else 12, if (primeiro) 30 else 31),
            )
        }
        TipoPeriodo.ANO -> Periodo(tipo, LocalDate.of(ref.year, 1, 1), LocalDate.of(ref.year, 12, 31))
    }
}

data class ItemRelatorio(val qtdMilli: Long, val custoUnitCent: Long?)

data class GastoRelatorio(val valorCent: Long, val tipo: String, val situacao: String)

data class DadosPeriodo(
    /** Totais das vendas não canceladas e não rascunho, na data da venda. */
    val totaisVendasCent: List<Long>,
    val itens: List<ItemRelatorio>,
    val gastos: List<GastoRelatorio>,
    val recebidoBrutoCent: Long,
    val estornadoCent: Long,
)

data class RelatorioPeriodo(
    val vendas: Int,
    val faturamentoCent: Long,
    val ticketMedioCent: Long,
    /** Custo das mercadorias vendidas, pelo custo guardado em cada item no dia da venda. */
    val custoVendidoCent: Long,
    val itensSemCusto: Int,
    val lucroBrutoCent: Long,
    /** Fixas + variáveis + operacionais + financeiras (competência do período, sem canceladas). */
    val despesasCent: Long,
    /** Lucro bruto menos despesas: estimativa, não é caixa. */
    val resultadoEstimadoCent: Long,
    val comprasMercadoriaCent: Long,
    val investimentosCent: Long,
    val recebidoLiquidoCent: Long,
    val gastosPagosCent: Long,
    val gastosEmAbertoCent: Long,
    val gastosPorTipoCent: Map<String, Long>,
)

data class Variacao(val atualCent: Long, val anteriorCent: Long) {
    val diferencaCent get() = atualCent - anteriorCent

    /** Em pontos-base (1% = 100). Nulo quando o período anterior é zero. */
    val percentualBp: Long?
        get() = if (anteriorCent == 0L) null
        else Math.round(diferencaCent.toDouble() * 10_000 / kotlin.math.abs(anteriorCent))
}

object CalculoRelatorio {
    private val DESPESAS = setOf(TipoGasto.FIXA, TipoGasto.VARIAVEL, TipoGasto.OPERACIONAL, TipoGasto.FINANCEIRA)

    /** qtd (milésimos) × custo unitário, arredondado para cima a partir de meio centavo. */
    fun custoDoItem(qtdMilli: Long, custoUnitCent: Long): Long = (qtdMilli * custoUnitCent + 500) / 1000

    fun calcular(d: DadosPeriodo): RelatorioPeriodo {
        val gastos = d.gastos.filter { it.situacao != SituacaoLancamento.CANCELADA }
        fun soma(tipos: Set<String>) = gastos.filter { it.tipo in tipos }.sumOf { it.valorCent }
        val faturamento = d.totaisVendasCent.sum()
        val custo = d.itens.sumOf { i -> i.custoUnitCent?.let { custoDoItem(i.qtdMilli, it) } ?: 0L }
        val despesas = soma(DESPESAS)
        val bruto = faturamento - custo
        return RelatorioPeriodo(
            vendas = d.totaisVendasCent.size,
            faturamentoCent = faturamento,
            ticketMedioCent = if (d.totaisVendasCent.isEmpty()) 0 else Math.round(faturamento.toDouble() / d.totaisVendasCent.size),
            custoVendidoCent = custo,
            itensSemCusto = d.itens.count { it.custoUnitCent == null },
            lucroBrutoCent = bruto,
            despesasCent = despesas,
            resultadoEstimadoCent = bruto - despesas,
            comprasMercadoriaCent = soma(setOf(TipoGasto.MERCADORIA)),
            investimentosCent = soma(setOf(TipoGasto.INVESTIMENTO)),
            recebidoLiquidoCent = d.recebidoBrutoCent - d.estornadoCent,
            gastosPagosCent = gastos.filter { it.situacao == SituacaoLancamento.PAGA }.sumOf { it.valorCent },
            gastosEmAbertoCent = gastos.filter { it.situacao != SituacaoLancamento.PAGA }.sumOf { it.valorCent },
            gastosPorTipoCent = gastos.groupBy { it.tipo }.mapValues { (_, v) -> v.sumOf { it.valorCent } },
        )
    }

    fun comparar(atual: RelatorioPeriodo, anterior: RelatorioPeriodo): Map<String, Variacao> = mapOf(
        "faturamento" to Variacao(atual.faturamentoCent, anterior.faturamentoCent),
        "lucroBruto" to Variacao(atual.lucroBrutoCent, anterior.lucroBrutoCent),
        "despesas" to Variacao(atual.despesasCent, anterior.despesasCent),
        "resultado" to Variacao(atual.resultadoEstimadoCent, anterior.resultadoEstimadoCent),
        "recebido" to Variacao(atual.recebidoLiquidoCent, anterior.recebidoLiquidoCent),
    )
}
