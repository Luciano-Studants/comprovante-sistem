package br.com.comprovantesistem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import br.com.comprovantesistem.ui.tema.CadernetaTema
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.ui.acesso.AcessoScreen
import br.com.comprovantesistem.ui.acesso.AcessoViewModel
import br.com.comprovantesistem.ui.acesso.FaseAcesso
import br.com.comprovantesistem.ui.navegacao.AppNavigation
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val acesso: AcessoViewModel by viewModels()

    @javax.inject.Inject lateinit var preferencias: br.com.comprovantesistem.data.PreferenciasApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val tamanho by preferencias.tamanhoLetra.collectAsStateWithLifecycle()
            val primeiroUso by preferencias.primeiroUsoConcluido.collectAsStateWithLifecycle()
            val modoTema by preferencias.modoTema.collectAsStateWithLifecycle()
            val escuro = when (modoTema) {
                1 -> false
                2 -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            CadernetaTema(escalaFonte = br.com.comprovantesistem.data.PreferenciasApp.escala(tamanho), escuro = escuro) {
                if (!primeiroUso) {
                    br.com.comprovantesistem.ui.primeirouso.PrimeiroUsoScreen(onConcluir = preferencias::concluirPrimeiroUso)
                    return@CadernetaTema
                }
                if (!ConfiguracaoApp.LOGIN_LOCAL) {
                    AppNavigation()
                    return@CadernetaTema
                }
                val estado by acesso.estado.collectAsStateWithLifecycle()
                if (estado.fase == FaseAcesso.LIBERADO) {
                    AppNavigation(onBloquear = acesso::bloquear)
                } else {
                    AcessoScreen(estado, acesso)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (ConfiguracaoApp.LOGIN_LOCAL) acesso.verificarInatividade()
    }

    override fun onStop() {
        super.onStop()
        if (ConfiguracaoApp.LOGIN_LOCAL) acesso.registrarSaida()
    }
}
