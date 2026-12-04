package br.com.comprovantesistem.domain.backup

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Properties

/** Resumo gravado dentro de todo arquivo de backup (.cdb). */
data class ManifestoBackup(
    val formato: Int,
    val versaoBanco: Int,
    val criadoEm: String,
    val vendas: Int,
    val clientes: Int,
) {
    fun paraTexto(): String = Properties().apply {
        setProperty("app", "caderneta")
        setProperty("formato", formato.toString())
        setProperty("versaoBanco", versaoBanco.toString())
        setProperty("criadoEm", criadoEm)
        setProperty("vendas", vendas.toString())
        setProperty("clientes", clientes.toString())
    }.let { p -> java.io.StringWriter().also { p.store(it, null) }.toString() }
}

sealed interface ResultadoValidacao {
    data class Ok(val manifesto: ManifestoBackup) : ResultadoValidacao
    data class Invalido(val motivo: String) : ResultadoValidacao
}

object RegrasBackup {
    const val FORMATO = 1
    const val EXTENSAO = "cdb"
    const val DIAS_PARA_LEMBRAR = 15L

    fun nomeArquivo(data: LocalDate) = "caderneta_backup_$data.$EXTENSAO"

    fun lerManifesto(texto: String?): ManifestoBackup? {
        if (texto == null) return null
        val p = Properties().apply { runCatching { load(texto.reader()) } }
        if (p.getProperty("app") != "caderneta") return null
        return runCatching {
            ManifestoBackup(
                formato = p.getProperty("formato").toInt(),
                versaoBanco = p.getProperty("versaoBanco").toInt(),
                criadoEm = p.getProperty("criadoEm"),
                vendas = p.getProperty("vendas").toInt(),
                clientes = p.getProperty("clientes").toInt(),
            )
        }.getOrNull()
    }

    /** O arquivo precisa ser da Caderneta, do formato conhecido e de um banco que este app sabe abrir. */
    fun validar(manifesto: ManifestoBackup?, versaoBancoDoApp: Int, versaoBancoDoArquivo: Int?): ResultadoValidacao {
        if (manifesto == null) return ResultadoValidacao.Invalido("Esse arquivo não é um backup da Caderneta.")
        if (manifesto.formato > FORMATO) return ResultadoValidacao.Invalido("Esse backup foi feito por uma versão mais nova da Caderneta. Atualize o app e tente de novo.")
        if (versaoBancoDoArquivo == null) return ResultadoValidacao.Invalido("O backup está danificado (não foi possível ler os dados).")
        if (versaoBancoDoArquivo != manifesto.versaoBanco) return ResultadoValidacao.Invalido("O backup está danificado (os dados não conferem).")
        if (manifesto.versaoBanco > versaoBancoDoApp) return ResultadoValidacao.Invalido("Esse backup é de uma versão mais nova da Caderneta. Atualize o app e tente de novo.")
        return ResultadoValidacao.Ok(manifesto)
    }

    /** Lembra de fazer backup quando já há dados e o último foi há mais de 15 dias (ou nunca). */
    fun precisaLembrar(ultimoIso: String?, hoje: LocalDate, temDados: Boolean): Boolean {
        if (!temDados) return false
        val ultimo = ultimoIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return true
        return ChronoUnit.DAYS.between(ultimo, hoje) > DIAS_PARA_LEMBRAR
    }
}
