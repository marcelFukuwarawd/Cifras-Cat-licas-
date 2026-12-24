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
    primary = Color(0xFFB94F2D), onPrimary = Color.White,
    primaryContainer = Color(0xFFF5DACF), onPrimaryContainer = Color(0xFF5C2412),
    secondary = Color(0xFF8A5A3C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF7E3D3), onSecondaryContainer = Color(0xFF4A2A17),
    tertiary = Color(0xFFB9682F), onTertiary = Color.White, tertiaryContainer = Color(0xFFF1CDA2), onTertiaryContainer = Color(0xFFB0602A),
    background = Color(0xFFF9F6F1), onBackground = Color(0xFF0D1B3E),
    surface = Color(0xFFF9F6F1), onSurface = Color(0xFF0D1B3E),
    surfaceVariant = Color(0xFFF3E9E1), onSurfaceVariant = Color(0xFF4B4643),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F0E9), surfaceContainer = Color(0xFFF5ECE5),
    surfaceContainerHigh = Color(0xFFF4EDE5), surfaceContainerHighest = Color(0xFFEEE3D9),
    outline = Color(0xFFD9A893), outlineVariant = Color(0xFFE6D6CC),
)

private val Escuro = darkColorScheme(
    primary = Color(0xFFFFB59B), onPrimary = Color(0xFF55200D),
    primaryContainer = Color(0xFF5E2A18), onPrimaryContainer = Color(0xFFFFDBCF),
    secondary = Color(0xFFE7BDA6), onSecondary = Color(0xFF442A1B),
    secondaryContainer = Color(0xFF4A3426), onSecondaryContainer = Color(0xFFF7E3D3),
    tertiary = Color(0xFFF1CDA2), onTertiary = Color(0xFF47290F), tertiaryContainer = Color(0xFF6B4522), onTertiaryContainer = Color(0xFFF7D9B5),
    background = Color(0xFF16120F), onBackground = Color(0xFFF0E7E0),
    surface = Color(0xFF16120F), onSurface = Color(0xFFF0E7E0),
    surfaceVariant = Color(0xFF342B26), onSurfaceVariant = Color(0xFFCFC1B8),
    surfaceContainerLowest = Color(0xFF100D0B), surfaceContainerLow = Color(0xFF1E1915), surfaceContainer = Color(0xFF241E1A),
    surfaceContainerHigh = Color(0xFF2E2722), surfaceContainerHighest = Color(0xFF39312B),
    outline = Color(0xFF8F6B5B), outlineVariant = Color(0xFF46392F),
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
