package br.com.comprovantesistem.domain.comprovante

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ComprovanteDadosTest {
    private fun dados(versao: Int = 1, emitido: String = "2026-12-01T10:00:00Z", recebido: Long = 0) = ComprovanteDados(
        tipo = TipoDocumento.VENDA, versaoDocumento = versao, emitidoEm = emitido,
        loja = LojaSnapshot(nome = "Loja X"), vendaNumero = "AB12-00001", dataVenda = "2026-12-01",
        clienteNome = "Maria", itens = listOf(ItemSnapshot("Camisa", null, 2_000, 5_000, 0, 10_000)),
        subtotalCent = 10_000, descontoGeralCent = 0, totalCent = 10_000,
        parcelas = listOf(ParcelaSnapshot(1, 10_000, "2026-12-10")),
        recebidoCent = recebido, saldoCent = 10_000 - recebido, situacao = "Aguardando pagamento",
    )

    @Test
    fun jsonIdaEVoltaPreservaTudo() {
        val d = dados()
        assertEquals(d, ComprovanteJson.decodificar(ComprovanteJson.codificar(d)))
    }

    @Test
    fun jsonIgnoraCamposDesconhecidos() {
        val texto = ComprovanteJson.codificar(dados()).dropLast(1) + ",\"novo\":1}"
        assertEquals(dados(), ComprovanteJson.decodificar(texto))
    }

    @Test
    fun semMetadadosIgnoraVersaoEDataMasNaoOConteudo() {
        assertEquals(dados(1, "a").semMetadados(), dados(2, "b").semMetadados())
        assertNotEquals(dados().semMetadados(), dados(recebido = 100).semMetadados())
    }

    @Test
    fun quitadaSoComSaldoZero() {
        assertEquals("Quitada", SituacaoComprovante.rotulo(false, 0, 10_000, false))
        assertEquals("Parcialmente paga", SituacaoComprovante.rotulo(false, 500, 9_500, false))
        assertEquals("Venda cancelada", SituacaoComprovante.rotulo(true, 0, 0, false))
        assertEquals("Aguardando pagamento · com parcelas vencidas", SituacaoComprovante.rotulo(false, 500, 0, true))
    }
}
