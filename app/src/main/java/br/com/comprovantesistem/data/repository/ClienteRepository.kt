package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.ClienteDao
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.domain.validacao.Cpf
import br.com.comprovantesistem.domain.validacao.Email
import br.com.comprovantesistem.domain.validacao.Telefone
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class ClienteForm(
    val id: String? = null,
    val nome: String = "",
    val telefone: String = "",
    val email: String = "",
    val cpf: String = "",
    val endereco: String = "",
    val observacoes: String = "",
    val ativo: Boolean = true,
)

sealed interface ResultadoSalvarCliente {
    data class Sucesso(val id: String) : ResultadoSalvarCliente
    /** Mapa campo -> mensagem. */
    data class Invalido(val erros: Map<String, String>) : ResultadoSalvarCliente
    /** Alerta (sem bloqueio): já existe cliente com o mesmo telefone. */
    data class PossivelDuplicidade(val similares: List<ClienteEntity>) : ResultadoSalvarCliente
}

@Singleton
class ClienteRepository @Inject constructor(
    private val dao: ClienteDao,
    private val dispositivo: DispositivoInfo,
) {
    fun buscar(termo: String): Flow<List<ClienteEntity>> = dao.buscar(termo)

    suspend fun obter(id: String): ClienteEntity? = dao.obter(id)

    /** Cliente genérico para vendas rápidas, criado na primeira vez que for usado. */
    suspend fun clienteAvulso(): ClienteEntity {
        val nome = "Cliente avulso"
        dao.buscar(nome).first().firstOrNull { it.nome == nome }?.let { return it }
        val novo = ClienteEntity(
            id = UUID.randomUUID().toString(),
            nome = nome,
            telefone = "",
            criadoEm = Instant.now().toString(),
            dispositivoId = dispositivo.id,
        )
        dao.inserir(novo)
        return novo
    }

    suspend fun salvar(form: ClienteForm, ignorarDuplicidade: Boolean = false): ResultadoSalvarCliente {
        val erros = mutableMapOf<String, String>()
        val nome = form.nome.trim()
        if (nome.isEmpty()) erros["nome"] = "Informe o nome completo."
        val telefone = Telefone.normalizar(form.telefone)
        if (telefone == null) erros["telefone"] = "Telefone inválido. Use DDD + número."
        val email = form.email.trim()
        if (email.isNotEmpty() && !Email.valido(email)) erros["email"] = "E-mail inválido."
        val cpf = form.cpf.filter { it.isDigit() }
        if (cpf.isNotEmpty() && !Cpf.valido(cpf)) erros["cpf"] = "CPF inválido."
        if (erros.isNotEmpty() || telefone == null) return ResultadoSalvarCliente.Invalido(erros)

        if (!ignorarDuplicidade) {
            val similares = dao.porTelefone(telefone).filter { it.id != form.id }
            if (similares.isNotEmpty()) return ResultadoSalvarCliente.PossivelDuplicidade(similares)
        }

        val existente = form.id?.let { dao.obter(it) }
        val entidade = ClienteEntity(
            id = existente?.id ?: UUID.randomUUID().toString(),
            nome = nome,
            telefone = telefone,
            email = email.ifEmpty { null },
            cpf = cpf.ifEmpty { null },
            endereco = form.endereco.trim().ifEmpty { null },
            observacoes = form.observacoes.trim().ifEmpty { null },
            ativo = form.ativo,
            criadoEm = existente?.criadoEm ?: Instant.now().toString(),
            dispositivoId = existente?.dispositivoId ?: dispositivo.id,
        )
        if (existente == null) dao.inserir(entidade) else dao.atualizar(entidade)
        return ResultadoSalvarCliente.Sucesso(entidade.id)
    }
}
