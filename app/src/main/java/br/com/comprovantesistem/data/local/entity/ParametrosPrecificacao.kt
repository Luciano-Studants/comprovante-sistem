package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Premissas de precificação da loja (uma linha, id "loja"). Percentuais em basis points, dinheiro em centavos. */
@Entity(tableName = "parametros_precificacao")
data class ParametrosPrecificacaoEntity(
    @PrimaryKey val id: String = ID_LOJA,
    @ColumnInfo(name = "impostos_bp") val impostosBp: Long = 0,
    @ColumnInfo(name = "comissao_bp") val comissaoBp: Long = 0,
    @ColumnInfo(name = "taxa_pagamento_bp") val taxaPagamentoBp: Long = 0,
    @ColumnInfo(name = "taxa_fixa_cent") val taxaFixaCent: Long = 0,
    @ColumnInfo(name = "embalagem_cent") val embalagemCent: Long = 0,
    @ColumnInfo(name = "margem_desejada_bp") val margemDesejadaBp: Long = 3_000,
    /** Unidades que a loja prevê vender por mês (milésimos; 1000 = 1), base do rateio das despesas fixas. */
    @ColumnInfo(name = "volume_previsto_milli") val volumePrevistoMilli: Long = 0,
    /** Despesas fixas mensais informadas à mão; null = usar os gastos fixos lançados no mês. */
    @ColumnInfo(name = "fixas_mensais_cent") val fixasMensaisCent: Long? = null,
    @ColumnInfo(name = "atualizado_em") val atualizadoEm: String,
) {
    companion object {
        const val ID_LOJA = "loja"
    }
}
