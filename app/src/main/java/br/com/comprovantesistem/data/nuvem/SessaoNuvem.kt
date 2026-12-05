package br.com.comprovantesistem.data.nuvem

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DadosSessao(val acesso: String, val renovacao: String, val expiraEm: Long, val usuarioId: String, val email: String)

/** Login da nuvem guardado no aparelho (área privada do app). Fica salvo até a pessoa sair da conta. */
@Singleton
class SessaoNuvem @Inject constructor(@ApplicationContext contexto: Context) {
    private val prefs = contexto.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)
    private val _conectado = MutableStateFlow(atual() != null)
    val conectado: StateFlow<Boolean> = _conectado.asStateFlow()
    private val _email = MutableStateFlow(prefs.getString("email", null))
    val email: StateFlow<String?> = _email.asStateFlow()

    fun atual(): DadosSessao? {
        val a = prefs.getString("acesso", null) ?: return null
        val r = prefs.getString("renovacao", null) ?: return null
        return DadosSessao(a, r, prefs.getLong("expira_em", 0), prefs.getString("usuario", "") ?: "", prefs.getString("email", "") ?: "")
    }

    fun salvar(s: DadosSessao) {
        prefs.edit().putString("acesso", s.acesso).putString("renovacao", s.renovacao).putLong("expira_em", s.expiraEm)
            .putString("usuario", s.usuarioId).putString("email", s.email).apply()
        _conectado.value = true
        _email.value = s.email
    }

    /** Sair da conta: apaga o login e a posição da sincronização; os dados do aparelho ficam. */
    fun sair() {
        prefs.edit().clear().apply()
        _conectado.value = false
        _email.value = null
    }

    var cursor: String?
        get() = prefs.getString("cursor", null)
        set(v) { prefs.edit().putString("cursor", v).apply() }

    var ultimaSincronizacao: Long
        get() = prefs.getLong("ultima", 0)
        set(v) { prefs.edit().putLong("ultima", v).apply() }

    companion object {
        const val ARQUIVO = "nuvem"
    }
}
