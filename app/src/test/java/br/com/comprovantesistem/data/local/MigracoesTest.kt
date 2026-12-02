package br.com.comprovantesistem.data.local

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Trava de segurança: o esquema do banco só pode mudar junto com um schema versionado e uma Migration,
 * para que atualizar o app nunca apague os dados do proprietário.
 */
class MigracoesTest {
    private fun arquivoSchema(versao: Int): File {
        val nome = "${AppDatabase::class.java.name}/$versao.json"
        return listOf(File("schemas/$nome"), File("app/schemas/$nome")).firstOrNull { it.exists() }
            ?: error("Falta o schema da versão $versao (schemas/$nome). Rode o build e faça commit do arquivo gerado.")
    }

    @Test
    fun existeSchemaVersionadoParaCadaVersaoDoBanco() {
        for (v in 1..AppDatabase.VERSAO) {
            val json = Json.parseToJsonElement(arquivoSchema(v).readText()).jsonObject
            assertEquals(v, json["database"]!!.jsonObject["version"]!!.jsonPrimitive.int)
        }
    }

    @Test
    fun migracoesCobremTodosOsPassosAteAVersaoAtual() {
        val passos = Migracoes.TODAS.map { it.startVersion to it.endVersion }.toSet()
        for (v in 1 until AppDatabase.VERSAO) {
            assertTrue("Falta Migration de $v para ${v + 1}", (v to v + 1) in passos)
        }
        assertTrue(Migracoes.TODAS.all { it.endVersion <= AppDatabase.VERSAO })
    }
}
