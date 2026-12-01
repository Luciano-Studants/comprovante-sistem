package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.FormaPagamentoDao
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class FormaPagamentoRepository @Inject constructor(
    private val dao: FormaPagamentoDao,
) {
    fun listarTodas(): Flow<List<FormaPagamentoEntity>> = dao.listarTodas()

    /** Devolve mensagem de erro ou null em caso de sucesso. */
    suspend fun criar(nome: String): String? {
        val n = nome.trim()
        if (n.isEmpty()) return "Informe o nome da forma de pagamento."
        dao.inserir(
            FormaPagamentoEntity(
                id = UUID.randomUUID().toString(),
                nome = n,
                padrao = false,
                ativa = true,
                criadoEm = Instant.now().toString(),
            ),
        )
        return null
    }

    /** Renomear ou ativar/desativar não altera registros históricos (eles guardam só o id). */
    suspend fun renomear(forma: FormaPagamentoEntity, novoNome: String): String? {
        val n = novoNome.trim()
        if (n.isEmpty()) return "Informe o nome da forma de pagamento."
        dao.atualizar(forma.copy(nome = n))
        return null
    }

    suspend fun definirAtiva(forma: FormaPagamentoEntity, ativa: Boolean) {
        dao.atualizar(forma.copy(ativa = ativa))
    }
}
