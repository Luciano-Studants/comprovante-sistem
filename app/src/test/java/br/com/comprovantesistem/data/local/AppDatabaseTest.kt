package br.com.comprovantesistem.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.ItemVendaEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.Sentido
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.TipoEstorno
import br.com.comprovantesistem.data.local.entity.VendaEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppDatabaseTest {

    private lateinit var db: AppDatabase
    private val agora = "2026-12-01T12:00:00Z"
    private val disp = "teste"

    @Before
    fun criarBanco() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .addCallback(FormasPadraoCallback())
            .build()
    }

    @After
    fun fecharBanco() = db.close()

    private fun cliente(id: String = "c1") =
        ClienteEntity(id = id, nome = "Maria Silva", telefone = "+5591999990000", criadoEm = agora, dispositivoId = disp)

    private fun venda(id: String = "v1", clienteId: String = "c1", total: Long = 10_000) = VendaEntity(
        id = id, numeroLocal = "teste-1", clienteId = clienteId, status = Status.CONCLUIDA,
        subtotalCent = total, totalCent = total, dataVenda = "2026-12-01", criadoEm = agora, dispositivoId = disp,
    )

    private fun receb(id: String, valor: Long, formaId: String) = RecebimentoEntity(
        id = id, vendaId = "v1", formaPagamentoId = formaId, valorCent = valor,
        dataEfetiva = "2026-12-01", criadoEm = agora, dispositivoId = disp,
    )

    @Test
    fun formasPadraoSaoCriadasNoPrimeiroUso() = runBlocking {
        val formas = db.formaPagamentoDao().listarAtivas().first()
        assertEquals(FormasPadraoCallback.NOMES_PADRAO.size, formas.size)
        assertTrue(formas.all { it.padrao })
        assertTrue(formas.any { it.nome == "PIX" })
    }

    @Test
    fun vendaGuardaItensComSnapshot() = runBlocking {
        db.clienteDao().inserir(cliente())
        db.vendaDao().inserir(venda())
        db.itemVendaDao().inserirTodos(
            listOf(
                ItemVendaEntity(
                    id = "i1", vendaId = "v1", produtoId = null, descricao = "Item avulso",
                    qtdMilli = 2_000, precoUnitCent = 5_000, totalItemCent = 10_000,
                ),
            ),
        )
        val itens = db.itemVendaDao().porVenda("v1")
        assertEquals(1, itens.size)
        assertEquals("Item avulso", itens[0].descricao)
        assertEquals(null, itens[0].produtoId)
    }

    @Test
    fun vendaSemClienteExistenteEhRejeitada() {
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { db.vendaDao().inserir(venda(clienteId = "inexistente")) }
        }
    }

    @Test
    fun saldoConsideraRecebimentosEstornosEAjustes() = runBlocking {
        db.clienteDao().inserir(cliente())
        db.vendaDao().inserir(venda(total = 10_000))
        db.formaPagamentoDao().inserir(FormaPagamentoEntity("f1", "PIX", padrao = true, criadoEm = agora))
        db.recebimentoDao().inserir(receb("r1", 4_000, "f1"))
        db.recebimentoDao().inserir(receb("r2", 1_000, "f1"))
        // estorno do segundo recebimento
        db.estornoAjusteDao().inserir(
            EstornoAjusteEntity(
                id = "e1", vendaId = "v1", recebimentoId = "r2", tipo = TipoEstorno.ESTORNO_RECEBIMENTO,
                valorCent = 1_000, motivo = "Pagamento lançado por engano", dataOperacao = "2026-12-01",
                criadoEm = agora, dispositivoId = disp,
            ),
        )
        // abatimento (crédito ao cliente) de R$ 5,00
        db.estornoAjusteDao().inserir(
            EstornoAjusteEntity(
                id = "e2", vendaId = "v1", tipo = TipoEstorno.ABATIMENTO, sentido = Sentido.CREDITO,
                valorCent = 500, motivo = "Desconto combinado", dataOperacao = "2026-12-01",
                criadoEm = agora, dispositivoId = disp,
            ),
        )
        val saldo = db.vendaDao().saldo("v1")
        assertNotNull(saldo)
        assertEquals(4_000, saldo!!.recebidoLiquidoCent)
        assertEquals(500, saldo.ajustesLiquidosCent)
        assertEquals(5_500, saldo.saldoCent())
    }

    @Test
    fun ajusteDeDebitoAumentaOSaldo() = runBlocking {
        db.clienteDao().inserir(cliente())
        db.vendaDao().inserir(venda(total = 10_000))
        db.estornoAjusteDao().inserir(
            EstornoAjusteEntity(
                id = "e1", vendaId = "v1", tipo = TipoEstorno.AJUSTE, sentido = Sentido.DEBITO,
                valorCent = 300, motivo = "Taxa de entrega esquecida", dataOperacao = "2026-12-01",
                criadoEm = agora, dispositivoId = disp,
            ),
        )
        assertEquals(10_300, db.vendaDao().saldo("v1")!!.saldoCent())
    }
}
