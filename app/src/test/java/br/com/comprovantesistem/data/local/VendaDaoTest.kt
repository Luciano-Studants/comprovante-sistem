package br.com.comprovantesistem.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.ItemVendaEntity
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.VendaEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VendaDaoTest {

    private lateinit var db: AppDatabase
    private val agora = "2026-12-01T12:00:00Z"

    @Before
    fun criar() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After
    fun fechar() = db.close()

    private fun venda(id: String, status: String) = VendaEntity(
        id = id, numeroLocal = "N-$id", clienteId = "c1", status = status, subtotalCent = 1_000, totalCent = 1_000,
        dataVenda = "2026-12-01", criadoEm = agora, dispositivoId = "d",
    )

    private fun item(id: String, vendaId: String) = ItemVendaEntity(
        id = id, vendaId = vendaId, descricao = "Item", qtdMilli = 1_000, precoUnitCent = 1_000, totalItemCent = 1_000,
    )

    @Test
    fun rascunhoPodeSerApagadoMasVendaFinalizadaNao() = runBlocking {
        db.clienteDao().inserir(ClienteEntity("c1", "Maria", "+5591999990000", criadoEm = agora, dispositivoId = "d"))
        db.vendaDao().inserir(venda("r1", Status.RASCUNHO))
        db.vendaDao().inserir(venda("f1", Status.ATIVA))
        db.itemVendaDao().inserirTodos(listOf(item("i1", "r1"), item("i2", "f1")))

        // tentativa de apagar a venda finalizada e seus itens: nada acontece
        db.itemVendaDao().excluirDoRascunho("f1")
        assertEquals(0, db.vendaDao().excluirRascunho("f1"))
        assertEquals(1, db.itemVendaDao().porVenda("f1").size)
        assertNotNull(db.vendaDao().obter("f1"))

        // o rascunho pode ser descartado (itens primeiro, por causa da chave estrangeira)
        db.itemVendaDao().excluirDoRascunho("r1")
        assertEquals(1, db.vendaDao().excluirRascunho("r1"))
        assertNull(db.vendaDao().obter("r1"))
    }

    @Test
    fun listagemTrazClienteESaldo() = runBlocking {
        db.clienteDao().inserir(ClienteEntity("c1", "Maria", "+5591999990000", criadoEm = agora, dispositivoId = "d"))
        db.vendaDao().inserir(venda("f1", Status.ATIVA))
        val lista = db.vendaDao().listagem().first()
        assertEquals(1, lista.size)
        assertEquals("Maria", lista[0].clienteNome)
        assertEquals("N-f1", lista[0].numero)
        assertEquals(1_000L, lista[0].saldoCent)
    }
}
