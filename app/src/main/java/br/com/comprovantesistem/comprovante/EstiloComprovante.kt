package br.com.comprovantesistem.comprovante

import android.graphics.Bitmap
import br.com.comprovantesistem.domain.comprovante.PaletaComprovante

/** Aparência do comprovante: cor de fundo, cor de destaque e logotipo opcional da loja. */
data class EstiloComprovante(
    val fundo: Int = PaletaComprovante.PADRAO.fundo,
    val destaque: Int = PaletaComprovante.PADRAO.destaque,
    val logo: Bitmap? = null,
)
