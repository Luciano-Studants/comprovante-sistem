package br.com.comprovantesistem.domain.seguranca

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SegurancaTest {
    @Test
    fun hashConfereSoComASenhaCerta() {
        val sal = SenhaHash.novoSal()
        val h = SenhaHash.hash("segredo123", sal, 1_000)
        assertTrue(SenhaHash.confere("segredo123", sal, h, 1_000))
        assertFalse(SenhaHash.confere("segredo124", sal, h, 1_000))
    }

    @Test
    fun salDiferenteGeraHashDiferente() {
        val a = SenhaHash.hash("segredo123", SenhaHash.novoSal(), 1_000)
        val b = SenhaHash.hash("segredo123", SenhaHash.novoSal(), 1_000)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun validaSenhaNova() {
        assertNotNull(PoliticaAcesso.erroSenha("curta", "curta"))
        assertNotNull(PoliticaAcesso.erroSenha("senha-longa", "outra-coisa"))
        assertNull(PoliticaAcesso.erroSenha("senha-longa", "senha-longa"))
    }

    @Test
    fun bloqueiaPorInatividadeSoAposOLimite() {
        val t = 1_000_000L
        assertFalse(PoliticaAcesso.bloquearPorInatividade(t, t + 60_000))
        assertFalse(PoliticaAcesso.bloquearPorInatividade(t, t + PoliticaAcesso.LIMITE_INATIVIDADE_MS))
        assertTrue(PoliticaAcesso.bloquearPorInatividade(t, t + PoliticaAcesso.LIMITE_INATIVIDADE_MS + 1))
        assertTrue(PoliticaAcesso.bloquearPorInatividade(t, t - 1)) // relógio voltou
    }

    @Test
    fun esperaCrescePorTentativasErradas() {
        assertEquals(0L, PoliticaAcesso.esperaSegundos(4))
        assertEquals(30L, PoliticaAcesso.esperaSegundos(5))
        assertEquals(60L, PoliticaAcesso.esperaSegundos(6))
        assertEquals(15 * 60L, PoliticaAcesso.esperaSegundos(50))
    }
}
