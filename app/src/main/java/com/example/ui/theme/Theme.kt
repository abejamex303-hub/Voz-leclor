package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ReaderColors(
    val highlightSentence: Color,
    val highlightWord: Color,
    val onHighlightWord: Color,
    val hairlineBorder: Color,
    val inkMuted: Color,
)

val LocalReaderColors = staticCompositionLocalOf {
    ReaderColors(
        highlightSentence = ReaderHighlightSentenceLight,
        highlightWord = ReaderHighlightWordLight,
        onHighlightWord = ReaderOnHighlightWordLight,
        hairlineBorder = PaperBorder,
        inkMuted = InkTertiary,
    )
}

private val LightColors = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = AmberTertiary,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperSurface,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PaperSurfaceContainer,
    surfaceContainer = PaperSurfaceVariant,
    surfaceContainerHigh = PaperSurfaceContainerHigh,
    outline = PaperBorder,
    outlineVariant = PaperBorder,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
)

private val DarkColors = darkColorScheme(
    primary = EmberPrimary,
    onPrimary = EmberOnPrimary,
    primaryContainer = EmberContainer,
    onPrimaryContainer = OnEmberContainer,
    secondary = MintSecondary,
    onSecondary = MintOnSecondary,
    secondaryContainer = MintContainer,
    onSecondaryContainer = OnMintContainer,
    tertiary = GoldTertiary,
    onTertiary = Color(0xFF2B1C00),
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = NightBackground,
    onBackground = ParchmentPrimary,
    surface = NightSurface,
    onSurface = ParchmentPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = ParchmentSecondary,
    surfaceContainerLowest = NightBackground,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightSurfaceContainer,
    surfaceContainerHigh = NightSurfaceContainerHigh,
    outline = NightBorder,
    outlineVariant = NightBorder,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
)

private val LectorShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LectorVozTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val readerColors = if (darkTheme) {
        ReaderColors(
            highlightSentence = ReaderHighlightSentenceDark,
            highlightWord = ReaderHighlightWordDark,
            onHighlightWord = ReaderOnHighlightWordDark,
            hairlineBorder = NightBorder,
            inkMuted = ParchmentTertiary,
        )
    } else {
        ReaderColors(
            highlightSentence = ReaderHighlightSentenceLight,
            highlightWord = ReaderHighlightWordLight,
            onHighlightWord = ReaderOnHighlightWordLight,
            hairlineBorder = PaperBorder,
            inkMuted = InkTertiary,
        )
    }

    CompositionLocalProvider(LocalReaderColors provides readerColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LectorTypography,
            shapes = LectorShapes,
            content = content,
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    LectorVozTheme(darkTheme = darkTheme, content = content)
}
