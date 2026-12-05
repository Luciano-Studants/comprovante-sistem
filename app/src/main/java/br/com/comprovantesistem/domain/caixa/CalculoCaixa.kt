package br.com.comprovantesistem.domain.caixa

import br.com.comprovantesistem.domain.hoje.DadosVenda
import br.com.comprovantesistem.domain.hoje.ParcelaPrevista
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class ProgressoMeta(
    val metaCent: Long,
    val realizadoCent: Long,
    val faltaCent: Long,
    /** Arredondado para baixo; passa de 100 quando a meta é superada. */
    val percentual: Int,
    val diasRestantes: Int,
    /** Quanto vender por dia, em média, nos dias que faltam para fechar a meta (0 se já bateu). */
    val porDiaCent: Long,
)

data class SemanaPrevisao(
    val inicio: String,
    val fim: String,
    val entradaCent: Long,
    val saidaCent: Long,
    /** Soma de tudo até o fim desta semana, incluindo o que já está atrasado. */
    val saldoAcumuladoCent: Long,
)

data class PrevisaoCaixa(
    val atrasadoReceberCent: Long,
    val atrasadoPagarCent: Long,
    val semanas: List<SemanaPrevisao>,
    val totalEntradaCent: Long,
    val totalSaidaCent: Long,
    val saldoFinalCent: Long,
)

object CalculoCaixa {
    fun mesDe(data: LocalDate): String = YearMonth.from(data).toString()

    fun progresso(metaCent: Long, realizadoCent: Long, hoje: LocalDate): ProgressoMeta {
        val falta = (metaCent - realizadoCent).coerceAtLeast(0)
        val dias = YearMonth.from(hoje).lengthOfMonth() - hoje.dayOfMonth + 1
        val pct = if (metaCent <= 0) 0 else (realizadoCent.coerceAtLeast(0) * 100 / metaCent).toInt()
        val porDia = if (falta == 0L || dias <= 0) 0 else (falta + dias - 1) / dias
        return ProgressoMeta(metaCent, realizadoCent, falta, pct, dias, porDia)
    }

    /**
     * Parcelas de uma venda que ainda não foram pagas. O que já entrou (total - saldo) abate as
     * parcelas mais antigas primeiro, e o total em aberto nunca passa do saldo da venda.
     */
    fun parcelasEmAberto(venda: DadosVenda, parcelas: List<ParcelaPrevista>): List<ParcelaPrevista> {
        if (venda.status != "ativa" && venda.status != "concluida") return emptyList()
        if (venda.saldoCent <= 0) return emptyList()
        var pago = (venda.totalCent - venda.saldoCent).coerceAtLeast(0)
        var restanteDoSaldo = venda.saldoCent
        val resultado = mutableListOf<ParcelaPrevista>()
        for (p in parcelas.sortedBy { it.data }) {
            val abatido = minOf(pago, p.valorCent)
            pago -= abatido
            val aberto = minOf(p.valorCent - abatido, restanteDoSaldo)
            if (aberto > 0) {
                resultado += p.copy(valorCent = aberto)
                restanteDoSaldo -= aberto
            }
        }
        return resultado
    }

    /**
     * Previsão dos próximos [dias] dias em blocos de 7 dias. [entradas] e [saidas] são pares
     * (data ISO, valor). O que já venceu entra como "atrasado" e conta no saldo desde o começo.
     */
    fun prever(
        hoje: LocalDate,
        entradas: List<Pair<String, Long>>,
        saidas: List<Pair<String, Long>>,
        dias: Int = 30,
    ): PrevisaoCaixa {
        fun deslocamento(iso: String) = ChronoUnit.DAYS.between(hoje, LocalDate.parse(iso))
        val atrasadoReceber = entradas.filter { deslocamento(it.first) < 0 }.sumOf { it.second }
        val atrasadoPagar = saidas.filter { deslocamento(it.first) < 0 }.sumOf { it.second }
        val blocos = (dias + 1 + 6) / 7
        var acumulado = atrasadoReceber - atrasadoPagar
        var totalEntrada = 0L
        var totalSaida = 0L
        val semanas = (0 until blocos).map { i ->
            val de = i * 7L
            val ate = minOf(de + 6, dias.toLong())
            val ent = entradas.filter { deslocamento(it.first) in de..ate }.sumOf { it.second }
            val sai = saidas.filter { deslocamento(it.first) in de..ate }.sumOf { it.second }
            acumulado += ent - sai
            totalEntrada += ent
            totalSaida += sai
            SemanaPrevisao(hoje.plusDays(de).toString(), hoje.plusDays(ate).toString(), ent, sai, acumulado)
        }
        return PrevisaoCaixa(atrasadoReceber, atrasadoPagar, semanas, totalEntrada, totalSaida, acumulado)
    }
}
