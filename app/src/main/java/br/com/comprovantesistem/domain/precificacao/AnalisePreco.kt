package br.com.comprovantesistem.domain.precificacao

import br.com.comprovantesistem.domain.calculo.CalculoVenda

data class AnaliseProduto(
    val entrada: EntradaPreco,
    val fixasMensaisCent: Long,
    val precoMinimoCent: Long?,
    val precoEquilibrioCent: Long?,
    val precoInicioLucroCent: Long?,
    val precoRecomendadoCent: Long?,
    val margemDesejadaBp: Long,
    val atual: ResultadoPreco?,
    val desejado: ResultadoPreco?,
    val cenarios: List<CenarioPreco>,
    /** Quanto precisa vender para cobrir as despesas fixas usando o preço de referência. */
    val equilibrioNegocio: EquilibrioNegocio?,
    val precoReferenciaCent: Long?,
)

object Precificacao {
    /** Parte das despesas fixas mensais que cabe a uma unidade, pelo volume previsto. Sem volume, nada é atribuído. */
    fun fixaPorUnidade(fixasMensaisCent: Long, volumePrevistoMilli: Long): Long =
        if (volumePrevistoMilli <= 0 || fixasMensaisCent <= 0) 0 else CalculoVenda.dividirArredondando(fixasMensaisCent * 1_000L, volumePrevistoMilli)

    fun analisar(
        entrada: EntradaPreco,
        fixasMensaisCent: Long,
        margemDesejadaBp: Long,
        precoAtualCent: Long?,
        precoDesejadoCent: Long?,
        precosCenarioCent: List<Long>,
        qtdCenarioMilli: Long,
    ): AnaliseProduto {
        val recomendado = CalculoPreco.precoParaMargem(entrada, margemDesejadaBp)
        val referencia = precoDesejadoCent ?: precoAtualCent?.takeIf { it > 0 } ?: recomendado
        val equilibrio = referencia?.let {
            CalculoPreco.equilibrioDoNegocio(fixasMensaisCent, CalculoPreco.resultado(entrada, it).contribuicaoUnitCent, it)
        }
        return AnaliseProduto(
            entrada = entrada,
            fixasMensaisCent = fixasMensaisCent,
            precoMinimoCent = CalculoPreco.precoMinimo(entrada),
            precoEquilibrioCent = CalculoPreco.precoEquilibrio(entrada),
            precoInicioLucroCent = CalculoPreco.precoInicioLucro(entrada),
            precoRecomendadoCent = recomendado,
            margemDesejadaBp = margemDesejadaBp,
            atual = precoAtualCent?.let { CalculoPreco.resultado(entrada, it) },
            desejado = precoDesejadoCent?.let { CalculoPreco.resultado(entrada, it) },
            cenarios = if (precosCenarioCent.isEmpty()) emptyList() else CalculoPreco.simular(entrada, precosCenarioCent, qtdCenarioMilli),
            equilibrioNegocio = equilibrio,
            precoReferenciaCent = referencia,
        )
    }
}
