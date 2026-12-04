package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Cada entrada ou saída de estoque de um produto (nada é apagado: o saldo é a soma dos movimentos). */
@Entity(tableName = "movimento_estoque", indices = [Index("produto_id")])
data class MovimentoEstoqueEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "produto_id") val produtoId: String,
    val tipo: String,
    /** Positivo entra, negativo sai (em milésimos da unidade). */
    @ColumnInfo(name = "qtd_milli") val qtdMilli: Long,
    @ColumnInfo(name = "saldo_apos_milli") val saldoAposMilli: Long,
    val motivo: String? = null,
    @ColumnInfo(name = "venda_id") val vendaId: String? = null,
    @ColumnInfo(name = "compra_id") val compraId: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

object TipoMovimento {
    const val INICIAL = "inicial"
    const val VENDA = "venda"
    const val CANCELAMENTO_VENDA = "cancelamento_venda"
    const val COMPRA = "compra"
    const val CANCELAMENTO_COMPRA = "cancelamento_compra"
    const val AJUSTE = "ajuste"

    fun rotulo(t: String) = when (t) {
        INICIAL -> "Estoque inicial"
        VENDA -> "Venda"
        CANCELAMENTO_VENDA -> "Venda cancelada"
        COMPRA -> "Compra"
        CANCELAMENTO_COMPRA -> "Compra cancelada"
        AJUSTE -> "Ajuste"
        else -> t
    }
}
