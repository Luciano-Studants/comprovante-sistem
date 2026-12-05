package br.com.comprovantesistem.ui.nuvem

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.nuvem.ClienteSupabase
import br.com.comprovantesistem.data.nuvem.DadosSessao
import br.com.comprovantesistem.data.nuvem.ErroNuvem
import br.com.comprovantesistem.data.nuvem.ResultadoConta
import br.com.comprovantesistem.data.nuvem.SessaoNuvem
import br.com.comprovantesistem.data.nuvem.SincronizadorNuvem
import br.com.comprovantesistem.data.repository.AcessoRepository
import br.com.comprovantesistem.domain.nuvem.RegrasNuvem
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ModoConta { ENTRAR, CRIAR, PEDIR_CODIGO, DIGITAR_CODIGO }

data class EstadoConta(
    val modo: ModoConta = ModoConta.ENTRAR,
    val ocupado: Boolean = false,
    val erro: String? = null,
    val info: String? = null,
)

@HiltViewModel
class NuvemViewModel @Inject constructor(
    private val nuvem: ClienteSupabase,
    private val sessao: SessaoNuvem,
    private val sincronizador: SincronizadorNuvem,
    private val acesso: AcessoRepository,
) : ViewModel() {
    val configurada: Boolean get() = nuvem.configurado
    val conectado: StateFlow<Boolean> = sessao.conectado
    val email: StateFlow<String?> = sessao.email
    val sync: StateFlow<br.com.comprovantesistem.data.nuvem.EstadoSincronizacao> = sincronizador.estado

    private val _conta = MutableStateFlow(EstadoConta())
    val conta: StateFlow<EstadoConta> = _conta.asStateFlow()

    fun mudarModo(m: ModoConta) = _conta.update { EstadoConta(modo = m) }

    private fun executar(aoSucesso: () -> Unit, bloco: suspend () -> Unit) {
        _conta.update { it.copy(ocupado = true, erro = null, info = null) }
        viewModelScope.launch {
            try {
                bloco()
                _conta.update { it.copy(ocupado = false) }
                aoSucesso()
            } catch (e: ErroNuvem) {
                _conta.update { it.copy(ocupado = false, erro = e.message) }
            } catch (e: IOException) {
                _conta.update { it.copy(ocupado = false, erro = "Sem internet. Para entrar pela primeira vez é preciso estar conectada.") }
            } catch (e: Exception) {
                _conta.update { it.copy(ocupado = false, erro = "Não consegui falar com a nuvem. Confira a conexão e tente de novo.") }
            }
        }
    }

    private fun conectar(s: DadosSessao, senha: String) {
        sessao.salvar(s)
        acesso.definirDaNuvem(s.email, senha)
        viewModelScope.launch { sincronizador.sincronizar() }
    }

    fun entrar(email: String, senha: String, aoSucesso: () -> Unit) {
        RegrasNuvem.erroCadastro(email, "12345678")?.let { return _conta.update { c -> c.copy(erro = it) } }
        if (senha.isEmpty()) return _conta.update { it.copy(erro = "Digite a senha.") }
        executar(aoSucesso) { conectar(nuvem.entrar(email, senha), senha) }
    }

    fun criar(email: String, senha: String, confirmacao: String, aoSucesso: () -> Unit) {
        RegrasNuvem.erroCadastro(email, senha)?.let { return _conta.update { c -> c.copy(erro = it) } }
        if (senha != confirmacao) return _conta.update { it.copy(erro = "As senhas não são iguais.") }
        var entrou = false
        executar({ if (entrou) aoSucesso() }) {
            when (val r = nuvem.criarConta(email, senha)) {
                is ResultadoConta.Entrou -> { conectar(r.sessao, senha); entrou = true }
                ResultadoConta.ConfirmarEmail -> _conta.update {
                    it.copy(modo = ModoConta.ENTRAR, info = "Conta criada. Abra o link que enviamos para o seu e-mail e depois toque em Entrar.")
                }
            }
        }
    }

    fun pedirCodigo(email: String) {
        RegrasNuvem.erroCadastro(email, "12345678")?.let { return _conta.update { c -> c.copy(erro = it) } }
        executar({}) {
            nuvem.pedirCodigoDeRecuperacao(email)
            _conta.update { it.copy(modo = ModoConta.DIGITAR_CODIGO, info = "Enviamos um código para $email. Digite-o abaixo com a nova senha.") }
        }
    }

    fun redefinir(email: String, codigo: String, nova: String, aoSucesso: () -> Unit) {
        RegrasNuvem.erroCadastro(email, nova)?.let { return _conta.update { c -> c.copy(erro = it) } }
        if (codigo.isBlank()) return _conta.update { it.copy(erro = "Digite o código que chegou por e-mail.") }
        executar(aoSucesso) {
            val s = nuvem.confirmarCodigo(email, codigo)
            nuvem.trocarSenha(s.acesso, nova)
            conectar(s, nova)
        }
    }

    fun sair() {
        sessao.sair()
        _conta.value = EstadoConta()
    }

    fun sincronizarAgora() {
        viewModelScope.launch {
            sincronizador.sincronizar()
            // sessão vencida: sai do estado conectado para pedir novo login
        }
    }
}
