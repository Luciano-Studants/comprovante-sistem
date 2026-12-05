package br.com.comprovantesistem.data.nuvem

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.repository.DispositivoInfo
import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Servidor de mentira que imita a tabela sync_rows (upsert por chave e leitura por hora de atualização). */
private class ServidorFalso : ClienteSupabase(SessaoNuvem(ApplicationProvider.getApplicationContext())) {
    val linhas = linkedMapOf<Triple<String, String, String>, JsonObject>()
    private var relogio = 0L
    override val configurado: Boolean get() = true

    override suspend fun chamar(metodo: String, caminho: String, corpo: String?, token: String?, extras: Map<String, String>): RespostaHttp {
        if (metodo == "POST") {
            for (e in json.parseToJsonElement(corpo!!).jsonArray) {
                val o = e.jsonObject
                val k = Triple(o["user_id"]!!.jsonPrimitive.content, o["tabela"]!!.jsonPrimitive.content, o["chave"]!!.jsonPrimitive.content)
                val hora = "2026-12-05T10:00:00.%06d+00:00".format(++relogio)
                linhas[k] = JsonObject(o + ("atualizado_em" to JsonPrimitive(hora)))
            }
            return RespostaHttp(201, "")
        }
        val filtro = Regex("atualizado_em=gte\\.([^&]+)").find(caminho)?.groupValues?.get(1)?.let { URLDecoder.decode(it, "UTF-8") }
        val lista = linhas.values.filter { filtro == null || it["atualizado_em"]!!.jsonPrimitive.content >= filtro }
            .sortedBy { it["atualizado_em"]!!.jsonPrimitive.content }
        return RespostaHttp(200, JsonArray(lista).toString())
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SincronizadorNuvemTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val bancos = mutableListOf<AppDatabase>()

    private class Aparelho(val db: AppDatabase, val sinc: SincronizadorNuvem)

    private fun aparelho(@Suppress("UNUSED_PARAMETER") nome: String, servidor: ServidorFalso): Aparelho {
        val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().addCallback(FormasPadraoCallback()).build()
        bancos += db
        val sessao = SessaoNuvem(ctx)
        sessao.salvar(DadosSessao("tok", "ren", System.currentTimeMillis() + 3_600_000, "usuario-1", "ana@loja.com"))
        return Aparelho(db, SincronizadorNuvem(ctx, db, servidor, sessao, DispositivoInfo(ctx)))
    }

    @Before fun limpar() { ctx.getSharedPreferences("nuvem", 0).edit().clear().commit() }
    @After fun fechar() { bancos.forEach { it.close() } }

    private fun cliente(id: String, nome: String) = ClienteEntity(id, nome, "11999990000", criadoEm = "2026-12-05T10:00:00Z", dispositivoId = "d")

    @Test fun enviaDeUmAparelhoERecebeNoOutroSemDuplicarPadroes() = runBlocking {
        val servidor = ServidorFalso()
        val a = aparelho("a", servidor)
        a.db.clienteDao().inserir(cliente("c1", "Maria"))
        assertTrue(a.sinc.sincronizar())
        assertTrue(servidor.linhas.keys.any { it.second == "cliente" && it.third == "c1" })

        // segundo aparelho: tem as próprias formas de pagamento padrão, com códigos diferentes
        ctx.getSharedPreferences("nuvem", 0).edit().remove("cursor").commit()
        val b = aparelho("b", servidor)
        assertTrue(b.sinc.sincronizar())
        assertEquals("Maria", b.db.clienteDao().obter("c1")?.nome)
        val formasB = b.db.openHelper.readableDatabase.query("SELECT COUNT(*), COUNT(DISTINCT nome) FROM forma_pagamento").use { it.moveToFirst(); it.getInt(0) to it.getInt(1) }
        assertEquals("sem formas de pagamento repetidas", formasB.first, formasB.second)
    }

    @Test fun alteracaoFeitaEmUmLadoChegaNoOutro() = runBlocking {
        val servidor = ServidorFalso()
        val a = aparelho("a", servidor)
        a.db.clienteDao().inserir(cliente("c1", "Maria"))
        a.sinc.sincronizar()
        a.db.clienteDao().atualizar(cliente("c1", "Maria Souza"))
        assertTrue(a.sinc.sincronizar())
        val dados = servidor.linhas.entries.first { it.key.third == "c1" }.value["dados"]!!.jsonObject
        assertEquals("Maria Souza", dados["nome"]!!.jsonPrimitive.content)
        assertEquals(1, a.sinc.estado.value.enviadas)
        assertNotNull(a.sinc.estado.value.ultimaEm)
        // sem mudanças, nada é reenviado
        a.sinc.sincronizar()
        assertEquals(0, a.sinc.estado.value.enviadas)
    }
}
