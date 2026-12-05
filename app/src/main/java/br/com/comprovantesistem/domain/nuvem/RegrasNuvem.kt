package br.com.comprovantesistem.domain.nuvem

import java.security.MessageDigest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Regras puras da sincronização (testáveis sem Android). */
object RegrasNuvem {
    /** Tabelas que vão para a nuvem. Visões e tabelas internas do Room ficam de fora. */
    val TABELAS = listOf(
        "loja_perfil", "cliente", "produto", "forma_pagamento", "categoria_gasto", "fornecedor",
        "venda", "item_venda", "vencimento", "recebimento", "estorno_ajuste", "comprovante", "mensagem_cliente",
        "lancamento", "compra", "compra_item", "custo_produto_historico", "parametros_precificacao",
        "meta_mes", "movimento_estoque",
    )

    /** Linha em JSON com colunas em ordem alfabética, para o hash ser sempre igual para o mesmo conteúdo. */
    fun linhaParaJson(colunas: Map<String, Any?>): JsonObject = JsonObject(
        colunas.toSortedMap().mapValues { (_, v) ->
            when (v) {
                null -> JsonNull
                is Number -> JsonPrimitive(v)
                is Boolean -> JsonPrimitive(if (v) 1 else 0)
                else -> JsonPrimitive(v.toString())
            }
        },
    )

    fun hash(json: JsonObject): String =
        MessageDigest.getInstance("SHA-256").digest(json.toString().toByteArray()).joinToString("") { "%02x".format(it) }

    /** Valor do JSON no tipo certo para gravar no SQLite (texto continua texto, número continua número). */
    fun valorSql(e: JsonElement): Any? = when {
        e is JsonNull -> null
        e is JsonPrimitive && e.isString -> e.content
        e is JsonPrimitive -> e.content.toLongOrNull() ?: e.content.toDoubleOrNull() ?: e.content
        else -> e.toString()
    }

    /** Chave da linha: colunas da chave primária unidas por "|". */
    fun chave(colunas: Map<String, Any?>, pk: List<String>): String = pk.joinToString("|") { colunas[it].toString() }

    /** O app só aceita contas com e-mail válido e senha de 8+ caracteres, como no cadastro local. */
    fun erroCadastro(email: String, senha: String): String? = when {
        !Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(email.trim()) -> "E-mail inválido."
        senha.length < 8 -> "A senha precisa ter pelo menos 8 caracteres."
        else -> null
    }
}
