package com.abhaykrishna.moodmark.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalThemePalette = compositionLocalOf { MoodMarkThemePalette.AURA_VIOLET }

data class MoodMarkColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val navIndicator: Color,
    val playerProgress: Color,
    val momentTimestamp: Color,
    val onPrimary: Color,
    val onSecondary: Color
)

val LocalMoodMarkColors = staticCompositionLocalOf {
    MoodMarkColors(
        primary = PrimaryViolet,
        secondary = SecondaryLavender,
        tertiary = MomentAmber,
        navIndicator = Color(0xFF33264D),
        playerProgress = PrimaryViolet,
        momentTimestamp = MomentAmber,
        onPrimary = Color.Black,
        onSecondary = Color.Black
    )
}

class MoodMarkThemeController(context: Context) {
    private val prefs = ThemePreferences.getInstance(context)

    var currentPalette by mutableStateOf(prefs.currentTheme)
        private set

    fun selectTheme(palette: MoodMarkThemePalette) {
        currentPalette = palette
        prefs.currentTheme = palette
    }
}

val LocalThemeController = compositionLocalOf<MoodMarkThemeController> {
    error("ThemeController not provided")
}

fun getPaletteColorScheme(palette: MoodMarkThemePalette) = when (palette) {
    MoodMarkThemePalette.AURA_VIOLET -> darkColorScheme(
        primary = PrimaryViolet,
        onPrimary = Color.Black,
        secondary = SecondaryLavender,
        onSecondary = Color.Black,
        tertiary = MomentAmber,
        background = Background,
        onBackground = PrimaryText,
        surface = GlassSurface,
        onSurface = PrimaryText,
        surfaceVariant = GlassBackground,
        onSurfaceVariant = SecondaryText,
        outline = GlassBorder
    )
    MoodMarkThemePalette.OCEAN_BLUE -> darkColorScheme(
        primary = Color(0xFF2563EB),
        onPrimary = Color.White,
        secondary = Color(0xFF93C5FD),
        onSecondary = Color.Black,
        tertiary = Color(0xFF38BDF8),
        background = Background,
        onBackground = PrimaryText,
        surface = GlassSurface,
        onSurface = PrimaryText,
        surfaceVariant = GlassBackground,
        onSurfaceVariant = SecondaryText,
        outline = GlassBorder
    )
    MoodMarkThemePalette.FOREST_GREEN -> darkColorScheme(
        primary = Color(0xFF047857),
        onPrimary = Color.White,
        secondary = Color(0xFF6EE7B7),
        onSecondary = Color.Black,
        tertiary = Color(0xFFFBBF24),
        background = Background,
        onBackground = PrimaryText,
        surface = GlassSurface,
        onSurface = PrimaryText,
        surfaceVariant = GlassBackground,
        onSurfaceVariant = SecondaryText,
        outline = GlassBorder
    )
    MoodMarkThemePalette.ROSE -> darkColorScheme(
        primary = Color(0xFFE11D48),
        onPrimary = Color.White,
        secondary = Color(0xFFFDA4AF),
        onSecondary = Color.Black,
        tertiary = Color(0xFFFB7185),
        background = Background,
        onBackground = PrimaryText,
        surface = GlassSurface,
        onSurface = PrimaryText,
        surfaceVariant = GlassBackground,
        onSurfaceVariant = SecondaryText,
        outline = GlassBorder
    )
    MoodMarkThemePalette.SUNSET -> darkColorScheme(
        primary = Color(0xFFF97316),
        onPrimary = Color.Black,
        secondary = Color(0xFFFDBA74),
        onSecondary = Color.Black,
        tertiary = Color(0xFFFACC15),
        background = Background,
        onBackground = PrimaryText,
        surface = GlassSurface,
        onSurface = PrimaryText,
        surfaceVariant = GlassBackground,
        onSurfaceVariant = SecondaryText,
        outline = GlassBorder
    )
}

fun getMoodMarkColors(palette: MoodMarkThemePalette): MoodMarkColors = when (palette) {
    MoodMarkThemePalette.AURA_VIOLET -> MoodMarkColors(
        primary = PrimaryViolet,
        secondary = SecondaryLavender,
        tertiary = MomentAmber,
        navIndicator = Color(0xFF33264D),
        playerProgress = PrimaryViolet,
        momentTimestamp = MomentAmber,
        onPrimary = Color.Black,
        onSecondary = Color.Black
    )
    MoodMarkThemePalette.OCEAN_BLUE -> MoodMarkColors(
        primary = Color(0xFF2563EB),
        secondary = Color(0xFF93C5FD),
        tertiary = Color(0xFF38BDF8),
        navIndicator = Color(0xFF1E3A8A),
        playerProgress = Color(0xFF2563EB),
        momentTimestamp = Color(0xFF38BDF8),
        onPrimary = Color.White,
        onSecondary = Color.Black
    )
    MoodMarkThemePalette.FOREST_GREEN -> MoodMarkColors(
        primary = Color(0xFF047857),
        secondary = Color(0xFF6EE7B7),
        tertiary = Color(0xFFFBBF24),
        navIndicator = Color(0xFF065F46),
        playerProgress = Color(0xFF047857),
        momentTimestamp = Color(0xFFFBBF24),
        onPrimary = Color.White,
        onSecondary = Color.Black
    )
    MoodMarkThemePalette.ROSE -> MoodMarkColors(
        primary = Color(0xFFE11D48),
        secondary = Color(0xFFFDA4AF),
        tertiary = Color(0xFFFB7185),
        navIndicator = Color(0xFF881337),
        playerProgress = Color(0xFFE11D48),
        momentTimestamp = Color(0xFFFB7185),
        onPrimary = Color.White,
        onSecondary = Color.Black
    )
    MoodMarkThemePalette.SUNSET -> MoodMarkColors(
        primary = Color(0xFFF97316),
        secondary = Color(0xFFFDBA74),
        tertiary = Color(0xFFFACC15),
        navIndicator = Color(0xFF7C2D12),
        playerProgress = Color(0xFFF97316),
        momentTimestamp = Color(0xFFFACC15),
        onPrimary = Color.Black,
        onSecondary = Color.Black
    )
}

@Composable
fun MoodMarkTheme(
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val controller = remember { MoodMarkThemeController(context) }
    val palette = controller.currentPalette
    val colors = getMoodMarkColors(palette)

    CompositionLocalProvider(
        LocalThemePalette provides palette,
        LocalThemeController provides controller,
        LocalMoodMarkColors provides colors
    ) {
        MaterialTheme(
            colorScheme = getPaletteColorScheme(palette),
            content = content
        )
    }
}
