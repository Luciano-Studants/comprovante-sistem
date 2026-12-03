package br.com.comprovantesistem.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/** Conversões de campos de texto para quantidade (milésimos) e percentual (basis points). */
object Numeros {

    private fun escalar(bruto: String, casas: Int): Long? {
        val s = bruto.trim().replace(" ", "")
        if (s.isEmpty()) return null
        val normal = if (',' in s) s.replace(".", "").replace(',', '.') else s
        val valor = try {
            BigDecimal(normal)
        } catch (e: NumberFormatException) {
            return null
        }
        if (valor.signum() < 0 || valor.scale() > casas) return null
        return valor.setScale(casas).movePointRight(casas).longValueExact()
    }

    /** "2" -> 2000; "1,5" -> 1500. Até 3 casas decimais. */
    fun paraMilli(bruto: String): Long? = escalar(bruto, 3)

    /** "10" -> 1000; "10,5" -> 1050. Até 2 casas decimais. */
    fun paraBasisPoints(bruto: String): Long? = escalar(bruto, 2)

    fun milliParaCampo(milli: Long): String = decimalParaCampo(milli, 1_000, 3)

    fun basisPointsParaCampo(bp: Long): String = decimalParaCampo(bp, 100, 2)

    private fun decimalParaCampo(valor: Long, divisor: Long, casas: Int): String {
        val inteiro = valor / divisor
        val fracao = (valor % divisor).toString().padStart(casas, '0').trimEnd('0')
        return if (fracao.isEmpty()) "$inteiro" else "$inteiro,$fracao"
    }
}

/** Datas comerciais no padrão brasileiro DD/MM/AAAA, fuso de Brasília (DEC037). */
object Datas {
    private val formato: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)

    fun parse(texto: String): LocalDate? = try {
        LocalDate.parse(texto.trim(), formato)
    } catch (e: DateTimeParseException) {
        null
    }

    fun formatar(data: LocalDate): String = data.format(formato)

    /** Converte "AAAA-MM-DD" (como gravado no banco) para "DD/MM/AAAA". */
    fun isoParaTela(iso: String): String = formatar(LocalDate.parse(iso))

    /** Digitando só números vira DD/MM/AAAA (as barras entram sozinhas); aceita colar "01/01/2027". */
    fun mascarar(digitado: String): String {
        val d = digitado.filter { it.isDigit() }.take(8)
        return buildString {
            d.forEachIndexed { i, c ->
                if (i == 2 || i == 4) append('/')
                append(c)
            }
        }
    }

    fun hoje(): LocalDate = LocalDate.now(ZoneId.of("America/Sao_Paulo"))
}
