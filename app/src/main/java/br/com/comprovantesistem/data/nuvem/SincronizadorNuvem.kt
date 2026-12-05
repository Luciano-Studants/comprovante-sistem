package br.com.comprovantesistem.data.nuvem

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.room.InvalidationTracker
import androidx.sqlite.db.SupportSQLiteDatabase
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.repository.DispositivoInfo
import br.com.comprovantesistem.domain.nuvem.RegrasNuvem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class EstadoSincronizacao(
    val sincronizando: Boolean = false,
    val ultimaEm: Long = 0,
    val erro: String? = null,
    val enviadas: Int = 0,
    val recebidas: Int = 0,
)

/**
 * Sincronização com o Supabase, linha a linha. Cada linha de cada tabela vira um registro (tabela, chave, dados, hash)
 * na tabela `sync_rows` do Supabase, protegida por usuário. O app sempre trabalha no banco local; a nuvem só é
 * consultada quando há internet. Regra de conflito: o que foi alterado neste aparelho e ainda não enviado vence.
 */
@Singleton
class SincronizadorNuvem @Inject constructor(
    @ApplicationContext private val contexto: Context,
    private val banco: AppDatabase,
    private val nuvem: ClienteSupabase,
    private val sessao: SessaoNuvem,
    private val dispositivo: DispositivoInfo,
) {
    private val trava = Mutex()
    private val _estado = MutableStateFlow(EstadoSincronizacao(ultimaEm = sessao.ultimaSincronizacao))
    val estado: StateFlow<EstadoSincronizacao> = _estado.asStateFlow()
    private val pedidos = Channel<Unit>(Channel.CONFLATED)

    fun temInternet(): Boolean {
        val cm = contexto.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Liga a sincronização automática: depois de qualquer alteração local e a cada poucos minutos. */
    fun iniciarAutomatico(escopo: CoroutineScope) {
        escopo.launch {
            banco.invalidationTracker.addObserver(object : InvalidationTracker.Observer(RegrasNuvem.TABELAS.toTypedArray()) {
                override fun onInvalidated(tables: Set<String>) {
                    pedidos.trySend(Unit)
                }
            })
            for (p in pedidos) {
                delay(4_000)
                if (sessao.conectado.value && temInternet()) sincronizar()
            }
        }
        escopo.launch {
            while (true) {
                if (sessao.conectado.value && nuvem.configurado && temInternet()) sincronizar()
                delay(120_000)
            }
        }
    }

    /** Sincroniza agora. Nunca lança erro: o resultado fica em [estado]. */
    suspend fun sincronizar(): Boolean {
        if (!nuvem.configurado || !sessao.conectado.value) return false
        if (!trava.tryLock()) return false
        try {
            _estado.update { it.copy(sincronizando = true, erro = null) }
            val primeira = sessao.cursor == null
            var enviadas = 0
            var recebidas = 0
            val tk = nuvem.tokenValido()
            if (primeira) {
                recebidas += receber(tk)
                enviadas += enviar(tk)
            } else {
                enviadas += enviar(tk)
                recebidas += receber(tk)
            }
            val agora = System.currentTimeMillis()
            sessao.ultimaSincronizacao = agora
            _estado.value = EstadoSincronizacao(false, agora, null, enviadas, recebidas)
            return true
        } catch (e: ErroNuvem) {
            if (e.precisaEntrar) sessao.sair()
            _estado.update { it.copy(sincronizando = false, erro = e.message) }
        } catch (e: IOException) {
            _estado.update { it.copy(sincronizando = false, erro = "Sem conexão com a internet. Seus dados continuam salvos no aparelho e serão enviados depois.") }
        } catch (e: Exception) {
            _estado.update { it.copy(sincronizando = false, erro = "Não consegui sincronizar agora (${e.javaClass.simpleName}). Tente de novo mais tarde.") }
        } finally {
            trava.unlock()
        }
        return false
    }

    private class Coluna(val nome: String, val pk: Int)

    private fun colunas(db: SupportSQLiteDatabase, tabela: String): List<Coluna> =
        db.query("PRAGMA table_info(`$tabela`)").use { c ->
            buildList { while (c.moveToNext()) add(Coluna(c.getString(c.getColumnIndexOrThrow("name")), c.getInt(c.getColumnIndexOrThrow("pk")))) }
        }

    private fun lerLinha(c: android.database.Cursor): Map<String, Any?> = buildMap {
        for (i in 0 until c.columnCount) {
            put(
                c.getColumnName(i),
                when (c.getType(i)) {
                    android.database.Cursor.FIELD_TYPE_NULL -> null
                    android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                    android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                    else -> c.getString(i)
                },
            )
        }
    }

    private suspend fun enviar(tk: DadosSessao): Int {
        val db = banco.openHelper.readableDatabase
        val pendentes = mutableListOf<Triple<String, String, JsonObject>>() // tabela, chave, dados
        for (tabela in RegrasNuvem.TABELAS) {
            val pk = colunas(db, tabela).filter { it.pk > 0 }.sortedBy { it.pk }.map { it.nome }
            val salvos = mutableMapOf<String, String>()
            db.query("SELECT chave, hash FROM sync_estado WHERE tabela = ?", arrayOf(tabela)).use { c ->
                while (c.moveToNext()) salvos[c.getString(0)] = c.getString(1)
            }
            db.query("SELECT * FROM `$tabela`").use { c ->
                while (c.moveToNext()) {
                    val linha = lerLinha(c)
                    val json = RegrasNuvem.linhaParaJson(linha)
                    val chave = RegrasNuvem.chave(linha, pk)
                    if (salvos[chave] != RegrasNuvem.hash(json)) pendentes += Triple(tabela, chave, json)
                }
            }
        }
        for (lote in pendentes.chunked(200)) {
            val corpo = JsonArray(
                lote.map { (t, k, d) ->
                    JsonObject(
                        mapOf(
                            "user_id" to JsonPrimitive(tk.usuarioId),
                            "tabela" to JsonPrimitive(t),
                            "chave" to JsonPrimitive(k),
                            "dados" to d,
                            "hash" to JsonPrimitive(RegrasNuvem.hash(d)),
                            "origem" to JsonPrimitive(dispositivo.id),
                        ),
                    )
                },
            ).toString()
            val r = nuvem.chamar(
                "POST", "/rest/v1/sync_rows?on_conflict=user_id,tabela,chave", corpo, tk.acesso,
                mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
            )
            if (r.codigo == 401) throw ErroNuvem("Sua sessão na nuvem expirou. Entre de novo.", precisaEntrar = true)
            if (r.codigo !in 200..299) throw ErroNuvem(erroDeDados(r))
            banco.runInTransaction {
                val w = banco.openHelper.writableDatabase
                lote.forEach { (t, k, d) ->
                    w.execSQL("INSERT OR REPLACE INTO sync_estado (tabela, chave, hash) VALUES (?, ?, ?)", arrayOf(t, k, RegrasNuvem.hash(d)))
                }
            }
        }
        return pendentes.size
    }

    private fun erroDeDados(r: RespostaHttp): String = when (r.codigo) {
        404 -> "A tabela de dados ainda não existe no Supabase. Rode o arquivo schema.sql (ver guia)."
        403 -> "O Supabase recusou o acesso aos dados (regras de segurança). Confira o schema.sql."
        else -> nuvem.mensagemDeErro(r)
    }

    private suspend fun receber(tk: DadosSessao): Int {
        var total = 0
        var cursor = sessao.cursor
        val limite = 500
        while (true) {
            val filtro = if (cursor == null) "" else "&atualizado_em=gte." + URLEncoder.encode(cursor, "UTF-8")
            val r = nuvem.chamar(
                "GET",
                "/rest/v1/sync_rows?select=tabela,chave,dados,hash,atualizado_em&order=atualizado_em.asc,chave.asc&limit=$limite$filtro",
                null, tk.acesso,
            )
            if (r.codigo == 401) throw ErroNuvem("Sua sessão na nuvem expirou. Entre de novo.", precisaEntrar = true)
            if (r.codigo !in 200..299) throw ErroNuvem(erroDeDados(r))
            val linhas = nuvem.json.parseToJsonElement(r.corpo).jsonArray.map { it.jsonObject }
            total += aplicar(linhas)
            val ultimo = linhas.lastOrNull()?.get("atualizado_em")?.jsonPrimitive?.contentOrNull
            if (ultimo != null) {
                cursor = ultimo
                sessao.cursor = ultimo
            } else if (cursor == null) {
                // Nuvem vazia: marca que a primeira sincronização já aconteceu.
                cursor = "1970-01-01T00:00:00+00:00"
                sessao.cursor = cursor
            }
            if (linhas.size < limite) break
        }
        return total
    }

    /** Grava as linhas recebidas. Devolve quantas realmente mudaram aqui. */
    private fun aplicar(linhas: List<JsonObject>): Int {
        var aplicadas = 0
        banco.runInTransaction {
            val db = banco.openHelper.writableDatabase
            db.execSQL("PRAGMA defer_foreign_keys = ON")
            val colunasPorTabela = mutableMapOf<String, List<Coluna>>()
            for (l in linhas) {
                val tabela = l["tabela"]!!.jsonPrimitive.content
                if (tabela !in RegrasNuvem.TABELAS) continue
                val chave = l["chave"]!!.jsonPrimitive.content
                val hashRemoto = l["hash"]!!.jsonPrimitive.content
                val dados = l["dados"]!!.jsonObject
                val cols = colunasPorTabela.getOrPut(tabela) { colunas(db, tabela) }
                val pk = cols.filter { it.pk > 0 }.sortedBy { it.pk }.map { it.nome }
                val valoresPk = chave.split("|")
                if (pk.size != valoresPk.size) continue

                val salvo = db.query("SELECT hash FROM sync_estado WHERE tabela = ? AND chave = ?", arrayOf(tabela, chave)).use { if (it.moveToFirst()) it.getString(0) else null }
                if (salvo == hashRemoto) continue
                val onde = pk.joinToString(" AND ") { "`$it` = ?" }
                val atual = db.query("SELECT * FROM `$tabela` WHERE $onde", valoresPk.toTypedArray()).use { c ->
                    if (c.moveToFirst()) lerLinha(c) else null
                }
                if (atual != null) {
                    val hashLocal = RegrasNuvem.hash(RegrasNuvem.linhaParaJson(atual))
                    if (hashLocal == hashRemoto) { gravarEstado(db, tabela, chave, hashRemoto); continue }
                    if (salvo != hashLocal) continue // alterada aqui e ainda não enviada: a versão local vence
                }
                if (tabela == "forma_pagamento" || tabela == "categoria_gasto") removerPadraoRepetido(db, tabela, dados, chave)

                val valores = ContentValues()
                for (col in cols) {
                    val e = dados[col.nome] ?: continue
                    when (val v = RegrasNuvem.valorSql(e)) {
                        null -> valores.putNull(col.nome)
                        is Long -> valores.put(col.nome, v)
                        is Double -> valores.put(col.nome, v)
                        else -> valores.put(col.nome, v.toString())
                    }
                }
                val naoPk = ContentValues(valores).also { cv -> pk.forEach { cv.remove(it) } }
                if (atual == null) db.insert(tabela, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE, valores)
                else if (naoPk.size() > 0) db.update(tabela, android.database.sqlite.SQLiteDatabase.CONFLICT_NONE, naoPk, onde, valoresPk.toTypedArray())
                gravarEstado(db, tabela, chave, hashRemoto)
                aplicadas++
            }
        }
        return aplicadas
    }

    private fun gravarEstado(db: SupportSQLiteDatabase, tabela: String, chave: String, hash: String) {
        db.execSQL("INSERT OR REPLACE INTO sync_estado (tabela, chave, hash) VALUES (?, ?, ?)", arrayOf(tabela, chave, hash))
    }

    /**
     * Cada aparelho cria as formas de pagamento e categorias padrão com códigos próprios. Ao receber as da nuvem,
     * tira a cópia local de mesmo nome que nunca foi usada, para não aparecer tudo em dobro.
     */
    private fun removerPadraoRepetido(db: SupportSQLiteDatabase, tabela: String, dados: JsonObject, chave: String) {
        val nome = dados["nome"]?.jsonPrimitive?.contentOrNull ?: return
        if (dados["padrao"]?.jsonPrimitive?.contentOrNull != "1") return
        try {
            db.execSQL("DELETE FROM `$tabela` WHERE nome = ? AND padrao = 1 AND id <> ? AND id NOT IN (SELECT chave FROM sync_estado WHERE tabela = ?)", arrayOf(nome, chave, tabela))
        } catch (e: SQLiteConstraintException) {
            // já foi usada em algum registro: mantém
        }
    }
}
