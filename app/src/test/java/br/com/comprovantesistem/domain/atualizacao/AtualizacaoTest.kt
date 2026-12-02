package br.com.comprovantesistem.domain.atualizacao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AtualizacaoTest {
    private val base = "https://github.com/${Atualizacao.REPO}/releases/download/v0.2.0/"

    private fun release(
        tag: String = "v0.2.0",
        assets: List<AssetGitHub> = listOf(
            AssetGitHub("ComprovanteSistem-v0.2.0.apk", base + "ComprovanteSistem-v0.2.0.apk", 1000),
            AssetGitHub("ComprovanteSistem-v0.2.0.apk.sha256", base + "ComprovanteSistem-v0.2.0.apk.sha256", 90),
        ),
        draft: Boolean = false,
        prerelease: Boolean = false,
    ) = ReleaseGitHub(tag, "x", "Notas da versão", draft, prerelease, assets)

    @Test
    fun comparaVersoes() {
        assertTrue(Versao.maisNova("v0.2.0", "0.1.9"))
        assertTrue(Versao.maisNova("1.0", "0.9.9"))
        assertTrue(Versao.maisNova("0.10.0", "0.9.0"))
        assertFalse(Versao.maisNova("0.2.0", "0.2.0"))
        assertFalse(Versao.maisNova("0.1.0", "0.2.0"))
        assertFalse(Versao.maisNova("lixo", "0.2.0"))
        assertFalse(Versao.maisNova("0.3.0", "lixo"))
    }

    @Test
    fun ofereceSoVersaoMaisNovaComApkEHash() {
        assertNotNull(Atualizacao.escolher(release(), "0.1.0"))
        assertNull(Atualizacao.escolher(release(), "0.2.0"))
        assertNull(Atualizacao.escolher(release(draft = true), "0.1.0"))
        assertNull(Atualizacao.escolher(release(prerelease = true), "0.1.0"))
        assertNull(Atualizacao.escolher(release(assets = release().assets.take(1)), "0.1.0")) // sem .sha256
    }

    @Test
    fun recusaArquivosDeForaDoRepositorio() {
        val fora = release().assets.map { it.copy(url = "https://exemplo.com/" + it.name) }
        assertNull(Atualizacao.escolher(release(assets = fora), "0.1.0"))
    }

    @Test
    fun leJsonDoGitHubIgnorandoCamposExtras() {
        val json = """{"tag_name":"v0.3.0","name":"n","body":"- novidade","draft":false,"prerelease":false,"id":1,
            "assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk","size":5,"outro":1}]}"""
        val r = Atualizacao.lerRelease(json)
        assertEquals("v0.3.0", r.tag)
        assertEquals(1, r.assets.size)
    }

    @Test
    fun leSha256NoFormatoDoSha256sum() {
        val h = "a".repeat(64)
        assertEquals(h, Atualizacao.lerSha256("$h  ComprovanteSistem-v0.2.0.apk\n"))
        assertEquals(h, Atualizacao.lerSha256(h.uppercase()))
        assertNull(Atualizacao.lerSha256("<html>erro</html>"))
        assertNull(Atualizacao.lerSha256(""))
    }
}
