package br.com.comprovantesistem

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                if (!ConfiguracaoApp.LOGIN_LOCAL) {
                    AppNavigation()
                    return@MaterialTheme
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
