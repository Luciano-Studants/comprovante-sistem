package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.DatabaseView

/**
 * Valores derivados por venda; nunca são digitados.
 * saldo = total - ajustesLiquidos - recebidoLiquido
 */
@DatabaseView(
    viewName = "v_saldo_venda",
    value = """
        SELECT v.id AS venda_id,
               v.total_cent AS total_cent,
               (COALESCE((SELECT SUM(r.valor_cent) FROM recebimento r WHERE r.venda_id = v.id), 0)
                - COALESCE((SELECT SUM(e.valor_cent) FROM estorno_ajuste e
                            WHERE e.venda_id = v.id AND e.tipo = 'estorno_recebimento'), 0)) AS recebido_liquido_cent,
               (COALESCE((SELECT SUM(e.valor_cent) FROM estorno_ajuste e
                          WHERE e.venda_id = v.id AND e.tipo IN ('abatimento', 'ajuste') AND e.sentido = 'credito'), 0)
                - COALESCE((SELECT SUM(e.valor_cent) FROM estorno_ajuste e
                            WHERE e.venda_id = v.id AND e.tipo = 'ajuste' AND e.sentido = 'debito'), 0)) AS ajustes_liquidos_cent
        FROM venda v
    """,
)
data class SaldoVenda(
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "total_cent") val totalCent: Long,
    @ColumnInfo(name = "recebido_liquido_cent") val recebidoLiquidoCent: Long,
    @ColumnInfo(name = "ajustes_liquidos_cent") val ajustesLiquidosCent: Long,
) {
    fun saldoCent(): Long = totalCent - ajustesLiquidosCent - recebidoLiquidoCent
}
