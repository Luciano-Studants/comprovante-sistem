package br.com.comprovantesistem.ui.atualizacao

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.atualizacao.AtualizadorApp
import br.com.comprovantesistem.data.atualizacao.ResultadoDownload
import br.com.comprovantesistem.data.atualizacao.ResultadoVerificacao
import br.com.comprovantesistem.domain.atualizacao.InfoAtualizacao
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoAtualizacao(
    val versaoAtual: String,
    val verificando: Boolean = false,
    val info: InfoAtualizacao? = null,
    val baixando: Boolean = false,
    val progresso: Float = 0f,
    val apk: File? = null,
    val mensagem: String? = null,
)

@HiltViewModel
class AtualizacaoViewModel @Inject constructor(private val atualizador: AtualizadorApp) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoAtualizacao(atualizador.versaoAtual()))
    val estado: StateFlow<EstadoAtualizacao> = _estado.asStateFlow()

    fun verificar() {
        if (_estado.value.verificando || _estado.value.baixando) return
        _estado.update { it.copy(verificando = true, mensagem = null, info = null, apk = null) }
        viewModelScope.launch {
            when (val r = atualizador.verificar()) {
                is ResultadoVerificacao.Disponivel -> _estado.update { it.copy(verificando = false, info = r.info) }
                ResultadoVerificacao.EmDia -> _estado.update { it.copy(verificando = false, mensagem = "O app está atualizado.") }
                is ResultadoVerificacao.Falha -> _estado.update { it.copy(verificando = false, mensagem = r.mensagem) }
            }
        }
    }

    fun baixar() {
        val info = _estado.value.info ?: return
        if (_estado.value.baixando) return
        _estado.update { it.copy(baixando = true, progresso = 0f, mensagem = null) }
        viewModelScope.launch {
            when (val r = atualizador.baixar(info) { p -> _estado.update { it.copy(progresso = p) } }) {
                is ResultadoDownload.Pronto -> _estado.update {
                    it.copy(baixando = false, apk = r.arquivo, mensagem = "Download conferido (SHA-256). Pronto para instalar.")
                }
                is ResultadoDownload.Falha -> _estado.update { it.copy(baixando = false, mensagem = r.mensagem) }
            }
        }
    }

    /** Intent de instalação, ou a da tela de permissão se o Android ainda não liberou este app. */
    fun intentInstalacao(): Intent? {
        val apk = _estado.value.apk ?: return null
        return atualizador.intentPermissao() ?: atualizador.intentInstalar(apk)
    }
}
