package br.com.comprovantesistem.ui.tema

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Ícones de traço fino (24x24), no mesmo desenho dos wireframes. Pinte com o parâmetro tint do Icon. */
object Icones {
    private fun circulo(cx: Float, cy: Float, r: Float) =
        "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

    private fun icone(nome: String, vararg caminhos: String): ImageVector {
        val b = ImageVector.Builder(nome, 24.dp, 24.dp, 24f, 24f)
        caminhos.forEach { d ->
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Casa = icone("casa", "M4 11l8-7 8 7v9H4z", "M10 20v-6h4v6")
    val Carrinho = icone("carrinho", "M3 4h3l2.5 11h9L20 7H7", circulo(10f, 20f, 1f), circulo(17f, 20f, 1f))
    val Dinheiro = icone("dinheiro", "M6 7h12a3 3 0 0 1 3 3v4a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3v-4a3 3 0 0 1 3-3z", circulo(12f, 12f, 2.5f))
    val Mais = icone("mais", circulo(5f, 12f, 1.5f), circulo(12f, 12f, 1.5f), circulo(19f, 12f, 1.5f))
    val Voltar = icone("voltar", "M15 5l-7 7 7 7")
    val Ajuda = icone("ajuda", circulo(12f, 12f, 9f), "M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.4-1 .9-1 1.7", "M12 17h.01")
    val Adicionar = icone("adicionar", "M12 5v14M5 12h14")
    val Remover = icone("remover", "M5 12h14")
    val Confirmar = icone("confirmar", "M5 12l5 5 9-10")
    val Atencao = icone("atencao", "M12 4l9 16H3z", "M12 10v4M12 17h.01")
    val Pessoa = icone("pessoa", circulo(12f, 8f, 4f), "M5 20a7 7 0 0 1 14 0")
    val Caixa = icone("caixa", "M4 8l8-4 8 4v8l-8 4-8-4z", "M4 8l8 4 8-4M12 12v8")
    val Enviar = icone("enviar", "M4 12l16-8-6 16-3-7z")
    val Recibo = icone("recibo", "M6 3h12v18l-3-2-3 2-3-2-3 2z", "M9 8h6M9 12h6")
    val Grafico = icone("grafico", "M4 20V4M4 20h16M8 16v-5M12 16V8M16 16v-8")
    val Etiqueta = icone("etiqueta", "M3 12V4h8l10 10-8 8z", "M7.5 8h.01")
    val Caminhao = icone("caminhao", "M3 6h11v10H3zM14 10h4l3 3v3h-7", circulo(7f, 19f, 1f), circulo(17f, 19f, 1f))
    val Sino = icone("sino", "M6 16v-5a6 6 0 0 1 12 0v5l2 2H4z", "M10 21h4")
    val Busca = icone("busca", circulo(11f, 11f, 6f), "M20 20l-4.5-4.5")
    val Caderno = icone("caderno", "M5 4h12a2 2 0 0 1 2 2v14H7a2 2 0 0 1-2-2z", "M5 18a2 2 0 0 1 2-2h12", "M10 4v8l2-1.5 2 1.5V4")
    val Seta = icone("seta", "M5 12h14M13 6l6 6-6 6")
    val Avancar = icone("avancar", "M9 5l7 7-7 7")
}
