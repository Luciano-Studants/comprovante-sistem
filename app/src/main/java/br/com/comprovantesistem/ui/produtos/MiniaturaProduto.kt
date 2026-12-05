package br.com.comprovantesistem.ui.produtos

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.data.carregarFotoProduto
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Foto do produto em quadrado arredondado; sem foto, mostra o ícone de caixa. [nova] tem prioridade (foto ainda não salva). */
@Composable
fun MiniaturaProduto(nome: String?, lado: Dp = 56.dp, nova: Bitmap? = null) {
    val contexto = LocalContext.current
    val guardada by produceState<Bitmap?>(null, nome) {
        value = if (nome.isNullOrBlank()) null else withContext(Dispatchers.IO) { carregarFotoProduto(contexto, nome, 300) }
    }
    val bmp = nova ?: guardada
    Box(
        modifier = Modifier.size(lado).clip(RoundedCornerShape(14.dp)).background(Cores.AzulFundo),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(bmp.asImageBitmap(), contentDescription = "Foto do produto", contentScale = ContentScale.Crop, modifier = Modifier.size(lado))
        } else {
            Icon(Icones.Caixa, contentDescription = null, tint = Cores.Azul, modifier = Modifier.size(lado / 2))
        }
    }
}
