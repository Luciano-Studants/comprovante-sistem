package br.com.comprovantesistem.domain.backup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegrasBackupTest {
    private val m = ManifestoBackup(1, 5, "2026-12-04T10:00:00Z", 12, 7)

    @Test fun manifestoVaiEVolta() {
        assertEquals(m, RegrasBackup.lerManifesto(m.paraTexto()))
    }

    @Test fun textoQueNaoEDaCadernetaEhRecusado() {
        assertNull(RegrasBackup.lerManifesto("app=outro\nformato=1"))
        assertNull(RegrasBackup.lerManifesto(null))
        assertNull(RegrasBackup.lerManifesto("lixo"))
    }

    @Test fun validacao() {
        assertTrue(RegrasBackup.validar(m, 5, 5) is ResultadoValidacao.Ok)
        assertTrue(RegrasBackup.validar(m, 6, 5) is ResultadoValidacao.Ok) // backup antigo: o app migra
        assertTrue(RegrasBackup.validar(m, 4, 5) is ResultadoValidacao.Invalido) // mais novo que o app
        assertTrue(RegrasBackup.validar(null, 5, 5) is ResultadoValidacao.Invalido)
        assertTrue(RegrasBackup.validar(m, 5, null) is ResultadoValidacao.Invalido)
        assertTrue(RegrasBackup.validar(m, 5, 4) is ResultadoValidacao.Invalido) // não confere
        assertTrue(RegrasBackup.validar(m.copy(formato = 2), 5, 5) is ResultadoValidacao.Invalido)
    }

    @Test fun lembrete() {
        val hoje = LocalDate.of(2026, 12, 20)
        assertFalse(RegrasBackup.precisaLembrar(null, hoje, temDados = false))
        assertTrue(RegrasBackup.precisaLembrar(null, hoje, temDados = true))
        assertFalse(RegrasBackup.precisaLembrar("2026-12-05", hoje, true)) // 15 dias
        assertTrue(RegrasBackup.precisaLembrar("2026-12-04", hoje, true)) // 16 dias
    }

    @Test fun nomeDoArquivo() {
        assertEquals("caderneta_backup_2026-12-04.cdb", RegrasBackup.nomeArquivo(LocalDate.of(2026, 12, 4)))
    }
}
