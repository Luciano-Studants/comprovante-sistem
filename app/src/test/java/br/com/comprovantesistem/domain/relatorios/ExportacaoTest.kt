package br.com.comprovantesistem.domain.relatorios

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportacaoTest {
    private val periodo = Periodo(TipoPeriodo.MES, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))

    @Test fun relatorioDeVendasSomaTudo() {
        val t = ConstrutorTabelas.vendas(
            periodo,
            listOf(
                VendaExport("1", "2026-12-02", "Ana", "1 × Vestido · Tam. M", 10000, 6000, 10000, 0),
                VendaExport("2", "2026-12-01", "Bia", "2 × Saia", 8000, null, 3000, 5000),
            ),
        )
        assertEquals("Bia", t.linhas.first()[2]) // ordenado por data
        assertTrue(t.resumo.any { it.first == "Faturamento" && it.second == "R$ 180,00" })
        assertTrue(t.resumo.any { it.first == "Ainda a receber" && it.second == "R$ 50,00" })
        assertTrue(t.resumo.any { it.first == "Atenção" })
        assertEquals("", t.linhasPlanilha.first()[5]) // custo desconhecido fica vazio
    }

    @Test fun relatorioDeGastosIgnoraCanceladosEAgrupaPorTipo() {
        val t = ConstrutorTabelas.gastos(
            periodo,
            listOf(
                GastoExport("2026-12-05", "2026-12-05", "Aluguel", "Aluguel", "fixa", "", 100000, "paga", "2026-12-05"),
                GastoExport("2026-12-06", "2026-12-10", "Luz", "Energia", "fixa", "", 20000, "pendente", null),
                GastoExport("2026-12-07", "2026-12-07", "Errado", "Outros", "variavel", "", 999, "cancelada", null),
            ),
        )
        assertEquals(2, t.linhas.size)
        assertTrue(t.resumo.any { it.first == "Total de contas e despesas" && it.second == "R$ 1.200,00" })
        assertTrue(t.resumo.any { it.first == "Ainda em aberto" && it.second == "R$ 200,00" })
        assertTrue(t.resumo.any { it.first.trim() == "Fixa" })
    }

    @Test fun csvUsaPontoEVirgulaEEscapa() {
        val t = ConstrutorTabelas.gastos(
            periodo,
            listOf(GastoExport("2026-12-05", "2026-12-05", "Taxa; \"extra\"", "Outros", "variavel", "Loja X", 1250, "paga", "2026-12-05")),
        )
        val csv = ExportCsv.gerar(t)
        assertTrue(csv.startsWith("﻿"))
        assertTrue(csv.contains("\"Taxa; \"\"extra\"\"\""))
        assertTrue(csv.contains(";12,50"))
    }
}
