package br.com.comprovantesistem.data.nuvem

import br.com.comprovantesistem.BuildConfig
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** Erro já traduzido para a pessoa. [precisaEntrar] = o login da nuvem não vale mais. */
class ErroNuvem(mensagem: String, val precisaEntrar: Boolean = false) : Exception(mensagem)

class RespostaHttp(val codigo: Int, val corpo: String)

sealed interface ResultadoConta {
    data class Entrou(val sessao: DadosSessao) : ResultadoConta
    /** Conta criada, mas o Supabase exige confirmar o e-mail antes do primeiro login. */
    data object ConfirmarEmail : ResultadoConta
}

/** Conversa com o Supabase (login e dados) por HTTPS, sem biblioteca extra. */
@Singleton
open class ClienteSupabase @Inject constructor(private val sessao: SessaoNuvem) {
    val json = Json { ignoreUnknownKeys = true }
    val url: String = BuildConfig.SUPABASE_URL.trim().trimEnd('/')
    private val chave: String = BuildConfig.SUPABASE_ANON_KEY.trim()
    open val configurado: Boolean get() = url.startsWith("https://") && chave.isNotEmpty()

    open suspend fun chamar(
        metodo: String,
        caminho: String,
        corpo: String? = null,
        token: String? = null,
        extras: Map<String, String> = emptyMap(),
    ): RespostaHttp = withContext(Dispatchers.IO) {
        if (!configurado) throw ErroNuvem("A nuvem ainda não está configurada neste app.")
        val c = URL(url + caminho).openConnection() as HttpURLConnection
        try {
            c.requestMethod = metodo
            c.connectTimeout = 15_000
            c.readTimeout = 30_000
            c.setRequestProperty("apikey", chave)
            // Chaves novas (sb_publishable_...) não são JWT: vão só no cabeçalho apikey. Depois do login, vale o token da pessoa.
            if (token != null) c.setRequestProperty("Authorization", "Bearer $token")
            else if (!chave.startsWith("sb_")) c.setRequestProperty("Authorization", "Bearer $chave")
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Accept", "application/json")
            extras.forEach { (k, v) -> c.setRequestProperty(k, v) }
            if (corpo != null) {
                c.doOutput = true
                c.outputStream.use { it.write(corpo.toByteArray()) }
            }
            val codigo = c.responseCode
            val stream = if (codigo in 200..299) c.inputStream else c.errorStream
            RespostaHttp(codigo, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            c.disconnect()
        }
    }

    suspend fun criarConta(email: String, senha: String): ResultadoConta {
        val r = traduzir { chamar("POST", "/auth/v1/signup", corpoJson("email" to email.trim(), "password" to senha)) }
        val o = json.parseToJsonElement(r.corpo).jsonObject
        return if (o["access_token"] != null) ResultadoConta.Entrou(lerSessao(o, email)) else ResultadoConta.ConfirmarEmail
    }

    suspend fun entrar(email: String, senha: String): DadosSessao {
        val r = traduzir { chamar("POST", "/auth/v1/token?grant_type=password", corpoJson("email" to email.trim(), "password" to senha)) }
        return lerSessao(json.parseToJsonElement(r.corpo).jsonObject, email)
    }

    suspend fun pedirCodigoDeRecuperacao(email: String) {
        traduzir { chamar("POST", "/auth/v1/recover", corpoJson("email" to email.trim())) }
    }

    /** Confere o código de 6 dígitos recebido por e-mail e entra; em seguida a senha pode ser trocada. */
    suspend fun confirmarCodigo(email: String, codigo: String): DadosSessao {
        val r = traduzir { chamar("POST", "/auth/v1/verify", corpoJson("type" to "recovery", "email" to email.trim(), "token" to codigo.trim())) }
        return lerSessao(json.parseToJsonElement(r.corpo).jsonObject, email)
    }

    suspend fun trocarSenha(acesso: String, nova: String) {
        traduzir { chamar("PUT", "/auth/v1/user", corpoJson("password" to nova), token = acesso) }
    }

    /** Devolve um token de acesso válido, renovando se estiver perto de vencer. */
    suspend fun tokenValido(): DadosSessao {
        val s = sessao.atual() ?: throw ErroNuvem("Entre na sua conta para sincronizar.", precisaEntrar = true)
        if (s.expiraEm - System.currentTimeMillis() > 60_000) return s
        val r = try {
            chamar("POST", "/auth/v1/token?grant_type=refresh_token", corpoJson("refresh_token" to s.renovacao))
        } catch (e: IOException) {
            throw e
        }
        if (r.codigo in 400..401) throw ErroNuvem("Sua sessão na nuvem expirou. Entre de novo.", precisaEntrar = true)
        if (r.codigo !in 200..299) throw ErroNuvem("A nuvem não respondeu direito (${r.codigo}). Tente mais tarde.")
        val nova = lerSessao(json.parseToJsonElement(r.corpo).jsonObject, s.email)
        sessao.salvar(nova)
        return nova
    }

    private fun lerSessao(o: JsonObject, emailPadrao: String): DadosSessao {
        val acesso = o["access_token"]?.jsonPrimitive?.contentOrNull ?: throw ErroNuvem("Resposta de login inesperada.")
        val renovacao = o["refresh_token"]?.jsonPrimitive?.contentOrNull ?: throw ErroNuvem("Resposta de login inesperada.")
        val expiraEm = o["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600
        val usuario = o["user"]?.jsonObject
        return DadosSessao(
            acesso, renovacao, System.currentTimeMillis() + expiraEm * 1000,
            usuario?.get("id")?.jsonPrimitive?.contentOrNull.orEmpty(),
            (usuario?.get("email")?.jsonPrimitive?.contentOrNull ?: emailPadrao).trim().lowercase(),
        )
    }

    private suspend fun traduzir(bloco: suspend () -> RespostaHttp): RespostaHttp {
        val r = bloco()
        if (r.codigo in 200..299) return r
        throw ErroNuvem(mensagemDeErro(r))
    }

    fun mensagemDeErro(r: RespostaHttp): String {
        val o = runCatching { json.parseToJsonElement(r.corpo).jsonObject }.getOrNull()
        val codigo = o?.get("error_code")?.jsonPrimitive?.contentOrNull.orEmpty()
        val texto = listOf("msg", "message", "error_description", "error").firstNotNullOfOrNull { o?.get(it)?.jsonPrimitive?.contentOrNull }.orEmpty()
        val t = texto.lowercase()
        return when {
            codigo == "invalid_credentials" || "invalid login" in t -> "E-mail ou senha incorretos."
            codigo == "user_already_exists" || "already registered" in t -> "Este e-mail já tem conta. Toque em Entrar."
            codigo == "weak_password" || "password should" in t -> "Senha fraca. Use pelo menos 8 caracteres."
            codigo == "email_not_confirmed" || "not confirmed" in t -> "Confirme seu e-mail pelo link que enviamos e depois entre."
            codigo == "otp_expired" || "expired" in t || "invalid" in t && "token" in t -> "Código inválido ou vencido. Peça um novo."
            codigo.contains("rate_limit") || r.codigo == 429 -> "Muitos pedidos seguidos. Espere alguns minutos e tente de novo."
            codigo == "signup_disabled" -> "Novos cadastros estão desligados no Supabase."
            r.codigo >= 500 -> "A nuvem está com problema agora. Tente mais tarde."
            texto.isNotEmpty() -> texto
            else -> "Não deu certo (erro ${r.codigo})."
        }
    }

    companion object {
        fun corpoJson(vararg pares: Pair<String, String>): String =
            JsonObject(pares.associate { it.first to JsonPrimitive(it.second) as JsonElement }).toString()
    }
}
