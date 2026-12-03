package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.CategoriaGastoDao
import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.dao.RelatorioDao
import br.com.comprovantesistem.domain.relatorios.CalculoRelatorio
import br.com.comprovantesistem.domain.relatorios.DadosPeriodo
import br.com.comprovantesistem.domain.relatorios.GastoRelatorio
import br.com.comprovantesistem.domain.relatorios.ItemRelatorio
import br.com.comprovantesistem.domain.relatorios.Periodo
import br.com.comprovantesistem.domain.relatorios.RelatorioPeriodo
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class RelatorioRepository @Inject constructor(
    private val dao: RelatorioDao,
    private val lancamentos: LancamentoDao,
    private val categorias: CategoriaGastoDao,
) {
    suspend fun gerar(p: Periodo): RelatorioPeriodo {
        val ini = p.inicio.toString(); val fim = p.fim.toString()
        val tipoPorCategoria = categorias.listarTodas().first().associate { it.id to it.tipo }
        val gastos = lancamentos.doPeriodoUmaVez(ini, fim).mapNotNull { l ->
            tipoPorCategoria[l.categoriaId]?.let { GastoRelatorio(l.valorCent, it, l.situacao) }
        }
        return CalculoRelatorio.calcular(
            DadosPeriodo(
                totaisVendasCent = dao.totaisVendas(ini, fim),
                itens = dao.itensVendidos(ini, fim).map { ItemRelatorio(it.qtdMilli, it.custoUnitCent) },
                gastos = gastos,
                recebidoBrutoCent = dao.recebido(ini, fim),
                estornadoCent = dao.estornado(ini, fim),
            ),
        )
    }
}
