package br.com.comprovantesistem.data.repository

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Identificador estável deste aparelho, gravado nos registros criados aqui (usado na sincronização). */
@Singleton
class DispositivoInfo @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("dispositivo", Context.MODE_PRIVATE)

    val id: String = prefs.getString("id", null)
        ?: UUID.randomUUID().toString().also { prefs.edit().putString("id", it).apply() }

    /** Número provisório da venda, sequencial neste aparelho: ex. "A1B2-00001". O oficial vem na sincronização. */
    @Synchronized
    fun proximoNumeroVenda(): String {
        val proximo = prefs.getInt("seq_venda", 0) + 1
        prefs.edit().putInt("seq_venda", proximo).commit()
        return "${id.take(4).uppercase()}-${proximo.toString().padStart(5, '0')}"
    }
}
