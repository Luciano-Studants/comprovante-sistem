package br.com.comprovantesistem.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Identificador estável deste aparelho, gravado nos registros criados aqui (usado na sincronização). */
@Singleton
class DispositivoInfo @Inject constructor(@ApplicationContext context: Context) {
    val id: String = run {
        val prefs = context.getSharedPreferences("dispositivo", Context.MODE_PRIVATE)
        prefs.getString("id", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("id", it).apply() }
    }
}
