package br.com.comprovantesistem.domain.calculo

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class VencimentoEntrada(
    val numero: Int,
    val valorCent: Long,
    val dataPrevista: LocalDate,
)

enum class SituacaoFinanceira { AGUARDANDO, PARCIAL, PAGA }

data class ResumoFinanceiro(
    val totalCent: Long,
    val recebidoLiquidoCent: Long,
    val ajustesLiquidosCent: Long,
    /** total - ajustes - recebido. Negativo indica valor recebido acima do devido. */
    val saldoCent: Long,
    val situacao: SituacaoFinanceira,
    val vencidoCent: Long,
    val vencimentosAtrasados: Int,
    val maiorAtrasoDias: Long,
    val proximoVencimento: LocalDate?,
) {
    /** "Com vencidos" é um alerta sobre a situação, não substitui a situação (DEC015). */
    val temVencidos: Boolean get() = vencimentosAtrasados > 0
}

/**
 * Saldo, situação financeira e atrasos de uma venda (DEC008, DEC015).
 *
 * Regra de abatimento nos vencimentos: o valor já quitado (recebido líquido + ajustes líquidos a crédito)
 * cobre os vencimentos em ordem cronológica (data, depois número da parcela). Um vencimento está em aberto
 * enquanto sua parte não coberta for maior que zero; está vencido se em aberto e com data anterior a [hoje].
 * Não depende do vínculo recebimento -> vencimento, que é apenas informativo.
 */
object CalculoFinanceiro {

    fun resumir(
        totalCent: Long,
        recebidoLiquidoCent: Long,
        ajustesLiquidosCent: Long,
        vencimentos: List<VencimentoEntrada>,
        hoje: LocalDate,
    ): ResumoFinanceiro {
        val saldo = totalCent - ajustesLiquidosCent - recebidoLiquidoCent
        val situacao = when {
            saldo <= 0 -> SituacaoFinanceira.PAGA
            recebidoLiquidoCent > 0 -> SituacaoFinanceira.PARCIAL
            else -> SituacaoFinanceira.AGUARDANDO
        }

        var cobertura = maxOf(0L, recebidoLiquidoCent + ajustesLiquidosCent)
        var vencido = 0L
        var atrasados = 0
        var maiorAtraso = 0L
        var proximo: LocalDate? = null

        vencimentos.sortedWith(compareBy({ it.dataPrevista }, { it.numero })).forEach { v ->
            val coberto = minOf(v.valorCent, cobertura)
            cobertura -= coberto
            val emAberto = v.valorCent - coberto
            if (emAberto > 0) {
                if (v.dataPrevista.isBefore(hoje)) {
                    vencido += emAberto
                    atrasados += 1
                    maiorAtraso = maxOf(maiorAtraso, ChronoUnit.DAYS.between(v.dataPrevista, hoje))
                } else if (proximo == null) {
                    proximo = v.dataPrevista
                }
            }
        }

        return ResumoFinanceiro(
            totalCent = totalCent,
            recebidoLiquidoCent = recebidoLiquidoCent,
            ajustesLiquidosCent = ajustesLiquidosCent,
            saldoCent = saldo,
            situacao = situacao,
            vencidoCent = vencido,
            vencimentosAtrasados = atrasados,
            maiorAtrasoDias = maiorAtraso,
            proximoVencimento = proximo,
        )
    }

    /** Recebimento acima do saldo não é aceito sem registrar crédito explícito (DEC008). */
    fun recebimentoPermitido(saldoCent: Long, valorCent: Long): Boolean =
        valorCent > 0 && valorCent <= saldoCent
}
