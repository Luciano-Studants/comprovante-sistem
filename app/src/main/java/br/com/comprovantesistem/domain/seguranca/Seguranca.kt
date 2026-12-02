package br.com.comprovantesistem.domain.seguranca

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Hash de senha com PBKDF2-HMAC-SHA256 e sal aleatório; a senha nunca é guardada. */
object SenhaHash {
    const val ITERACOES = 120_000
    private const val BITS = 256

    fun novoSal(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(senha: String, sal: ByteArray, iteracoes: Int = ITERACOES): ByteArray {
        val spec = PBEKeySpec(senha.toCharArray(), sal, iteracoes, BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun confere(senha: String, sal: ByteArray, esperado: ByteArray, iteracoes: Int = ITERACOES): Boolean =
        MessageDigest.isEqual(hash(senha, sal, iteracoes), esperado)
}

object PoliticaAcesso {
    const val SENHA_MINIMA = 8
    const val LIMITE_INATIVIDADE_MS = 5 * 60_000L
    const val FALHAS_ATE_ESPERA = 5
    private const val ESPERA_BASE_S = 30L
    private const val ESPERA_MAXIMA_S = 15 * 60L

    fun erroSenha(senha: String, confirmacao: String): String? = when {
        senha.length < SENHA_MINIMA -> "A senha precisa ter ao menos $SENHA_MINIMA caracteres."
        senha != confirmacao -> "A confirmação não confere com a senha."
        else -> null
    }

    /** O app volta bloqueado se ficou fora de uso por mais que o limite (ou se o relógio andou para trás). */
    fun bloquearPorInatividade(saiuEmMs: Long, agoraMs: Long, limiteMs: Long = LIMITE_INATIVIDADE_MS): Boolean =
        agoraMs < saiuEmMs || agoraMs - saiuEmMs > limiteMs

    /** Segundos de espera exigidos após [falhasSeguidas] senhas erradas: 0 até o limite, depois dobra (30s, 60s, ...). */
    fun esperaSegundos(falhasSeguidas: Int): Long {
        if (falhasSeguidas < FALHAS_ATE_ESPERA) return 0
        val passos = (falhasSeguidas - FALHAS_ATE_ESPERA).coerceAtMost(6)
        return minOf(ESPERA_BASE_S shl passos, ESPERA_MAXIMA_S)
    }
}
