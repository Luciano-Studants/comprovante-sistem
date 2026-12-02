package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Registro de mensagem preparada para o cliente (DEC014). O estado diz apenas o que o proprietário fez
 * (preparada = copiada; compartilhada = enviada ao aplicativo escolhido); nunca "entregue" ou "lida".
 */
@Entity(
    tableName = "mensagem_cliente",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["cliente_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("cliente_id"), Index("venda_id")],
)
data class MensagemClienteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "cliente_id") val clienteId: String,
    @ColumnInfo(name = "venda_id") val vendaId: String?,
    val tipo: String,
    val texto: String,
    val estado: String,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

object EstadoMensagem {
    const val PREPARADA = "preparada"
    const val COMPARTILHADA = "compartilhada"
}
