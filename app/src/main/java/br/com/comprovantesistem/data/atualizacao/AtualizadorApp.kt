package br.com.comprovantesistem.data.atualizacao

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import br.com.comprovantesistem.domain.atualizacao.Atualizacao
import br.com.comprovantesistem.domain.atualizacao.InfoAtualizacao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Resposta HTTP que não é de sucesso. */
class ErroHttp(val codigo: Int) : java.io.IOException("HTTP $codigo")

sealed interface ResultadoVerificacao {
    data class Disponivel(val info: InfoAtualizacao) : ResultadoVerificacao
    data object EmDia : ResultadoVerificacao
    data class Falha(val mensagem: String) : ResultadoVerificacao
}

sealed interface ResultadoDownload {
    data class Pronto(val arquivo: File) : ResultadoDownload
    data class Falha(val mensagem: String) : ResultadoDownload
}

/** Consulta o último Release no GitHub, baixa o APK, confere o SHA-256 e entrega ao instalador do Android. */
@Singleton
class AtualizadorApp @Inject constructor(@ApplicationContext private val context: Context) {

    fun versaoAtual(): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "0.0.0"

    suspend fun verificar(): ResultadoVerificacao = withContext(Dispatchers.IO) {
        try {
            val texto = baixarTexto(Atualizacao.URL_ULTIMO_RELEASE, "application/vnd.github+json")
            val info = Atualizacao.escolher(Atualizacao.lerRelease(texto), versaoAtual())
            if (info != null) ResultadoVerificacao.Disponivel(info) else ResultadoVerificacao.EmDia
        } catch (e: ErroHttp) {
            ResultadoVerificacao.Falha(
                when (e.codigo) {
                    404 -> "Ainda não há nenhuma versão publicada para atualizar. Quando uma nova versão for publicada, ela aparece aqui."
                    403, 429 -> "O GitHub limitou as consultas por alguns minutos. Tente de novo daqui a pouco."
                    else -> "O servidor respondeu com erro (${e.codigo}). Tente de novo mais tarde."
                },
            )
        } catch (e: java.io.IOException) {
            ResultadoVerificacao.Falha("Sem conexão com a internet. Confira o Wi-Fi ou os dados móveis e tente novamente.")
        } catch (e: Exception) {
            ResultadoVerificacao.Falha("A versão publicada veio em um formato que o app não entendeu. Avise o suporte.")
        }
    }

    suspend fun baixar(info: InfoAtualizacao, progresso: (Float) -> Unit): ResultadoDownload = withContext(Dispatchers.IO) {
        try {
            val esperado = Atualizacao.lerSha256(baixarTexto(info.sha256Url, "*/*"))
                ?: return@withContext ResultadoDownload.Falha("Arquivo de verificação (SHA-256) inválido; atualização não instalada.")
            val dir = File(context.cacheDir, "atualizacoes").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val destino = File(dir, "atualizacao.apk")
            val md = MessageDigest.getInstance("SHA-256")
            val conexao = abrir(info.apkUrl, "application/octet-stream")
            val total = conexao.contentLengthLong.takeIf { it > 0 } ?: info.apkTamanho
            var lidos = 0L
            conexao.inputStream.use { entrada ->
                destino.outputStream().use { saida ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = entrada.read(buf)
                        if (n < 0) break
                        saida.write(buf, 0, n)
                        md.update(buf, 0, n)
                        lidos += n
                        if (total > 0) progresso((lidos.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
            val obtido = md.digest().joinToString("") { "%02x".format(it) }
            if (obtido != esperado) {
                destino.delete()
                return@withContext ResultadoDownload.Falha("O arquivo baixado não confere com o SHA-256 publicado. Nada foi instalado.")
            }
            ResultadoDownload.Pronto(destino)
        } catch (e: Exception) {
            ResultadoDownload.Falha("Falha no download. Tente novamente com boa conexão.")
        }
    }

    /** Se o Android ainda não permite instalar por este app, devolve a Intent da tela de permissão. */
    fun intentPermissao(): Intent? =
        if (context.packageManager.canRequestPackageInstalls()) null
        else Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    fun intentInstalar(apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun abrir(url: String, aceita: String): HttpURLConnection {
        require(url.startsWith("https://")) { "Somente HTTPS" }
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", aceita)
            setRequestProperty("User-Agent", "ComprovanteSistem")
            if (responseCode !in 200..299) throw ErroHttp(responseCode)
        }
    }

    private fun baixarTexto(url: String, aceita: String): String =
        abrir(url, aceita).inputStream.bufferedReader().use { it.readText() }
}
