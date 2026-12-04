package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.TipoMovimento
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class EstoqueRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var estoque: EstoqueRepository
    private lateinit var vendas: VendaRepository
    private lateinit var ops: OperacaoFinanceiraRepository
    private lateinit var compras: CompraRepository
    private lateinit var produtos: ProdutoRepository
    private val dia = LocalDate.of(2026, 12, 4)

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().addCallback(FormasPadraoCallback()).build()
        val disp = DispositivoInfo(ctx)
        estoque = EstoqueRepository(db.produtoDao(), db.movimentoEstoqueDao(), db.itemVendaDao(), db.compraDao(), disp)
        vendas = VendaRepository(db, db.vendaDao(), db.itemVendaDao(), db.vencimentoDao(), db.recebimentoDao(), db.estornoAjusteDao(), db.clienteDao(), disp, estoque)
        ops = OperacaoFinanceiraRepository(db, db.vendaDao(), db.recebimentoDao(), db.estornoAjusteDao(), db.formaPagamentoDao(), disp, estoque)
        val gastos = GastosRepository(db, db.categoriaGastoDao(), db.fornecedorDao(), db.lancamentoDao(), db.formaPagamentoDao(), disp)
        compras = CompraRepository(db, db.compraDao(), db.produtoDao(), db.fornecedorDao(), gastos, disp, estoque)
        produtos = ProdutoRepository(db.produtoDao(), disp, estoque)
    }

    @After
    fun fechar() = db.close()

    private suspend fun produto(id: String, controla: Boolean, saldo: Long = 0, minimo: Long = 0) {
        db.produtoDao().inserir(
            ProdutoEntity(id, null, "Vestido $id", null, null, 0, 10_000, true, "2026-12-01T00:00:00Z", "d",
                controlaEstoque = controla, estoqueMilli = saldo, estoqueMinimoMilli = minimo),
        )
    }

    private suspend fun vender(produtoId: String, qtdMilli: Long): String {
        if (db.clienteDao().obter("c1") == null) {
            db.clienteDao().inserir(ClienteEntity("c1", "Maria", "+5591999990000", criadoEm = "2026-12-01T00:00:00Z", dispositivoId = "d"))
        }
        val item = ItemParaSalvar(produtoId, "Vestido", null, null, qtdMilli, 10_000, null)
        val total = 10L * qtdMilli // preço 10_000 cent × qtd (milli/1000) = 10 × qtdMilli
        val r = vendas.finalizar(
            VendaParaSalvar(null, "c1", dia, listOf(item), null, null, listOf(VencimentoParaSalvar(total, dia))),
        ) as ResultadoVenda.Sucesso
        return r.id
    }

    @Test
    fun vendaBaixaEstoqueECancelamentoDevolve() = runBlocking {
        produto("p1", controla = true, saldo = 5_000)
        val v = vender("p1", 2_000)
        assertEquals(3_000L, db.produtoDao().obter("p1")!!.estoqueMilli)
        ops.cancelarVenda(v, "cliente desistiu", dia)
        assertEquals(5_000L, db.produtoDao().obter("p1")!!.estoqueMilli)
        val tipos = db.movimentoEstoqueDao().doProdutoUmaVez("p1").map { it.tipo }
        assertTrue(tipos.containsAll(listOf(TipoMovimento.VENDA, TipoMovimento.CANCELAMENTO_VENDA)))
    }

    @Test
    fun produtoSemControleNaoMudaNemGeraMovimento() = runBlocking {
        produto("p2", controla = false)
        vender("p2", 1_000)
        assertEquals(0L, db.produtoDao().obter("p2")!!.estoqueMilli)
        assertTrue(db.movimentoEstoqueDao().doProdutoUmaVez("p2").isEmpty())
    }

    @Test
    fun vendaSemEstoqueDeixaSaldoNegativoEAcusaEstoqueBaixo() = runBlocking {
        produto("p3", controla = true, saldo = 1_000, minimo = 2_000)
        assertTrue(db.produtoDao().obter("p3")!!.estoqueBaixo())
        vender("p3", 3_000)
        assertEquals(-2_000L, db.produtoDao().obter("p3")!!.estoqueMilli)
        assertEquals(listOf("p3"), estoque.produtosComEstoqueBaixo().map { it.id })
    }

    @Test
    fun compraSomaECancelamentoDesfaz() = runBlocking {
        produto("p4", controla = true, saldo = 1_000)
        val r = compras.registrar(
            CompraParaSalvar(null, dia, listOf(ItemCompraParaSalvar("p4", 4_000, 2_000))),
        ) as ResultadoCompra.Sucesso
        assertEquals(5_000L, db.produtoDao().obter("p4")!!.estoqueMilli)
        assertNull(compras.cancelar(r.compraId))
        assertEquals(1_000L, db.produtoDao().obter("p4")!!.estoqueMilli)
    }

    @Test
    fun corrigirCompraNaoDuplicaEstoque() = runBlocking {
        produto("p5", controla = true, saldo = 0)
        val r = compras.registrar(CompraParaSalvar(null, dia, listOf(ItemCompraParaSalvar("p5", 4_000, 2_000)))) as ResultadoCompra.Sucesso
        compras.corrigir(r.compraId, CompraParaSalvar(null, dia, listOf(ItemCompraParaSalvar("p5", 6_000, 2_000))))
        assertEquals(6_000L, db.produtoDao().obter("p5")!!.estoqueMilli)
    }

    @Test
    fun ajusteManualExigeMotivoERegistraMovimento() = runBlocking {
        produto("p6", controla = true, saldo = 3_000)
        assertNotNull(estoque.ajustarPara("p6", 2_000, ""))
        assertNotNull(estoque.ajustarPara("p6", -1, "Contagem"))
        assertNull(estoque.ajustarPara("p6", 2_000, "Contagem"))
        assertEquals(2_000L, db.produtoDao().obter("p6")!!.estoqueMilli)
        val m = db.movimentoEstoqueDao().doProdutoUmaVez("p6").first()
        assertEquals(-1_000L, m.qtdMilli)
        assertEquals(2_000L, m.saldoAposMilli)
    }

    @Test
    fun ligarControleNoCadastroGravaEstoqueInicial() = runBlocking {
        val r = produtos.salvar(ProdutoForm(nome = "Saia", preco = "50,00", controlaEstoque = true, estoque = "8", estoqueMinimo = "2")) as ResultadoSalvarProduto.Sucesso
        val p = db.produtoDao().obter(r.id)!!
        assertTrue(p.controlaEstoque)
        assertEquals(8_000L, p.estoqueMilli)
        assertEquals(2_000L, p.estoqueMinimoMilli)
        assertEquals(TipoMovimento.INICIAL, db.movimentoEstoqueDao().doProdutoUmaVez(r.id).single().tipo)
        // editar de novo não mexe no saldo (ele só muda por venda, compra ou ajuste)
        produtos.salvar(ProdutoForm(id = r.id, nome = "Saia", preco = "55,00", controlaEstoque = true, estoque = "99", estoqueMinimo = "3"))
        assertEquals(8_000L, db.produtoDao().obter(r.id)!!.estoqueMilli)
        assertEquals(3_000L, db.produtoDao().obter(r.id)!!.estoqueMinimoMilli)
        assertFalse(db.produtoDao().obter(r.id)!!.estoqueBaixo())
    }
}
