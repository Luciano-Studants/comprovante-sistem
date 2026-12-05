package br.com.comprovantesistem.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidades conforme o "Esquema físico — Fase 1" (v0.2).
 * Dinheiro em centavos (Long), quantidade em milésimos, percentual em basis points.
 * Datas comerciais "AAAA-MM-DD" (sem fuso); instantes em ISO 8601 UTC.
 * Valores enumerados são guardados como texto; ver [Status], [TipoEstorno] etc.
 */

@Entity(tableName = "loja_perfil")
data class LojaPerfilEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val proprietario: String?,
    val documento: String?,
    val endereco: String?,
    val telefone: String?,
    val email: String?,
    @ColumnInfo(name = "logo_ref") val logoRef: String?,
    val rodape: String?,
    val versao: Int = 1,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
)

@Entity(
    tableName = "cliente",
    indices = [Index("nome"), Index("telefone")],
)
data class ClienteEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val telefone: String,
    val email: String? = null,
    val cpf: String? = null,
    val endereco: String? = null,
    val observacoes: String? = null,
    val ativo: Boolean = true,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

@Entity(
    tableName = "produto",
    indices = [Index(value = ["codigo"], unique = true)],
)
data class ProdutoEntity(
    @PrimaryKey val id: String,
    val codigo: String? = null,
    val nome: String,
    val categoria: String? = null,
    val descricao: String? = null,
    @ColumnInfo(name = "custo_cent") val custoCent: Long = 0,
    @ColumnInfo(name = "preco_cent") val precoCent: Long,
    val ativo: Boolean = true,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
    val tamanho: String? = null,
    val cor: String? = null,
    @ColumnInfo(defaultValue = "'un'") val unidade: String = "un",
    @ColumnInfo(name = "fornecedor_id") val fornecedorId: String? = null,
    /** Quando ligado, venda e compra atualizam o estoque deste produto. */
    @ColumnInfo(name = "controla_estoque", defaultValue = "0") val controlaEstoque: Boolean = false,
    @ColumnInfo(name = "estoque_milli", defaultValue = "0") val estoqueMilli: Long = 0,
    @ColumnInfo(name = "estoque_minimo_milli", defaultValue = "0") val estoqueMinimoMilli: Long = 0,
    /** Nome do arquivo da foto dentro da pasta "fotos" do app (null = sem foto). */
    @ColumnInfo(name = "foto_arquivo") val fotoArquivo: String? = null,
) {
    /** Estoque abaixo do mínimo (ou zerado/negativo) em produto que controla estoque. */
    fun estoqueBaixo(): Boolean = controlaEstoque && estoqueMilli <= maxOf(estoqueMinimoMilli, 0L)

    /** Nome completo para listas e vendas: "Vestido floral · Tam. M · Rosa". */
    fun nomeCompleto(): String = listOfNotNull(nome, tamanho?.takeIf { it.isNotBlank() }?.let { "Tam. $it" }, cor?.takeIf { it.isNotBlank() }).joinToString(" · ")
}

@Entity(tableName = "forma_pagamento")
data class FormaPagamentoEntity(
    @PrimaryKey val id: String,
    val nome: String,
    val padrao: Boolean = false,
    val ativa: Boolean = true,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
)

@Entity(
    tableName = "venda",
    foreignKeys = [
        ForeignKey(
            entity = ClienteEntity::class,
            parentColumns = ["id"],
            childColumns = ["cliente_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["cliente_id", "data_venda"])],
)
data class VendaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "numero_local") val numeroLocal: String,
    @ColumnInfo(name = "numero_oficial") val numeroOficial: Int? = null,
    @ColumnInfo(name = "cliente_id") val clienteId: String,
    val status: String,
    @ColumnInfo(name = "estado_negociacao") val estadoNegociacao: String = EstadoNegociacao.ORIGINAL,
    @ColumnInfo(name = "subtotal_cent") val subtotalCent: Long = 0,
    @ColumnInfo(name = "desconto_geral_tipo") val descontoGeralTipo: String? = null,
    @ColumnInfo(name = "desconto_geral_valor") val descontoGeralValor: Long? = null,
    @ColumnInfo(name = "desconto_geral_cent") val descontoGeralCent: Long = 0,
    @ColumnInfo(name = "total_cent") val totalCent: Long = 0,
    val observacoes: String? = null,
    @ColumnInfo(name = "data_venda") val dataVenda: String,
    @ColumnInfo(name = "finalizada_em") val finalizadaEm: String? = null,
    @ColumnInfo(name = "cancelada_em") val canceladaEm: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

@Entity(
    tableName = "item_venda",
    foreignKeys = [
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = ProdutoEntity::class,
            parentColumns = ["id"],
            childColumns = ["produto_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("venda_id"), Index("produto_id")],
)
data class ItemVendaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "produto_id") val produtoId: String? = null,
    val descricao: String,
    val codigo: String? = null,
    @ColumnInfo(name = "qtd_milli") val qtdMilli: Long,
    @ColumnInfo(name = "preco_unit_cent") val precoUnitCent: Long,
    @ColumnInfo(name = "custo_unit_cent") val custoUnitCent: Long? = null,
    @ColumnInfo(name = "desconto_item_tipo") val descontoItemTipo: String? = null,
    @ColumnInfo(name = "desconto_item_valor") val descontoItemValor: Long? = null,
    @ColumnInfo(name = "desconto_item_cent") val descontoItemCent: Long = 0,
    @ColumnInfo(name = "desconto_geral_rateado_cent") val descontoGeralRateadoCent: Long = 0,
    @ColumnInfo(name = "total_item_cent") val totalItemCent: Long,
)

@Entity(
    tableName = "vencimento",
    foreignKeys = [
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("venda_id"), Index("data_prevista")],
)
data class VencimentoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "numero_parcela") val numeroParcela: Int,
    @ColumnInfo(name = "valor_cent") val valorCent: Long,
    @ColumnInfo(name = "data_prevista") val dataPrevista: String,
    @ColumnInfo(name = "encargos_politica") val encargosPolitica: String? = null, // reservado (DEC040)
    @ColumnInfo(name = "criado_em") val criadoEm: String,
)

