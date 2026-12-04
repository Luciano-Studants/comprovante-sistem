package br.com.comprovantesistem.ui.preferencias

import androidx.lifecycle.ViewModel
import br.com.comprovantesistem.data.PreferenciasApp
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

@HiltViewModel
class PreferenciasViewModel @Inject constructor(private val prefs: PreferenciasApp) : ViewModel() {
    val tamanhoLetra: StateFlow<Int> = prefs.tamanhoLetra
    val modoTema: StateFlow<Int> = prefs.modoTema
    fun definirModoTema(modo: Int) = prefs.definirModoTema(modo)
    fun definirTamanhoLetra(nivel: Int) = prefs.definirTamanhoLetra(nivel)
}
