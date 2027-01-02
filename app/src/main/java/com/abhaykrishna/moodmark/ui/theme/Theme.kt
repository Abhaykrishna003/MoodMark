package com.abhaykrishna.moodmark.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val LocalThemePalette = compositionLocalOf { MoodMarkThemePalette.AURA_VIOLET }

data class MoodMarkColors(
    val background: Color,
    val backgroundSecondary: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val artworkPlaceholder: Color,
    val miniPlayerSurface: Color,
    val chipSelected: Color,
    val chipUnselected: Color,
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val navIndicator: Color,
    val playerProgress: Color,
    val momentTimestamp: Color,
    val onPrimary: Color,
    val onSecondary: Color
)

object MoodMarkTypography {
    val screenTitle = androidx.compose.ui.text.TextStyle(
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = PrimaryText
    )
    val sectionHeading = androidx.compose.ui.text.TextStyle(
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = PrimaryText
    )
    val songTitle = androidx.compose.ui.text.TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = PrimaryText
    )
    val artistName = androidx.compose.ui.text.TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        color = SecondaryText
    )
    val label = androidx.compose.ui.text.TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = SecondaryText
    )
    val secondaryInfo = androidx.compose.ui.text.TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        color = MutedText
    )
}

val LocalMoodMarkColors = staticCompositionLocalOf {
    MoodMarkColors(
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF171020),
        miniPlayerSurface = Color(0xFF211B2D).copy(alpha = 0.94f),
        chipSelected = PrimaryViolet.copy(alpha = 0.25f),
        chipUnselected = Color(0xFF2E2240).copy(alpha = 0.8f),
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
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF171020),
        miniPlayerSurface = Color(0xFF211B2D).copy(alpha = 0.94f),
        chipSelected = PrimaryViolet.copy(alpha = 0.25f),
        chipUnselected = Color(0xFF2E2240).copy(alpha = 0.8f),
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
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF1E3A8A).copy(alpha = 0.35f),
        miniPlayerSurface = Color(0xFF1E293B).copy(alpha = 0.94f),
        chipSelected = Color(0xFF2563EB).copy(alpha = 0.25f),
        chipUnselected = Color(0xFF1E293B).copy(alpha = 0.8f),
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
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF065F46).copy(alpha = 0.35f),
        miniPlayerSurface = Color(0xFF064E3B).copy(alpha = 0.94f),
        chipSelected = Color(0xFF047857).copy(alpha = 0.25f),
        chipUnselected = Color(0xFF064E3B).copy(alpha = 0.8f),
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
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF881337).copy(alpha = 0.35f),
        miniPlayerSurface = Color(0xFF4C0519).copy(alpha = 0.94f),
        chipSelected = Color(0xFFE11D48).copy(alpha = 0.25f),
        chipUnselected = Color(0xFF4C0519).copy(alpha = 0.8f),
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
        background = Background,
        backgroundSecondary = BackgroundSecondary,
        glassSurface = GlassSurface,
        glassBorder = GlassBorder,
        primaryText = PrimaryText,
        secondaryText = SecondaryText,
        mutedText = MutedText,
        artworkPlaceholder = Color(0xFF7C2D12).copy(alpha = 0.35f),
        miniPlayerSurface = Color(0xFF431407).copy(alpha = 0.94f),
        chipSelected = Color(0xFFF97316).copy(alpha = 0.25f),
        chipUnselected = Color(0xFF431407).copy(alpha = 0.8f),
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
