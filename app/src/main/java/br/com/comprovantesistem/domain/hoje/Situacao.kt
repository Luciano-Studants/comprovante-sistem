package br.com.comprovantesistem.domain.hoje

/** Situação de uma venda para a usuária: sempre mostrada com palavra, nunca só cor. */
enum class SituacaoVenda { PAGA, A_RECEBER, ATRASADA, CANCELADA, EM_ANDAMENTO }

/** Parcela prevista de uma venda (data ISO AAAA-MM-DD). */
data class ParcelaPrevista(val vendaId: String, val valorCent: Long, val data: String)

data class DadosVenda(
    val id: String,
    val status: String, // rascunho, ativa, concluida, cancelada
    val totalCent: Long,
    val saldoCent: Long,
)

data class ResumoHoje(
    val aReceberHojeCent: Long = 0,
    val atrasadoCent: Long = 0,
    val vendasAtrasadas: Int = 0,
    val aPagarHojeCent: Long = 0,
    val contasHoje: Int = 0,
    val totalAReceberCent: Long = 0,
    val totalAPagarCent: Long = 0,
)

object CalculoHoje {
    /**
     * Quanto já deveria ter sido pago até [ate] (inclusive) e ainda não foi.
     * As parcelas são cobertas na ordem: tudo que já entrou (total - saldo) abate as mais antigas.
     */
    fun emAbertoAte(venda: DadosVenda, parcelas: List<ParcelaPrevista>, ate: String): Long {
        if (venda.status != "ativa" && venda.status != "concluida") return 0
        val pago = (venda.totalCent - venda.saldoCent).coerceAtLeast(0)
        val devido = parcelas.filter { it.data <= ate }.sumOf { it.valorCent }
        return (devido - pago).coerceIn(0, venda.saldoCent.coerceAtLeast(0))
    }

    private fun diaAnterior(iso: String): String = java.time.LocalDate.parse(iso).minusDays(1).toString()

    fun situacao(venda: DadosVenda, parcelas: List<ParcelaPrevista>, hoje: String): SituacaoVenda = when {
        venda.status == "cancelada" -> SituacaoVenda.CANCELADA
        venda.status == "rascunho" -> SituacaoVenda.EM_ANDAMENTO
        venda.saldoCent <= 0 -> SituacaoVenda.PAGA
        emAbertoAte(venda, parcelas, diaAnterior(hoje)) > 0 -> SituacaoVenda.ATRASADA
        else -> SituacaoVenda.A_RECEBER
    }

    fun resumo(
        vendas: List<DadosVenda>,
        parcelas: List<ParcelaPrevista>,
        contasAbertas: List<Pair<String, Long>>, // vencimento ISO, valor
        hoje: String,
    ): ResumoHoje {
        val porVenda = parcelas.groupBy { it.vendaId }
        var atrasado = 0L
        var ateHoje = 0L
        var qtdAtrasadas = 0
        for (v in vendas) {
            val ps = porVenda[v.id].orEmpty()
            val a = emAbertoAte(v, ps, diaAnterior(hoje))
            val h = emAbertoAte(v, ps, hoje)
            atrasado += a
            ateHoje += h
            if (a > 0) qtdAtrasadas++
        }
        val deHoje = contasAbertas.filter { it.first == hoje }
        return ResumoHoje(
            aReceberHojeCent = ateHoje - atrasado,
            atrasadoCent = atrasado,
            vendasAtrasadas = qtdAtrasadas,
            aPagarHojeCent = deHoje.sumOf { it.second },
            contasHoje = deHoje.size,
            totalAReceberCent = vendas.filter { it.status == "ativa" || it.status == "concluida" }.sumOf { it.saldoCent.coerceAtLeast(0) },
            totalAPagarCent = contasAbertas.sumOf { it.second },
        )
    }
}
