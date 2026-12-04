package br.com.comprovantesistem.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Preferências simples do app (tamanho da letra, primeiro uso). Ficam só neste aparelho. */
@Singleton
class PreferenciasApp @Inject constructor(@ApplicationContext contexto: Context) {
    private val prefs = contexto.getSharedPreferences("caderneta_prefs", Context.MODE_PRIVATE)

    private val _tamanhoLetra = MutableStateFlow(prefs.getInt(CHAVE_LETRA, 0).coerceIn(0, 2))
    /** 0 = Normal, 1 = Grande, 2 = Muito grande. */
    val tamanhoLetra: StateFlow<Int> = _tamanhoLetra.asStateFlow()

    private val _primeiroUsoConcluido = MutableStateFlow(prefs.getBoolean(CHAVE_PRIMEIRO_USO, false))
    val primeiroUsoConcluido: StateFlow<Boolean> = _primeiroUsoConcluido.asStateFlow()

    private val _modoTema = MutableStateFlow(prefs.getInt(CHAVE_TEMA, 0).coerceIn(0, 2))
    /** 0 = igual ao celular, 1 = claro, 2 = escuro. */
    val modoTema: StateFlow<Int> = _modoTema.asStateFlow()

    private val _ultimoBackup = MutableStateFlow(prefs.getString(CHAVE_BACKUP, null))
    /** Data (AAAA-MM-DD) do último backup feito neste aparelho. */
    val ultimoBackup: StateFlow<String?> = _ultimoBackup.asStateFlow()

    fun registrarBackup(dataIso: String) {
        prefs.edit().putString(CHAVE_BACKUP, dataIso).apply()
        _ultimoBackup.value = dataIso
    }

    fun definirModoTema(modo: Int) {
        val m = modo.coerceIn(0, 2)
        prefs.edit().putInt(CHAVE_TEMA, m).apply()
        _modoTema.value = m
    }

    fun definirTamanhoLetra(nivel: Int) {
        val n = nivel.coerceIn(0, 2)
        prefs.edit().putInt(CHAVE_LETRA, n).apply()
        _tamanhoLetra.value = n
    }

    fun concluirPrimeiroUso() {
        prefs.edit().putBoolean(CHAVE_PRIMEIRO_USO, true).apply()
        _primeiroUsoConcluido.value = true
    }

    companion object {
        private const val CHAVE_LETRA = "tamanho_letra"
        private const val CHAVE_BACKUP = "ultimo_backup"
        private const val CHAVE_TEMA = "modo_tema"
        private const val CHAVE_PRIMEIRO_USO = "primeiro_uso_concluido"

        val ROTULOS_TEMA = listOf("Igual ao celular", "Claro", "Escuro")

        val ROTULOS = listOf("Normal", "Grande", "Muito grande")

        fun escala(nivel: Int): Float = when (nivel) {
            1 -> 1.15f
            2 -> 1.3f
            else -> 1f
        }
    }
}
