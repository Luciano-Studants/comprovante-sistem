package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.CategoriaGastoDao
import br.com.comprovantesistem.data.local.dao.FornecedorDao
import br.com.comprovantesistem.data.local.dao.ItemVendaDao
import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.relatorios.ConstrutorTabelas
import br.com.comprovantesistem.domain.relatorios.GastoExport
import br.com.comprovantesistem.domain.relatorios.Periodo
import br.com.comprovantesistem.domain.relatorios.TabelaRelatorio
import br.com.comprovantesistem.domain.relatorios.VendaExport
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Monta as tabelas dos relatórios de vendas e de gastos de um período. */
@Singleton
class ExportacaoRepository @Inject constructor(
    private val vendas: VendaRepository,
    private val itens: ItemVendaDao,
    private val lancamentos: LancamentoDao,
    private val categorias: CategoriaGastoDao,
    private val fornecedores: FornecedorDao,
) {
    suspend fun vendas(p: Periodo): TabelaRelatorio {
        val ini = p.inicio.toString(); val fim = p.fim.toString()
        val linhas = vendas.listagem().first()
            .filter { (it.status == Status.ATIVA || it.status == Status.CONCLUIDA) && it.dataVenda in ini..fim }
            .map { v ->
                val its = itens.porVenda(v.id)
                val custo = if (its.any { it.custoUnitCent == null }) null
                else its.sumOf { (it.qtdMilli * (it.custoUnitCent ?: 0L) + 500) / 1000 }
                VendaExport(
                    numero = v.numero, dataIso = v.dataVenda, cliente = v.clienteNome,
                    itens = its.joinToString("; ") { "${Numeros.milliParaCampo(it.qtdMilli)} × ${it.descricao}" },
                    totalCent = v.totalCent, custoCent = custo,
                    recebidoCent = (v.totalCent - v.saldoCent).coerceAtLeast(0), saldoCent = v.saldoCent.coerceAtLeast(0),
                )
            }
        return ConstrutorTabelas.vendas(p, linhas)
    }

    suspend fun gastos(p: Periodo): TabelaRelatorio {
        val cats = categorias.listarTodas().first().associateBy { it.id }
        val forn = fornecedores.listarAtivosUmaVez().associate { it.id to it.nome }
        val linhas = lancamentos.doPeriodoUmaVez(p.inicio.toString(), p.fim.toString()).map { l ->
            val c = cats[l.categoriaId]
            GastoExport(
                l.dataCompetencia, l.vencimento, l.descricao, c?.nome ?: "—", c?.tipo ?: "",
                l.fornecedorId?.let { forn[it] }.orEmpty(), l.valorCent, l.situacao, l.dataPagamento,
            )
        }
        return ConstrutorTabelas.gastos(p, linhas)
    }
}
