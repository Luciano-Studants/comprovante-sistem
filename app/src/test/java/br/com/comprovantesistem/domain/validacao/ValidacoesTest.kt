package br.com.comprovantesistem.domain.validacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidacoesTest {

    @Test
    fun telefoneCelularEhPadronizado() {
        assertEquals("+5591999990000", Telefone.normalizar("(91) 99999-0000"))
        assertEquals("+5591999990000", Telefone.normalizar("91999990000"))
        assertEquals("+5591999990000", Telefone.normalizar("+55 91 99999-0000"))
        assertEquals("+5591999990000", Telefone.normalizar("5591999990000"))
    }

    @Test
    fun telefoneFixoEhAceito() {
        assertEquals("+559132221111", Telefone.normalizar("(91) 3222-1111"))
    }

    @Test
    fun telefonesInvalidosSaoRejeitados() {
        assertNull(Telefone.normalizar(""))
        assertNull(Telefone.normalizar("99999-0000"))          // sem DDD
        assertNull(Telefone.normalizar("(01) 99999-0000"))     // DDD inválido
        assertNull(Telefone.normalizar("(91) 89999-0000"))     // celular deve começar com 9
        assertNull(Telefone.normalizar("(91) 9999-00"))        // curto
    }

    @Test
    fun telefoneEhFormatadoParaExibicao() {
        assertEquals("(91) 99999-0000", Telefone.formatar("+5591999990000"))
        assertEquals("(91) 3222-1111", Telefone.formatar("+559132221111"))
        assertEquals("abc", Telefone.formatar("abc"))
    }

    @Test
    fun cpfValidoEInvalido() {
        assertTrue(Cpf.valido("529.982.247-25"))
        assertTrue(Cpf.valido("52998224725"))
        assertFalse(Cpf.valido("529.982.247-24"))
        assertFalse(Cpf.valido("111.111.111-11"))
        assertFalse(Cpf.valido("123"))
    }

    @Test
    fun emailSimples() {
        assertTrue(Email.valido("maria@exemplo.com"))
        assertFalse(Email.valido("maria@exemplo"))
        assertFalse(Email.valido("maria exemplo.com"))
    }

    @Test
    fun documentoDaLojaAceitaCpfOuCnpjPeloTamanho() {
        assertTrue(DocumentoLoja.valido("529.982.247-25"))
        assertTrue(DocumentoLoja.valido("12.345.678/0001-95"))
        assertFalse(DocumentoLoja.valido("12345"))
    }
}
