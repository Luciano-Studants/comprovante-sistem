package br.com.comprovantesistem.domain.mensagens

import br.com.comprovantesistem.domain.mensagens.MensagensCliente.TomCobranca
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CobrancaGentilTest {
    private fun ctx(saldo: Long, atrasadas: Int = 0, dias: Long = 0, vencido: Long = 0, prox: LocalDate? = LocalDate.of(2026, 12, 20)) = ContextoMensagem(
        lojaNome = "Loja da Ana", clienteNome = "Maria Souza", vendaNumero = "12", totalCent = 30_000, recebidoCent = 30_000 - saldo,
        saldoCent = saldo, proximoVencimento = prox, vencidoCent = vencido, parcelasAtrasadas = atrasadas, maiorAtrasoDias = dias,
    )

    @Test fun tomDependeDoAtraso() {
        assertEquals(TomCobranca.QUITADA, MensagensCliente.tomDaCobranca(ctx(0)))
        assertEquals(TomCobranca.A_VENCER, MensagensCliente.tomDaCobranca(ctx(10_000)))
        assertEquals(TomCobranca.ATRASO_LEVE, MensagensCliente.tomDaCobranca(ctx(10_000, 1, 3, 10_000)))
        assertEquals(TomCobranca.ATRASO_LEVE, MensagensCliente.tomDaCobranca(ctx(10_000, 1, 7, 10_000)))
        assertEquals(TomCobranca.ATRASO_LONGO, MensagensCliente.tomDaCobranca(ctx(10_000, 2, 8, 20_000)))
    }

    @Test fun mensagensTrazemNomeValorEData() {
        val aVencer = MensagensCliente.cobrancaGentil(ctx(10_000))
        assertTrue(aVencer.contains("Maria") && aVencer.contains("R$ 100,00") && aVencer.contains("20/12/2026"))
        val leve = MensagensCliente.cobrancaGentil(ctx(10_000, 1, 1, 10_000))
        assertTrue(leve.contains("ontem") && leve.contains("desconsidere"))
        val longo = MensagensCliente.cobrancaGentil(ctx(30_000, 2, 20, 20_000))
        assertTrue(longo.contains("20 dias") && longo.contains("R$ 200,00") && longo.contains("R$ 300,00"))
        assertTrue(MensagensCliente.cobrancaGentil(ctx(0)).contains("toda paga"))
    }
}
