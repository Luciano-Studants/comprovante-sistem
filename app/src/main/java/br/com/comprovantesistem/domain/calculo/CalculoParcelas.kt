package br.com.comprovantesistem.domain.calculo

import java.time.LocalDate

data class ParcelaCalculada(
    val numero: Int,
    val valorCent: Long,
    val dataPrevista: LocalDate,
)

/**
 * Divisão de um total em parcelas sem diferença residual (DEC037).
 * Regra: os centavos que sobram da divisão vão, 1 a 1, para as primeiras parcelas;
 * assim as parcelas diferem no máximo em 1 centavo e a soma é sempre o total exato.
 */
object CalculoParcelas {

    fun dividir(
        totalCent: Long,
        quantidade: Int,
        primeiraData: LocalDate,
        intervaloMeses: Long = 1,
    ): List<ParcelaCalculada> {
        require(quantidade >= 1) { "Informe ao menos 1 parcela." }
        require(totalCent > 0) { "O total a parcelar deve ser maior que zero." }
        require(totalCent >= quantidade) { "Cada parcela deve ter ao menos 1 centavo." }
        require(intervaloMeses >= 1) { "O intervalo entre parcelas deve ser de ao menos 1 mês." }

        val base = totalCent / quantidade
        val sobra = (totalCent % quantidade).toInt()
        return List(quantidade) { i ->
            ParcelaCalculada(
                numero = i + 1,
                valorCent = base + if (i < sobra) 1 else 0,
                // plusMonths a partir da primeira data evita "derrapar" o dia (31/01 -> 28/02 -> 31/03).
                dataPrevista = primeiraData.plusMonths(i * intervaloMeses),
            )
        }
    }

    /** Valida parcelas personalizadas: todas positivas e somando exatamente o total. */
    fun somaConfere(totalCent: Long, valoresCent: List<Long>): Boolean =
        valoresCent.isNotEmpty() && valoresCent.all { it > 0 } && valoresCent.sum() == totalCent
}
