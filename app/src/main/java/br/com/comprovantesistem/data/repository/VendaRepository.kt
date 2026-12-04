package br.com.comprovantesistem.data.repository

import androidx.room.withTransaction
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.dao.ClienteDao
import br.com.comprovantesistem.data.local.dao.EstornoAjusteDao
import br.com.comprovantesistem.data.local.dao.ItemVendaDao
import br.com.comprovantesistem.data.local.dao.RecebimentoDao
import br.com.comprovantesistem.data.local.dao.VencimentoDao
import br.com.comprovantesistem.data.local.dao.VendaDao
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.ItemVendaEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.TipoEstorno
import br.com.comprovantesistem.data.local.entity.TipoDesconto
import br.com.comprovantesistem.data.local.entity.VencimentoEntity
import br.com.comprovantesistem.data.local.entity.VendaEntity
import br.com.comprovantesistem.data.local.entity.VendaListagem
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.calculo.CalculoFinanceiro
import br.com.comprovantesistem.domain.calculo.CalculoParcelas
import br.com.comprovantesistem.domain.calculo.CalculoVenda
import br.com.comprovantesistem.domain.calculo.Desconto
import br.com.comprovantesistem.domain.calculo.ItemEntrada
import br.com.comprovantesistem.domain.calculo.ResumoFinanceiro
import br.com.comprovantesistem.domain.calculo.VencimentoEntrada
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Item já interpretado (valores numéricos). Totais são sempre recalculados no repositório. */
data class ItemParaSalvar(
    val produtoId: String?,
    val descricao: String,
    val codigo: String?,
    val custoUnitCent: Long?,
    val qtdMilli: Long,
    val precoUnitCent: Long,
    val desconto: Desconto?,
)

data class VencimentoParaSalvar(
    val valorCent: Long,
    val dataPrevista: LocalDate,
)

data class VendaParaSalvar(
    val id: String?,
    val clienteId: String,
    val dataVenda: LocalDate,
    val itens: List<ItemParaSalvar>,
    val descontoGeral: Desconto?,
    val observacoes: String?,
    /** null = condições ainda não definidas (permitido só em rascunho). */
    val vencimentos: List<VencimentoParaSalvar>?,
)

sealed interface ResultadoVenda {
    data class Sucesso(val id: String) : ResultadoVenda
    data class Invalido(val mensagem: String) : ResultadoVenda
}

data class VendaCarregada(
    val venda: VendaEntity,
    val cliente: ClienteEntity?,
    val itens: List<ItemVendaEntity>,
    val vencimentos: List<VencimentoEntity>,
)

data class VendaDetalhe(
    val venda: VendaEntity,
    val cliente: ClienteEntity?,
    val itens: List<ItemVendaEntity>,
    val vencimentos: List<VencimentoEntity>,
    val recebimentos: List<RecebimentoEntity>,
    val estornosEAjustes: List<EstornoAjusteEntity>,
    /** Total já estornado por recebimento (id -> centavos). */
    val estornadoPorRecebimento: Map<String, Long>,
    val resumo: ResumoFinanceiro,
)

