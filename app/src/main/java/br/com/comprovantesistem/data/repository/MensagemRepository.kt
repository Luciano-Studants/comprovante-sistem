package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.MensagemClienteDao
import br.com.comprovantesistem.data.local.entity.MensagemClienteEntity
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class MensagemRepository @Inject constructor(
    private val dao: MensagemClienteDao,
    private val dispositivo: DispositivoInfo,
) {
    fun porVenda(vendaId: String): Flow<List<MensagemClienteEntity>> = dao.porVenda(vendaId)

    suspend fun registrar(clienteId: String, vendaId: String?, tipo: String, texto: String, estado: String) {
        dao.inserir(
            MensagemClienteEntity(
                id = UUID.randomUUID().toString(),
                clienteId = clienteId,
                vendaId = vendaId,
                tipo = tipo,
                texto = texto,
                estado = estado,
                criadoEm = Instant.now().toString(),
                dispositivoId = dispositivo.id,
            ),
        )
    }
}
