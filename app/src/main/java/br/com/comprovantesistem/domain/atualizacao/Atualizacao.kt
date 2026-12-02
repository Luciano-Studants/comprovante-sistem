package br.com.comprovantesistem.domain.atualizacao

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class AssetGitHub(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
)

@Serializable
data class ReleaseGitHub(
    @SerialName("tag_name") val tag: String,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<AssetGitHub> = emptyList(),
)

data class InfoAtualizacao(
    val versao: String,
    val notas: String,
    val apkUrl: String,
    val apkNome: String,
    val apkTamanho: Long,
    val sha256Url: String,
)

/** Versão no formato 1.2.3 (com ou sem "v"); sufixos como -beta são ignorados na comparação. */
object Versao {
    fun partes(texto: String): List<Int>? {
        val limpo = texto.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        if (limpo.isEmpty()) return null
        val nums = limpo.split('.').map { it.toIntOrNull() ?: return null }
        return nums
    }

    /** true se [candidata] é estritamente maior que [atual]; versão ilegível nunca conta como mais nova. */
    fun maisNova(candidata: String, atual: String): Boolean {
        val c = partes(candidata) ?: return false
        val a = partes(atual) ?: return false
        val n = maxOf(c.size, a.size)
        for (i in 0 until n) {
            val x = c.getOrElse(i) { 0 }
            val y = a.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}

object Atualizacao {
    private val json = Json { ignoreUnknownKeys = true }
    const val REPO = "Luciano-Studants/comprovante-sistem"
    const val URL_ULTIMO_RELEASE = "https://api.github.com/repos/$REPO/releases/latest"
    private const val PREFIXO_DOWNLOAD = "https://github.com/$REPO/releases/download/"

    fun lerRelease(texto: String): ReleaseGitHub = json.decodeFromString(ReleaseGitHub.serializer(), texto)

    /**
     * Decide se há atualização. Exige APK e arquivo .sha256 no Release, hospedados neste repositório;
     * sem o hash, a atualização não é oferecida (não instalamos arquivo que não dá para conferir).
     */
    fun escolher(release: ReleaseGitHub, versaoAtual: String): InfoAtualizacao? {
        if (release.draft || release.prerelease) return null
        if (!Versao.maisNova(release.tag, versaoAtual)) return null
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && it.url.startsWith(PREFIXO_DOWNLOAD) }
            ?: return null
        val sha = release.assets.firstOrNull { it.name == apk.name + ".sha256" && it.url.startsWith(PREFIXO_DOWNLOAD) }
            ?: return null
        return InfoAtualizacao(
            versao = release.tag.removePrefix("v"),
            notas = release.body?.trim().orEmpty().ifEmpty { "Sem notas desta versão." },
            apkUrl = apk.url,
            apkNome = apk.name,
            apkTamanho = apk.size,
            sha256Url = sha.url,
        )
    }

    /** Extrai o hash de um arquivo no formato do sha256sum ("<hash>  <arquivo>"). */
    fun lerSha256(conteudo: String): String? =
        conteudo.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { Regex("[0-9a-f]{64}").matches(it) }
}
