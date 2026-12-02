package br.com.comprovantesistem.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Migra de verdade um banco v1 com dados para a v2 e confere o esquema esperado pelo Room. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigracaoRealTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test
    fun migra1Para2PreservandoDados() {
        helper.createDatabase("teste.db", 1).apply {
            execSQL("INSERT INTO cliente (id, nome, telefone, ativo, criado_em, dispositivo_id) VALUES ('c1','Maria','+5591999990000',1,'2026-12-01T00:00:00Z','d')")
            close()
        }
        val db = helper.runMigrationsAndValidate("teste.db", 2, true, Migracoes.DE_1_PARA_2)
        db.query("SELECT nome FROM cliente WHERE id = 'c1'").use {
            it.moveToFirst()
            assertEquals("Maria", it.getString(0))
        }
        db.query("SELECT COUNT(*) FROM lancamento").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migra1Para3PreservandoDadosEEstruturaNova() {
        helper.createDatabase("teste3.db", 1).apply {
            execSQL("INSERT INTO produto (id, nome, custo_cent, preco_cent, ativo, criado_em, dispositivo_id) VALUES ('p1','Camisa',500,1000,1,'2026-12-01T00:00:00Z','d')")
            close()
        }
        val db = helper.runMigrationsAndValidate("teste3.db", 3, true, *Migracoes.TODAS)
        db.query("SELECT custo_cent FROM produto WHERE id = 'p1'").use {
            it.moveToFirst()
            assertEquals(500, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM compra").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }

    @Test
    fun migra1Para4CriandoParametrosDePrecificacao() {
        helper.createDatabase("teste4.db", 1).apply {
            execSQL("INSERT INTO produto (id, nome, custo_cent, preco_cent, ativo, criado_em, dispositivo_id) VALUES ('p1','Camisa',500,1000,1,'2026-12-01T00:00:00Z','d')")
            close()
        }
        val db = helper.runMigrationsAndValidate("teste4.db", 4, true, *Migracoes.TODAS)
        db.query("SELECT custo_cent FROM produto WHERE id = 'p1'").use {
            it.moveToFirst()
            assertEquals(500, it.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM parametros_precificacao").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
    }
}
