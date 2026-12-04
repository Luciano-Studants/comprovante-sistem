package br.com.comprovantesistem.data.backup

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.core.content.FileProvider
import br.com.comprovantesistem.data.PersonalizacaoComprovante
import br.com.comprovantesistem.data.PreferenciasApp
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.backup.ManifestoBackup
import br.com.comprovantesistem.domain.backup.RegrasBackup
import br.com.comprovantesistem.domain.backup.ResultadoValidacao
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ResultadoPreparo {
    data class Pronto(val manifesto: ManifestoBackup) : ResultadoPreparo
    data class Erro(val motivo: String) : ResultadoPreparo
}

/**
 * Backup = um arquivo .cdb (zip) com o banco, a logo e a cor do comprovante.
 * Restaurar = preparar (ler e conferir) e depois confirmar; a troca dos arquivos acontece na próxima abertura do app,
 * antes de o banco ser aberto (veja [RestauradorBackup]).
 */
@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val contexto: Context,
    private val banco: AppDatabase,
    private val prefs: PreferenciasApp,
    private val personalizacao: PersonalizacaoComprovante,
) {
    private fun contar(tabela: String): Int =
        banco.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $tabela").use { if (it.moveToFirst()) it.getInt(0) else 0 }

    fun temDados(): Boolean = contar("venda") + contar("cliente") + contar("lancamento") > 0

    /** Gera o arquivo de backup no cache e devolve o arquivo. */
    fun criar(): File {
        // grava no arquivo principal tudo o que ainda está no diário (WAL) para a cópia ficar completa
        banco.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
        val manifesto = ManifestoBackup(
            formato = RegrasBackup.FORMATO,
            versaoBanco = AppDatabase.VERSAO,
            criadoEm = Instant.now().toString(),
            vendas = contar("venda"),
            clientes = contar("cliente"),
        )
        val dir = File(contexto.cacheDir, "comprovantes").apply { mkdirs() }
        val arquivo = File(dir, RegrasBackup.nomeArquivo(Datas.hoje()))
        ZipOutputStream(arquivo.outputStream().buffered()).use { zip ->
            fun entrada(nome: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(nome)); zip.write(bytes); zip.closeEntry()
            }
            entrada(MANIFESTO, manifesto.paraTexto().toByteArray())
            zip.putNextEntry(ZipEntry(BANCO))
            contexto.getDatabasePath(AppDatabase.NOME).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            File(contexto.filesDir, "logo_comprovante.png").takeIf { it.exists() }?.let { entrada(LOGO, it.readBytes()) }
            entrada(COR, personalizacao.cor.value.id.toByteArray())
        }
        prefs.registrarBackup(Datas.hoje().toString())
        return arquivo
    }

    fun intentCompartilhar(arquivo: File): Intent {
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.fileprovider", arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Backup da Caderneta")
            clipData = ClipData.newRawUri(arquivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(envio, "Guardar o backup").apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    /** Lê o arquivo escolhido, confere e deixa tudo separado, esperando a confirmação. */
    fun preparar(uri: Uri): ResultadoPreparo {
        val pasta = RestauradorBackup.pastaPendente(contexto)
        pasta.deleteRecursively()
        pasta.mkdirs()
        var manifestoTexto: String? = null
        var temBanco = false
        runCatching {
            contexto.contentResolver.openInputStream(uri)?.use { entrada ->
                ZipInputStream(entrada.buffered()).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        when (e.name) {
                            MANIFESTO -> manifestoTexto = zip.readBytes().toString(Charsets.UTF_8)
                            BANCO -> { File(pasta, BANCO).outputStream().use { zip.copyTo(it) }; temBanco = true }
                            LOGO -> File(pasta, LOGO).writeBytes(zip.readBytes())
                            COR -> File(pasta, COR).writeBytes(zip.readBytes())
                        }
                        e = zip.nextEntry
                    }
                }
            }
        }.onFailure { pasta.deleteRecursively(); return ResultadoPreparo.Erro("Não consegui ler esse arquivo. Ele é mesmo um backup da Caderneta?") }

        val manifesto = RegrasBackup.lerManifesto(manifestoTexto)
        val versaoNoArquivo = if (temBanco) versaoDoBanco(File(pasta, BANCO)) else null
        return when (val r = RegrasBackup.validar(manifesto, AppDatabase.VERSAO, versaoNoArquivo)) {
            is ResultadoValidacao.Ok -> ResultadoPreparo.Pronto(r.manifesto)
            is ResultadoValidacao.Invalido -> { pasta.deleteRecursively(); ResultadoPreparo.Erro(r.motivo) }
        }
    }

    private fun versaoDoBanco(arquivo: File): Int? = runCatching {
        SQLiteDatabase.openDatabase(arquivo.path, null, SQLiteDatabase.OPEN_READONLY).use { it.version }
    }.getOrNull()

    /** Marca a restauração para acontecer na próxima abertura do app. */
    fun confirmarRestauracao() {
        File(RestauradorBackup.pastaPendente(contexto), RestauradorBackup.PRONTO).writeText("ok")
    }

    fun cancelarRestauracao() {
        RestauradorBackup.pastaPendente(contexto).deleteRecursively()
    }

    companion object {
        const val MANIFESTO = "backup.properties"
        const val BANCO = "banco.db"
        const val LOGO = "logo.png"
        const val COR = "cor.txt"
    }
}
