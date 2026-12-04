package br.com.comprovantesistem.ui.tema

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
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

/**
 * Paleta da Caderneta (docs: Identidade e Experiência do Usuário). Cada cor tem versão clara e escura;
 * [escuro] é um estado do Compose, então as telas se redesenham sozinhas quando o modo muda.
 */
object Cores {
    var escuro by mutableStateOf(false)
        internal set

    private fun cor(claro: Long, escura: Long) = Color(if (escuro) escura else claro)

    val Fundo get() = cor(0xFFF3F5F9, 0xFF0F131C)
    val Superficie get() = cor(0xFFFFFFFF, 0xFF1A2030)
    val Contorno get() = cor(0xFFD5DDF0, 0xFF343D58)
    val ContornoSuave get() = cor(0xFFE6EAF2, 0xFF283048)
    val Azul get() = cor(0xFF2F5BEA, 0xFF8FA9FF)
    val AzulClaro get() = cor(0xFF4C74F5, 0xFFA9BDFF)
    val AzulFundo get() = cor(0xFFE8EEFF, 0xFF1F2B57)
    val Verde get() = cor(0xFF17835A, 0xFF4CC38A)
    val VerdeFundo get() = cor(0xFFE3F6EC, 0xFF14301F)
    val Vermelho get() = cor(0xFFC93B3B, 0xFFFF8F8F)
    val VermelhoFundo get() = cor(0xFFFDECEC, 0xFF3A1B1E)
    val Ambar get() = cor(0xFF7A5600, 0xFFF2C14E)
    val AmbarFundo get() = cor(0xFFFFF6DD, 0xFF352A0F)
    val AmbarBorda get() = cor(0xFFF2D48A, 0xFF6B5416)
    val Texto get() = cor(0xFF1E2433, 0xFFE8ECF5)
    val TextoSecundario get() = cor(0xFF5B6578, 0xFFA3ADC2)
    val CampoFundo get() = cor(0xFFE8ECF5, 0xFF232A3D)

    /** Botões e destaques com texto branco por cima: iguais nos dois modos. */
    val BotaoDe = Color(0xFF4C74F5)
    val BotaoPara = Color(0xFF2F5BEA)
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

private fun esquema(escuro: Boolean) = (if (escuro) darkColorScheme() else lightColorScheme()).copy(
    primary = Cores.Azul,
    onPrimary = if (escuro) Color(0xFF0F1A3F) else Color.White,
    primaryContainer = Cores.AzulFundo,
    onPrimaryContainer = if (escuro) Color(0xFFC9D6FF) else Color(0xFF1B3FB8),
    secondary = Cores.TextoSecundario,
    onSecondary = if (escuro) Color(0xFF0F131C) else Color.White,
    secondaryContainer = Cores.AzulFundo,
    onSecondaryContainer = Cores.Azul,
    tertiary = Cores.Verde,
    onTertiary = if (escuro) Color(0xFF0B2316) else Color.White,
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
    onError = if (escuro) Color(0xFF3A0B0B) else Color.White,
    errorContainer = Cores.VermelhoFundo,
    onErrorContainer = if (escuro) Color(0xFFFFC9C9) else Color(0xFF8A1F1F),
)

@Composable
fun CadernetaTema(escalaFonte: Float = 1f, escuro: Boolean = false, conteudo: @Composable () -> Unit) {
    // O modo é gravado antes de desenhar qualquer tela, para todas lerem a paleta certa.
    Cores.escuro = escuro
    val janela = (LocalView.current.context as? Activity)?.window
    val vista = LocalView.current
    if (!vista.isInEditMode && janela != null) {
        SideEffect {
            val controle = WindowCompat.getInsetsController(janela, vista)
            controle.isAppearanceLightStatusBars = !escuro
            controle.isAppearanceLightNavigationBars = !escuro
            janela.statusBarColor = Cores.Fundo.toArgb()
            janela.navigationBarColor = Cores.Fundo.toArgb()
        }
    }
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * escalaFonte)) {
        MaterialTheme(colorScheme = esquema(escuro), typography = Tipografia, shapes = Formas, content = conteudo)
    }
}
