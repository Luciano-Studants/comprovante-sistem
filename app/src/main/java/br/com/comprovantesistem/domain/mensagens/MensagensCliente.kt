package br.com.comprovantesistem.domain.mensagens

import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import java.time.LocalDate

enum class TipoMensagem(val rotulo: String) {
    LEMBRETE("Lembrete"),
    COBRANCA("Cobrança"),
    CONFIRMACAO("Confirmação"),
    NEGOCIACAO("Negociação"),
    ATUALIZACAO("Atualização"),
}

data class ContextoMensagem(
    val lojaNome: String,
    val clienteNome: String,
    val vendaNumero: String,
    val totalCent: Long,
    val recebidoCent: Long,
    val saldoCent: Long,
    val proximoVencimento: LocalDate?,
    val vencidoCent: Long,
    val parcelasAtrasadas: Int,
    val maiorAtrasoDias: Long,
)

/**
 * Modelos de mensagem para o proprietário revisar e enviar por conta própria (DEC014).
 * O sistema não envia nada e não afirma que a mensagem foi entregue ou lida.
 */
object MensagensCliente {

    fun gerar(tipo: TipoMensagem, c: ContextoMensagem): String {
        val nome = c.clienteNome.trim().substringBefore(' ').ifEmpty { "tudo bem" }
        val saldo = Dinheiro.formatar(maxOf(c.saldoCent, 0))
        val compra = "compra ${c.vendaNumero}"
        val abertura = "Olá, $nome!"
        return when (tipo) {
            TipoMensagem.LEMBRETE -> {
                if (c.saldoCent <= 0) {
                    "$abertura Obrigado(a) por manter a $compra em dia na ${c.lojaNome}. Não há valores em aberto."
                } else {
                    val venc = c.proximoVencimento?.let { ", com próximo vencimento em ${Datas.formatar(it)}" }.orEmpty()
                    "$abertura Passando para lembrar que há $saldo em aberto da $compra na ${c.lojaNome}$venc. " +
                        "Qualquer dúvida, estou à disposição."
                }
            }
            TipoMensagem.COBRANCA -> {
                if (c.parcelasAtrasadas > 0) {
                    val parcelas = if (c.parcelasAtrasadas == 1) "1 parcela" else "${c.parcelasAtrasadas} parcelas"
                    "$abertura Identificamos $parcelas vencida(s) da $compra na ${c.lojaNome}, " +
                        "somando ${Dinheiro.formatar(c.vencidoCent)} (saldo total em aberto: $saldo). " +
                        "Você consegue me informar quando poderá regularizar? Obrigado(a)!"
                } else if (c.saldoCent > 0) {
                    "$abertura Há $saldo em aberto da $compra na ${c.lojaNome}. Quando puder, combinamos o pagamento? Obrigado(a)!"
                } else {
                    "$abertura A $compra na ${c.lojaNome} está quitada. Obrigado(a)!"
                }
            }
            TipoMensagem.CONFIRMACAO -> {
                val recebido = if (c.recebidoCent > 0) " Já recebemos ${Dinheiro.formatar(c.recebidoCent)}." else ""
                val situacao = if (c.saldoCent <= 0) " A compra está quitada." else " Saldo em aberto: $saldo."
                "$abertura Confirmamos o registro da $compra na ${c.lojaNome}, no valor de ${Dinheiro.formatar(c.totalCent)}.$recebido$situacao Obrigado pela preferência!"
            }
            TipoMensagem.NEGOCIACAO -> {
                if (c.saldoCent <= 0) {
                    "$abertura A $compra na ${c.lojaNome} está quitada, não há nada a negociar. Obrigado(a)!"
                } else {
                    "$abertura Sobre a $compra na ${c.lojaNome}, há $saldo em aberto. " +
                        "Podemos conversar para encontrar uma condição de pagamento que funcione para você? Me diga o que seria melhor."
                }
            }
            TipoMensagem.ATUALIZACAO -> {
                val atraso = if (c.parcelasAtrasadas > 0) " Parcelas vencidas: ${Dinheiro.formatar(c.vencidoCent)}." else ""
                "$abertura Atualização da $compra na ${c.lojaNome}: total ${Dinheiro.formatar(c.totalCent)}, " +
                    "recebido ${Dinheiro.formatar(c.recebidoCent)}, saldo em aberto $saldo.$atraso"
            }
        }
    }
}
