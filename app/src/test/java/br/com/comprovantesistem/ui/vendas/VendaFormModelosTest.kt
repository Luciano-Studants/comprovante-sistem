package br.com.comprovantesistem.ui.vendas

import br.com.comprovantesistem.data.local.entity.ClienteEntity
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VendaFormModelosTest {

    private val cliente = ClienteEntity(
        id = "c1", nome = "Maria", telefone = "+5591999990000", criadoEm = "2026-12-01T00:00:00Z", dispositivoId = "d",
    )

    private fun base() = VendaFormState(
        cliente = cliente,
        dataVenda = "01/12/2026",
        itens = listOf(
            ItemForm(descricao = "Camiseta", qtd = "2", preco = "50,00"),
            ItemForm(descricao = "Boné", qtd = "1", preco = "30,00"),
        ),
    )

    @Test
    fun previaCalculaTotais() {
        val p = base().previa()
        assertNull(p.erroValores)
        assertEquals(13_000L, p.calculada!!.totalCent)
    }

    @Test
    fun descontoPorItemEGeral() {
        val f = base().copy(
            itens = base().itens.mapIndexed { i, it ->
                if (i == 0) it.copy(tipoDesconto = TipoDescontoForm.PERCENTUAL, valorDesconto = "10") else it
            },
            descontoGeralTipo = TipoDescontoForm.PERCENTUAL,
            descontoGeral = "10",
        )
        val c = f.previa().calculada!!
        assertEquals(12_000L, c.subtotalCent)       // 90,00 + 30,00
        assertEquals(1_200L, c.descontoGeralCent)
        assertEquals(10_800L, c.totalCent)
    }

    @Test
    fun aVistaGeraUmVencimentoNaDataDaVenda() {
        val p = base().previa()
        assertEquals(listOf(LocalDate.of(2026, 12, 1)), p.vencimentos!!.map { it.dataPrevista })
        assertEquals(13_000L, p.vencimentos!!.sumOf { it.valorCent })
    }

    @Test
    fun parceladoDivideSemResiduo() {
        val f = base().copy(
            itens = listOf(ItemForm(descricao = "Item", qtd = "1", preco = "100,00")),
            modo = ModoPagamento.PARCELADO,
            qtdParcelas = "3",
            primeiraParcela = "10/01/2027",
        )
        val v = f.previa().vencimentos!!
        assertEquals(listOf(3_334L, 3_333L, 3_333L), v.map { it.valorCent })
        assertEquals(LocalDate.of(2027, 3, 10), v.last().dataPrevista)
    }

    @Test
    fun personalizadoExigeSomaIgualAoTotal() {
        val ruim = base().copy(
            modo = ModoPagamento.PERSONALIZADO,
            vencimentos = listOf(
                VencimentoForm(valor = "100,00", data = "10/12/2026"),
                VencimentoForm(valor = "20,00", data = "10/01/2027"),
            ),
        ).previa()
        assertNull(ruim.vencimentos)
        assertTrue(ruim.erroPagamento!!.contains("difere do total"))

        val bom = base().copy(
            modo = ModoPagamento.PERSONALIZADO,
            vencimentos = listOf(
                VencimentoForm(valor = "100,00", data = "10/12/2026"),
                VencimentoForm(valor = "30,00", data = "10/01/2027"),
            ),
        ).previa()
        assertNotNull(bom.vencimentos)
        assertNull(bom.erroPagamento)
    }

    @Test
    fun valoresInvalidosGeramMensagens() {
        val qtd = base().copy(itens = listOf(ItemForm(descricao = "X", qtd = "0", preco = "10"))).previa()
        assertEquals("Item 1: quantidade inválida.", qtd.erroValores)

        val preco = base().copy(itens = listOf(ItemForm(descricao = "X", qtd = "1", preco = "abc"))).previa()
        assertEquals("Item 1: preço inválido.", preco.erroValores)

        val desc = base().copy(descontoGeralTipo = TipoDescontoForm.PERCENTUAL, descontoGeral = "150").previa()
        assertTrue(desc.erroValores!!.contains("percentual inválido"))

        val maior = base().copy(descontoGeralTipo = TipoDescontoForm.FIXO, descontoGeral = "999,00").previa()
        assertTrue(maior.erroValores!!.contains("Desconto maior"))
    }

    @Test
    fun paraSalvarExigeClienteEDataValida() {
        assertEquals("Selecione o cliente.", base().copy(cliente = null).paraSalvar().second)
        assertTrue(base().copy(dataVenda = "31/02/2026").paraSalvar().second!!.contains("Data da venda"))
        val (venda, erro) = base().paraSalvar()
        assertNull(erro)
        assertEquals("c1", venda!!.clienteId)
        assertEquals(2, venda.itens.size)
        assertEquals(2_000L, venda.itens[0].qtdMilli)
    }

    @Test
    fun rascunhoPodeIrSemCondicoesValidasMasFinalizarExigeNoRepositorio() {
        val f = base().copy(modo = ModoPagamento.PARCELADO, qtdParcelas = "x")
        val (venda, erro) = f.paraSalvar()
        assertNull(erro)
        assertNull(venda!!.vencimentos)   // condições inválidas não são enviadas
    }
}
