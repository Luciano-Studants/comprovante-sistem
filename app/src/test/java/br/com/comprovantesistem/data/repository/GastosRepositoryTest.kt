package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import java.time.LocalDate
import java.time.YearMonth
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
class GastosRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: GastosRepository
    private val dia = LocalDate.of(2027, 1, 31)

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java)
            .allowMainThreadQueries().addCallback(FormasPadraoCallback()).build()
        repo = GastosRepository(db, db.categoriaGastoDao(), db.fornecedorDao(), db.lancamentoDao(), db.formaPagamentoDao(), DispositivoInfo(ctx))
    }

    @After
    fun fechar() = db.close()

    private suspend fun categoria(): String {
        repo.garantirCategoriasPadrao()
        return repo.categorias().first().first { it.nome == "Aluguel" }.id
    }

    private fun novo(cat: String?, situacao: String = SituacaoLancamento.PENDENTE, rep: Int = 1, valor: Long? = 150_000) =
        LancamentoParaSalvar(cat, null, "Aluguel da loja", valor, dia, dia, situacao, repeticoesMensais = rep)

    @Test
    fun categoriasPadraoSaoCriadasUmaVezSo() = runBlocking {
        repo.garantirCategoriasPadrao()
        val n = repo.categorias().first().size
        repo.garantirCategoriasPadrao()
        assertEquals(n, repo.categorias().first().size)
        assertTrue(n >= 10)
    }

    @Test
    fun validaCamposObrigatorios() = runBlocking {
        val r = repo.criar(novo(null, valor = 0)) as ResultadoGasto.Invalido
        assertNotNull(r.erros["categoria"])
        assertNotNull(r.erros["valor"])
        assertEquals(0, db.lancamentoDao().doPeriodoUmaVez("2000-01-01", "2100-01-01").size)
    }

    @Test
    fun recorrenciaMensalCriaUmLancamentoPorMesLigadosPorGrupo() = runBlocking {
        assertEquals(ResultadoGasto.Sucesso, repo.criar(novo(categoria(), rep = 3)))
        val todos = db.lancamentoDao().doPeriodoUmaVez("2027-01-01", "2027-12-31")
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31"), todos.map { it.vencimento })
        assertEquals(1, todos.map { it.grupoRecorrenciaId }.toSet().size)
        assertEquals(listOf(1, 2, 3), todos.map { it.numeroRecorrencia })
    }

    @Test
    fun pagarDesfazerECancelar() = runBlocking {
        repo.criar(novo(categoria()))
        val id = db.lancamentoDao().doPeriodoUmaVez("2027-01-01", "2027-01-31").single().id
        assertNull(repo.pagar(id, dia, null))
        assertEquals(SituacaoLancamento.PAGA, repo.obter(id)!!.situacao)
        assertNotNull(repo.pagar(id, dia, null)) // já paga
        assertNotNull(repo.cancelar(id)) // pago: precisa desfazer antes
        assertNull(repo.desfazerPagamento(id))
        assertEquals(SituacaoLancamento.PENDENTE, repo.obter(id)!!.situacao)
        assertNull(repo.cancelar(id))
        assertEquals(SituacaoLancamento.CANCELADA, repo.obter(id)!!.situacao)
        assertEquals(1, repo.doMes(YearMonth.of(2027, 1)).first().size) // cancelado continua registrado
    }

    @Test
    fun previstaPodeSerConfirmadaEPagaNasceComData() = runBlocking {
        repo.criar(novo(categoria(), SituacaoLancamento.PREVISTA))
        val id = db.lancamentoDao().doPeriodoUmaVez("2027-01-01", "2027-01-31").single().id
        assertNull(repo.confirmarPrevisao(id))
        assertEquals(SituacaoLancamento.PENDENTE, repo.obter(id)!!.situacao)

        repo.criar(novo(categoria(), SituacaoLancamento.PAGA), dataPagamentoInicial = LocalDate.of(2027, 1, 5))
        val paga = db.lancamentoDao().doPeriodoUmaVez("2027-01-01", "2027-01-31").first { it.situacao == SituacaoLancamento.PAGA }
        assertEquals("2027-01-05", paga.dataPagamento)
        assertTrue((repo.criar(novo(categoria(), SituacaoLancamento.PAGA, rep = 2)) as ResultadoGasto.Invalido).erros.containsKey("repeticoes"))
    }

    @Test
    fun fornecedorECategoriaNaoDuplicam() = runBlocking {
        assertNull(repo.criarFornecedor("Atacado Silva"))
        assertNotNull(repo.criarFornecedor("atacado silva"))
        assertNull(repo.criarCategoria("Seguros", "fixa"))
        assertNotNull(repo.criarCategoria("SEGUROS", "fixa"))
        assertNotNull(repo.criarCategoria("X", "tipo-invalido"))
    }

    @Test
    fun editarContaPendenteMudaValorEDatas() = runBlocking {
        val cat = categoria()
        val id = repo.criarComIds(novo(cat)).second.single()
        val nova = novo(cat, valor = 180_000).copy(descricao = "Aluguel corrigido", vencimento = LocalDate.of(2027, 2, 5))
        assertEquals(ResultadoGasto.Sucesso, repo.editar(id, nova))
        val l = repo.obter(id)!!
        assertEquals(180_000L, l.valorCent)
        assertEquals("Aluguel corrigido", l.descricao)
        assertEquals("2027-02-05", l.vencimento)
        assertEquals(SituacaoLancamento.PENDENTE, l.situacao)
    }

    @Test
    fun editarContaPagaSoMudaNomeFornecedorEObservacoes() = runBlocking {
        val cat = categoria()
        val id = repo.criarComIds(novo(cat, situacao = SituacaoLancamento.PAGA)).second.single()
        val r = repo.editar(id, novo(cat, valor = 1).copy(descricao = "Outro nome", observacoes = "paga no pix"))
        assertEquals(ResultadoGasto.Sucesso, r)
        val l = repo.obter(id)!!
        assertEquals(150_000L, l.valorCent) // valor não muda
        assertEquals(SituacaoLancamento.PAGA, l.situacao)
        assertEquals("Outro nome", l.descricao)
        assertEquals("paga no pix", l.observacoes)
    }

    @Test
    fun contaCanceladaNaoEditaEValorZeroEhRecusado() = runBlocking {
        val cat = categoria()
        val id = repo.criarComIds(novo(cat)).second.single()
        val ruim = repo.editar(id, novo(cat, valor = 0)) as ResultadoGasto.Invalido
        assertNotNull(ruim.erros["valor"])
        repo.cancelar(id)
        val r = repo.editar(id, novo(cat)) as ResultadoGasto.Invalido
        assertNotNull(r.erros["geral"])
    }
}