@Singleton
class VendaRepository @Inject constructor(
    private val db: AppDatabase,
    private val vendaDao: VendaDao,
    private val itemDao: ItemVendaDao,
    private val vencimentoDao: VencimentoDao,
    private val recebimentoDao: RecebimentoDao,
    private val estornoDao: EstornoAjusteDao,
    private val clienteDao: ClienteDao,
    private val dispositivo: DispositivoInfo,
    private val estoque: EstoqueRepository,
) {
    fun listagem(): Flow<List<VendaListagem>> = vendaDao.listagem()

    suspend fun salvarRascunho(venda: VendaParaSalvar): ResultadoVenda = gravar(venda, finalizar = false)

    /** Congela a venda: a partir daqui ela é imutável (itens e valores são um snapshot). */
    suspend fun finalizar(venda: VendaParaSalvar): ResultadoVenda = gravar(venda, finalizar = true)

    suspend fun descartarRascunho(id: String) {
        db.withTransaction {
            itemDao.excluirDoRascunho(id)
            vencimentoDao.excluirDoRascunho(id)
            vendaDao.excluirRascunho(id)
        }
    }

    suspend fun carregar(id: String): VendaCarregada? {
        val venda = vendaDao.obter(id) ?: return null
        return VendaCarregada(
            venda = venda,
            cliente = clienteDao.obter(venda.clienteId),
            itens = itemDao.porVenda(id),
            vencimentos = vencimentoDao.porVenda(id),
        )
    }

    suspend fun detalhe(id: String): VendaDetalhe? {
        val c = carregar(id) ?: return null
        val saldo = vendaDao.saldo(id)
        val resumo = CalculoFinanceiro.resumir(
            totalCent = c.venda.totalCent,
            recebidoLiquidoCent = saldo?.recebidoLiquidoCent ?: 0,
            ajustesLiquidosCent = saldo?.ajustesLiquidosCent ?: 0,
            vencimentos = c.vencimentos.map {
                VencimentoEntrada(it.numeroParcela, it.valorCent, LocalDate.parse(it.dataPrevista))
            },
            hoje = Datas.hoje(),
        )
        val estornos = estornoDao.porVenda(id)
        return VendaDetalhe(
            venda = c.venda,
            cliente = c.cliente,
            itens = c.itens,
            vencimentos = c.vencimentos,
            recebimentos = recebimentoDao.porVenda(id),
            estornosEAjustes = estornos,
            estornadoPorRecebimento = estornos
                .filter { it.tipo == TipoEstorno.ESTORNO_RECEBIMENTO && it.recebimentoId != null }
                .groupBy { it.recebimentoId!! }
                .mapValues { (_, lista) -> lista.sumOf { it.valorCent } },
            resumo = resumo,
        )
    }

    private suspend fun gravar(v: VendaParaSalvar, finalizar: Boolean): ResultadoVenda = db.withTransaction {
        val existente = v.id?.let { vendaDao.obter(it) }
        if (existente != null && existente.status != Status.RASCUNHO) {
            return@withTransaction ResultadoVenda.Invalido("Esta venda já foi finalizada e não pode ser alterada.")
        }
        if (clienteDao.obter(v.clienteId) == null) {
            return@withTransaction ResultadoVenda.Invalido("Cliente não encontrado.")
        }
        val calculada = try {
            CalculoVenda.calcular(v.itens.map { ItemEntrada(it.qtdMilli, it.precoUnitCent, it.desconto) }, v.descontoGeral)
        } catch (e: IllegalArgumentException) {
            return@withTransaction ResultadoVenda.Invalido(e.message ?: "Valores inválidos.")
        } catch (e: ArithmeticException) {
            return@withTransaction ResultadoVenda.Invalido("Valor muito alto.")
        }

        val valoresParcelas = v.vencimentos?.map { it.valorCent }
        val parcelasConferem = valoresParcelas != null && CalculoParcelas.somaConfere(calculada.totalCent, valoresParcelas)
        if (finalizar) {
            if (v.itens.isEmpty()) return@withTransaction ResultadoVenda.Invalido("Adicione ao menos um item.")
            if (calculada.totalCent <= 0) {
                return@withTransaction ResultadoVenda.Invalido("O total da venda deve ser maior que zero.")
            }
            if (!parcelasConferem) {
                return@withTransaction ResultadoVenda.Invalido(
                    "Defina as condições de pagamento: a soma das parcelas deve ser igual ao total.",
                )
            }
        }

        val agora = Instant.now().toString()
        val vendaId = existente?.id ?: UUID.randomUUID().toString()
        val venda = VendaEntity(
            id = vendaId,
            numeroLocal = when {
                finalizar -> dispositivo.proximoNumeroVenda()
                else -> existente?.numeroLocal ?: "R-" + vendaId.take(6).uppercase()
            },
            numeroOficial = null,
            clienteId = v.clienteId,
            status = if (finalizar) Status.ATIVA else Status.RASCUNHO,
            subtotalCent = calculada.subtotalCent,
            descontoGeralTipo = tipoDe(v.descontoGeral),
            descontoGeralValor = valorDe(v.descontoGeral),
            descontoGeralCent = calculada.descontoGeralCent,
            totalCent = calculada.totalCent,
            observacoes = v.observacoes,
            dataVenda = v.dataVenda.toString(),
            finalizadaEm = if (finalizar) agora else null,
            criadoEm = existente?.criadoEm ?: agora,
            dispositivoId = existente?.dispositivoId ?: dispositivo.id,
        )
        if (existente == null) {
            vendaDao.inserir(venda)
        } else {
            itemDao.excluirDoRascunho(vendaId)
            vencimentoDao.excluirDoRascunho(vendaId)
            vendaDao.atualizar(venda)
        }

        itemDao.inserirTodos(
            v.itens.mapIndexed { i, item ->
                val c = calculada.itens[i]
                ItemVendaEntity(
                    id = UUID.randomUUID().toString(),
                    vendaId = vendaId,
                    produtoId = item.produtoId,
                    descricao = item.descricao,
                    codigo = item.codigo,
                    qtdMilli = item.qtdMilli,
                    precoUnitCent = item.precoUnitCent,
                    custoUnitCent = item.custoUnitCent,
                    descontoItemTipo = tipoDe(item.desconto),
                    descontoItemValor = valorDe(item.desconto),
                    descontoItemCent = c.descontoItemCent,
                    descontoGeralRateadoCent = c.descontoGeralRateadoCent,
                    totalItemCent = c.totalCent,
                )
            },
        )
        if (v.vencimentos != null && parcelasConferem) {
            vencimentoDao.inserirTodos(
                v.vencimentos.mapIndexed { i, p ->
                    VencimentoEntity(
                        id = UUID.randomUUID().toString(),
                        vendaId = vendaId,
                        numeroParcela = i + 1,
                        valorCent = p.valorCent,
                        dataPrevista = p.dataPrevista.toString(),
                        criadoEm = agora,
                    )
                },
            )
        }
        if (finalizar) estoque.baixarVenda(vendaId)
        ResultadoVenda.Sucesso(vendaId)
    }

    private fun tipoDe(d: Desconto?): String? = when (d) {
        null -> null
        is Desconto.Percentual -> TipoDesconto.PERCENTUAL
        is Desconto.Fixo -> TipoDesconto.FIXO
    }

    private fun valorDe(d: Desconto?): Long? = when (d) {
        null -> null
        is Desconto.Percentual -> d.basisPoints
        is Desconto.Fixo -> d.centavos
    }
}
