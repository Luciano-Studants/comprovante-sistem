package br.com.comprovantesistem.ui.acesso

import androidx.lifecycle.ViewModel
import br.com.comprovantesistem.data.repository.AcessoRepository
import br.com.comprovantesistem.data.repository.ResultadoCriarAcesso
import br.com.comprovantesistem.data.repository.ResultadoLogin
import br.com.comprovantesistem.domain.seguranca.PoliticaAcesso
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class FaseAcesso { CRIAR, BLOQUEADO, LIBERADO }

data class EstadoAcesso(
    val fase: FaseAcesso,
    val email: String? = null,
    val erros: Map<String, String> = emptyMap(),
    val aviso: String? = null,
)

/** Estado de sessão do app inteiro (escopo da Activity): só fica LIBERADO após senha correta. */
@HiltViewModel
class AcessoViewModel @Inject constructor(private val repo: AcessoRepository) : ViewModel() {
    private val _estado = MutableStateFlow(
        EstadoAcesso(if (repo.configurado()) FaseAcesso.BLOQUEADO else FaseAcesso.CRIAR, repo.email()),
    )
    val estado: StateFlow<EstadoAcesso> = _estado.asStateFlow()

    private var saiuEm: Long? = null

    fun criar(email: String, senha: String, confirmacao: String) {
        when (val r = repo.criar(email, senha, confirmacao)) {
            ResultadoCriarAcesso.Sucesso -> _estado.value = EstadoAcesso(FaseAcesso.LIBERADO, repo.email())
            is ResultadoCriarAcesso.Invalido -> _estado.update { it.copy(erros = r.erros) }
        }
    }

    /** Depois de entrar na conta da nuvem (o acesso local já foi alinhado): libera o app. */
    fun liberar() {
        _estado.value = EstadoAcesso(FaseAcesso.LIBERADO, repo.email())
    }

    fun entrar(senha: String) {
        when (val r = repo.verificar(senha)) {
            ResultadoLogin.Sucesso -> _estado.value = EstadoAcesso(FaseAcesso.LIBERADO, repo.email())
            is ResultadoLogin.Incorreta -> _estado.update {
                it.copy(aviso = "Senha incorreta. Restam ${r.tentativasAntesDaEspera} tentativa(s) antes de uma espera.")
            }
            is ResultadoLogin.Espera -> _estado.update { it.copy(aviso = "Muitas tentativas. Aguarde ${r.segundos}s e tente de novo.") }
            ResultadoLogin.NaoConfigurado -> _estado.value = EstadoAcesso(FaseAcesso.CRIAR)
        }
    }

    fun bloquear() {
        if (_estado.value.fase == FaseAcesso.LIBERADO) _estado.value = EstadoAcesso(FaseAcesso.BLOQUEADO, repo.email())
    }

    /** Chamado quando o app sai da tela (Activity.onStop). */
    fun registrarSaida(agora: Long = System.currentTimeMillis()) {
        saiuEm = agora
    }

    /** Chamado quando o app volta à tela (Activity.onStart): bloqueia se ficou fora por muito tempo. */
    fun verificarInatividade(agora: Long = System.currentTimeMillis()) {
        val saiu = saiuEm ?: return
        saiuEm = null
        if (PoliticaAcesso.bloquearPorInatividade(saiu, agora)) bloquear()
    }
}
