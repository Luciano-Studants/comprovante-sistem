package br.com.comprovantesistem.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Lê uma foto guardada pelo app, já reduzida para no máximo [maxLado] pixels. */
fun carregarFotoProduto(contexto: Context, nome: String?, maxLado: Int = 400): Bitmap? {
    if (nome.isNullOrBlank()) return null
    val arquivo = File(File(contexto.filesDir, FotosProduto.PASTA), nome)
    if (!arquivo.exists()) return null
    return runCatching {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(arquivo.path, limites)
        var amostra = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (amostra * 2) >= maxLado) amostra *= 2
        BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply { inSampleSize = amostra })
    }.getOrNull()
}

/** Fotos dos produtos: reduzidas e guardadas só neste aparelho (pasta "fotos" dentro do app). */
@Singleton
class FotosProduto @Inject constructor(@ApplicationContext private val contexto: Context) {
    private val pasta = File(contexto.filesDir, PASTA)

    /** Lê a imagem escolhida e devolve uma versão de no máximo 900 px, na posição certa. Null se não for imagem. */
    fun reduzir(uri: Uri): Bitmap? = runCatching {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contexto.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return null
        var amostra = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (amostra * 2) >= MAXIMO) amostra *= 2
        val lida = contexto.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = amostra })
        } ?: return null
        val graus = contexto.contentResolver.openInputStream(uri)?.use { lerRotacao(it) } ?: 0
        val maior = maxOf(lida.width, lida.height)
        val fator = if (maior > MAXIMO) MAXIMO.toFloat() / maior else 1f
        val m = Matrix().apply {
            postScale(fator, fator)
            if (graus != 0) postRotate(graus.toFloat())
        }
        Bitmap.createBitmap(lida, 0, 0, lida.width, lida.height, m, true)
    }.getOrNull()

    private fun lerRotacao(entrada: java.io.InputStream): Int = runCatching {
        when (ExifInterface(entrada).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    /** Grava a foto e devolve o nome do arquivo (muda a cada troca, para as telas recarregarem). */
    fun salvar(produtoId: String, bitmap: Bitmap): String {
        pasta.mkdirs()
        val nome = "$produtoId-${System.currentTimeMillis()}.jpg"
        File(pasta, nome).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        return nome
    }

    fun remover(nome: String?) {
        if (nome.isNullOrBlank()) return
        File(pasta, nome).delete()
    }

    companion object {
        const val PASTA = "fotos"
        private const val MAXIMO = 900
    }
}
