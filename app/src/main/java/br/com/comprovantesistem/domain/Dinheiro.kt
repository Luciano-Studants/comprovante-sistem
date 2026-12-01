package br.com.comprovantesistem.domain

import java.math.BigDecimal
import java.math.RoundingMode

/** Conversões de valores em reais (texto) para centavos (Long) e vice-versa. BRL: vírgula decimal, ponto de milhar. */
object Dinheiro {

    /** Aceita "1.234,56", "1234,56", "1234.56", "12", "12,5", "R$ 10,00". Devolve null se inválido ou negativo. */
    fun paraCentavos(bruto: String): Long? {
        val s = bruto.trim().removePrefix("R$").trim().replace(" ", "")
        if (s.isEmpty()) return null
        val normal = when {
            ',' in s -> s.replace(".", "").replace(',', '.')
            s.count { it == '.' } == 1 && s.substringAfter('.').length <= 2 -> s
            else -> s.replace(".", "")
        }
        val valor = try {
            BigDecimal(normal)
        } catch (e: NumberFormatException) {
            return null
        }
        if (valor.signum() < 0 || valor.scale() > 2) return null
        return valor.setScale(2, RoundingMode.UNNECESSARY).movePointRight(2).longValueExact()
    }

    /** "R$ 1.234,56" */
    fun formatar(centavos: Long): String = "R$ " + paraCampo(centavos)

    /** "1.234,56" (sem símbolo), para campos de edição. */
    fun paraCampo(centavos: Long): String {
        val negativo = centavos < 0
        val abs = Math.abs(centavos)
        val reais = (abs / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val cents = (abs % 100).toString().padStart(2, '0')
        return (if (negativo) "-" else "") + "$reais,$cents"
    }
}
