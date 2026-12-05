package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.dao.MetaMesDao
import br.com.comprovantesistem.data.local.dao.RelatorioDao
import br.com.comprovantesistem.data.local.dao.VencimentoDao
import br.com.comprovantesistem.data.local.entity.MetaMesEntity
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.caixa.CalculoCaixa
import br.com.comprovantesistem.domain.caixa.PrevisaoCaixa
import br.com.comprovantesistem.domain.caixa.ProgressoMeta
import br.com.comprovantesistem.domain.hoje.DadosVenda
import br.com.comprovantesistem.domain.hoje.ParcelaPrevista
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class EstadoCaixa(
    /** Null quando nenhuma meta foi definida. */
    val meta: ProgressoMeta?,
    val previsao: PrevisaoCaixa,
)

@Singleton
class CaixaRepository @Inject constructor(
    private val metaDao: MetaMesDao,
    private val relatorioDao: RelatorioDao,
    private val vencimentoDao: VencimentoDao,
    private val lancamentoDao: LancamentoDao,
    private val vendas: VendaRepository,
    private val dispositivo: DispositivoInfo,
) {
    /** Meta (ou null) e progresso do mês de [hoje]; atualiza quando vendas ou meta mudam. */
    fun progressoDoMes(hoje: LocalDate = Datas.hoje()): Flow<ProgressoMeta?> =
        combine(metaDao.vigente(CalculoCaixa.mesDe(hoje)), vendas.listagem()) { meta, _ ->
            if (meta == null || meta.valorCent <= 0) null else progresso(meta.valorCent, hoje)
        }

    private suspend fun progresso(metaCent: Long, hoje: LocalDate): ProgressoMeta {
        val mes = YearMonth.from(hoje)
        val realizado = relatorioDao.totaisVendas(mes.atDay(1).toString(), mes.atEndOfMonth().toString()).sum()
        return CalculoCaixa.progresso(metaCent, realizado, hoje)
    }

    fun estado(hoje: LocalDate = Datas.hoje()): Flow<EstadoCaixa> =
        combine(progressoDoMes(hoje), vendas.listagem(), lancamentoDao.emAberto()) { meta, lista, contas ->
            val todas = vencimentoDao.ate("9999-12-31").groupBy { it.vendaId }
            val entradas = lista.flatMap { v ->
                val ps = todas[v.id].orEmpty().map { ParcelaPrevista(it.vendaId, it.valorCent, it.dataPrevista) }
                CalculoCaixa.parcelasEmAberto(DadosVenda(v.id, v.status, v.totalCent, v.saldoCent), ps)
            }.map { it.data to it.valorCent }
            val saidas = contas.map { it.vencimento to it.valorCent }
            EstadoCaixa(meta, CalculoCaixa.prever(hoje, entradas, saidas))
        }

    /** Valor 0 (ou vazio) tira a meta do mês. */
    suspend fun definirMeta(valorCent: Long, hoje: LocalDate = Datas.hoje()) {
        val mes = CalculoCaixa.mesDe(hoje)
        if (valorCent <= 0) metaDao.remover(mes) else metaDao.salvar(MetaMesEntity(mes, valorCent, hoje.toString()))
    }

    fun metaAtualCent(hoje: LocalDate = Datas.hoje()): Flow<Long> =
        metaDao.vigente(CalculoCaixa.mesDe(hoje)).map { it?.valorCent ?: 0L }
}
