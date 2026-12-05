package br.com.comprovantesistem.domain.alertas

import br.com.comprovantesistem.domain.precificacao.EntradaPreco
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertasTest {
    private fun produto(preco: Long, custo: Long = 1_000, hist: List<Long> = emptyList(), fixa: Long = 0) = ProdutoAlerta(
        "p", "Camisa", preco, EntradaPreco(custoCent = custo, fixaPorUnidadeCent = fixa),
        hist.mapIndexed { i, c -> CustoHistorico(c, "2026-0${9 - i}-01") },
    )

    private fun dados(
        produtos: List<ProdutoAlerta> = emptyList(),
        compras: List<CompraFrete> = emptyList(),
        fixasAtual: Long = 0, fixasAnt: Long = 0,
        vendas: Int = 5, resultado: Long = 1_000, lanc: Boolean = true,
    ) = DadosAlertas(produtos, compras, 3_000, fixasAtual, fixasAnt, vendas, resultado, lanc)

    private fun codigos(d: DadosAlertas) = RegrasAlertas.avaliar(d).map { it.codigo }

    @Test fun custoSubiuAcimaDe5PorCento() {
        assertTrue("custo_subiu" in codigos(dados(listOf(produto(2_000, hist = listOf(1_100, 1_000))))))
        assertTrue("custo_subiu" !in codigos(dados(listOf(produto(2_000, hist = listOf(1_040, 1_000))))))
        assertTrue("custo_subiu" !in codigos(dados(listOf(produto(2_000, hist = listOf(900, 1_000))))))
        assertTrue("custo_subiu" !in codigos(dados(listOf(produto(2_000, hist = listOf(1_100))))))
    }

    @Test fun precoAbaixoDoMinimoEhAlta() {
        val a = RegrasAlertas.avaliar(dados(listOf(produto(800)))).first { it.codigo == "venda_abaixo_minimo" }
        assertEquals(Gravidade.ALTA, a.gravidade)
    }

    @Test fun precoEntreMinimoEEquilibrioNaoCobreFixas() {
        assertEquals(listOf("prejuizo_com_fixas"), codigos(dados(listOf(produto(1_100, fixa = 500)))))
    }

    @Test fun margemBaixaEhSoInformativa() {
        // custo 1000, margem 3000bp: recomendado ceil(1000*10000/7000)=1429; a 1200 há lucro mas margem < 30%
        val a = RegrasAlertas.avaliar(dados(listOf(produto(1_200)))).single()
        assertEquals("margem_baixa", a.codigo); assertEquals(Gravidade.INFO, a.gravidade)
    }

    @Test fun precoSaudavelNaoGeraAlerta() {
        assertTrue(codigos(dados(listOf(produto(2_000)))).isEmpty())
    }

    @Test fun produtoSemCustoOuPrecoEhIgnorado() {
        assertTrue(codigos(dados(listOf(produto(0), produto(500, custo = 0)))).isEmpty())
    }

    @Test fun freteAcimaDoHabitualExigeHistorico() {
        val alto = listOf(CompraFrete(2_000, 10_000), CompraFrete(500, 10_000), CompraFrete(500, 10_000))
        assertTrue("frete_alto" in codigos(dados(compras = alto)))
        assertTrue("frete_alto" !in codigos(dados(compras = alto.take(2))))
        val normal = listOf(CompraFrete(520, 10_000), CompraFrete(500, 10_000), CompraFrete(500, 10_000))
        assertTrue("frete_alto" !in codigos(dados(compras = normal)))
    }

    @Test fun fixasCrescendoAcimaDe10PorCento() {
        assertTrue("fixas_crescendo" in codigos(dados(fixasAtual = 1_150, fixasAnt = 1_000)))
        assertTrue("fixas_crescendo" !in codigos(dados(fixasAtual = 1_050, fixasAnt = 1_000)))
        assertTrue("fixas_crescendo" !in codigos(dados(fixasAtual = 500, fixasAnt = 0)))
    }

    @Test fun resultadoDoMesAnterior() {
        assertTrue("vendas_insuficientes" in codigos(dados(resultado = -500)))
        assertEquals(listOf("sem_dados"), codigos(dados(vendas = 0, lanc = false)))
        assertTrue(codigos(dados(vendas = 0, lanc = true, resultado = 0)).isEmpty())
    }

    @Test fun ordenaPorGravidade() {
        val l = RegrasAlertas.avaliar(dados(listOf(produto(800)), resultado = -1, fixasAtual = 2_000, fixasAnt = 1_000))
        assertEquals(l.sortedBy { it.gravidade }.map { it.codigo }, l.map { it.codigo })
        assertEquals(Gravidade.ALTA, l.first().gravidade)
    }

    @Test fun estoqueZeradoEBaixoGeramAlertas() {
        val base = dados(emptyList())
        val d = base.copy(estoqueBaixo = listOf(
            EstoqueBaixoAlerta("a", "Camisa P", 0, 2_000),
            EstoqueBaixoAlerta("b", "Calça M", 1_000, 2_000),
        ))
        val r = RegrasAlertas.avaliar(d)
        assertTrue(r.any { it.codigo == "ESTOQUE_ZERADO_a" && it.gravidade == Gravidade.ALTA })
        assertTrue(r.any { it.codigo == "ESTOQUE_BAIXO_b" && it.gravidade == Gravidade.MEDIA })
        assertTrue(RegrasAlertas.avaliar(base).none { it.codigo.startsWith("ESTOQUE") })
    }
}
