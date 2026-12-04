package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.Sentido
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.calculo.Desconto
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OperacoesFinanceirasTest {

    private lateinit var db: AppDatabase
    private lateinit var vendas: VendaRepository
    private lateinit var ops: OperacaoFinanceiraRepository
    private val hoje = LocalDate.of(2026, 12, 1)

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
    }

    @After
    fun fechar() = db.close()

    private suspend fun clienteExistente() {
        db.clienteDao().inserir(ClienteEntity("c1", "Maria", "+5591999990000", criadoEm = "2026-12-01T00:00:00Z", dispositivoId = "d"))
    }

    private fun item(preco: Long = 10_000, qtdMilli: Long = 1_000) = ItemParaSalvar(
        produtoId = null, descricao = "Item", codigo = null, custoUnitCent = null,
        qtdMilli = qtdMilli, precoUnitCent = preco, desconto = null,
    )

    private fun vendaParaSalvar(
        id: String? = null,
        parcelas: List<VencimentoParaSalvar>? = listOf(VencimentoParaSalvar(10_000, hoje)),
    ) = VendaParaSalvar(id, "c1", hoje, listOf(item()), null, null, parcelas)

    /** Cria e finaliza uma venda de R$ 100,00 e devolve seu id. */
    private suspend fun vendaFinalizada(): String {
        clienteExistente()
        val r = vendas.finalizar(vendaParaSalvar())
        return (r as ResultadoVenda.Sucesso).id
    }

    private suspend fun formaId() = db.formaPagamentoDao().listarAtivas().first().first().id

    // ---------------- vendas

    @Test
    fun finalizarCongelaAVendaESoRascunhoPodeSerAlterado() = runBlocking {
        val id = vendaFinalizada()
        val venda = db.vendaDao().obter(id)!!
        assertEquals(Status.ATIVA, venda.status)
        assertEquals(10_000L, venda.totalCent)
        assertEquals(1, db.vencimentoDao().porVenda(id).size)

        val tentativa = vendas.salvarRascunho(vendaParaSalvar(id = id))
        assertTrue(tentativa is ResultadoVenda.Invalido)
        assertEquals(1, db.itemVendaDao().porVenda(id).size)
    }

    @Test
    fun finalizarExigeParcelasQueSomamOTotal() = runBlocking {
        clienteExistente()
        val r = vendas.finalizar(vendaParaSalvar(parcelas = listOf(VencimentoParaSalvar(9_999, hoje))))
        assertTrue(r is ResultadoVenda.Invalido)
        val semParcelas = vendas.finalizar(vendaParaSalvar(parcelas = null))
        assertTrue(semParcelas is ResultadoVenda.Invalido)
        assertEquals(0, db.vendaDao().listagem().first().size)
    }

    @Test
    fun rascunhoGuardaItensEPodeSerReeditadoEDescartado() = runBlocking {
        clienteExistente()
        val id = (vendas.salvarRascunho(vendaParaSalvar(parcelas = null)) as ResultadoVenda.Sucesso).id
        val editado = vendaParaSalvar(id = id, parcelas = null).copy(
            itens = listOf(item(5_000, 2_000)), descontoGeral = Desconto.Fixo(500),
        )
        vendas.salvarRascunho(editado)
        val carregada = vendas.carregar(id)!!
        assertEquals(Status.RASCUNHO, carregada.venda.status)
        assertEquals(9_500L, carregada.venda.totalCent)
        assertEquals(1, carregada.itens.size)

        vendas.descartarRascunho(id)
        assertEquals(null, vendas.carregar(id))
    }

    @Test
    fun cadaVendaFinalizadaRecebeUmNumeroProvisorioProprio() = runBlocking {
        clienteExistente()
        val a = (vendas.finalizar(vendaParaSalvar()) as ResultadoVenda.Sucesso).id
        val b = (vendas.finalizar(vendaParaSalvar()) as ResultadoVenda.Sucesso).id
        val na = db.vendaDao().obter(a)!!.numeroLocal
        val nb = db.vendaDao().obter(b)!!.numeroLocal
        assertTrue(na != nb)
    }

    // ---------------- recebimentos

    @Test
    fun recebimentoParcialEDepoisQuitacao() = runBlocking {
        val id = vendaFinalizada()
        val forma = formaId()
        assertEquals(ResultadoOperacao.Sucesso, ops.registrarRecebimento(id, 4_000, hoje, forma, "PIX123"))
        assertEquals(6_000L, db.vendaDao().saldo(id)!!.saldoCent())
        assertEquals(ResultadoOperacao.Sucesso, ops.registrarRecebimento(id, 6_000, hoje, forma, null))
        assertEquals(0L, db.vendaDao().saldo(id)!!.saldoCent())
        assertEquals(2, db.recebimentoDao().porVenda(id).size)
    }

    @Test
    fun recebimentoAcimaDoSaldoEhRecusado() = runBlocking {
        val id = vendaFinalizada()
        val r = ops.registrarRecebimento(id, 10_001, hoje, formaId(), null)
        assertTrue(r is ResultadoOperacao.Invalido)
        assertEquals(0, db.recebimentoDao().porVenda(id).size)
        assertTrue(ops.registrarRecebimento(id, 0, hoje, formaId(), null) is ResultadoOperacao.Invalido)
    }

    @Test
    fun formaInativaOuInexistenteEhRecusada() = runBlocking {
        val id = vendaFinalizada()
        assertTrue(ops.registrarRecebimento(id, 1_000, hoje, "nao-existe", null) is ResultadoOperacao.Invalido)
        val forma = db.formaPagamentoDao().listarAtivas().first().first()
        db.formaPagamentoDao().atualizar(forma.copy(ativa = false))
        assertTrue(ops.registrarRecebimento(id, 1_000, hoje, forma.id, null) is ResultadoOperacao.Invalido)
    }

    // ---------------- estornos

    @Test
    fun estornoParcialReabreSaldoELimitaOValor() = runBlocking {
        val id = vendaFinalizada()
        ops.registrarRecebimento(id, 10_000, hoje, formaId(), null)
        val rec = db.recebimentoDao().porVenda(id).single()

        assertTrue(ops.estornarRecebimento(rec.id, 3_000, "", hoje) is ResultadoOperacao.Invalido) // sem justificativa
        assertEquals(ResultadoOperacao.Sucesso, ops.estornarRecebimento(rec.id, 3_000, "Valor lançado errado", hoje))
        assertEquals(3_000L, db.vendaDao().saldo(id)!!.saldoCent())

        assertTrue(ops.estornarRecebimento(rec.id, 7_001, "Excede", hoje) is ResultadoOperacao.Invalido)
        assertEquals(ResultadoOperacao.Sucesso, ops.estornarRecebimento(rec.id, 7_000, "Estorno do restante", hoje))
        assertEquals(10_000L, db.vendaDao().saldo(id)!!.saldoCent())
        // o recebimento original continua registrado
        assertEquals(1, db.recebimentoDao().porVenda(id).size)
    }

    // ---------------- abatimentos e ajustes

    @Test
    fun abatimentoReduzOSaldoSemExcedelo() = runBlocking {
        val id = vendaFinalizada()
        assertTrue(ops.registrarAjuste(id, TipoAjuste.ABATIMENTO, Sentido.CREDITO, 1_000, " ", hoje) is ResultadoOperacao.Invalido)
        assertEquals(ResultadoOperacao.Sucesso, ops.registrarAjuste(id, TipoAjuste.ABATIMENTO, Sentido.CREDITO, 1_000, "Desconto de fidelidade", hoje))
        assertEquals(9_000L, db.vendaDao().saldo(id)!!.saldoCent())
        assertTrue(ops.registrarAjuste(id, TipoAjuste.ABATIMENTO, Sentido.CREDITO, 9_001, "Demais", hoje) is ResultadoOperacao.Invalido)
        assertTrue(ops.registrarAjuste(id, TipoAjuste.ABATIMENTO, Sentido.DEBITO, 100, "Sentido errado", hoje) is ResultadoOperacao.Invalido)
    }

    @Test
    fun ajusteADebitoAumentaOSaldo() = runBlocking {
        val id = vendaFinalizada()
        assertEquals(ResultadoOperacao.Sucesso, ops.registrarAjuste(id, TipoAjuste.AJUSTE, Sentido.DEBITO, 500, "Taxa de entrega esquecida", hoje))
        assertEquals(10_500L, db.vendaDao().saldo(id)!!.saldoCent())
    }

    // ---------------- cancelamento

    @Test
    fun cancelarVendaPreservaRecebimentosEBloqueiaNovasOperacoes() = runBlocking {
        val id = vendaFinalizada()
        ops.registrarRecebimento(id, 4_000, hoje, formaId(), null)

        assertTrue(ops.cancelarVenda(id, "", hoje) is ResultadoOperacao.Invalido)
        assertEquals(ResultadoOperacao.Sucesso, ops.cancelarVenda(id, "Cliente desistiu", hoje))

        val venda = db.vendaDao().obter(id)!!
        assertEquals(Status.CANCELADA, venda.status)
        assertTrue(venda.canceladaEm != null)
        assertEquals(1, db.recebimentoDao().porVenda(id).size)       // não apaga recebimentos
        assertEquals(1, db.itemVendaDao().porVenda(id).size)         // nem itens

        assertTrue(ops.cancelarVenda(id, "De novo", hoje) is ResultadoOperacao.Invalido)
        assertTrue(ops.registrarRecebimento(id, 1_000, hoje, formaId(), null) is ResultadoOperacao.Invalido)
        assertTrue(ops.registrarAjuste(id, TipoAjuste.AJUSTE, Sentido.DEBITO, 100, "x", hoje) is ResultadoOperacao.Invalido)

        // listagem mostra saldo zero para vendas canceladas
        assertEquals(0L, db.vendaDao().listagem().first().single().saldoCent)

        // o valor recebido ainda pode ser estornado depois do cancelamento
        val rec = db.recebimentoDao().porVenda(id).single()
        assertEquals(ResultadoOperacao.Sucesso, ops.estornarRecebimento(rec.id, 4_000, "Devolução ao cliente", hoje))
    }
}
