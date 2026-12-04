package br.com.comprovantesistem.domain.relatorios

import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro

/** Tabela pronta para virar PDF (texto formatado) ou planilha (valores simples). */
data class TabelaRelatorio(
    val titulo: String,
    val periodo: String,
    val colunas: List<String>,
    /** Largura relativa de cada coluna no PDF. */
    val pesos: List<Float>,
    /** Colunas alinhadas à direita (valores em dinheiro). */
    val direita: Set<Int>,
    val linhas: List<List<String>>,
    val linhasPlanilha: List<List<String>>,
    val resumo: List<Pair<String, String>>,
)

data class VendaExport(
    val numero: String,
    val dataIso: String,
    val cliente: String,
    val itens: String,
    val totalCent: Long,
    /** Custo das mercadorias vendidas; null se algum item não tem custo informado. */
    val custoCent: Long?,
    val recebidoCent: Long,
    val saldoCent: Long,
)

data class GastoExport(
    val competenciaIso: String,
    val vencimentoIso: String,
    val descricao: String,
    val categoria: String,
    val tipo: String,
    val fornecedor: String,
    val valorCent: Long,
    val situacao: String,
    val pagoEmIso: String?,
)

object ConstrutorTabelas {
    private fun plano(c: Long): String {
        val abs = kotlin.math.abs(c)
        return (if (c < 0) "-" else "") + "${abs / 100}," + (abs % 100).toString().padStart(2, '0')
    }

    private fun dia(iso: String?) = if (iso.isNullOrBlank()) "" else Datas.isoParaTela(iso)

    private fun textoPeriodo(p: Periodo) = "${Datas.formatar(p.inicio)} a ${Datas.formatar(p.fim)}"

    fun vendas(periodo: Periodo, vendas: List<VendaExport>): TabelaRelatorio {
        val ordenadas = vendas.sortedBy { it.dataIso }
        val colunas = listOf("Data", "Venda", "Cliente", "Produtos", "Total", "Custo", "Lucro", "Recebido", "Falta")
        fun situacaoCusto(v: VendaExport) = v.custoCent
        val linhas = ordenadas.map { v ->
            val lucro = v.custoCent?.let { v.totalCent - it }
            listOf(
                dia(v.dataIso), v.numero, v.cliente, v.itens, Dinheiro.formatar(v.totalCent),
                v.custoCent?.let(Dinheiro::formatar) ?: "—", lucro?.let(Dinheiro::formatar) ?: "—",
                Dinheiro.formatar(v.recebidoCent), Dinheiro.formatar(v.saldoCent),
            )
        }
        val planilha = ordenadas.map { v ->
            val lucro = v.custoCent?.let { v.totalCent - it }
            listOf(
                dia(v.dataIso), v.numero, v.cliente, v.itens, plano(v.totalCent),
                v.custoCent?.let(::plano) ?: "", lucro?.let(::plano) ?: "", plano(v.recebidoCent), plano(v.saldoCent),
            )
        }
        val total = ordenadas.sumOf { it.totalCent }
        val custo = ordenadas.sumOf { it.custoCent ?: 0L }
        val semCusto = ordenadas.count { it.custoCent == null }
        val resumo = buildList {
            add("Vendas no período" to ordenadas.size.toString())
            add("Faturamento" to Dinheiro.formatar(total))
            add("Custo das mercadorias" to Dinheiro.formatar(custo))
            add("Lucro bruto" to Dinheiro.formatar(total - custo))
            add("Já recebido" to Dinheiro.formatar(ordenadas.sumOf { it.recebidoCent }))
            add("Ainda a receber" to Dinheiro.formatar(ordenadas.sumOf { it.saldoCent }))
            if (semCusto > 0) add("Atenção" to "$semCusto venda(s) com produto sem custo informado")
        }
        return TabelaRelatorio(
            "Relatório de vendas", textoPeriodo(periodo), colunas,
            listOf(1.2f, 0.9f, 2f, 3.2f, 1.5f, 1.5f, 1.5f, 1.5f, 1.5f), setOf(4, 5, 6, 7, 8), linhas, planilha, resumo,
        )
    }

    fun rotuloTipo(tipo: String) = when (tipo) {
        "mercadoria" -> "Mercadoria"
        "fixa" -> "Fixa"
        "variavel" -> "Variável"
        "operacional" -> "Operacional"
        "investimento" -> "Investimento"
        "financeira" -> "Financeira"
        else -> tipo
    }

    fun rotuloSituacaoGasto(s: String) = when (s) {
        "paga" -> "Pago"
        "pendente" -> "A pagar"
        "prevista" -> "Previsto"
        "cancelada" -> "Cancelado"
        else -> s
    }

    fun gastos(periodo: Periodo, gastos: List<GastoExport>): TabelaRelatorio {
        val validos = gastos.filter { it.situacao != "cancelada" }.sortedBy { it.competenciaIso }
        val colunas = listOf("Data", "Conta", "Categoria", "Tipo", "Fornecedor", "Situação", "Valor")
        val linhas = validos.map { g ->
            listOf(
                dia(g.competenciaIso), g.descricao, g.categoria, rotuloTipo(g.tipo), g.fornecedor.ifBlank { "—" },
                rotuloSituacaoGasto(g.situacao) + if (g.situacao == "paga" && g.pagoEmIso != null) " em ${dia(g.pagoEmIso)}" else "",
                Dinheiro.formatar(g.valorCent),
            )
        }
        val planilha = validos.map { g ->
            listOf(
                dia(g.competenciaIso), g.descricao, g.categoria, rotuloTipo(g.tipo), g.fornecedor,
                rotuloSituacaoGasto(g.situacao), plano(g.valorCent),
            )
        }
        val resumo = buildList {
            add("Total de contas e despesas" to Dinheiro.formatar(validos.sumOf { it.valorCent }))
            add("Já pagas" to Dinheiro.formatar(validos.filter { it.situacao == "paga" }.sumOf { it.valorCent }))
            add("Ainda em aberto" to Dinheiro.formatar(validos.filter { it.situacao != "paga" }.sumOf { it.valorCent }))
            validos.groupBy { it.tipo }.entries.sortedByDescending { e -> e.value.sumOf { it.valorCent } }.forEach { (tipo, lista) ->
                add("  ${rotuloTipo(tipo)}" to Dinheiro.formatar(lista.sumOf { it.valorCent }))
            }
        }
        return TabelaRelatorio(
            "Relatório de gastos", textoPeriodo(periodo), colunas,
            listOf(1.2f, 3f, 2f, 1.7f, 2f, 2f, 1.6f), setOf(6), linhas, planilha, resumo,
        )
    }
}

object ExportCsv {
    private fun campo(t: String): String = if (t.any { it == ';' || it == '"' || it == '\n' }) "\"" + t.replace("\"", "\"\"") + "\"" else t

    /** CSV com ponto e vírgula e BOM, para abrir direto no Excel/Planilhas em português. */
    fun gerar(t: TabelaRelatorio): String = buildString {
        append('﻿')
        append(campo(t.titulo)).append(';').append(campo(t.periodo)).append("\r\n")
        append(t.colunas.joinToString(";") { campo(it) }).append("\r\n")
        t.linhasPlanilha.forEach { append(it.joinToString(";") { c -> campo(c) }).append("\r\n") }
        append("\r\n")
        t.resumo.forEach { (k, v) -> append(campo(k.trim())).append(';').append(campo(v)).append("\r\n") }
    }
}
