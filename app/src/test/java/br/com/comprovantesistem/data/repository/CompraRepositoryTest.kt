package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CompraRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: CompraRepository
    private lateinit var gastos: GastosRepository

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().addCallback(FormasPadraoCallback()).build()
        val disp = DispositivoInfo(ctx)
        gastos = GastosRepository(db, db.categoriaGastoDao(), db.fornecedorDao(), db.lancamentoDao(), db.formaPagamentoDao(), disp)
        repo = CompraRepository(db, db.compraDao(), db.produtoDao(), db.fornecedorDao(), gastos, disp, EstoqueRepository(db.produtoDao(), db.movimentoEstoqueDao(), db.itemVendaDao(), db.compraDao(), disp))
    }

    @After
    fun fechar() = db.close()

    private suspend fun produto(id: String = "p1", custo: Long = 0): String {
        db.produtoDao().inserir(ProdutoEntity(id, null, "Camisa $id", null, null, custo, 5_000, true, "2026-12-01T00:00:00Z", "d"))
        return id
    }

    private fun compra(produtoId: String, preco: Long, data: LocalDate, frete: Long = 0, lancar: String? = null) = CompraParaSalvar(
        fornecedorId = null, dataCompra = data, itens = listOf(ItemCompraParaSalvar(produtoId, 10_000, preco)),
        freteCent = frete, lancarGasto = lancar,
    )

    private val d1 = LocalDate.of(2026, 12, 1)
    private val d2 = LocalDate.of(2026, 12, 10)

    @Test
    fun compraAtualizaCustoDoProdutoEGravaHistorico() = runBlocking {
        val p = produto()
        val r = repo.registrar(compra(p, 1_000, d1, frete = 1_000)) as ResultadoCompra.Sucesso
        assertTrue(r.variacoes.isEmpty()) // primeira compra: sem custo anterior
        assertEquals(1_100L, db.produtoDao().obter(p)!!.custoCent)
        assertEquals(1, repo.historico(p).first().size)
        assertEquals(11_000L, repo.obter(r.compraId)!!.totalCent)
    }

    @Test
    fun aumentoDeCustoGeraVariacaoENovaReferencia() = runBlocking {
        val p = produto()
        repo.registrar(compra(p, 1_000, d1))
        val r = repo.registrar(compra(p, 1_200, d2)) as ResultadoCompra.Sucesso
        val v = r.variacoes.single().variacao
        assertEquals(1_000L, v.anteriorCent)
        assertEquals(1_200L, v.novoCent)
        assertEquals(2_000L, v.basisPoints)
        assertEquals(1_200L, db.produtoDao().obter(p)!!.custoCent)
        assertEquals(listOf(1_200L, 1_000L), repo.historico(p).first().map { it.custoUnitCent })
    }

    @Test
    fun compraAntigaLancadaDepoisNaoSobrescreveCustoMaisRecente() = runBlocking {
        val p = produto()
        repo.registrar(compra(p, 1_200, d2))
        repo.registrar(compra(p, 900, d1))
        assertEquals(1_200L, db.produtoDao().obter(p)!!.custoCent)
    }

    @Test
    fun cancelarVoltaOCustoParaOAnterior() = runBlocking {
        val p = produto()
        repo.registrar(compra(p, 1_000, d1))
        val segunda = repo.registrar(compra(p, 1_200, d2)) as ResultadoCompra.Sucesso
        assertNull(repo.cancelar(segunda.compraId))
        assertEquals(1_000L, db.produtoDao().obter(p)!!.custoCent)
        assertEquals(1, repo.historico(p).first().size)
        assertNotNull(repo.obter(segunda.compraId)) // continua registrada
    }

    @Test
    fun podeGerarGastoPendenteEOCancelamentoDaCompraCancelaOGasto() = runBlocking {
        val p = produto()
        val r = repo.registrar(compra(p, 1_000, d1, frete = 500, lancar = SituacaoLancamento.PENDENTE)) as ResultadoCompra.Sucesso
        val lid = repo.obter(r.compraId)!!.lancamentoId!!
        assertEquals(10_500L, gastos.obter(lid)!!.valorCent)
        assertEquals(SituacaoLancamento.PENDENTE, gastos.obter(lid)!!.situacao)
        assertNull(repo.cancelar(r.compraId))
        assertEquals(SituacaoLancamento.CANCELADA, gastos.obter(lid)!!.situacao)
    }

    @Test
    fun naoCancelaCompraComGastoJaPago() = runBlocking {
        val p = produto()
        val r = repo.registrar(compra(p, 1_000, d1, lancar = SituacaoLancamento.PAGA)) as ResultadoCompra.Sucesso
        assertNotNull(repo.cancelar(r.compraId))
        assertEquals("ativa", repo.obter(r.compraId)!!.situacao)
    }

    @Test
    fun recusaCompraInvalida() = runBlocking {
        val p = produto()
        assertTrue(repo.registrar(CompraParaSalvar(null, d1, emptyList())) is ResultadoCompra.Invalido)
        assertTrue(repo.registrar(compra("nao-existe", 1_000, d1)) is ResultadoCompra.Invalido)
        assertTrue(repo.registrar(compra(p, 1_000, d1).copy(descontoGeralCent = 999_999)) is ResultadoCompra.Invalido)
        assertEquals(0, db.compraDao().listar().first().size)
    }

    @Test
    fun corrigirCompraSubstituiAAntigaEAjustaOCusto() = runBlocking {
        val p = produto()
        val antiga = repo.registrar(compra(p, 1_000, d1, lancar = SituacaoLancamento.PENDENTE)) as ResultadoCompra.Sucesso
        val r = repo.corrigir(antiga.compraId, compra(p, 1_300, d1, lancar = SituacaoLancamento.PENDENTE)) as ResultadoCompra.Sucesso
        assertEquals("cancelada", repo.obter(antiga.compraId)!!.situacao)
        assertTrue(repo.obter(antiga.compraId)!!.observacoes!!.contains("Corrigida"))
        assertEquals("ativa", repo.obter(r.compraId)!!.situacao)
        assertEquals(1_300L, db.produtoDao().obter(p)!!.custoCent)
        assertEquals(listOf(1_300L), repo.historico(p).first().map { it.custoUnitCent })
    }

    @Test
    fun corrigirComGastoPagoPedeParaDesfazerOPagamento() = runBlocking {
        val p = produto()
        val antiga = repo.registrar(compra(p, 1_000, d1, lancar = SituacaoLancamento.PAGA)) as ResultadoCompra.Sucesso
        val r = repo.corrigir(antiga.compraId, compra(p, 1_300, d1))
        assertTrue(r is ResultadoCompra.Invalido)
        assertEquals("ativa", repo.obter(antiga.compraId)!!.situacao)
        assertEquals(1_000L, db.produtoDao().obter(p)!!.custoCent)
    }

    @Test
    fun correcaoInvalidaNaoPerdeACompraOriginal() = runBlocking {
        val p = produto()
        val antiga = repo.registrar(compra(p, 1_000, d1)) as ResultadoCompra.Sucesso
        val vazia = CompraParaSalvar(fornecedorId = null, dataCompra = d1, itens = emptyList())
        assertTrue(repo.corrigir(antiga.compraId, vazia) is ResultadoCompra.Invalido)
        assertEquals("ativa", repo.obter(antiga.compraId)!!.situacao)
    }
}
