package br.com.comprovantesistem.comprovante

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import br.com.comprovantesistem.domain.comprovante.ComprovanteDados
import br.com.comprovantesistem.domain.comprovante.TipoDocumento
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class FormatoArquivo(val extensao: String, val mime: String) {
    PNG("png", "image/png"),
    PDF("pdf", "application/pdf"),
}

/** Gera os arquivos do comprovante no cache e os entrega ao app de destino escolhido pelo proprietário. */
@Singleton
class ComprovanteArquivos @Inject constructor(
    @ApplicationContext private val context: Context,
    private val personalizacao: br.com.comprovantesistem.data.PersonalizacaoComprovante,
) {
    private val renderer = ComprovanteRenderer()

    fun nomeArquivo(d: ComprovanteDados, formato: FormatoArquivo): String {
        val tipo = if (d.tipo == TipoDocumento.PAGAMENTO) "pagamento" else "venda"
        val numero = d.vendaNumero.replace(Regex("[^A-Za-z0-9-]"), "_")
        return "comprovante_${tipo}_${numero}_v${d.versaoDocumento}.${formato.extensao}"
    }

    fun bytes(d: ComprovanteDados, formato: FormatoArquivo): ByteArray {
        val estilo = personalizacao.estilo()
        return when (formato) {
            FormatoArquivo.PNG -> renderer.png(d, estilo)
            FormatoArquivo.PDF -> renderer.pdf(d, estilo)
        }
    }

    fun intentCompartilhar(d: ComprovanteDados, formato: FormatoArquivo): Intent {
        val dir = File(context.cacheDir, "comprovantes").apply { mkdirs() }
        val arquivo = File(dir, nomeArquivo(d, formato))
        arquivo.writeBytes(bytes(d, formato))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = formato.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(arquivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(envio, "Compartilhar comprovante").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    /** Abre direto o WhatsApp com o comprovante anexado (para o número do cliente, se houver). */
    fun intentWhatsApp(d: ComprovanteDados, formato: FormatoArquivo, telefoneE164: String?): Intent {
        val dir = File(context.cacheDir, "comprovantes").apply { mkdirs() }
        val arquivo = File(dir, nomeArquivo(d, formato))
        arquivo.writeBytes(bytes(d, formato))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", arquivo)
        return Intent(Intent.ACTION_SEND).apply {
            type = formato.mime
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_STREAM, uri)
            val digitos = telefoneE164?.filter { it.isDigit() }.orEmpty()
            if (digitos.length >= 12) putExtra("jid", "$digitos@s.whatsapp.net")
            clipData = ClipData.newRawUri(arquivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun salvar(d: ComprovanteDados, formato: FormatoArquivo, destino: android.net.Uri): Boolean = runCatching {
        context.contentResolver.openOutputStream(destino)?.use { it.write(bytes(d, formato)) } != null
    }.getOrDefault(false)
}
