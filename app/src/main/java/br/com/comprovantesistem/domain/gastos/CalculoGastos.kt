package br.com.comprovantesistem.domain.gastos

import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import java.time.LocalDate
import java.time.YearMonth

/** Dados mínimos de um lançamento para os totais (Kotlin puro). */
data class GastoCalc(
    val valorCent: Long,
    val tipo: String,
    val situacao: String,
    val vencimento: LocalDate,
)

data class ResumoGastos(
    /** Soma dos lançamentos não cancelados (pagos + pendentes + previstos). */
    val totalCent: Long,
    val pagoCent: Long,
    /** Contas a pagar já confirmadas (pendentes). */
    val pendenteCent: Long,
    /** Estimativas ainda não confirmadas. */
    val previstoCent: Long,
    /** Parte do pendente com vencimento anterior a hoje. */
    val vencidoCent: Long,
    val porTipoCent: Map<String, Long>,
)

object CalculoGastos {
    fun resumir(gastos: List<GastoCalc>, hoje: LocalDate): ResumoGastos {
        val validos = gastos.filter { it.situacao != SituacaoLancamento.CANCELADA }
        fun soma(situacao: String) = validos.filter { it.situacao == situacao }.sumOf { it.valorCent }
        return ResumoGastos(
            totalCent = validos.sumOf { it.valorCent },
            pagoCent = soma(SituacaoLancamento.PAGA),
            pendenteCent = soma(SituacaoLancamento.PENDENTE),
            previstoCent = soma(SituacaoLancamento.PREVISTA),
            vencidoCent = validos
                .filter { it.situacao == SituacaoLancamento.PENDENTE && it.vencimento.isBefore(hoje) }
                .sumOf { it.valorCent },
            porTipoCent = validos.groupBy { it.tipo }.mapValues { (_, v) -> v.sumOf { it.valorCent } },
        )
    }

    /** Um lançamento pendente vencido é só um alerta; a situação continua "pendente". */
    fun vencido(situacao: String, vencimento: LocalDate, hoje: LocalDate) =
        situacao == SituacaoLancamento.PENDENTE && vencimento.isBefore(hoje)

    fun limitesDoMes(mes: YearMonth): Pair<String, String> = mes.atDay(1).toString() to mes.atEndOfMonth().toString()
}

/** Datas de uma recorrência mensal: sempre calculadas a partir da data original (31/01 -> 28/02 -> 31/03). */
object Recorrencia {
    const val MAXIMO = 60

    fun mensal(inicio: LocalDate, quantidade: Int): List<LocalDate> {
        require(quantidade in 1..MAXIMO) { "Quantidade de repetições fora do limite" }
        return (0 until quantidade).map { inicio.plusMonths(it.toLong()) }
    }
}
