package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Categoria de gasto. O tipo separa custo de mercadoria, despesas e investimentos (não são tratados como iguais). */
@Entity(tableName = "categoria_gasto", indices = [Index("nome")])
data class CategoriaGastoEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val tipo: String,
    val ativa: Boolean = true,
    val padrao: Boolean = false,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
)

@Entity(tableName = "fornecedor", indices = [Index("nome")])
data class FornecedorEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val telefone: String? = null,
    val observacoes: String? = null,
    val ativo: Boolean = true,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

/**
 * Lançamento de gasto/custo/investimento. Nunca é apagado: cancela-se. Recorrência cria um lançamento
 * por período, ligados pelo [grupoRecorrenciaId].
 */
@Entity(
    tableName = "lancamento",
    foreignKeys = [
        ForeignKey(
            entity = CategoriaGastoEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoria_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = FornecedorEntity::class,
            parentColumns = ["id"],
            childColumns = ["fornecedor_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = FormaPagamentoEntity::class,
            parentColumns = ["id"],
            childColumns = ["forma_pagamento_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("categoria_id"),
        Index("fornecedor_id"),
        Index("forma_pagamento_id"),
        Index("data_competencia"),
        Index("situacao"),
    ],
)
data class LancamentoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "categoria_id") val categoriaId: String,
    @ColumnInfo(name = "fornecedor_id") val fornecedorId: String? = null,
    val descricao: String,
    @ColumnInfo(name = "valor_cent") val valorCent: Long,
    /** AAAA-MM-DD: mês a que o gasto pertence. */
    @ColumnInfo(name = "data_competencia") val dataCompetencia: String,
    /** AAAA-MM-DD */
    val vencimento: String,
    val situacao: String,
    @ColumnInfo(name = "data_pagamento") val dataPagamento: String? = null,
    @ColumnInfo(name = "forma_pagamento_id") val formaPagamentoId: String? = null,
    @ColumnInfo(name = "grupo_recorrencia_id") val grupoRecorrenciaId: String? = null,
    @ColumnInfo(name = "numero_recorrencia") val numeroRecorrencia: Int? = null,
    val observacoes: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

object TipoGasto {
    const val MERCADORIA = "mercadoria"
    const val FIXA = "fixa"
    const val VARIAVEL = "variavel"
    const val OPERACIONAL = "operacional"
    const val INVESTIMENTO = "investimento"
    const val FINANCEIRA = "financeira"

    val TODOS = listOf(MERCADORIA, FIXA, VARIAVEL, OPERACIONAL, INVESTIMENTO, FINANCEIRA)

    fun rotulo(tipo: String) = when (tipo) {
        MERCADORIA -> "Custo de mercadoria"
        FIXA -> "Despesa fixa"
        VARIAVEL -> "Despesa variável"
        OPERACIONAL -> "Custo operacional"
        INVESTIMENTO -> "Investimento"
        FINANCEIRA -> "Despesa financeira"
        else -> tipo
    }
}

object SituacaoLancamento {
    const val PREVISTA = "prevista"
    const val PENDENTE = "pendente"
    const val PAGA = "paga"
    const val CANCELADA = "cancelada"
}
