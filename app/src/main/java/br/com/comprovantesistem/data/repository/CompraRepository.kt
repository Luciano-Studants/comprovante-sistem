package br.com.comprovantesistem.data.repository

import androidx.room.withTransaction
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.dao.CompraDao
import br.com.comprovantesistem.data.local.dao.FornecedorDao
import br.com.comprovantesistem.data.local.dao.ProdutoDao
import br.com.comprovantesistem.data.local.entity.CompraEntity
import br.com.comprovantesistem.data.local.entity.CompraItemEntity
import br.com.comprovantesistem.data.local.entity.CustoProdutoHistoricoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoCompra
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.domain.compras.CalculoCompra
import br.com.comprovantesistem.domain.compras.CriterioRateio
import br.com.comprovantesistem.domain.compras.ItemCompraEntrada
import br.com.comprovantesistem.domain.compras.VariacaoCusto
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class ItemCompraParaSalvar(
    val produtoId: String,
    val qtdMilli: Long,
    val precoUnitCent: Long,
    val descontoItemCent: Long = 0,
)

data class CompraParaSalvar(
    val fornecedorId: String?,
    val dataCompra: LocalDate,
    val itens: List<ItemCompraParaSalvar>,
    val freteCent: Long = 0,
    val seguroCent: Long = 0,
    val outrosCent: Long = 0,
    val descontoGeralCent: Long = 0,
    val criterio: CriterioRateio = CriterioRateio.VALOR,
    /** null = não gerar gasto; "pendente" ou "paga" gera um lançamento de mercadoria com o total da compra. */
    val lancarGasto: String? = null,
    val observacoes: String? = null,
)

data class VariacaoProduto(val produtoNome: String, val variacao: VariacaoCusto)

sealed interface ResultadoCompra {
    data class Sucesso(val compraId: String, val variacoes: List<VariacaoProduto>) : ResultadoCompra
    data class Invalido(val mensagem: String) : ResultadoCompra
}

/**
 * Compras de mercadoria: calcula o custo real de cada produto (preço − desconto + frete e outros custos de
 * entrada rateados), guarda o histórico e atualiza o custo de referência do produto. Vendas já feitas
 * mantêm o custo que tinham (congelado no item da venda).
 */
