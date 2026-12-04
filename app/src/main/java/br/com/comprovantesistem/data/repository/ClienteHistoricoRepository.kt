package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.ClienteDao
import br.com.comprovantesistem.data.local.dao.VencimentoDao
import br.com.comprovantesistem.data.local.dao.VendaDao
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.calculo.CalculoCliente
import br.com.comprovantesistem.domain.calculo.CalculoFinanceiro
import br.com.comprovantesistem.domain.calculo.ResumoCliente
import br.com.comprovantesistem.domain.calculo.ResumoFinanceiro
import br.com.comprovantesistem.domain.calculo.VencimentoEntrada
import br.com.comprovantesistem.domain.calculo.VendaCliente
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class LinhaHistorico(
    val vendaId: String,
    val numero: String,
    /** AAAA-MM-DD */
    val dataVenda: String,
    val totalCent: Long,
    val status: String,
    val resumo: ResumoFinanceiro,
    val itens: List<br.com.comprovantesistem.data.local.entity.ItemVendaEntity> = emptyList(),
) {
    val cancelada: Boolean get() = status == Status.CANCELADA
    val saldoCent: Long get() = if (cancelada) 0L else maxOf(resumo.saldoCent, 0L)
}

data class HistoricoCliente(
    val cliente: ClienteEntity,
    val resumo: ResumoCliente,
    val vendas: List<LinhaHistorico>,
)

@Singleton
class ClienteHistoricoRepository @Inject constructor(
    private val clienteDao: ClienteDao,
    private val vendaDao: VendaDao,
    private val vencimentoDao: VencimentoDao,
    private val itemVendaDao: br.com.comprovantesistem.data.local.dao.ItemVendaDao,
) {
    suspend fun historico(clienteId: String): HistoricoCliente? {
        val cliente = clienteDao.obter(clienteId) ?: return null
        val hoje = Datas.hoje()
        val linhas = vendaDao.finalizadasDoCliente(clienteId).map { v ->
            val saldo = vendaDao.saldo(v.id)
            val resumo = CalculoFinanceiro.resumir(
                totalCent = v.totalCent,
                recebidoLiquidoCent = saldo?.recebidoLiquidoCent ?: 0,
                ajustesLiquidosCent = saldo?.ajustesLiquidosCent ?: 0,
                vencimentos = vencimentoDao.porVenda(v.id).map {
                    VencimentoEntrada(it.numeroParcela, it.valorCent, LocalDate.parse(it.dataPrevista))
                },
                hoje = hoje,
            )
            LinhaHistorico(v.id, v.numeroOficial?.toString() ?: v.numeroLocal, v.dataVenda, v.totalCent, v.status, resumo, itemVendaDao.porVenda(v.id))
        }
        return HistoricoCliente(
            cliente = cliente,
            resumo = CalculoCliente.resumir(linhas.map { VendaCliente(it.cancelada, it.totalCent, it.resumo) }),
            vendas = linhas,
        )
    }
}
