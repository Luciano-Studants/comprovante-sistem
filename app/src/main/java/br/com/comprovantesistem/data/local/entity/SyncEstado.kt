package br.com.comprovantesistem.data.local.entity

import androidx.room.Entity

/** Última versão (hash) de cada linha que já foi enviada à nuvem ou recebida dela. */
@Entity(tableName = "sync_estado", primaryKeys = ["tabela", "chave"])
data class SyncEstadoEntity(
    val tabela: String,
    val chave: String,
    val hash: String,
)
