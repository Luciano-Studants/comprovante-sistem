package br.com.comprovantesistem.data.repository

import androidx.room.withTransaction
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.dao.ComprovanteDao
import br.com.comprovantesistem.data.local.dao.FormaPagamentoDao
import br.com.comprovantesistem.data.local.dao.LojaPerfilDao
import br.com.comprovantesistem.data.local.entity.ComprovanteEntity
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.comprovante.ComprovanteDados
import br.com.comprovantesistem.domain.comprovante.ComprovanteJson
import br.com.comprovantesistem.domain.comprovante.ItemSnapshot
import br.com.comprovantesistem.domain.comprovante.LojaSnapshot
import br.com.comprovantesistem.domain.comprovante.PagamentoSnapshot
import br.com.comprovantesistem.domain.comprovante.ParcelaSnapshot
import br.com.comprovantesistem.domain.comprovante.SituacaoComprovante
import br.com.comprovantesistem.domain.comprovante.TipoDocumento
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

sealed interface ResultadoEmissao {
    /** [novaVersao] é false quando nada mudou desde a última emissão e ela foi reaproveitada. */
    data class Sucesso(val comprovanteId: String, val novaVersao: Boolean) : ResultadoEmissao
    data class Invalido(val mensagem: String) : ResultadoEmissao
}

/**
 * Emissão e consulta de comprovantes (DEC011). Cada emissão guarda um snapshot (JSON).
 * Se nada mudou desde a última versão, ela é reaproveitada; se algo mudou (recebimento, estorno,
 * cancelamento, perfil da loja...), nasce uma nova versão e a anterior continua disponível.
 */
@Singleton
class ComprovanteRepository @Inject constructor(
    private val db: AppDatabase,
    private val comprovanteDao: ComprovanteDao,
    private val vendas: VendaRepository,
    private val perfilDao: LojaPerfilDao,
    private val formaDao: FormaPagamentoDao,
) {
    suspend fun obter(id: String): ComprovanteEntity? = comprovanteDao.obter(id)

    /** Todas as versões do mesmo documento (mesma venda, tipo e recebimento), da mais nova para a mais antiga. */
    suspend fun versoesDe(c: ComprovanteEntity): List<ComprovanteEntity> =
        comprovanteDao.porVenda(c.vendaId)
            .filter { it.tipo == c.tipo && it.recebimentoId == c.recebimentoId }
            .sortedByDescending { it.versao }

    fun dados(c: ComprovanteEntity): ComprovanteDados = ComprovanteJson.decodificar(c.dadosJson)

    suspend fun emitirVenda(vendaId: String): ResultadoEmissao =
        emitir(vendaId, TipoDocumento.VENDA, recebimentoId = null)

    suspend fun emitirPagamento(vendaId: String, recebimentoId: String): ResultadoEmissao =
        emitir(vendaId, TipoDocumento.PAGAMENTO, recebimentoId)

    private suspend fun emitir(vendaId: String, tipo: String, recebimentoId: String?): ResultadoEmissao =
        db.withTransaction {
            val d = vendas.detalhe(vendaId) ?: return@withTransaction ResultadoEmissao.Invalido("Venda não encontrada.")
            if (d.venda.status == Status.RASCUNHO) {
                return@withTransaction ResultadoEmissao.Invalido("Finalize a venda antes de emitir o comprovante.")
            }
            val recebimento = recebimentoId?.let { id -> d.recebimentos.firstOrNull { it.id == id } }
            if (recebimentoId != null && recebimento == null) {
                return@withTransaction ResultadoEmissao.Invalido("Recebimento não encontrado.")
            }

            val perfil = perfilDao.atual().first()
            val loja = LojaSnapshot(
                nome = perfil?.nome ?: "Loja",
                proprietario = perfil?.proprietario,
                documento = perfil?.documento,
                endereco = perfil?.endereco,
                telefone = perfil?.telefone,
                email = perfil?.email,
                rodape = perfil?.rodape,
                versaoPerfil = perfil?.versao ?: 0,
            )
            val cancelada = d.venda.status == Status.CANCELADA
            val r = d.resumo
            val saldo = if (cancelada) 0L else maxOf(r.saldoCent, 0L)

            val existentes = comprovanteDao.porVenda(vendaId)
                .filter { it.tipo == tipo && it.recebimentoId == recebimentoId }
            val ultima = existentes.maxByOrNull { it.versao }
            val versao = (ultima?.versao ?: 0) + 1

            val dados = ComprovanteDados(
                tipo = tipo,
                versaoDocumento = versao,
                emitidoEm = Instant.now().toString(),
                loja = loja,
                vendaNumero = (d.venda.numeroOficial?.toString() ?: d.venda.numeroLocal),
                dataVenda = d.venda.dataVenda,
                clienteNome = d.cliente?.nome ?: "—",
                clienteTelefone = d.cliente?.telefone,
                itens = d.itens.map {
                    ItemSnapshot(
                        descricao = it.descricao,
                        codigo = it.codigo,
                        qtdMilli = it.qtdMilli,
                        precoUnitCent = it.precoUnitCent,
                        descontoItemCent = it.descontoItemCent,
                        liquidoCent = it.totalItemCent + it.descontoGeralRateadoCent,
                    )
                },
                subtotalCent = d.venda.subtotalCent,
                descontoGeralCent = d.venda.descontoGeralCent,
                totalCent = d.venda.totalCent,
                parcelas = d.vencimentos.map { ParcelaSnapshot(it.numeroParcela, it.valorCent, it.dataPrevista) },
                recebidoCent = r.recebidoLiquidoCent,
                saldoCent = saldo,
                situacao = SituacaoComprovante.rotulo(cancelada, saldo, r.recebidoLiquidoCent, r.temVencidos),
                observacoes = d.venda.observacoes,
                pagamento = recebimento?.let {
                    PagamentoSnapshot(
                        valorCent = it.valorCent,
                        dataEfetiva = it.dataEfetiva,
                        forma = formaDao.obter(it.formaPagamentoId)?.nome ?: "—",
                        referencia = it.referencia,
                        estornadoCent = d.estornadoPorRecebimento[it.id] ?: 0L,
                    )
                },
            )

            if (ultima != null && ComprovanteJson.decodificar(ultima.dadosJson).semMetadados() == dados.semMetadados()) {
                return@withTransaction ResultadoEmissao.Sucesso(ultima.id, novaVersao = false)
            }
            val entidade = ComprovanteEntity(
                id = UUID.randomUUID().toString(),
                tipo = tipo,
                vendaId = vendaId,
                recebimentoId = recebimentoId,
                versao = versao,
                dadosJson = ComprovanteJson.codificar(dados),
                perfilLojaVersao = loja.versaoPerfil,
                geradoEm = dados.emitidoEm,
            )
            comprovanteDao.inserir(entidade)
            ResultadoEmissao.Sucesso(entidade.id, novaVersao = true)
        }
}
