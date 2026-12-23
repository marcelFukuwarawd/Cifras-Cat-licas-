package br.cifras.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import br.cifras.app.R

/** Dourado: reservado para o tom original da música. */
data class CoresExtras(val original: Color, val fundoOriginal: Color)

val LocalCores = staticCompositionLocalOf { CoresExtras(Color(0xFF8A5A00), Color(0xFFFBE7BE)) }

private val Claro = lightColorScheme(
    primary = Color(0xFF7A2338), onPrimary = Color.White,
    primaryContainer = Color(0xFFF6DFE2), onPrimaryContainer = Color(0xFF4A0F1F),
    secondary = Color(0xFF75565B), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E3E1), onSecondaryContainer = Color(0xFF3B2A2C),
    background = Color(0xFFFBF8F5), onBackground = Color(0xFF231C1D),
    surface = Color(0xFFFBF8F5), onSurface = Color(0xFF231C1D),
    surfaceVariant = Color(0xFFF0E9E5), onSurfaceVariant = Color(0xFF64585A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F2EE), surfaceContainer = Color(0xFFF3EDE9),
    surfaceContainerHigh = Color(0xFFEEE7E3), surfaceContainerHighest = Color(0xFFE8E0DC),
    outline = Color(0xFF8C7E80), outlineVariant = Color(0xFFDDD2CF),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFFFFB1BF), onPrimary = Color(0xFF561023),
    primaryContainer = Color(0xFF5B1A2B), onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = Color(0xFFE3BDC2), onSecondary = Color(0xFF43292D),
    secondaryContainer = Color(0xFF43332F), onSecondaryContainer = Color(0xFFF6DEDC),
    background = Color(0xFF171213), onBackground = Color(0xFFEFE4E2),
    surface = Color(0xFF171213), onSurface = Color(0xFFEFE4E2),
    surfaceVariant = Color(0xFF332B2C), onSurfaceVariant = Color(0xFFCDBFC0),
    surfaceContainerLowest = Color(0xFF110D0E), surfaceContainerLow = Color(0xFF1E1819), surfaceContainer = Color(0xFF231D1E),
    surfaceContainerHigh = Color(0xFF2D2627), surfaceContainerHighest = Color(0xFF383031),
    outline = Color(0xFF9A8B8D), outlineVariant = Color(0xFF4A3F41),
)

@OptIn(ExperimentalTextApi::class)
val Lora = FontFamily(
    Font(R.font.lora, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.lora, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
)

@Composable
fun Tema(escuro: Boolean = isSystemInDarkTheme(), conteudo: @Composable () -> Unit) {
    val base = Typography()
    fun TextStyle.lora() = copy(fontFamily = Lora, fontWeight = FontWeight.SemiBold)
    val extras = if (escuro) CoresExtras(Color(0xFFF2C66D), Color(0xFF4A3710)) else CoresExtras(Color(0xFF8A5A00), Color(0xFFFBE7BE))
    CompositionLocalProvider(LocalCores provides extras) {
        MaterialTheme(
            colorScheme = if (escuro) Escuro else Claro,
            typography = base.copy(
                headlineMedium = base.headlineMedium.lora(), headlineSmall = base.headlineSmall.lora(),
                titleLarge = base.titleLarge.lora().copy(fontSize = 20.sp, lineHeight = 25.sp),
            ),
            content = conteudo,
        )
    }
}
