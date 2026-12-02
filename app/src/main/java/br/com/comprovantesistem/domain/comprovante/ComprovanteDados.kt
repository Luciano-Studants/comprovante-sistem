package br.com.comprovantesistem.domain.comprovante

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Snapshot completo de um comprovante. O PNG/PDF é sempre desenhado a partir deste conteúdo guardado,
 * então regenerar um comprovante antigo reproduz exatamente o que foi emitido (DEC011).
 */
@Serializable
data class LojaSnapshot(
    val nome: String,
    val proprietario: String? = null,
    val documento: String? = null,
    val endereco: String? = null,
    val telefone: String? = null,
    val email: String? = null,
    val rodape: String? = null,
    /** 0 = perfil da loja ainda não configurado na emissão. */
    val versaoPerfil: Int = 0,
)

@Serializable
data class ItemSnapshot(
    val descricao: String,
    val codigo: String? = null,
    val qtdMilli: Long,
    val precoUnitCent: Long,
    val descontoItemCent: Long,
    /** Valor do item após o desconto do item (antes do desconto geral). */
    val liquidoCent: Long,
)

@Serializable
data class ParcelaSnapshot(
    val numero: Int,
    val valorCent: Long,
    /** AAAA-MM-DD */
    val data: String,
)

@Serializable
data class PagamentoSnapshot(
    val valorCent: Long,
    val dataEfetiva: String,
    val forma: String,
    val referencia: String? = null,
    val estornadoCent: Long = 0,
)

object TipoDocumento {
    const val VENDA = "venda"
    const val PAGAMENTO = "pagamento"
}

@Serializable
data class ComprovanteDados(
    val tipo: String,
    val versaoDocumento: Int,
    /** Instante UTC da emissão (ISO 8601). */
    val emitidoEm: String,
    val loja: LojaSnapshot,
    val vendaNumero: String,
    val dataVenda: String,
    val clienteNome: String,
    val clienteTelefone: String? = null,
    val itens: List<ItemSnapshot> = emptyList(),
    val subtotalCent: Long,
    val descontoGeralCent: Long,
    val totalCent: Long,
    val parcelas: List<ParcelaSnapshot> = emptyList(),
    val recebidoCent: Long,
    val saldoCent: Long,
    /** Texto já decidido na emissão. Nunca indica quitação se houver saldo pendente. */
    val situacao: String,
    val observacoes: String? = null,
    val pagamento: PagamentoSnapshot? = null,
) {
    /** Conteúdo sem os campos que mudam a cada emissão; usado para saber se algo realmente mudou. */
    fun semMetadados(): ComprovanteDados = copy(versaoDocumento = 0, emitidoEm = "")
}

object ComprovanteJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun codificar(dados: ComprovanteDados): String = json.encodeToString(ComprovanteDados.serializer(), dados)

    fun decodificar(texto: String): ComprovanteDados = json.decodeFromString(ComprovanteDados.serializer(), texto)
}

/** Texto de situação para o comprovante: só diz "Quitada" quando não há saldo pendente. */
object SituacaoComprovante {
    fun rotulo(cancelada: Boolean, saldoCent: Long, recebidoCent: Long, temVencidos: Boolean): String = when {
        cancelada -> "Venda cancelada"
        saldoCent <= 0 -> "Quitada"
        recebidoCent > 0 -> "Parcialmente paga" + if (temVencidos) " · com parcelas vencidas" else ""
        else -> "Aguardando pagamento" + if (temVencidos) " · com parcelas vencidas" else ""
    }
}
