package br.com.comprovantesistem.data.repository

import androidx.room.withTransaction
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.dao.EstornoAjusteDao
import br.com.comprovantesistem.data.local.dao.FormaPagamentoDao
import br.com.comprovantesistem.data.local.dao.RecebimentoDao
import br.com.comprovantesistem.data.local.dao.VendaDao
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.Sentido
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.TipoEstorno
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.calculo.CalculoFinanceiro
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ResultadoOperacao {
    object Sucesso : ResultadoOperacao
    data class Invalido(val mensagem: String) : ResultadoOperacao
}

/** Tipos de correção de saldo aceitos em [OperacaoFinanceiraRepository.registrarAjuste]. */
enum class TipoAjuste { ABATIMENTO, AJUSTE }

/**
 * Operações financeiras sobre uma venda finalizada (DEC008, DEC016).
 * Nada é apagado ou sobrescrito: cada operação cria um registro rastreável com data e motivo.
 * Cada operação roda em uma transação, relendo o saldo dentro dela.
 */
@Singleton
class OperacaoFinanceiraRepository @Inject constructor(
    private val db: AppDatabase,
    private val vendaDao: VendaDao,
    private val recebimentoDao: RecebimentoDao,
    private val estornoDao: EstornoAjusteDao,
    private val formaDao: FormaPagamentoDao,
    private val dispositivo: DispositivoInfo,
    private val estoque: EstoqueRepository,
) {
    private fun invalido(msg: String) = ResultadoOperacao.Invalido(msg)

    private fun vendaOperavel(status: String) = status == Status.ATIVA || status == Status.CONCLUIDA

    /** Recebimento (dinheiro efetivamente recebido). Não aceita valor acima do saldo. */
    suspend fun registrarRecebimento(
        vendaId: String,
        valorCent: Long,
        dataEfetiva: LocalDate,
        formaPagamentoId: String,
        referencia: String?,
    ): ResultadoOperacao = db.withTransaction {
        val venda = vendaDao.obter(vendaId) ?: return@withTransaction invalido("Venda não encontrada.")
        if (!vendaOperavel(venda.status)) {
            return@withTransaction invalido("Só é possível receber em vendas ativas (finalizadas e não canceladas).")
        }
        val forma = formaDao.obter(formaPagamentoId)
        if (forma == null || !forma.ativa) return@withTransaction invalido("Forma de pagamento inválida ou inativa.")
        if (valorCent <= 0) return@withTransaction invalido("Informe um valor maior que zero.")
        val saldo = vendaDao.saldo(vendaId)?.saldoCent() ?: venda.totalCent
        if (!CalculoFinanceiro.recebimentoPermitido(saldo, valorCent)) {
            return@withTransaction invalido(
                "O valor (${Dinheiro.formatar(valorCent)}) é maior que o saldo (${Dinheiro.formatar(maxOf(saldo, 0))}). " +
                    "Recebimento acima do saldo exigiria registrar crédito, ainda não disponível.",
            )
        }
        recebimentoDao.inserir(
            RecebimentoEntity(
                id = UUID.randomUUID().toString(),
                vendaId = vendaId,
                vencimentoId = null,
                formaPagamentoId = formaPagamentoId,
                valorCent = valorCent,
                dataEfetiva = dataEfetiva.toString(),
                referencia = referencia?.trim()?.ifEmpty { null },
                observacoes = null,
                criadoEm = Instant.now().toString(),
                dispositivoId = dispositivo.id,
            ),
        )
        ResultadoOperacao.Sucesso
    }

    /** Estorno total ou parcial de um recebimento. Aponta para o recebimento original; justificativa obrigatória. */
    suspend fun estornarRecebimento(
        recebimentoId: String,
        valorCent: Long,
        motivo: String,
        data: LocalDate,
    ): ResultadoOperacao = db.withTransaction {
        if (motivo.isBlank()) return@withTransaction invalido("Informe a justificativa do estorno.")
        val recebimento = recebimentoDao.obter(recebimentoId) ?: return@withTransaction invalido("Recebimento não encontrado.")
        val venda = vendaDao.obter(recebimento.vendaId) ?: return@withTransaction invalido("Venda não encontrada.")
        if (venda.status == Status.RASCUNHO) return@withTransaction invalido("Venda ainda é rascunho.")
        if (valorCent <= 0) return@withTransaction invalido("Informe um valor maior que zero.")
        val restante = recebimento.valorCent - estornoDao.totalEstornado(recebimentoId)
        if (valorCent > restante) {
            return@withTransaction invalido(
                "O valor excede o que ainda pode ser estornado deste recebimento (${Dinheiro.formatar(maxOf(restante, 0))}).",
            )
        }
        estornoDao.inserir(
            novo(venda.id, TipoEstorno.ESTORNO_RECEBIMENTO, null, valorCent, motivo, data, recebimentoId),
        )
        ResultadoOperacao.Sucesso
    }

    /**
     * Abatimento (sempre a crédito: reduz o saldo devido) ou ajuste com sentido.
     * Crédito reduz o saldo e não pode deixá-lo negativo; débito aumenta o saldo.
     */
    suspend fun registrarAjuste(
        vendaId: String,
        tipo: TipoAjuste,
        sentido: String,
        valorCent: Long,
        motivo: String,
        data: LocalDate,
    ): ResultadoOperacao = db.withTransaction {
        if (motivo.isBlank()) return@withTransaction invalido("Informe a justificativa.")
        if (valorCent <= 0) return@withTransaction invalido("Informe um valor maior que zero.")
        if (sentido != Sentido.CREDITO && sentido != Sentido.DEBITO) return@withTransaction invalido("Sentido inválido.")
        if (tipo == TipoAjuste.ABATIMENTO && sentido != Sentido.CREDITO) {
            return@withTransaction invalido("Abatimento é sempre a crédito do cliente.")
        }
        val venda = vendaDao.obter(vendaId) ?: return@withTransaction invalido("Venda não encontrada.")
        if (!vendaOperavel(venda.status)) return@withTransaction invalido("Só é possível ajustar vendas ativas.")
        val saldo = vendaDao.saldo(vendaId)?.saldoCent() ?: venda.totalCent
        if (sentido == Sentido.CREDITO && valorCent > saldo) {
            return@withTransaction invalido(
                "O valor excede o saldo em aberto (${Dinheiro.formatar(maxOf(saldo, 0))}).",
            )
        }
        val tipoRegistro = if (tipo == TipoAjuste.ABATIMENTO) TipoEstorno.ABATIMENTO else TipoEstorno.AJUSTE
        estornoDao.inserir(novo(vendaId, tipoRegistro, sentido, valorCent, motivo, data, null))
        ResultadoOperacao.Sucesso
    }

    /**
     * Cancela a venda. Não apaga recebimentos nem itens; apenas muda o status e registra o motivo.
     * Valores já recebidos continuam registrados e devem ser tratados por estorno, se for o caso.
     */
    suspend fun cancelarVenda(vendaId: String, motivo: String, data: LocalDate): ResultadoOperacao =
        db.withTransaction {
            if (motivo.isBlank()) return@withTransaction invalido("Informe a justificativa do cancelamento.")
            val venda = vendaDao.obter(vendaId) ?: return@withTransaction invalido("Venda não encontrada.")
            if (!vendaOperavel(venda.status)) {
                return@withTransaction invalido(
                    if (venda.status == Status.CANCELADA) "Esta venda já está cancelada." else "Só é possível cancelar vendas finalizadas.",
                )
            }
            estornoDao.inserir(
                novo(vendaId, TipoEstorno.CANCELAMENTO_VENDA, null, venda.totalCent, motivo, data, null),
            )
            vendaDao.atualizarStatus(vendaId, Status.CANCELADA, Instant.now().toString())
            estoque.devolverVenda(vendaId)
            ResultadoOperacao.Sucesso
        }

    private fun novo(
        vendaId: String,
        tipo: String,
        sentido: String?,
        valorCent: Long,
        motivo: String,
        data: LocalDate,
        recebimentoId: String?,
    ) = EstornoAjusteEntity(
        id = UUID.randomUUID().toString(),
        vendaId = vendaId,
        recebimentoId = recebimentoId,
        tipo = tipo,
        sentido = sentido,
        valorCent = valorCent,
        motivo = motivo.trim(),
        dataOperacao = data.toString(),
        criadoEm = Instant.now().toString(),
        dispositivoId = dispositivo.id,
    )
}
