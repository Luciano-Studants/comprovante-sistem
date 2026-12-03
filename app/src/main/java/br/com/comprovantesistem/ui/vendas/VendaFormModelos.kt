package br.com.comprovantesistem.ui.vendas

import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.repository.ItemParaSalvar
import br.com.comprovantesistem.data.repository.VencimentoParaSalvar
import br.com.comprovantesistem.data.repository.VendaParaSalvar
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.calculo.CalculoParcelas
import br.com.comprovantesistem.domain.calculo.CalculoVenda
import br.com.comprovantesistem.domain.calculo.Desconto
import br.com.comprovantesistem.domain.calculo.ItemEntrada
import br.com.comprovantesistem.domain.calculo.VendaCalculada
import java.util.UUID

enum class TipoDescontoForm { NENHUM, PERCENTUAL, FIXO }

enum class ModoPagamento { A_VISTA, PARCELADO, PERSONALIZADO }

data class ItemForm(
    val chave: String = UUID.randomUUID().toString(),
    val produtoId: String? = null,
    val descricao: String,
    val codigo: String? = null,
    val custoUnitCent: Long? = null,
    val qtd: String = "1",
    val preco: String,
    val tipoDesconto: TipoDescontoForm = TipoDescontoForm.NENHUM,
    val valorDesconto: String = "",
)

data class VencimentoForm(
    val chave: String = UUID.randomUUID().toString(),
    val valor: String = "",
    val data: String = "",
)

/** Estado editável da tela de venda (tudo como texto, como o usuário digita). */
data class VendaFormState(
    val id: String? = null,
    val cliente: ClienteEntity? = null,
    val dataVenda: String = Datas.formatar(Datas.hoje()),
    val itens: List<ItemForm> = emptyList(),
    val descontoGeralTipo: TipoDescontoForm = TipoDescontoForm.NENHUM,
    val descontoGeral: String = "",
    val modo: ModoPagamento = ModoPagamento.A_VISTA,
    val qtdParcelas: String = "2",
    val primeiraParcela: String = Datas.formatar(Datas.hoje().plusMonths(1)),
    val vencimentos: List<VencimentoForm> = emptyList(),
    val observacoes: String = "",
)

/** Resultado da interpretação do formulário: valores calculados e erros por seção. */
data class Previa(
    val calculada: VendaCalculada?,
    val erroValores: String?,
    val vencimentos: List<VencimentoParaSalvar>?,
    val erroPagamento: String?,
)

private fun interpretarDesconto(
    tipo: TipoDescontoForm,
    texto: String,
    rotulo: String,
): Pair<Desconto?, String?> = when (tipo) {
    TipoDescontoForm.NENHUM -> null to null
    TipoDescontoForm.PERCENTUAL -> {
        val bp = Numeros.paraBasisPoints(texto)
        if (bp == null || bp > 10_000) null to "$rotulo: percentual inválido (0 a 100)."
        else Desconto.Percentual(bp) to null
    }
    TipoDescontoForm.FIXO -> {
        val cent = Dinheiro.paraCentavos(texto)
        if (cent == null) null to "$rotulo: valor inválido." else Desconto.Fixo(cent) to null
    }
}

private fun interpretarItens(itens: List<ItemForm>): Pair<List<ItemParaSalvar>?, String?> {
    val resultado = mutableListOf<ItemParaSalvar>()
    itens.forEachIndexed { i, item ->
        val rotulo = "Item ${i + 1}"
        val qtd = Numeros.paraMilli(item.qtd)
        if (qtd == null || qtd <= 0) return null to "$rotulo: quantidade inválida."
        val preco = Dinheiro.paraCentavos(item.preco) ?: return null to "$rotulo: preço inválido."
        val (desconto, erro) = interpretarDesconto(item.tipoDesconto, item.valorDesconto, "$rotulo (desconto)")
        if (erro != null) return null to erro
        resultado += ItemParaSalvar(
            produtoId = item.produtoId,
            descricao = item.descricao,
            codigo = item.codigo,
            custoUnitCent = item.custoUnitCent,
            qtdMilli = qtd,
            precoUnitCent = preco,
            desconto = desconto,
        )
    }
    return resultado to null
}

