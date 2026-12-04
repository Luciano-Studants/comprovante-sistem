package br.com.comprovantesistem.comprovante

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Picture
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import br.com.comprovantesistem.domain.comprovante.ComprovanteDados
import br.com.comprovantesistem.domain.comprovante.TipoDocumento
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Desenha um comprovante a partir do snapshot guardado. O mesmo desenho gera PNG e PDF,
 * então os dois formatos sempre mostram o mesmo conteúdo.
 */
class ComprovanteRenderer {

    private class Pintor(val canvas: Canvas, val largura: Int, val estilo: EstiloComprovante) {
        val margem = 40f
        val util get() = largura - 2 * margem
        var y = margem

        private fun tinta(tamanho: Float, negrito: Boolean, cor: Int = Color.BLACK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamanho
            color = cor
            typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun bloco(texto: String, tamanho: Float = 22f, negrito: Boolean = false, cor: Int = Color.BLACK, alinhamento: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL) {
            if (texto.isBlank()) return
            val layout = StaticLayout.Builder.obtain(texto, 0, texto.length, tinta(tamanho, negrito, cor), util.toInt())
                .setAlignment(alinhamento)
                .build()
            canvas.save()
            canvas.translate(margem, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 6f
        }

        /** Linha com texto à esquerda (quebra se preciso) e valor à direita. */
        fun linha(esq: String, dir: String, tamanho: Float = 22f, negrito: Boolean = false) {
            val paint = tinta(tamanho, negrito)
            val larguraDir = paint.measureText(dir)
            val larguraEsq = (util - larguraDir - 16f).coerceAtLeast(80f)
            val layout = StaticLayout.Builder.obtain(esq, 0, esq.length, paint, larguraEsq.toInt()).build()
            canvas.save()
            canvas.translate(margem, y)
            layout.draw(canvas)
            canvas.restore()
            canvas.drawText(dir, margem + util - larguraDir, y + layout.getLineBaseline(0).toFloat(), paint)
            y += layout.height + 6f
        }

        fun divisor() {
            val p = Paint().apply { color = Color.argb(110, Color.red(estilo.destaque), Color.green(estilo.destaque), Color.blue(estilo.destaque)); strokeWidth = 2f }
            y += 4f
            canvas.drawLine(margem, y, margem + util, y, p)
            y += 12f
        }

        fun espaco(v: Float = 10f) { y += v }

        /** Logotipo centralizado no topo, no máximo 120 px de altura. */
        fun logo(bmp: Bitmap) {
            val escala = minOf(util / bmp.width, ALTURA_LOGO / bmp.height)
            val w = bmp.width * escala; val h = bmp.height * escala
            val x = margem + (util - w) / 2f
            canvas.drawBitmap(bmp, null, android.graphics.RectF(x, y, x + w, y + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            y += h + 12f
        }
    }

    private fun desenhar(canvas: Canvas, largura: Int, d: ComprovanteDados, estilo: EstiloComprovante): Int {
        val p = Pintor(canvas, largura, estilo)
        val centro = Layout.Alignment.ALIGN_CENTER
        estilo.logo?.let { p.logo(it) }
        p.bloco(d.loja.nome, 34f, negrito = true, cor = estilo.destaque, alinhamento = centro)
        d.loja.proprietario?.let { p.bloco(it, 20f, alinhamento = centro) }
        d.loja.documento?.let { p.bloco(it, 20f, alinhamento = centro) }
        d.loja.endereco?.let { p.bloco(it, 20f, alinhamento = centro) }
        listOfNotNull(d.loja.telefone, d.loja.email).joinToString(" · ").let { p.bloco(it, 20f, alinhamento = centro) }
        p.divisor()

        val titulo = if (d.tipo == TipoDocumento.PAGAMENTO) "COMPROVANTE DE PAGAMENTO" else "COMPROVANTE DE VENDA"
        p.bloco(titulo, 28f, negrito = true, cor = estilo.destaque, alinhamento = centro)
        p.bloco("Venda ${d.vendaNumero} · versão ${d.versaoDocumento}", 20f, alinhamento = centro)
        p.espaco()
        p.linha("Cliente", d.clienteNome)
        d.clienteTelefone?.let { p.linha("Telefone", it) }
        p.linha("Data da venda", Datas.isoParaTela(d.dataVenda))
        p.divisor()

        d.pagamento?.let { pg ->
            p.bloco("Pagamento recebido", 24f, negrito = true, cor = estilo.destaque)
            p.linha("Valor", Dinheiro.formatar(pg.valorCent), negrito = true)
            p.linha("Data", Datas.isoParaTela(pg.dataEfetiva))
            p.linha("Forma", pg.forma)
            pg.referencia?.let { p.linha("Referência", it) }
            if (pg.estornadoCent > 0) p.linha("Estornado", Dinheiro.formatar(pg.estornadoCent))
            p.divisor()
        }

        if (d.tipo == TipoDocumento.VENDA) {
            p.bloco("Itens", 24f, negrito = true, cor = estilo.destaque)
            d.itens.forEach { i ->
                val qtd = Numeros.milliParaCampo(i.qtdMilli)
                p.linha("$qtd x ${i.descricao}", Dinheiro.formatar(i.liquidoCent))
                if (i.descontoItemCent > 0) p.bloco("   desconto do item: ${Dinheiro.formatar(i.descontoItemCent)}", 18f, cor = Color.DKGRAY)
            }
            p.divisor()
            p.linha("Subtotal", Dinheiro.formatar(d.subtotalCent))
            if (d.descontoGeralCent > 0) p.linha("Desconto geral", "- " + Dinheiro.formatar(d.descontoGeralCent))
            p.linha("Total", Dinheiro.formatar(d.totalCent), 26f, negrito = true)
            p.divisor()
            if (d.parcelas.isNotEmpty()) {
                p.bloco("Parcelas", 24f, negrito = true, cor = estilo.destaque)
                d.parcelas.forEach { p.linha("${it.numero}. ${Datas.isoParaTela(it.data)}", Dinheiro.formatar(it.valorCent)) }
                p.divisor()
            }
        } else {
            p.linha("Total da venda", Dinheiro.formatar(d.totalCent))
        }

        p.linha("Recebido até a emissão", Dinheiro.formatar(d.recebidoCent))
        p.linha("Saldo", Dinheiro.formatar(d.saldoCent), 24f, negrito = true)
        p.linha("Situação", d.situacao, negrito = true)
        d.observacoes?.let { p.espaco(); p.bloco("Observações: $it", 20f) }
        p.divisor()
        d.loja.rodape?.let { p.bloco(it, 20f, alinhamento = centro) }
        val emissao = runCatching {
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.of("America/Sao_Paulo")).format(Instant.parse(d.emitidoEm))
        }.getOrDefault(d.emitidoEm)
        p.bloco("Emitido em $emissao", 18f, cor = Color.DKGRAY, alinhamento = centro)
        p.bloco("Documento comercial sem valor fiscal", 18f, cor = Color.DKGRAY, alinhamento = centro)
        return (p.y + p.margem).toInt()
    }

    private fun gravar(d: ComprovanteDados, estilo: EstiloComprovante): Pair<Picture, Int> {
        val pic = Picture()
        // primeira passada: mede a altura; a Picture é regravada com a altura exata
        val medida = Picture()
        val altura = desenhar(medida.beginRecording(LARGURA, 20_000), LARGURA, d, estilo).also { medida.endRecording() }
        desenhar(pic.beginRecording(LARGURA, altura), LARGURA, d, estilo)
        pic.endRecording()
        return pic to altura
    }

    fun png(d: ComprovanteDados, estilo: EstiloComprovante = EstiloComprovante()): ByteArray {
        val (pic, altura) = gravar(d, estilo)
        val bmp = Bitmap.createBitmap(LARGURA, altura, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(estilo.fundo)
        c.drawPicture(pic)
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    fun pdf(d: ComprovanteDados, estilo: EstiloComprovante = EstiloComprovante()): ByteArray {
        val (pic, altura) = gravar(d, estilo)
        val escala = PDF_LARGURA / LARGURA.toFloat()
        val doc = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(PDF_LARGURA, (altura * escala).toInt().coerceAtLeast(1), 1).create()
        val pagina = doc.startPage(info)
        pagina.canvas.drawColor(estilo.fundo)
        pagina.canvas.scale(escala, escala)
        pagina.canvas.drawPicture(pic)
        doc.finishPage(pagina)
        return ByteArrayOutputStream().use { out ->
            doc.writeTo(out)
            doc.close()
            out.toByteArray()
        }
    }

    private companion object {
        const val LARGURA = 800
        const val PDF_LARGURA = 595
        const val ALTURA_LOGO = 120f
    }
}
