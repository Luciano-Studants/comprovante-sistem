package br.com.comprovantesistem

import android.app.Application
import br.com.comprovantesistem.data.backup.RestauradorBackup
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ComprovanteApp : Application() {
    override fun onCreate() {
        // Se uma restauração de backup foi confirmada, os arquivos são trocados antes de o banco existir.
        RestauradorBackup.aplicarSePendente(this)
        super.onCreate()
    }
}
