package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.CompraDao
import br.com.comprovantesistem.data.local.dao.ItemVendaDao
import br.com.comprovantesistem.data.local.dao.MovimentoEstoqueDao
import br.com.comprovantesistem.data.local.dao.ProdutoDao
import br.com.comprovantesistem.data.local.entity.MovimentoEstoqueEntity
import br.com.comprovantesistem.data.local.entity.TipoMovimento
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Estoque por produto (cada tamanho/cor é um produto). Só mexe em produtos com "controla estoque" ligado.
 * Os métodos de venda e compra são chamados dentro da transação de quem os usa. O saldo pode ficar negativo
 * (venda sem estoque registrado): o app avisa, mas não impede a venda.
 */
@Singleton
class EstoqueRepository @Inject constructor(
    private val produtoDao: ProdutoDao,
    private val movimentoDao: MovimentoEstoqueDao,
    private val itemVendaDao: ItemVendaDao,
    private val compraDao: CompraDao,
    private val dispositivo: DispositivoInfo,
) {
    fun movimentos(produtoId: String): Flow<List<MovimentoEstoqueEntity>> = movimentoDao.doProduto(produtoId)

    suspend fun registrar(
        produtoId: String, deltaMilli: Long, tipo: String,
        motivo: String? = null, vendaId: String? = null, compraId: String? = null,
    ) {
        if (deltaMilli == 0L) return
        val p = produtoDao.obter(produtoId) ?: return
        if (!p.controlaEstoque) return
        val saldo = p.estoqueMilli + deltaMilli
        produtoDao.atualizar(p.copy(estoqueMilli = saldo))
        movimentoDao.inserir(
            MovimentoEstoqueEntity(
                id = UUID.randomUUID().toString(), produtoId = produtoId, tipo = tipo, qtdMilli = deltaMilli,
                saldoAposMilli = saldo, motivo = motivo, vendaId = vendaId, compraId = compraId,
                criadoEm = Instant.now().toString(), dispositivoId = dispositivo.id,
            ),
        )
    }

    /** Registra o estoque que o produto já tinha quando passou a ser controlado (o saldo já está gravado no produto). */
    suspend fun registrarInicial(produtoId: String, saldoMilli: Long) {
        if (saldoMilli == 0L) return
        movimentoDao.inserir(
            MovimentoEstoqueEntity(
                id = UUID.randomUUID().toString(), produtoId = produtoId, tipo = TipoMovimento.INICIAL, qtdMilli = saldoMilli,
                saldoAposMilli = saldoMilli, criadoEm = Instant.now().toString(), dispositivoId = dispositivo.id,
            ),
        )
    }

    /** Ajuste manual: a pessoa conta o estoque e informa o valor certo. */
    suspend fun ajustarPara(produtoId: String, novoSaldoMilli: Long, motivo: String): String? {
        val p = produtoDao.obter(produtoId) ?: return "Produto não encontrado."
        if (!p.controlaEstoque) return "Este produto não controla estoque."
        if (novoSaldoMilli < 0) return "O estoque não pode ser negativo."
        if (motivo.isBlank()) return "Escolha o motivo do ajuste."
        registrar(produtoId, novoSaldoMilli - p.estoqueMilli, TipoMovimento.AJUSTE, motivo = motivo.trim())
        return null
    }

    suspend fun baixarVenda(vendaId: String) {
        itemVendaDao.porVenda(vendaId).forEach { i ->
            i.produtoId?.let { registrar(it, -i.qtdMilli, TipoMovimento.VENDA, vendaId = vendaId) }
        }
    }

    suspend fun devolverVenda(vendaId: String) {
        itemVendaDao.porVenda(vendaId).forEach { i ->
            i.produtoId?.let { registrar(it, i.qtdMilli, TipoMovimento.CANCELAMENTO_VENDA, vendaId = vendaId) }
        }
    }

    suspend fun entradaCompra(compraId: String) {
        compraDao.itens(compraId).forEach { registrar(it.produtoId, it.qtdMilli, TipoMovimento.COMPRA, compraId = compraId) }
    }

    suspend fun saidaCompra(compraId: String) {
        compraDao.itens(compraId).forEach { registrar(it.produtoId, -it.qtdMilli, TipoMovimento.CANCELAMENTO_COMPRA, compraId = compraId) }
    }

    /** Produtos com estoque controlado que estão zerados, negativos ou abaixo do mínimo. */
    suspend fun produtosComEstoqueBaixo() = produtoDao.comEstoqueControlado().filter { it.estoqueBaixo() }
}
