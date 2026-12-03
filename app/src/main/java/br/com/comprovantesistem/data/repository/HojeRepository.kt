package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.dao.VencimentoDao
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.hoje.CalculoHoje
import br.com.comprovantesistem.domain.hoje.DadosVenda
import br.com.comprovantesistem.domain.hoje.ParcelaPrevista
import br.com.comprovantesistem.domain.hoje.ResumoHoje
import br.com.comprovantesistem.domain.hoje.SituacaoVenda
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

@Singleton
class HojeRepository @Inject constructor(
    private val vendas: VendaRepository,
    private val vencimentoDao: VencimentoDao,
    private val lancamentoDao: LancamentoDao,
) {
    private suspend fun parcelas(hoje: String): List<ParcelaPrevista> =
        vencimentoDao.ate(hoje).map { ParcelaPrevista(it.vendaId, it.valorCent, it.dataPrevista) }

    /** Situação de cada venda (id -> situação), atualizada quando vendas ou recebimentos mudam. */
    fun situacoes(): Flow<Map<String, SituacaoVenda>> = vendas.listagem().map { lista ->
        val hoje = Datas.hoje().toString()
        val ps = parcelas(hoje).groupBy { it.vendaId }
        lista.associate { v ->
            v.id to CalculoHoje.situacao(DadosVenda(v.id, v.status, v.totalCent, v.saldoCent), ps[v.id].orEmpty(), hoje)
        }
    }

    fun resumo(): Flow<ResumoHoje> = combine(vendas.listagem(), lancamentoDao.emAberto()) { lista, contas ->
        val hoje = Datas.hoje().toString()
        CalculoHoje.resumo(
            vendas = lista.map { DadosVenda(it.id, it.status, it.totalCent, it.saldoCent) },
            parcelas = parcelas(hoje),
            contasAbertas = contas.map { it.vencimento to it.valorCent },
            hoje = hoje,
        )
    }
}
