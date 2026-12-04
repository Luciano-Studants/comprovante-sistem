package br.com.comprovantesistem.data.repository

import androidx.room.withTransaction
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.dao.CategoriaGastoDao
import br.com.comprovantesistem.data.local.dao.FormaPagamentoDao
import br.com.comprovantesistem.data.local.dao.FornecedorDao
import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.entity.CategoriaGastoEntity
import br.com.comprovantesistem.data.local.entity.FornecedorEntity
import br.com.comprovantesistem.data.local.entity.LancamentoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.local.entity.TipoGasto
import br.com.comprovantesistem.domain.gastos.Recorrencia
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class LancamentoParaSalvar(
    val categoriaId: String?,
    val fornecedorId: String?,
    val descricao: String,
    val valorCent: Long?,
    val dataCompetencia: LocalDate,
    val vencimento: LocalDate,
    /** prevista, pendente ou paga */
    val situacaoInicial: String,
    val formaPagamentoId: String? = null,
    /** Quantidade de meses (1 = sem repetição). */
    val repeticoesMensais: Int = 1,
    val observacoes: String? = null,
)

sealed interface ResultadoGasto {
    data object Sucesso : ResultadoGasto
    data class Invalido(val erros: Map<String, String>) : ResultadoGasto
}

@Singleton
class GastosRepository @Inject constructor(
    private val db: AppDatabase,
    private val categoriaDao: CategoriaGastoDao,
    private val fornecedorDao: FornecedorDao,
    private val lancamentoDao: LancamentoDao,
    private val formaDao: FormaPagamentoDao,
    private val dispositivo: DispositivoInfo,
) {
    fun categorias(): Flow<List<CategoriaGastoEntity>> = categoriaDao.listarTodas()
    fun fornecedores(): Flow<List<FornecedorEntity>> = fornecedorDao.listarAtivos()
    fun doMes(mes: YearMonth): Flow<List<LancamentoEntity>> {
        val (ini, fim) = br.com.comprovantesistem.domain.gastos.CalculoGastos.limitesDoMes(mes)
        return lancamentoDao.doPeriodo(ini, fim)
    }
    fun emAberto(): Flow<List<LancamentoEntity>> = lancamentoDao.emAberto()

    /** Cria as categorias padrão no primeiro uso (idempotente). */
    /** Soma dos gastos de tipo "fixa" (não cancelados) com competência no mês. */
    suspend fun fixasDoMes(mes: YearMonth): Long {
        val (ini, fim) = br.com.comprovantesistem.domain.gastos.CalculoGastos.limitesDoMes(mes)
        val fixas = categoriaDao.listarTodas().first().filter { it.tipo == TipoGasto.FIXA }.map { it.id }.toSet()
        return lancamentoDao.doPeriodoUmaVez(ini, fim)
            .filter { it.categoriaId in fixas && it.situacao != SituacaoLancamento.CANCELADA }
            .sumOf { it.valorCent }
    }

    suspend fun categoriaPorNome(nome: String): CategoriaGastoEntity? = categoriaDao.porNome(nome)

    suspend fun garantirCategoriasPadrao() {
        if (categoriaDao.contar() > 0) return
        val agora = Instant.now().toString()
        categoriaDao.inserirTodas(
            PADROES.map { (nome, tipo) ->
                CategoriaGastoEntity(UUID.randomUUID().toString(), nome, tipo, ativa = true, padrao = true, criadoEm = agora)
            },
        )
    }

    suspend fun criarCategoria(nome: String, tipo: String): String? {
        val n = nome.trim()
        if (n.isEmpty() || tipo !in TipoGasto.TODOS) return "Informe o nome e o tipo da categoria."
        if (categoriaDao.porNome(n) != null) return "Já existe uma categoria com este nome."
        categoriaDao.inserir(CategoriaGastoEntity(UUID.randomUUID().toString(), n, tipo, criadoEm = Instant.now().toString()))
        return null
    }

    suspend fun criarFornecedor(nome: String): String? {
        val n = nome.trim()
        if (n.isEmpty()) return "Informe o nome do fornecedor."
        if (fornecedorDao.porNome(n) != null) return "Já existe um fornecedor com este nome."
        fornecedorDao.inserir(FornecedorEntity(UUID.randomUUID().toString(), n, criadoEm = Instant.now().toString(), dispositivoId = dispositivo.id))
        return null
    }

    suspend fun obter(id: String): LancamentoEntity? = lancamentoDao.obter(id)

    /** Se já nasce pago, [dataPagamentoInicial] é a data em que foi pago. */
    suspend fun criar(d: LancamentoParaSalvar, dataPagamentoInicial: LocalDate = br.com.comprovantesistem.domain.Datas.hoje()): ResultadoGasto =
        criarComIds(d, dataPagamentoInicial).first

    /** Igual a [criar], devolvendo também os ids dos lançamentos gerados. */
    suspend fun criarComIds(d: LancamentoParaSalvar, dataPagamentoInicial: LocalDate = br.com.comprovantesistem.domain.Datas.hoje()): Pair<ResultadoGasto, List<String>> = db.withTransaction {
        val erros = buildMap {
            if (d.categoriaId == null || categoriaDao.obter(d.categoriaId) == null) put("categoria", "Escolha a categoria.")
            if (d.descricao.isBlank()) put("descricao", "Informe a descrição.")
            if ((d.valorCent ?: 0) <= 0) put("valor", "Informe um valor maior que zero.")
            if (d.situacaoInicial !in listOf(SituacaoLancamento.PREVISTA, SituacaoLancamento.PENDENTE, SituacaoLancamento.PAGA)) {
                put("situacao", "Situação inválida.")
            }
            if (d.repeticoesMensais !in 1..Recorrencia.MAXIMO) put("repeticoes", "Repetições de 1 a ${Recorrencia.MAXIMO} meses.")
            if (d.situacaoInicial == SituacaoLancamento.PAGA && d.repeticoesMensais > 1) {
                put("repeticoes", "Lançamento já pago não se repete; repita como pendente ou previsto.")
            }
            if (d.formaPagamentoId != null && formaDao.obter(d.formaPagamentoId) == null) put("forma", "Forma de pagamento inválida.")
        }
        if (erros.isNotEmpty()) return@withTransaction ResultadoGasto.Invalido(erros) to emptyList()

        val competencias = Recorrencia.mensal(d.dataCompetencia, d.repeticoesMensais)
        val vencimentos = Recorrencia.mensal(d.vencimento, d.repeticoesMensais)
        val grupo = if (d.repeticoesMensais > 1) UUID.randomUUID().toString() else null
        val agora = Instant.now().toString()
        val paga = d.situacaoInicial == SituacaoLancamento.PAGA
        val novos = competencias.indices.map { i ->
                LancamentoEntity(
                    id = UUID.randomUUID().toString(),
                    categoriaId = d.categoriaId!!,
                    fornecedorId = d.fornecedorId,
                    descricao = d.descricao.trim(),
                    valorCent = d.valorCent!!,
                    dataCompetencia = competencias[i].toString(),
                    vencimento = vencimentos[i].toString(),
                    situacao = d.situacaoInicial,
                    dataPagamento = if (paga) dataPagamentoInicial.toString() else null,
                    formaPagamentoId = if (paga) d.formaPagamentoId else null,
                    grupoRecorrenciaId = grupo,
                    numeroRecorrencia = if (grupo != null) i + 1 else null,
                    observacoes = d.observacoes?.trim()?.ifEmpty { null },
                    criadoEm = agora,
                    dispositivoId = dispositivo.id,
                )
            }
        lancamentoDao.inserirTodos(novos)
        ResultadoGasto.Sucesso to novos.map { it.id }
    }

    /**
     * Edita um lançamento já salvo. Conta paga só aceita nome, fornecedor e observações (para mudar valor ou datas,
     * desfaça o pagamento antes). Conta cancelada não se edita. Repetições não são alteradas: cada mês é editado à parte.
     */
    suspend fun editar(id: String, d: LancamentoParaSalvar): ResultadoGasto = db.withTransaction {
        val l = lancamentoDao.obter(id) ?: return@withTransaction ResultadoGasto.Invalido(mapOf("geral" to "Conta não encontrada."))
        if (l.situacao == SituacaoLancamento.CANCELADA) {
            return@withTransaction ResultadoGasto.Invalido(mapOf("geral" to "Conta cancelada não pode ser editada."))
        }
        val paga = l.situacao == SituacaoLancamento.PAGA
        val erros = buildMap {
            if (d.descricao.isBlank()) put("descricao", "Informe o nome da conta.")
            if (!paga) {
                if (d.categoriaId == null || categoriaDao.obter(d.categoriaId) == null) put("categoria", "Escolha a categoria.")
                if ((d.valorCent ?: 0) <= 0) put("valor", "Informe um valor maior que zero.")
            }
        }
        if (erros.isNotEmpty()) return@withTransaction ResultadoGasto.Invalido(erros)
        val novo = if (paga) {
            l.copy(descricao = d.descricao.trim(), fornecedorId = d.fornecedorId, observacoes = d.observacoes?.trim()?.ifEmpty { null })
        } else {
            val situacao = if (d.situacaoInicial == SituacaoLancamento.PREVISTA) SituacaoLancamento.PREVISTA else SituacaoLancamento.PENDENTE
            l.copy(
                categoriaId = d.categoriaId!!, fornecedorId = d.fornecedorId, descricao = d.descricao.trim(), valorCent = d.valorCent!!,
                dataCompetencia = d.dataCompetencia.toString(), vencimento = d.vencimento.toString(), situacao = situacao,
                observacoes = d.observacoes?.trim()?.ifEmpty { null },
            )
        }
        lancamentoDao.atualizar(novo)
        ResultadoGasto.Sucesso
    }

    /** Marca como pago (pendente ou previsto). */
    suspend fun pagar(id: String, dataPagamento: LocalDate, formaPagamentoId: String?): String? {
        val l = lancamentoDao.obter(id) ?: return "Lançamento não encontrado."
        if (l.situacao != SituacaoLancamento.PENDENTE && l.situacao != SituacaoLancamento.PREVISTA) {
            return "Só é possível pagar lançamentos pendentes ou previstos."
        }
        if (formaPagamentoId != null && formaDao.obter(formaPagamentoId) == null) return "Forma de pagamento inválida."
        lancamentoDao.atualizar(
            l.copy(situacao = SituacaoLancamento.PAGA, dataPagamento = dataPagamento.toString(), formaPagamentoId = formaPagamentoId),
        )
        return null
    }

    /** Desfaz um pagamento lançado por engano: volta a pendente. */
    suspend fun desfazerPagamento(id: String): String? {
        val l = lancamentoDao.obter(id) ?: return "Lançamento não encontrado."
        if (l.situacao != SituacaoLancamento.PAGA) return "O lançamento não está pago."
        lancamentoDao.atualizar(l.copy(situacao = SituacaoLancamento.PENDENTE, dataPagamento = null, formaPagamentoId = null))
        return null
    }

    /** Confirma uma previsão como conta a pagar. */
    suspend fun confirmarPrevisao(id: String): String? {
        val l = lancamentoDao.obter(id) ?: return "Lançamento não encontrado."
        if (l.situacao != SituacaoLancamento.PREVISTA) return "O lançamento não é uma previsão."
        lancamentoDao.atualizar(l.copy(situacao = SituacaoLancamento.PENDENTE))
        return null
    }

    /** Cancela (não apaga). Lançamento pago precisa ter o pagamento desfeito antes. */
    suspend fun cancelar(id: String): String? {
        val l = lancamentoDao.obter(id) ?: return "Lançamento não encontrado."
        if (l.situacao == SituacaoLancamento.PAGA) return "Desfaça o pagamento antes de cancelar."
        if (l.situacao == SituacaoLancamento.CANCELADA) return null
        lancamentoDao.atualizar(l.copy(situacao = SituacaoLancamento.CANCELADA))
        return null
    }

    companion object {
        val PADROES = listOf(
            "Mercadoria para revenda" to TipoGasto.MERCADORIA,
            "Frete e transporte de compras" to TipoGasto.MERCADORIA,
            "Aluguel" to TipoGasto.FIXA,
            "Energia elétrica" to TipoGasto.FIXA,
            "Água" to TipoGasto.FIXA,
            "Internet e telefone" to TipoGasto.FIXA,
            "Salários e retirada" to TipoGasto.FIXA,
            "Sistemas e mensalidades" to TipoGasto.FIXA,
            "Embalagens" to TipoGasto.VARIAVEL,
            "Comissões" to TipoGasto.VARIAVEL,
            "Taxas de cartão e pagamento" to TipoGasto.VARIAVEL,
            "Impostos sobre vendas" to TipoGasto.VARIAVEL,
            "Materiais de trabalho" to TipoGasto.OPERACIONAL,
            "Manutenção" to TipoGasto.OPERACIONAL,
            "Móveis e equipamentos" to TipoGasto.INVESTIMENTO,
            "Divulgação e marketing" to TipoGasto.INVESTIMENTO,
            "Juros e encargos" to TipoGasto.FINANCEIRA,
            "Tarifas bancárias" to TipoGasto.FINANCEIRA,
        )
    }
}
