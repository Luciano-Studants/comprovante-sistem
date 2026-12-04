package br.com.comprovantesistem.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import br.com.comprovantesistem.domain.relatorios.ExportCsv
import br.com.comprovantesistem.domain.relatorios.TabelaRelatorio
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class FormatoExportacao(val extensao: String, val mime: String) {
    PDF("pdf", "application/pdf"),
    PLANILHA("csv", "text/csv"),
}

/** Gera PDF ou planilha (CSV) de uma tabela e prepara o compartilhamento. */
@Singleton
class ExportadorArquivos @Inject constructor(@ApplicationContext private val context: Context) {

    fun intent(t: TabelaRelatorio, formato: FormatoExportacao, nomeBase: String): Intent {
        val dir = File(context.cacheDir, "comprovantes").apply { mkdirs() }
        val arquivo = File(dir, "$nomeBase.${formato.extensao}")
        arquivo.writeBytes(if (formato == FormatoExportacao.PDF) pdf(t) else ExportCsv.gerar(t).toByteArray(Charsets.UTF_8))
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", arquivo)
        val envio = Intent(Intent.ACTION_SEND).apply {
            type = formato.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${t.titulo} — ${t.periodo}")
            clipData = ClipData.newRawUri(arquivo.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(envio, "Enviar ou salvar relatório").apply { addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    }

    /** PDF A4 em paisagem, com cabeçalho repetido a cada página e o resumo no fim. */
    fun pdf(t: TabelaRelatorio): ByteArray {
        val largura = 842; val altura = 595; val margem = 32f
        val util = largura - 2 * margem
        val soma = t.pesos.sum()
        val larguras = t.pesos.map { it / soma * util }
        val corpo = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = 0xFF1E2433.toInt() }
        val negrito = Paint(corpo).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val titulo = Paint(negrito).apply { textSize = 17f }
        val suave = Paint(corpo).apply { color = 0xFF5B6578.toInt() }
        val fundoCab = Paint().apply { color = 0xFFE8EEFF.toInt() }
        val linhaPaint = Paint().apply { color = 0xFFE6EAF2.toInt(); strokeWidth = 0.7f }

        val doc = PdfDocument()
        var pagina = 0
        lateinit var page: PdfDocument.Page
        var y = 0f

        fun quebrar(texto: String, paint: Paint, w: Float): List<String> {
            val saida = mutableListOf<String>()
            var atual = ""
            for (palavra in texto.split(" ")) {
                val tentativa = if (atual.isEmpty()) palavra else "$atual $palavra"
                if (paint.measureText(tentativa) <= w) atual = tentativa
                else {
                    if (atual.isNotEmpty()) saida += atual
                    atual = palavra
                    while (paint.measureText(atual) > w && atual.length > 1) {
                        val n = paint.breakText(atual, true, w, null).coerceAtLeast(1)
                        saida += atual.substring(0, n); atual = atual.substring(n)
                    }
                }
            }
            if (atual.isNotEmpty()) saida += atual
            return saida.ifEmpty { listOf("") }
        }

        fun cabecalhoTabela() {
            val c = page.canvas
            c.drawRect(margem, y - 11f, margem + util, y + 5f, fundoCab)
            var x = margem
            t.colunas.forEachIndexed { i, nome ->
                if (i in t.direita) c.drawText(nome, x + larguras[i] - 4 - negrito.measureText(nome), y, negrito) else c.drawText(nome, x + 3, y, negrito)
                x += larguras[i]
            }
            y += 16f
        }

        fun novaPagina() {
            if (pagina > 0) doc.finishPage(page)
            pagina += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(largura, altura, pagina).create())
            y = margem + 6f
            if (pagina == 1) {
                page.canvas.drawText(t.titulo, margem, y + 6, titulo); y += 22f
                page.canvas.drawText("Período: ${t.periodo}  ·  Caderneta", margem, y, suave); y += 20f
            } else {
                page.canvas.drawText("${t.titulo} — ${t.periodo} (continuação)", margem, y, suave); y += 18f
            }
            cabecalhoTabela()
        }

        novaPagina()
        if (t.linhas.isEmpty()) {
            page.canvas.drawText("Nenhum registro neste período.", margem + 3, y, corpo); y += 16f
        }
        t.linhas.forEach { linha ->
            val partes = linha.mapIndexed { i, texto -> quebrar(texto, corpo, larguras[i] - 7f) }
            val n = partes.maxOf { it.size }
            val h = n * 11f + 5f
            if (y + h > altura - margem) novaPagina()
            val c = page.canvas
            var x = margem
            partes.forEachIndexed { i, ls ->
                ls.forEachIndexed { k, s ->
                    val px = if (i in t.direita) x + larguras[i] - 4 - corpo.measureText(s) else x + 3
                    c.drawText(s, px, y + k * 11f, corpo)
                }
                x += larguras[i]
            }
            y += h
            c.drawLine(margem, y - 7f, margem + util, y - 7f, linhaPaint)
        }
        // resumo
        val alturaResumo = 22f + t.resumo.size * 14f
        if (y + alturaResumo > altura - margem) novaPagina()
        y += 10f
        page.canvas.drawText("Resumo", margem, y, negrito); y += 15f
        t.resumo.forEach { (k, v) ->
            page.canvas.drawText(k, margem, y, corpo)
            page.canvas.drawText(v, margem + 220f, y, negrito)
            y += 14f
        }
        doc.finishPage(page)
        val saida = ByteArrayOutputStream()
        doc.writeTo(saida)
        doc.close()
        return saida.toByteArray()
    }
}
