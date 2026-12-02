package br.com.comprovantesistem.data.local.entity

/** Linha da lista de vendas (consulta com cliente e saldo). */
data class VendaListagem(
    val id: String,
    val numero: String,
    val clienteNome: String,
    val status: String,
    val totalCent: Long,
    val dataVenda: String,
    val saldoCent: Long,
)