@Entity(
    tableName = "recebimento",
    foreignKeys = [
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = VencimentoEntity::class,
            parentColumns = ["id"],
            childColumns = ["vencimento_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = FormaPagamentoEntity::class,
            parentColumns = ["id"],
            childColumns = ["forma_pagamento_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("venda_id"), Index("vencimento_id"), Index("forma_pagamento_id")],
)
data class RecebimentoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "vencimento_id") val vencimentoId: String? = null,
    @ColumnInfo(name = "forma_pagamento_id") val formaPagamentoId: String,
    @ColumnInfo(name = "valor_cent") val valorCent: Long,
    @ColumnInfo(name = "data_efetiva") val dataEfetiva: String,
    val referencia: String? = null, // ex.: código de transação PIX (texto, não é anexo)
    val observacoes: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

@Entity(
    tableName = "estorno_ajuste",
    foreignKeys = [
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = RecebimentoEntity::class,
            parentColumns = ["id"],
            childColumns = ["recebimento_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("venda_id"), Index("recebimento_id")],
)
data class EstornoAjusteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "recebimento_id") val recebimentoId: String? = null,
    val tipo: String,
    /** Só para abatimento e ajuste, sob a ótica do cliente: credito reduz o saldo devido, debito aumenta. */
    val sentido: String? = null,
    @ColumnInfo(name = "valor_cent") val valorCent: Long,
    val motivo: String,
    @ColumnInfo(name = "data_operacao") val dataOperacao: String,
    @ColumnInfo(name = "criado_em") val criadoEm: String,
    @ColumnInfo(name = "dispositivo_id") val dispositivoId: String,
)

@Entity(
    tableName = "comprovante",
    foreignKeys = [
        ForeignKey(
            entity = VendaEntity::class,
            parentColumns = ["id"],
            childColumns = ["venda_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = RecebimentoEntity::class,
            parentColumns = ["id"],
            childColumns = ["recebimento_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("venda_id"),
        Index("recebimento_id"),
        Index(value = ["venda_id", "recebimento_id", "tipo", "versao"], unique = true),
    ],
)
data class ComprovanteEntity(
    @PrimaryKey val id: String,
    val tipo: String,
    @ColumnInfo(name = "venda_id") val vendaId: String,
    @ColumnInfo(name = "recebimento_id") val recebimentoId: String? = null,
    val versao: Int = 1,
    @ColumnInfo(name = "dados_json") val dadosJson: String,
    @ColumnInfo(name = "perfil_loja_versao") val perfilLojaVersao: Int,
    @ColumnInfo(name = "gerado_em") val geradoEm: String,
)

/** Valores textuais permitidos (validados na camada de domínio e no servidor). */
object Status {
    const val RASCUNHO = "rascunho"
    const val ATIVA = "ativa"
    const val CONCLUIDA = "concluida"
    const val CANCELADA = "cancelada"
}

object EstadoNegociacao {
    const val ORIGINAL = "original"
    const val RENEGOCIADA = "renegociada"
}

object TipoDesconto {
    const val PERCENTUAL = "percentual"
    const val FIXO = "fixo"
}

object TipoEstorno {
    const val CANCELAMENTO_VENDA = "cancelamento_venda"
    const val ESTORNO_RECEBIMENTO = "estorno_recebimento"
    const val ABATIMENTO = "abatimento"
    const val AJUSTE = "ajuste"
}

object Sentido {
    const val CREDITO = "credito"
    const val DEBITO = "debito"
}

object TipoComprovante {
    const val VENDA = "venda"
    const val PAGAMENTO = "pagamento"
}
