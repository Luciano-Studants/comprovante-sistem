package br.com.comprovantesistem.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AcessoRepositoryTest {
    private lateinit var repo: AcessoRepository
    private var t = 1_000_000L

    @Before
    fun preparar() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("acesso", Context.MODE_PRIVATE).edit().clear().commit()
        repo = AcessoRepository(ctx).also { it.agora = { t } }
    }

    @Test
    fun criarValidaEGuardaSoHash() {
        assertFalse(repo.configurado())
        assertTrue(repo.criar("x", "curta", "outra") is ResultadoCriarAcesso.Invalido)
        assertFalse(repo.configurado())

        assertEquals(ResultadoCriarAcesso.Sucesso, repo.criar(" Dono@Loja.com ", "senha-forte", "senha-forte"))
        assertTrue(repo.configurado())
        assertEquals("dono@loja.com", repo.email())
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val guardado = ctx.getSharedPreferences("acesso", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(guardado.contains("senha-forte"))
        assertTrue(repo.criar("a@b.com", "outra-senha", "outra-senha") is ResultadoCriarAcesso.Invalido)
    }

    @Test
    fun loginCertoEErrado() {
        assertEquals(ResultadoLogin.NaoConfigurado, repo.verificar("qualquer"))
        repo.criar("dono@loja.com", "senha-forte", "senha-forte")
        assertEquals(ResultadoLogin.Sucesso, repo.verificar("senha-forte"))
        assertEquals(ResultadoLogin.Incorreta(4), repo.verificar("errada"))
    }

    @Test
    fun aposCincoErrosHaEsperaEOLoginCertoTambemEhRecusadoDuranteAEspera() {
        repo.criar("dono@loja.com", "senha-forte", "senha-forte")
        repeat(4) { repo.verificar("errada") }
        assertEquals(ResultadoLogin.Espera(30), repo.verificar("errada"))
        assertTrue(repo.verificar("senha-forte") is ResultadoLogin.Espera)
        t += 31_000
        assertEquals(ResultadoLogin.Sucesso, repo.verificar("senha-forte"))
        assertEquals(ResultadoLogin.Incorreta(4), repo.verificar("errada")) // contador zerou
    }
}