@Singleton
class CompraRepository @Inject constructor(
    private val db: AppDatabase,
    private val compraDao: CompraDao,
    private val produtoDao: ProdutoDao,
    private val fornecedorDao: FornecedorDao,
    private val gastos: GastosRepository,
    private val dispositivo: DispositivoInfo,
    private val estoque: EstoqueRepository,
) {
    fun listar(): Flow<List<CompraEntity>> = compraDao.listar()
    fun historico(produtoId: String) = compraDao.historicoAtivo(produtoId)
    fun itensAtivosDoProduto(produtoId: String) = compraDao.itensAtivosDoProduto(produtoId)
    suspend fun obter(id: String) = compraDao.obter(id)
    suspend fun itens(compraId: String) = compraDao.itens(compraId)

    suspend fun registrar(c: CompraParaSalvar): ResultadoCompra = db.withTransaction {
        if (c.itens.isEmpty()) return@withTransaction ResultadoCompra.Invalido("Adicione ao menos um produto à compra.")
        if (c.fornecedorId != null && fornecedorDao.listarAtivosUmaVez().none { it.id == c.fornecedorId }) {
            return@withTransaction ResultadoCompra.Invalido("Fornecedor inválido.")
        }
        if (c.lancarGasto != null && c.lancarGasto != SituacaoLancamento.PENDENTE && c.lancarGasto != SituacaoLancamento.PAGA) {
            return@withTransaction ResultadoCompra.Invalido("Situação do gasto inválida.")
        }
        val produtos = c.itens.map { produtoDao.obter(it.produtoId) ?: return@withTransaction ResultadoCompra.Invalido("Produto não encontrado.") }
        val calc = try {
            CalculoCompra.calcular(
                c.itens.map { ItemCompraEntrada(it.qtdMilli, it.precoUnitCent, it.descontoItemCent) },
                c.freteCent, c.seguroCent, c.outrosCent, c.descontoGeralCent, c.criterio,
            )
        } catch (e: IllegalArgumentException) {
            return@withTransaction ResultadoCompra.Invalido(e.message ?: "Valores inválidos.")
        }

        // Custo de referência anterior de cada produto (histórico ativo mais recente), para mostrar a variação.
        val anteriores = c.itens.map { compraDao.historicoAtivoUmaVez(it.produtoId).firstOrNull()?.custoUnitCent }

        val agora = Instant.now().toString()
        val compraId = UUID.randomUUID().toString()
        var lancamentoId: String? = null
        if (c.lancarGasto != null) {
            gastos.garantirCategoriasPadrao()
            val categoria = gastos.categoriaPorNome("Mercadoria para revenda")
                ?: return@withTransaction ResultadoCompra.Invalido("Categoria 'Mercadoria para revenda' não encontrada; crie-a em Gastos.")
            val (res, ids) = gastos.criarComIds(
                LancamentoParaSalvar(
                    categoriaId = categoria.id, fornecedorId = c.fornecedorId, descricao = "Compra de mercadoria",
                    valorCent = calc.totalCent, dataCompetencia = c.dataCompra, vencimento = c.dataCompra,
                    situacaoInicial = c.lancarGasto,
                ),
                dataPagamentoInicial = c.dataCompra,
            )
            if (res !is ResultadoGasto.Sucesso) return@withTransaction ResultadoCompra.Invalido("Não foi possível gerar o gasto desta compra.")
            lancamentoId = ids.single()
        }

        compraDao.inserir(
            CompraEntity(
                id = compraId, fornecedorId = c.fornecedorId, dataCompra = c.dataCompra.toString(),
                freteCent = c.freteCent, seguroCent = c.seguroCent, outrosCent = c.outrosCent,
                descontoGeralCent = c.descontoGeralCent, criterioRateio = c.criterio.codigo, totalCent = calc.totalCent,
                lancamentoId = lancamentoId, observacoes = c.observacoes?.trim()?.ifEmpty { null },
                criadoEm = agora, dispositivoId = dispositivo.id,
            ),
        )
        val itens = c.itens.indices.map { i ->
            val it = c.itens[i]
            val r = calc.itens[i]
            CompraItemEntity(
                id = UUID.randomUUID().toString(), compraId = compraId, produtoId = it.produtoId, qtdMilli = it.qtdMilli,
                precoUnitCent = it.precoUnitCent, descontoItemCent = it.descontoItemCent,
                entradaRateadaCent = r.entradaRateadaCent, descontoGeralRateadoCent = r.descontoGeralRateadoCent,
                custoTotalCent = r.custoTotalCent, custoUnitCent = r.custoUnitCent,
            )
        }
        compraDao.inserirItens(itens)
        compraDao.inserirHistorico(
            itens.map {
                CustoProdutoHistoricoEntity(UUID.randomUUID().toString(), it.produtoId, it.id, it.custoUnitCent, c.dataCompra.toString(), agora)
            },
        )
        c.itens.map { it.produtoId }.distinct().forEach { atualizarCustoReferencia(it) }
        estoque.entradaCompra(compraId)

        val variacoes = itens.indices.mapNotNull { i ->
            val anterior = anteriores[i] ?: return@mapNotNull null
            if (anterior == itens[i].custoUnitCent) null else VariacaoProduto(produtos[i].nome, VariacaoCusto(anterior, itens[i].custoUnitCent))
        }
        ResultadoCompra.Sucesso(compraId, variacoes)
    }

    /** Cancela a compra (não apaga), cancela o gasto vinculado se ainda não foi pago e recalcula os custos de referência. */
    suspend fun cancelar(compraId: String): String? = db.withTransaction {
        val compra = compraDao.obter(compraId) ?: return@withTransaction "Compra não encontrada."
        if (compra.situacao == SituacaoCompra.CANCELADA) return@withTransaction null
        compra.lancamentoId?.let { lid ->
            val l = gastos.obter(lid)
            if (l?.situacao == SituacaoLancamento.PAGA) return@withTransaction "Desfaça o pagamento do gasto vinculado (em Gastos) antes de cancelar a compra."
            gastos.cancelar(lid)
        }
        compraDao.atualizar(compra.copy(situacao = SituacaoCompra.CANCELADA))
        estoque.saidaCompra(compraId)
        compraDao.itens(compraId).map { it.produtoId }.distinct().forEach { atualizarCustoReferencia(it) }
        null
    }

    /**
     * Corrige uma compra já salva: a original é cancelada (fica no histórico, marcada como corrigida) e a nova
     * assume o lugar. Se o gasto da original já foi pago, é preciso desfazer o pagamento antes.
     * Vendas já feitas mantêm o custo que tinham.
     */
    suspend fun corrigir(compraId: String, nova: CompraParaSalvar): ResultadoCompra = try {
        corrigirNaTransacao(compraId, nova)
    } catch (e: ErroCorrecao) {
        ResultadoCompra.Invalido(e.mensagem)
    }

    private suspend fun corrigirNaTransacao(compraId: String, nova: CompraParaSalvar): ResultadoCompra = db.withTransaction {
        val antiga = compraDao.obter(compraId) ?: return@withTransaction ResultadoCompra.Invalido("Compra não encontrada.")
        if (antiga.situacao == SituacaoCompra.CANCELADA) return@withTransaction ResultadoCompra.Invalido("Compra cancelada não pode ser corrigida.")
        val erro = cancelar(compraId)
        if (erro != null) return@withTransaction ResultadoCompra.Invalido(erro)
        val nota = "Corrigida em " + br.com.comprovantesistem.domain.Datas.formatar(br.com.comprovantesistem.domain.Datas.hoje())
        compraDao.obter(compraId)?.let { compraDao.atualizar(it.copy(observacoes = listOfNotNull(it.observacoes, nota).joinToString(" · "))) }
        val r = registrar(nova)
        if (r is ResultadoCompra.Invalido) throw ErroCorrecao(r.mensagem) // desfaz o cancelamento
        r
    }

    class ErroCorrecao(val mensagem: String) : RuntimeException(mensagem)

    /** O custo de referência do produto é o da compra ativa mais recente (por data); sem compras ativas, fica como está. */
    private suspend fun atualizarCustoReferencia(produtoId: String) {
        val ultimo = compraDao.historicoAtivoUmaVez(produtoId).firstOrNull() ?: return
        val produto = produtoDao.obter(produtoId) ?: return
        if (produto.custoCent != ultimo.custoUnitCent) produtoDao.atualizar(produto.copy(custoCent = ultimo.custoUnitCent))
    }
}
