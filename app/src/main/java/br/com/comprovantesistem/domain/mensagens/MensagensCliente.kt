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

    /** Faixa de atraso que decide o tom da cobrança. */
    enum class TomCobranca { EM_DIA, A_VENCER, ATRASO_LEVE, ATRASO_LONGO, QUITADA }

    fun tomDaCobranca(c: ContextoMensagem): TomCobranca = when {
        c.saldoCent <= 0 -> TomCobranca.QUITADA
        c.parcelasAtrasadas <= 0 -> if (c.proximoVencimento == null) TomCobranca.EM_DIA else TomCobranca.A_VENCER
        c.maiorAtrasoDias <= 7 -> TomCobranca.ATRASO_LEVE
        else -> TomCobranca.ATRASO_LONGO
    }

    /**
     * Cobrança gentil: o tom muda com o atraso. Parcela a vencer vira um lembrete leve; atraso curto parte do
     * princípio de que foi esquecimento; atraso longo pede uma data, sempre com educação.
     */
    fun cobrancaGentil(c: ContextoMensagem): String {
        val nome = c.clienteNome.trim().substringBefore(' ').ifEmpty { "tudo bem" }
        val abertura = "Oi, $nome! Tudo bem?"
        val saldo = Dinheiro.formatar(maxOf(c.saldoCent, 0))
        val vencido = Dinheiro.formatar(c.vencidoCent)
        return when (tomDaCobranca(c)) {
            TomCobranca.QUITADA -> "$abertura Passando para agradecer: sua compra na ${c.lojaNome} está toda paga. Obrigada pela confiança!"
            TomCobranca.EM_DIA, TomCobranca.A_VENCER -> {
                val quando = c.proximoVencimento?.let { " com vencimento em ${Datas.formatar(it)}" }.orEmpty()
                "$abertura Só um lembrete carinhoso da ${c.lojaNome}: há $saldo em aberto da sua compra$quando. " +
                    "Qualquer coisa, é só me chamar. Obrigada!"
            }
            TomCobranca.ATRASO_LEVE -> {
                val dias = if (c.maiorAtrasoDias <= 1) "ontem" else "há ${c.maiorAtrasoDias} dias"
                "$abertura Acho que passou batido: a parcela da sua compra na ${c.lojaNome} venceu $dias ($vencido). " +
                    "Você consegue acertar hoje ou amanhã? Se já pagou, desconsidere e me avise, por favor. Obrigada!"
            }
            TomCobranca.ATRASO_LONGO -> {
                "$abertura Estou entrando em contato sobre a sua compra na ${c.lojaNome}: " +
                    "há $vencido vencido há ${c.maiorAtrasoDias} dias (saldo total: $saldo). " +
                    "Podemos combinar uma data para você regularizar? Se estiver difícil neste momento, me conte que a gente encontra uma forma. Obrigada!"
            }
        }
    }
}
