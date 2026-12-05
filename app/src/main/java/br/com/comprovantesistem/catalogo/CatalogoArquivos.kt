package br.com.comprovantesistem.catalogo

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import br.com.comprovantesistem.data.PersonalizacaoComprovante
import br.com.comprovantesistem.data.carregarFotoProduto
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Monta o catálogo em PDF (foto, nome com tamanho e cor, preço) com a logo e a cor do comprovante. */
@Singleton
class CatalogoArquivos @Inject constructor(
    @ApplicationContext private val context: Context,
    private val personalizacao: PersonalizacaoComprovante,
) {
    fun pdf(nomeLoja: String, produtos: List<ProdutoEntity>): ByteArray {
        val estilo = personalizacao.estilo()
        val doc = PdfDocument()
        val larg = 595
        val alt = 842
        val margem = 28f
        val colunas = 2
        val gap = 14f
        val celLarg = (larg - 2 * margem - gap) / colunas
        val celAlt = 215f
        val fotoAlt = 140f
        val porPagina = colunas * 3

        fun tinta(tamanho: Float, negrito: Boolean, cor: Int = Color.BLACK) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = tamanho
            color = cor
            typeface = if (negrito) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        val paginas = if (produtos.isEmpty()) 1 else (produtos.size + porPagina - 1) / porPagina
        for (pg in 0 until paginas) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(larg, alt, pg + 1).create())
            val c = page.canvas
            c.drawColor(estilo.fundo)
            var topo = margem
            if (pg == 0) {
                estilo.logo?.let { logo ->
                    val h = 44f
                    val w = h * logo.width / logo.height
                    c.drawBitmap(logo, null, RectF(margem, topo, margem + w, topo + h), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                    topo += h + 6
                }
                c.drawText(nomeLoja, margem, topo + 24f, tinta(24f, true, estilo.destaque))
                c.drawText("Catálogo · " + Datas.formatar(Datas.hoje()), margem, topo + 44f, tinta(12f, false, Color.DKGRAY))
                topo += 62f
            } else {
                c.drawText("$nomeLoja · Catálogo", margem, topo + 14f, tinta(12f, true, estilo.destaque))
                topo += 30f
            }
            val fatia = produtos.drop(pg * porPagina).take(porPagina)
            fatia.forEachIndexed { i, p ->
                val x = margem + (i % colunas) * (celLarg + gap)
                val y = topo + (i / colunas) * (celAlt + gap)
                val caixa = RectF(x, y, x + celLarg, y + celAlt)
                c.drawRoundRect(caixa, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
                val areaFoto = RectF(x + 8, y + 8, x + celLarg - 8, y + 8 + fotoAlt)
                val foto = carregarFotoProduto(context, p.fotoArquivo, 700)
                if (foto != null) desenharRecortada(c, foto, areaFoto) else {
                    c.drawRoundRect(areaFoto, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, Color.red(estilo.destaque), Color.green(estilo.destaque), Color.blue(estilo.destaque)) })
                    val t = tinta(12f, false, Color.GRAY)
                    c.drawText("sem foto", areaFoto.centerX() - t.measureText("sem foto") / 2, areaFoto.centerY() + 4, t)
                }
                val nome = StaticLayout.Builder.obtain(p.nomeCompleto(), 0, p.nomeCompleto().length, tinta(12.5f, true), (celLarg - 20).toInt())
                    .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                c.save(); c.translate(x + 10, y + 8 + fotoAlt + 8); nome.draw(c); c.restore()
                c.drawText(Dinheiro.formatar(p.precoCent), x + 10, y + celAlt - 12, tinta(16f, true, estilo.destaque))
                foto?.recycle()
            }
            doc.finishPage(page)
        }
        return ByteArrayOutputStream().also { doc.writeTo(it); doc.close() }.toByteArray()
    }

    private fun desenharRecortada(c: Canvas, bmp: Bitmap, destino: RectF) {
        val proporcaoDestino = destino.width() / destino.height()
        val proporcaoFoto = bmp.width.toFloat() / bmp.height
        val origem = if (proporcaoFoto > proporcaoDestino) {
            val w = (bmp.height * proporcaoDestino).toInt()
            android.graphics.Rect((bmp.width - w) / 2, 0, (bmp.width + w) / 2, bmp.height)
        } else {
            val h = (bmp.width / proporcaoDestino).toInt()
            android.graphics.Rect(0, (bmp.height - h) / 2, bmp.width, (bmp.height + h) / 2)
        }
        c.save()
        val caminho = android.graphics.Path().apply { addRoundRect(destino, 10f, 10f, android.graphics.Path.Direction.CW) }
        c.clipPath(caminho)
        c.drawBitmap(bmp, origem, destino, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        c.restore()
    }

    fun intentCompartilhar(nomeLoja: String, produtos: List<ProdutoEntity>): Intent {
        val dir = File(context.cacheDir, "comprovantes").apply { mkdirs() }
        val arquivo = File(dir, "catalogo_${Datas.hoje()}.pdf")
        arquivo.writeBytes(pdf(nomeLoja, produtos))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(arquivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(envio, "Enviar catálogo").apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }
}
