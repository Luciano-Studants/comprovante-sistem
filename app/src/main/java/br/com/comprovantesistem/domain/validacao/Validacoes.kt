package br.com.comprovantesistem.domain.validacao

/** Telefones brasileiros padronizados em E.164 (+55DDNNNNNNNNN). */
object Telefone {
    fun normalizar(bruto: String): String? {
        var d = bruto.filter { it.isDigit() }
        if (d.length in 12..13 && d.startsWith("55")) d = d.substring(2)
        if (d.length !in 10..11) return null
        val ddd = d.substring(0, 2).toInt()
        if (ddd < 11) return null
        val numero = d.substring(2)
        val valido = if (numero.length == 9) numero[0] == '9' else numero[0] in '2'..'5'
        return if (valido) "+55$d" else null
    }

    /** Exibição amigável: (91) 99999-0000. Devolve o texto original se não reconhecer o formato. */
    fun formatar(e164: String): String {
        if (!e164.startsWith("+55")) return e164
        val d = e164.substring(3)
        return when (d.length) {
            11 -> "(${d.substring(0, 2)}) ${d.substring(2, 7)}-${d.substring(7)}"
            10 -> "(${d.substring(0, 2)}) ${d.substring(2, 6)}-${d.substring(6)}"
            else -> e164
        }
    }
}

object Cpf {
    fun valido(bruto: String): Boolean {
        val d = bruto.filter { it.isDigit() }
        if (d.length != 11 || d.all { it == d[0] }) return false
        val n = d.map { it - '0' }
        fun digito(qtd: Int): Int {
            val soma = (0 until qtd).sumOf { n[it] * (qtd + 1 - it) }
            return (soma * 10 % 11) % 10
        }
        return digito(9) == n[9] && digito(10) == n[10]
    }
}

object Email {
    private val padrao = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    fun valido(texto: String): Boolean = padrao.matches(texto.trim())
}

/** Documento da loja: CPF (11 dígitos) ou CNPJ (14 dígitos); validação leve de tamanho. */
object DocumentoLoja {
    fun valido(bruto: String): Boolean = bruto.filter { it.isDigit() }.length.let { it == 11 || it == 14 }
}
