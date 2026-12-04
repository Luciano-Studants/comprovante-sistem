package br.com.comprovantesistem.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import br.com.comprovantesistem.comprovante.EstiloComprovante
import br.com.comprovantesistem.domain.comprovante.CorComprovante
import br.com.comprovantesistem.domain.comprovante.PaletaComprovante
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Logo e cor do comprovante. Ficam só neste aparelho; valem para todos os comprovantes gerados daqui em diante. */
@Singleton
class PersonalizacaoComprovante @Inject constructor(@ApplicationContext private val contexto: Context) {
    private val prefs = contexto.getSharedPreferences("caderneta_prefs", Context.MODE_PRIVATE)
    private val arquivoLogo = File(contexto.filesDir, "logo_comprovante.png")

    private val _cor = MutableStateFlow(PaletaComprovante.porId(prefs.getString(CHAVE_COR, null)))
    val cor: StateFlow<CorComprovante> = _cor.asStateFlow()

    /** Muda a cada troca ou remoção da logo, para a tela recarregar a imagem. */
    private val _versaoLogo = MutableStateFlow(if (arquivoLogo.exists()) 1 else 0)
    val versaoLogo: StateFlow<Int> = _versaoLogo.asStateFlow()

    fun definirCor(id: String) {
        val nova = PaletaComprovante.porId(id)
        prefs.edit().putString(CHAVE_COR, nova.id).apply()
        _cor.value = nova
    }

    fun carregarLogo(): Bitmap? = if (arquivoLogo.exists()) BitmapFactory.decodeFile(arquivoLogo.path) else null

    /** Lê a imagem escolhida, reduz para no máximo 500 px e guarda dentro do app. Retorna false se não for uma imagem válida. */
    fun salvarLogo(uri: Uri): Boolean = runCatching {
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contexto.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, limites) }
        if (limites.outWidth <= 0 || limites.outHeight <= 0) return false
        var amostra = 1
        while (maxOf(limites.outWidth, limites.outHeight) / (amostra * 2) >= MAXIMO) amostra *= 2
        val opcoes = BitmapFactory.Options().apply { inSampleSize = amostra }
        val lida = contexto.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opcoes) } ?: return false
        val maior = maxOf(lida.width, lida.height)
        val final = if (maior > MAXIMO) {
            val f = MAXIMO.toFloat() / maior
            Bitmap.createScaledBitmap(lida, (lida.width * f).toInt().coerceAtLeast(1), (lida.height * f).toInt().coerceAtLeast(1), true)
        } else lida
        arquivoLogo.outputStream().use { final.compress(Bitmap.CompressFormat.PNG, 100, it) }
        _versaoLogo.value = _versaoLogo.value + 1
        true
    }.getOrDefault(false)

    fun removerLogo() {
        arquivoLogo.delete()
        _versaoLogo.value = 0
    }

    fun estilo(): EstiloComprovante {
        val c = _cor.value
        return EstiloComprovante(c.fundo, c.destaque, carregarLogo())
    }

    private companion object {
        const val CHAVE_COR = "comprovante_cor"
        const val MAXIMO = 500
    }
}
