package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.ProdutoDao
import br.com.comprovantesistem.data.local.dao.RelatorioDao
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.alertas.Alerta
import br.com.comprovantesistem.domain.alertas.CompraFrete
import br.com.comprovantesistem.domain.alertas.CustoHistorico
import br.com.comprovantesistem.domain.alertas.DadosAlertas
import br.com.comprovantesistem.domain.alertas.ProdutoAlerta
import br.com.comprovantesistem.domain.alertas.RegrasAlertas
import br.com.comprovantesistem.domain.precificacao.EntradaPreco
import br.com.comprovantesistem.domain.precificacao.Precificacao
import br.com.comprovantesistem.domain.relatorios.Periodos
import br.com.comprovantesistem.domain.relatorios.TipoPeriodo
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class AlertasRepository @Inject constructor(
    private val relatorioDao: RelatorioDao,
    private val produtoDao: ProdutoDao,
    private val parametros: ParametrosPrecificacaoRepository,
    private val gastos: GastosRepository,
    private val relatorios: RelatorioRepository,
    private val estoque: EstoqueRepository,
) {
    suspend fun avaliar(): List<Alerta> {
        val p = parametros.atual().first()
        val hoje = Datas.hoje()
        val mesAtual = YearMonth.from(hoje)
        val fixasAtual = gastos.fixasDoMes(mesAtual)
        val fixasAnt = gastos.fixasDoMes(mesAtual.minusMonths(1))
        val fixasBase = p.fixasMensaisCent ?: fixasAtual
        val fixaPorUnidade = Precificacao.fixaPorUnidade(fixasBase, p.volumePrevistoMilli)
        val historico = relatorioDao.historicoCustos().groupBy { it.produtoId }
        val produtos = produtoDao.listarAtivos().first().map { prod ->
            ProdutoAlerta(
                prod.id, prod.nome, prod.precoCent,
                EntradaPreco(prod.custoCent, p.embalagemCent, p.taxaFixaCent, p.impostosBp, p.comissaoBp, p.taxaPagamentoBp, fixaPorUnidade),
                historico[prod.id].orEmpty().map { CustoHistorico(it.custoUnitCent, it.dataVigencia) },
            )
        }
        val mesAnt = relatorios.gerar(Periodos.doTipo(TipoPeriodo.MES, hoje.withDayOfMonth(1).minusDays(1)))
        return RegrasAlertas.avaliar(
            DadosAlertas(
                produtos = produtos,
                compras = relatorioDao.comprasAtivas().map { CompraFrete(it.freteCent, it.totalCent) },
                margemDesejadaBp = p.margemDesejadaBp,
                fixasMesAtualCent = fixasAtual,
                fixasMesAnteriorCent = fixasAnt,
                mesAnteriorVendas = mesAnt.vendas,
                mesAnteriorResultadoCent = mesAnt.resultadoEstimadoCent,
                mesAnteriorTeveLancamentos = mesAnt.gastosPorTipoCent.isNotEmpty(),
                estoqueBaixo = estoque.produtosComEstoqueBaixo().map { br.com.comprovantesistem.domain.alertas.EstoqueBaixoAlerta(it.id, it.nomeCompleto(), it.estoqueMilli, it.estoqueMinimoMilli) },
            ),
        )
    }
}
