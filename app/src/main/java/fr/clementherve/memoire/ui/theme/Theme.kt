package fr.clementherve.memoire.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// A calm, paper-like palette: ink blue, coral and amber on cream.
val Ink = Color(0xFF2F4858)
val Coral = Color(0xFFF78154)
val Amber = Color(0xFFF2C14E)
val Sage = Color(0xFF5D9C76)
val Brick = Color(0xFFC8553D)
private val Cream = Color(0xFFFBF7F0)

private val Light = lightColorScheme(
    primary = Ink,
    onPrimary = Cream,
    primaryContainer = Color(0xFFD5E3EA),
    onPrimaryContainer = Color(0xFF13252F),
    secondary = Coral,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDD0),
    onSecondaryContainer = Color(0xFF3A1406),
    tertiary = Color(0xFF8A6A12),
    tertiaryContainer = Color(0xFFFBE7B5),
    background = Cream,
    onBackground = Color(0xFF1E1B16),
    surface = Cream,
    onSurface = Color(0xFF1E1B16),
    surfaceVariant = Color(0xFFEDE6DA),
    onSurfaceVariant = Color(0xFF4D463C),
    surfaceContainer = Color(0xFFF3EDE3),
    surfaceContainerHigh = Color(0xFFEDE6DA),
    outline = Color(0xFF8C8478),
    error = Brick,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA9C7D6),
    onPrimary = Color(0xFF12303D),
    primaryContainer = Color(0xFF2F4858),
    onPrimaryContainer = Color(0xFFD5E3EA),
    secondary = Color(0xFFFFB59A),
    onSecondary = Color(0xFF5A1C05),
    secondaryContainer = Color(0xFF7A3014),
    onSecondaryContainer = Color(0xFFFFDDD0),
    tertiary = Amber,
    tertiaryContainer = Color(0xFF5C4708),
    background = Color(0xFF15181A),
    onBackground = Color(0xFFE6E1D8),
    surface = Color(0xFF15181A),
    onSurface = Color(0xFFE6E1D8),
    surfaceVariant = Color(0xFF2A2F32),
    onSurfaceVariant = Color(0xFFC6C0B5),
    surfaceContainer = Color(0xFF1E2225),
    surfaceContainerHigh = Color(0xFF262B2E),
    outline = Color(0xFF8F8A80),
    error = Color(0xFFFF8A73),
)

private val base = Typography()
private val Serif = FontFamily.Serif

private val AppTypography = base.copy(
    displaySmall = base.displaySmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold),
)

/** Large figures in stats and exercises. */
val NumberStyle = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp)

@Composable
fun MemoireTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
        content = content,
    )
}
