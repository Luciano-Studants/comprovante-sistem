package br.com.comprovantesistem.domain.mensagens

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MensagensClienteTest {
    private fun ctx(saldo: Long, atrasadas: Int = 0, vencido: Long = 0) = ContextoMensagem(
        lojaNome = "Loja X", clienteNome = "Maria Silva", vendaNumero = "AB12-00001",
        totalCent = 10_000, recebidoCent = 10_000 - saldo, saldoCent = saldo,
        proximoVencimento = LocalDate.of(2026, 12, 20), vencidoCent = vencido,
        parcelasAtrasadas = atrasadas, maiorAtrasoDias = if (atrasadas > 0) 5 else 0,
    )

    @Test
    fun usaPrimeiroNomeELojaESaldo() {
        val t = MensagensCliente.gerar(TipoMensagem.LEMBRETE, ctx(4_000))
        assertTrue(t.contains("Maria!"))
        assertTrue(t.contains("Loja X"))
        assertTrue(t.contains("40,00"))
        assertTrue(t.contains("20/12/2026"))
    }

    @Test
    fun cobrancaComAtrasoCitaValorVencido() {
        val t = MensagensCliente.gerar(TipoMensagem.COBRANCA, ctx(4_000, 1, 4_000))
        assertTrue(t.contains("vencida"))
        assertTrue(t.contains("40,00"))
    }

    @Test
    fun quitadaNaoCobraNemPedeNegociacao() {
        TipoMensagem.entries.forEach {
            val t = MensagensCliente.gerar(it, ctx(0))
            assertFalse("$it", t.contains("em aberto:") && t.contains("R$ 0,00 em aberto"))
        }
        assertTrue(MensagensCliente.gerar(TipoMensagem.COBRANCA, ctx(0)).contains("quitada"))
        assertTrue(MensagensCliente.gerar(TipoMensagem.NEGOCIACAO, ctx(0)).contains("nada a negociar"))
    }

    @Test
    fun nuncaAfirmaEntregaOuLeitura() {
        TipoMensagem.entries.forEach {
            val t = MensagensCliente.gerar(it, ctx(4_000)).lowercase()
            assertFalse(Regex("\\bentregue\\b").containsMatchIn(t))
            assertFalse(Regex("\\blida\\b").containsMatchIn(t))
        }
    }
}
