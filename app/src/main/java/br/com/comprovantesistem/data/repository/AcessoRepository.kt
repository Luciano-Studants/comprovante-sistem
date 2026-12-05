package br.com.comprovantesistem.data.repository

import android.content.Context
import android.util.Base64
import br.com.comprovantesistem.domain.seguranca.PoliticaAcesso
import br.com.comprovantesistem.domain.seguranca.SenhaHash
import br.com.comprovantesistem.domain.validacao.Email
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ResultadoCriarAcesso {
    data object Sucesso : ResultadoCriarAcesso
    data class Invalido(val erros: Map<String, String>) : ResultadoCriarAcesso
}

sealed interface ResultadoLogin {
    data object Sucesso : ResultadoLogin
    data class Incorreta(val tentativasAntesDaEspera: Int) : ResultadoLogin
    data class Espera(val segundos: Long) : ResultadoLogin
    data object NaoConfigurado : ResultadoLogin
}

/**
 * Acesso local da Fase 1 (DEC: login local; Supabase Auth só na Fase 2): e-mail + senha do proprietário,
 * guardados apenas como hash com sal neste aparelho.
 */
@Singleton
class AcessoRepository @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("acesso", Context.MODE_PRIVATE)

    /** Relógio substituível em testes. */
    internal var agora: () -> Long = System::currentTimeMillis

    fun configurado(): Boolean = prefs.getString("hash", null) != null

    fun email(): String? = prefs.getString("email", null)

    fun criar(email: String, senha: String, confirmacao: String): ResultadoCriarAcesso {
        if (configurado()) return ResultadoCriarAcesso.Invalido(mapOf("geral" to "O acesso já foi criado neste aparelho."))
        val erros = buildMap {
            if (!Email.valido(email)) put("email", "E-mail inválido.")
            PoliticaAcesso.erroSenha(senha, confirmacao)?.let { put("senha", it) }
        }
        if (erros.isNotEmpty()) return ResultadoCriarAcesso.Invalido(erros)
        val sal = SenhaHash.novoSal()
        prefs.edit()
            .putString("email", email.trim().lowercase())
            .putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(SenhaHash.hash(senha, sal), Base64.NO_WRAP))
            .putInt("falhas", 0)
            .putLong("espera_ate", 0)
            .apply()
        return ResultadoCriarAcesso.Sucesso
    }

    /** Grava (ou troca) o acesso local com o e-mail e a senha da conta na nuvem, para destravar também sem internet. */
    fun definirDaNuvem(email: String, senha: String) {
        val sal = SenhaHash.novoSal()
        prefs.edit()
            .putString("email", email.trim().lowercase())
            .putString("sal", Base64.encodeToString(sal, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(SenhaHash.hash(senha, sal), Base64.NO_WRAP))
            .putInt("falhas", 0)
            .putLong("espera_ate", 0)
            .apply()
    }

    fun verificar(senha: String): ResultadoLogin {
        val hashSalvo = prefs.getString("hash", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        val sal = prefs.getString("sal", null)?.let { Base64.decode(it, Base64.NO_WRAP) }
        if (hashSalvo == null || sal == null) return ResultadoLogin.NaoConfigurado

        val t = agora()
        val esperaAte = prefs.getLong("espera_ate", 0)
        if (esperaAte > t) return ResultadoLogin.Espera((esperaAte - t + 999) / 1000)

        if (SenhaHash.confere(senha, sal, hashSalvo)) {
            prefs.edit().putInt("falhas", 0).putLong("espera_ate", 0).apply()
            return ResultadoLogin.Sucesso
        }
        val falhas = prefs.getInt("falhas", 0) + 1
        val espera = PoliticaAcesso.esperaSegundos(falhas)
        prefs.edit().putInt("falhas", falhas).putLong("espera_ate", if (espera > 0) t + espera * 1000 else 0).apply()
        return if (espera > 0) ResultadoLogin.Espera(espera)
        else ResultadoLogin.Incorreta(PoliticaAcesso.FALHAS_ATE_ESPERA - falhas)
    }
}
