package br.com.comprovantesistem.domain.nuvem

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegrasNuvemTest {
    @Test fun hashNaoDependeDaOrdemDasColunas() {
        val a = RegrasNuvem.linhaParaJson(linkedMapOf("id" to "1", "nome" to "Ana", "valor" to 10L))
        val b = RegrasNuvem.linhaParaJson(linkedMapOf("valor" to 10L, "nome" to "Ana", "id" to "1"))
        assertEquals(RegrasNuvem.hash(a), RegrasNuvem.hash(b))
    }

    @Test fun hashMudaQuandoUmValorMuda() {
        val a = RegrasNuvem.linhaParaJson(mapOf("id" to "1", "valor" to 10L))
        val b = RegrasNuvem.linhaParaJson(mapOf("id" to "1", "valor" to 11L))
        assertNotEquals(RegrasNuvem.hash(a), RegrasNuvem.hash(b))
    }

    @Test fun textoQueParecenumeroContinuaTexto() {
        val j = RegrasNuvem.linhaParaJson(mapOf("telefone" to "11999990000", "qtd" to 5L, "x" to null))
        assertEquals("11999990000", RegrasNuvem.valorSql(j["telefone"]!!))
        assertEquals(5L, RegrasNuvem.valorSql(j["qtd"]!!))
        assertNull(RegrasNuvem.valorSql(j["x"]!!))
        assertEquals(2.5, RegrasNuvem.valorSql(JsonPrimitive(2.5)))
    }

    @Test fun chaveComposta() {
        assertEquals("2026-12", RegrasNuvem.chave(mapOf("mes" to "2026-12", "v" to 1L), listOf("mes")))
        assertEquals("a|b", RegrasNuvem.chave(mapOf("x" to "a", "y" to "b"), listOf("x", "y")))
    }

    @Test fun validaCadastro() {
        assertNull(RegrasNuvem.erroCadastro("ana@loja.com", "12345678"))
        assertTrue(RegrasNuvem.erroCadastro("ana", "12345678")!!.contains("E-mail"))
        assertTrue(RegrasNuvem.erroCadastro("ana@loja.com", "123")!!.contains("8"))
    }

    @Test fun todasAsTabelasSaoUnicas() {
        assertEquals(RegrasNuvem.TABELAS.size, RegrasNuvem.TABELAS.toSet().size)
        assertEquals(20, RegrasNuvem.TABELAS.size)
    }
}
