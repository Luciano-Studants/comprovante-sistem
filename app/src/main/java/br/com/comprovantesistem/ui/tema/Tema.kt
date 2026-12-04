package br.com.comprovantesistem.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.comprovantesistem.R

/** Paleta da Caderneta (docs: Identidade e Experiência do Usuário). */
object Cores {
    val Fundo = Color(0xFFF3F5F9)
    val Superficie = Color(0xFFFFFFFF)
    val Contorno = Color(0xFFD5DDF0)
    val ContornoSuave = Color(0xFFE6EAF2)
    val Azul = Color(0xFF2F5BEA)
    val AzulClaro = Color(0xFF4C74F5)
    val AzulFundo = Color(0xFFE8EEFF)
    val Verde = Color(0xFF17835A)
    val VerdeFundo = Color(0xFFE3F6EC)
    val Vermelho = Color(0xFFC93B3B)
    val VermelhoFundo = Color(0xFFFDECEC)
    val Ambar = Color(0xFF7A5600)
    val AmbarFundo = Color(0xFFFFF6DD)
    val AmbarBorda = Color(0xFFF2D48A)
    val Texto = Color(0xFF1E2433)
    val TextoSecundario = Color(0xFF5B6578)
    val CampoFundo = Color(0xFFE8ECF5)
}

@OptIn(ExperimentalTextApi::class)
private val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

private fun estilo(tamanho: Int, peso: FontWeight, linha: Int = 0) = TextStyle(
    fontFamily = Jakarta,
    fontWeight = peso,
    fontSize = tamanho.sp,
    lineHeight = (if (linha > 0) linha else (tamanho * 13 / 10)).sp,
)

private val Tipografia = Typography(
    headlineMedium = estilo(30, FontWeight.SemiBold),
    headlineSmall = estilo(26, FontWeight.SemiBold),
    titleLarge = estilo(26, FontWeight.SemiBold),
    titleMedium = estilo(20, FontWeight.SemiBold),
    titleSmall = estilo(17, FontWeight.SemiBold),
    bodyLarge = estilo(18, FontWeight.Normal),
    bodyMedium = estilo(17, FontWeight.Normal),
    bodySmall = estilo(15, FontWeight.Normal),
    labelLarge = estilo(17, FontWeight.SemiBold),
    labelMedium = estilo(15, FontWeight.SemiBold),
    labelSmall = estilo(14, FontWeight.SemiBold),
)

private val Formas = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val Esquema = lightColorScheme(
    primary = Cores.Azul,
    onPrimary = Color.White,
    primaryContainer = Cores.AzulFundo,
    onPrimaryContainer = Color(0xFF1B3FB8),
    secondary = Cores.TextoSecundario,
    onSecondary = Color.White,
    secondaryContainer = Cores.AzulFundo,
    onSecondaryContainer = Cores.Azul,
    tertiary = Cores.Verde,
    onTertiary = Color.White,
    tertiaryContainer = Cores.VerdeFundo,
    onTertiaryContainer = Cores.Verde,
    background = Cores.Fundo,
    onBackground = Cores.Texto,
    surface = Cores.Superficie,
    onSurface = Cores.Texto,
    surfaceVariant = Cores.CampoFundo,
    onSurfaceVariant = Cores.TextoSecundario,
    surfaceTint = Color.Transparent,
    outline = Cores.Contorno,
    outlineVariant = Cores.ContornoSuave,
    error = Cores.Vermelho,
    onError = Color.White,
    errorContainer = Cores.VermelhoFundo,
    onErrorContainer = Color(0xFF8A1F1F),
)

@Composable
fun CadernetaTema(escalaFonte: Float = 1f, conteudo: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * escalaFonte)) {
        MaterialTheme(colorScheme = Esquema, typography = Tipografia, shapes = Formas, content = conteudo)
    }
}
