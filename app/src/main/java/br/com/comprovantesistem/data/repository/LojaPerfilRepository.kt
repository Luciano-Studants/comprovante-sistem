package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.LojaPerfilDao
import br.com.comprovantesistem.data.local.entity.LojaPerfilEntity
import br.com.comprovantesistem.domain.validacao.DocumentoLoja
import br.com.comprovantesistem.domain.validacao.Email
import br.com.comprovantesistem.domain.validacao.Telefone
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class LojaPerfilForm(
    val nome: String = "",
    val proprietario: String = "",
    val documento: String = "",
    val endereco: String = "",
    val telefone: String = "",
    val email: String = "",
    val rodape: String = "",
)

sealed interface ResultadoSalvarPerfil {
    data class Sucesso(val versao: Int) : ResultadoSalvarPerfil
    data class Invalido(val erros: Map<String, String>) : ResultadoSalvarPerfil
}

@Singleton
class LojaPerfilRepository @Inject constructor(
    private val dao: LojaPerfilDao,
) {
    fun atual(): Flow<LojaPerfilEntity?> = dao.atual()

    /** Cada salvamento cria uma nova versão; as anteriores permanecem (comprovantes antigos não mudam). */
    suspend fun salvar(form: LojaPerfilForm): ResultadoSalvarPerfil {
        val erros = mutableMapOf<String, String>()
        if (form.nome.isBlank()) erros["nome"] = "Informe o nome da loja."
        if (form.documento.isNotBlank() && !DocumentoLoja.valido(form.documento)) {
            erros["documento"] = "CPF/CNPJ com tamanho inválido."
        }
        if (form.email.isNotBlank() && !Email.valido(form.email)) erros["email"] = "E-mail inválido."
        val telefone = form.telefone.trim()
        val telefoneNormalizado = if (telefone.isEmpty()) null else Telefone.normalizar(telefone)
        if (telefone.isNotEmpty() && telefoneNormalizado == null) erros["telefone"] = "Telefone inválido."
        if (erros.isNotEmpty()) return ResultadoSalvarPerfil.Invalido(erros)

        val anterior = dao.atual().first()
        val versao = (anterior?.versao ?: 0) + 1
        dao.inserir(
            LojaPerfilEntity(
                id = UUID.randomUUID().toString(),
                nome = form.nome.trim(),
                proprietario = form.proprietario.trim().ifEmpty { null },
                documento = form.documento.filter { it.isDigit() }.ifEmpty { null },
                endereco = form.endereco.trim().ifEmpty { null },
                telefone = telefoneNormalizado,
                email = form.email.trim().ifEmpty { null },
                logoRef = anterior?.logoRef, // a escolha da logo será tratada junto dos comprovantes (bloco F)
                rodape = form.rodape.trim().ifEmpty { null },
                versao = versao,
                criadoEm = Instant.now().toString(),
            ),
        )
        return ResultadoSalvarPerfil.Sucesso(versao)
    }
}
