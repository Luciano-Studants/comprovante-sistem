package br.com.comprovantesistem.data.backup

import android.content.Context
import br.com.comprovantesistem.data.local.AppDatabase
import java.io.File

/**
 * Troca os arquivos do banco por os do backup. Roda no início do processo (ComprovanteApp), antes de qualquer
 * acesso ao banco, por isso não depende de Hilt nem do Room.
 */
object RestauradorBackup {
    const val PRONTO = "PRONTO"

    fun pastaPendente(contexto: Context) = File(contexto.filesDir, "restauracao_pendente")

    fun aplicarSePendente(contexto: Context) {
        val pasta = pastaPendente(contexto)
        if (!File(pasta, PRONTO).exists()) {
            if (pasta.exists()) pasta.deleteRecursively() // restauração não confirmada: descarta
            return
        }
        runCatching {
            val novo = File(pasta, BackupRepository.BANCO)
            val destino = contexto.getDatabasePath(AppDatabase.NOME)
            // cópia de segurança dos dados de antes, caso a pessoa precise voltar atrás
            if (destino.exists()) destino.copyTo(File(contexto.filesDir, "banco_antes_da_restauracao.db"), overwrite = true)
            listOf("", "-wal", "-shm", "-journal").forEach { sufixo -> File(destino.path + sufixo).delete() }
            destino.parentFile?.mkdirs()
            novo.copyTo(destino, overwrite = true)

            // depois de restaurar, a próxima sincronização relê tudo da nuvem
            contexto.getSharedPreferences("nuvem", Context.MODE_PRIVATE).edit().remove("cursor").apply()

            val logoDestino = File(contexto.filesDir, "logo_comprovante.png")
            val logo = File(pasta, BackupRepository.LOGO)
            if (logo.exists()) logo.copyTo(logoDestino, overwrite = true) else logoDestino.delete()
            val cor = File(pasta, BackupRepository.COR)
            if (cor.exists()) {
                contexto.getSharedPreferences("caderneta_prefs", Context.MODE_PRIVATE)
                    .edit().putString("comprovante_cor", cor.readText()).apply()
            }
        }
        pasta.deleteRecursively()
    }
}