private fun VendaFormState.interpretarCondicoes(total: Long): Pair<List<VencimentoParaSalvar>?, String?> {
    if (total <= 0) return null to null
    when (modo) {
        ModoPagamento.A_VISTA -> {
            val data = Datas.parse(dataVenda) ?: return null to "Data da venda inválida (use DD/MM/AAAA)."
            return listOf(VencimentoParaSalvar(total, data)) to null
        }
        ModoPagamento.PARCELADO -> {
            val n = qtdParcelas.trim().toIntOrNull()
            if (n == null || n < 1) return null to "Quantidade de parcelas inválida."
            if (n.toLong() > total) return null to "Há mais parcelas do que centavos no total."
            val primeira = Datas.parse(primeiraParcela) ?: return null to "Data da 1ª parcela inválida (use DD/MM/AAAA)."
            val parcelas = CalculoParcelas.dividir(total, n, primeira)
            return parcelas.map { VencimentoParaSalvar(it.valorCent, it.dataPrevista) } to null
        }
        ModoPagamento.PERSONALIZADO -> {
            if (vencimentos.isEmpty()) return null to "Adicione ao menos uma parcela."
            val lista = mutableListOf<VencimentoParaSalvar>()
            vencimentos.forEachIndexed { i, v ->
                val valor = Dinheiro.paraCentavos(v.valor)
                if (valor == null || valor <= 0) return null to "Parcela ${i + 1}: valor inválido."
                val data = Datas.parse(v.data) ?: return null to "Parcela ${i + 1}: data inválida (DD/MM/AAAA)."
                lista.lastOrNull()?.let { anterior ->
                    if (data.isBefore(anterior.dataPrevista)) {
                        return null to "Parcela ${i + 1}: a data (${Datas.formatar(data)}) é anterior à da parcela ${i} (${Datas.formatar(anterior.dataPrevista)})."
                    }
                }
                lista += VencimentoParaSalvar(valor, data)
            }
            val soma = lista.sumOf { it.valorCent }
            if (soma != total) {
                return null to "A soma das parcelas (${Dinheiro.formatar(soma)}) difere do total (${Dinheiro.formatar(total)})."
            }
            return lista to null
        }
    }
    @Suppress("UNREACHABLE_CODE")
    throw IllegalStateException("Modo de pagamento desconhecido")
}

fun VendaFormState.previa(): Previa {
    val (itensOk, erroItens) = interpretarItens(itens)
    val (geral, erroGeral) = interpretarDesconto(descontoGeralTipo, descontoGeral, "Desconto geral")
    if (itensOk == null || erroGeral != null) return Previa(null, erroItens ?: erroGeral, null, null)

    val calculada = try {
        CalculoVenda.calcular(itensOk.map { ItemEntrada(it.qtdMilli, it.precoUnitCent, it.desconto) }, geral)
    } catch (e: IllegalArgumentException) {
        return Previa(null, e.message ?: "Valores inválidos.", null, null)
    } catch (e: ArithmeticException) {
        return Previa(null, "Valor muito alto.", null, null)
    }
    val (venc, erroPag) = interpretarCondicoes(calculada.totalCent)
    return Previa(calculada, null, venc, erroPag)
}

/** Converte o formulário em dados prontos para o repositório, ou devolve a mensagem de erro. */
fun VendaFormState.paraSalvar(): Pair<VendaParaSalvar?, String?> {
    val c = cliente ?: return null to "Selecione o cliente."
    val data = Datas.parse(dataVenda) ?: return null to "Data da venda inválida (use DD/MM/AAAA)."
    val (itensOk, erroItens) = interpretarItens(itens)
    if (itensOk == null) return null to erroItens
    val (geral, erroGeral) = interpretarDesconto(descontoGeralTipo, descontoGeral, "Desconto geral")
    if (erroGeral != null) return null to erroGeral
    val p = previa()
    if (p.erroValores != null) return null to p.erroValores
    return VendaParaSalvar(
        id = id,
        clienteId = c.id,
        dataVenda = data,
        itens = itensOk,
        descontoGeral = geral,
        observacoes = observacoes.trim().ifEmpty { null },
        vencimentos = p.vencimentos,
    ) to null
}
