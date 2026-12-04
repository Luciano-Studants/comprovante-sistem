package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.domain.comprovante.TipoDocumento
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ComprovanteRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var vendas: VendaRepository
    private lateinit var ops: OperacaoFinanceiraRepository
    private lateinit var comprovantes: ComprovanteRepository
    private lateinit var historico: ClienteHistoricoRepository
    private val hoje = LocalDate.now()

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().addCallback(FormasPadraoCallback()).build()
        val disp = DispositivoInfo(ctx)
        val estoque = EstoqueRepository(db.produtoDao(), db.movimentoEstoqueDao(), db.itemVendaDao(), db.compraDao(), disp)
        vendas = VendaRepository(
            db, db.vendaDao(), db.itemVendaDao(), db.vencimentoDao(), db.recebimentoDao(),
            db.estornoAjusteDao(), db.clienteDao(), disp, estoque,
        )
        ops = OperacaoFinanceiraRepository(
            db, db.vendaDao(), db.recebimentoDao(), db.estornoAjusteDao(), db.formaPagamentoDao(), disp, estoque,
        )
        comprovantes = ComprovanteRepository(db, db.comprovanteDao(), vendas, db.lojaPerfilDao(), db.formaPagamentoDao())
        historico = ClienteHistoricoRepository(db.clienteDao(), db.vendaDao(), db.vencimentoDao(), db.itemVendaDao())
    }

    @After
    fun fechar() = db.close()

    private suspend fun vendaFinalizada(): String {
        db.clienteDao().inserir(ClienteEntity("c1", "Maria", "+5591999990000", criadoEm = "2026-12-01T00:00:00Z", dispositivoId = "d"))
        val item = ItemParaSalvar(null, "Item", null, null, 1_000, 10_000, null)
        val r = vendas.finalizar(VendaParaSalvar(null, "c1", hoje, listOf(item), null, null, listOf(VencimentoParaSalvar(10_000, hoje.plusDays(10)))))
        return (r as ResultadoVenda.Sucesso).id
    }

    private suspend fun formaId() = db.formaPagamentoDao().listarAtivas().first().first().id

    @Test
    fun emissaoSemMudancaReaproveitaAVersao() = runBlocking {
        val id = vendaFinalizada()
        val a = comprovantes.emitirVenda(id) as ResultadoEmissao.Sucesso
        val b = comprovantes.emitirVenda(id) as ResultadoEmissao.Sucesso
        assertTrue(a.novaVersao)
        assertFalse(b.novaVersao)
        assertEquals(a.comprovanteId, b.comprovanteId)
        assertEquals(1, db.comprovanteDao().porVenda(id).size)
    }

    @Test
    fun recebimentoGeraNovaVersaoEMantemAAnterior() = runBlocking {
        val id = vendaFinalizada()
        val v1 = comprovantes.emitirVenda(id) as ResultadoEmissao.Sucesso
        ops.registrarRecebimento(id, 4_000, hoje, formaId(), null)
        val v2 = comprovantes.emitirVenda(id) as ResultadoEmissao.Sucesso
        assertTrue(v2.novaVersao)
        assertNotEquals(v1.comprovanteId, v2.comprovanteId)

        val antiga = comprovantes.dados(comprovantes.obter(v1.comprovanteId)!!)
        val nova = comprovantes.dados(comprovantes.obter(v2.comprovanteId)!!)
        assertEquals(0L, antiga.recebidoCent)
        assertEquals(10_000L, antiga.saldoCent)
        assertEquals(4_000L, nova.recebidoCent)
        assertEquals(6_000L, nova.saldoCent)
        assertEquals("Parcialmente paga", nova.situacao)
        assertEquals(2, comprovantes.versoesDe(comprovantes.obter(v2.comprovanteId)!!).size)
        assertEquals(2, nova.versaoDocumento)
    }

    @Test
    fun comprovanteDePagamentoTrazOPagamentoESoDizQuitadaSemSaldo() = runBlocking {
        val id = vendaFinalizada()
        ops.registrarRecebimento(id, 4_000, hoje, formaId(), "PIX1")
        val rec = db.recebimentoDao().porVenda(id).single()
        val r = comprovantes.emitirPagamento(id, rec.id) as ResultadoEmissao.Sucesso
        val d = comprovantes.dados(comprovantes.obter(r.comprovanteId)!!)
        assertEquals(TipoDocumento.PAGAMENTO, d.tipo)
        assertEquals(4_000L, d.pagamento!!.valorCent)
        assertEquals("PIX1", d.pagamento!!.referencia)
        assertNotEquals("Quitada", d.situacao)
    }

    @Test
    fun rascunhoEPagamentoInexistenteSaoRecusados() = runBlocking {
        val id = vendaFinalizada()
        assertTrue(comprovantes.emitirPagamento(id, "nao-existe") is ResultadoEmissao.Invalido)
        assertTrue(comprovantes.emitirVenda("nao-existe") is ResultadoEmissao.Invalido)
    }

    @Test
    fun historicoDoClienteAgregaVendas() = runBlocking {
        val id = vendaFinalizada()
        ops.registrarRecebimento(id, 4_000, hoje, formaId(), null)
        val h = historico.historico("c1")!!
        assertEquals(1, h.vendas.size)
        assertEquals(10_000L, h.resumo.totalVendidoCent)
        assertEquals(4_000L, h.resumo.recebidoCent)
        assertEquals(6_000L, h.resumo.emAbertoCent)
    }
}
