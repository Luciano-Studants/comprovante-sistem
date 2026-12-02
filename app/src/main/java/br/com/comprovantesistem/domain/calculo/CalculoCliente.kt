package br.com.comprovantesistem.domain.calculo

enum class IndicadorCliente { EM_DIA, PENDENTE, ATRASADO, SEM_MOVIMENTACAO }

/** Uma venda finalizada de um cliente, com seu resumo financeiro. */
data class VendaCliente(
    val cancelada: Boolean,
    val totalCent: Long,
    val resumo: ResumoFinanceiro,
)

data class ResumoCliente(
    val quantidadeVendas: Int,
    val quantidadeCanceladas: Int,
    /** Faturamento das vendas não canceladas (não é recebimento nem lucro). */
    val totalVendidoCent: Long,
    val recebidoCent: Long,
    val emAbertoCent: Long,
    val vencidoCent: Long,
    val indicador: IndicadorCliente,
)

/** Resumo financeiro do cliente. Separa venda (negociado) de recebimento (dinheiro) e de pendência. */
object CalculoCliente {
    fun resumir(vendas: List<VendaCliente>): ResumoCliente {
        val validas = vendas.filterNot { it.cancelada }
        val emAberto = validas.sumOf { maxOf(it.resumo.saldoCent, 0L) }
        val vencido = validas.sumOf { it.resumo.vencidoCent }
        val indicador = when {
            validas.isEmpty() -> IndicadorCliente.SEM_MOVIMENTACAO
            vencido > 0 -> IndicadorCliente.ATRASADO
            emAberto > 0 -> IndicadorCliente.PENDENTE
            else -> IndicadorCliente.EM_DIA
        }
        return ResumoCliente(
            quantidadeVendas = vendas.size,
            quantidadeCanceladas = vendas.size - validas.size,
            totalVendidoCent = validas.sumOf { it.totalCent },
            // recebimentos líquidos de estornos, de todas as vendas (inclusive canceladas: o dinheiro entrou)
            recebidoCent = vendas.sumOf { it.resumo.recebidoLiquidoCent },
            emAbertoCent = emAberto,
            vencidoCent = vencido,
            indicador = indicador,
        )
    }
}
