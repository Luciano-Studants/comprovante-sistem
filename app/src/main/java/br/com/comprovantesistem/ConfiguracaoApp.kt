package br.com.comprovantesistem

/**
 * Chaves de recursos. O login local está DESLIGADO durante os testes: todo o código dele
 * continua no projeto (ui/acesso, domain/seguranca) e volta a valer mudando [LOGIN_LOCAL] para true.
 */
object ConfiguracaoApp {
    const val LOGIN_LOCAL = false
}
