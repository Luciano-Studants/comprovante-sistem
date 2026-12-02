package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Compra de mercadoria. Não é apagada: cancela-se (situacao). */
@Entity(
    tableName = "compra",
    foreignKeys = [
        ForeignKey(
            entity = FornecedorEntity::class,
            parentColumns = ["id"],
            childColumns = ["fornecedor_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("fornecedor_id"), Index("data_compra")],
)
data class CompraEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "fornecedor_id") val fornecedorId: String? = null,
    @ColumnInfo(name = "data_compra") val dataCompra: String,
    @ColumnInfo(name = "frete_cent") val freteCent: Long = 0,
    @ColumnInfo(name = "seguro_cent") val seguroCent: Long = 0,
    @ColumnInfo(name = "outros_cent") val outrosCent: Long = 0,
    @ColumnInfo(name = "desconto_geral_cent") val descontoGeralCent: Long = 0,
    @ColumnInfo(name = "criterio_rateio") val criterioRateio: String,
    @ColumnInfo(name = "total_cent") val totalCent: Long,
    val situacao: String = SituacaoCompra.ATIVA,
    /** Gasto gerado a partir desta compra (opcional). */
    @ColumnInfo(name = "lancamento_id") val lancamentoId: String? = null,
    val observacoes: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

@Entity(
    tableName = "compra_item",
    foreignKeys = [
        ForeignKey(entity = CompraEntity::class, parentColumns = ["id"], childColumns = ["compra_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = ProdutoEntity::class, parentColumns = ["id"], childColumns = ["produto_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("compra_id"), Index("produto_id")],
)
data class CompraItemEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "compra_id") val compraId: String,
    @ColumnInfo(name = "produto_id") val produtoId: String,
    @ColumnInfo(name = "qtd_milli") val qtdMilli: Long,
    @ColumnInfo(name = "preco_unit_cent") val precoUnitCent: Long,
    @ColumnInfo(name = "desconto_item_cent") val descontoItemCent: Long = 0,
    @ColumnInfo(name = "entrada_rateada_cent") val entradaRateadaCent: Long = 0,
    @ColumnInfo(name = "desconto_geral_rateado_cent") val descontoGeralRateadoCent: Long = 0,
    @ColumnInfo(name = "custo_total_cent") val custoTotalCent: Long,
    @ColumnInfo(name = "custo_unit_cent") val custoUnitCent: Long,
)

/** Histórico de custo real por produto: uma linha por item comprado. Vendas antigas não mudam (têm custo congelado). */
@Entity(
    tableName = "custo_produto_historico",
    foreignKeys = [
        ForeignKey(entity = ProdutoEntity::class, parentColumns = ["id"], childColumns = ["produto_id"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(entity = CompraItemEntity::class, parentColumns = ["id"], childColumns = ["compra_item_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("produto_id"), Index("compra_item_id")],
)
data class CustoProdutoHistoricoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "produto_id") val produtoId: String,
    @ColumnInfo(name = "compra_item_id") val compraItemId: String,
    @ColumnInfo(name = "custo_unit_cent") val custoUnitCent: Long,
    /** AAAA-MM-DD: data da compra. */
    @ColumnInfo(name = "data_vigencia") val dataVigencia: String,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
)

object SituacaoCompra {
    const val ATIVA = "ativa"
    const val CANCELADA = "cancelada"
}
