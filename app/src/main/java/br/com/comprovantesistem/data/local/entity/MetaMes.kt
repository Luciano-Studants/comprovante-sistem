package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Meta de faturamento de um mês ("AAAA-MM"). Vale também para os meses seguintes até uma nova meta ser definida. */
@Entity(tableName = "meta_mes")
data class MetaMesEntity(
    @PrimaryKey val mes: String,
    @ColumnInfo(name = "valor_cent") val valorCent: Long,
    @ColumnInfo(name = "atualizado_em") val atualizadoEm: String,
)
