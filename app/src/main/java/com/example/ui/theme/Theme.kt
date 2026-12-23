package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = PrussianIndigo,
    onPrimary = Color.White,
    primaryContainer = PrussianIndigoContainer,
    onPrimaryContainer = OnPrussianIndigoContainer,
    secondary = BurntTerracotta,
    onSecondary = Color.White,
    secondaryContainer = BurntTerracottaContainer,
    onSecondaryContainer = OnBurntTerracottaContainer,
    tertiary = BlueprintSlate,
    onTertiary = Color.White,
    tertiaryContainer = BlueprintSlateContainer,
    onTertiaryContainer = OnBlueprintSlateContainer,
    background = PapyrionIvory,
    onBackground = PapyrionInkCharcoal,
    surface = PapyrionIvory,
    onSurface = PapyrionInkCharcoal,
    surfaceVariant = PapyrionVellum,
    onSurfaceVariant = PapyrionInkMuted,
    surfaceContainerLowest = PapyrionCardLight,
    surfaceContainerLow = PapyrionIvory,
    surfaceContainer = PapyrionVellum,
    surfaceContainerHigh = Color(0xFFECE6DA),
    surfaceContainerHighest = Color(0xFFE3DCD0),
    outline = PapyrionOutlineLight,
    outlineVariant = Color(0xFFE7E0D5),
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorCrimsonContainer,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = SteelIndigo,
    onPrimary = Color(0xFF0A223B),
    primaryContainer = SteelIndigoContainer,
    onPrimaryContainer = OnSteelIndigoContainer,
    secondary = WarmAmberTerracotta,
    onSecondary = Color(0xFF3E180B),
    secondaryContainer = WarmAmberTerracottaContainer,
    onSecondaryContainer = OnWarmAmberTerracottaContainer,
    tertiary = SlateTealLight,
    onTertiary = Color(0xFF0E2936),
    tertiaryContainer = SlateTealContainer,
    onTertiaryContainer = OnSlateTealContainer,
    background = MidnightSlate,
    onBackground = ParchmentInk,
    surface = MidnightSlate,
    onSurface = ParchmentInk,
    surfaceVariant = MidnightElevated,
    onSurfaceVariant = ParchmentMuted,
    surfaceContainerLowest = Color(0xFF0D1014),
    surfaceContainerLow = MidnightElevated,
    surfaceContainer = MidnightCard,
    surfaceContainerHigh = Color(0xFF2B323E),
    surfaceContainerHighest = Color(0xFF343C4A),
    outline = MidnightOutline,
    outlineVariant = Color(0xFF282F39)
)

private val AmoledColorScheme = darkColorScheme(
    primary = SteelIndigo,
    onPrimary = Color(0xFF0A223B),
    primaryContainer = Color(0xFF102840),
    onPrimaryContainer = OnSteelIndigoContainer,
    secondary = WarmAmberTerracotta,
    onSecondary = Color(0xFF3E180B),
    secondaryContainer = Color(0xFF3B190D),
    onSecondaryContainer = OnWarmAmberTerracottaContainer,
    tertiary = SlateTealLight,
    onTertiary = Color(0xFF0E2936),
    tertiaryContainer = Color(0xFF132936),
    onTertiaryContainer = OnSlateTealContainer,
    background = Color.Black,
    onBackground = ParchmentInk,
    surface = Color.Black,
    onSurface = ParchmentInk,
    surfaceVariant = Color(0xFF0D0F12),
    onSurfaceVariant = ParchmentMuted,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0C0F),
    surfaceContainer = Color(0xFF12151A),
    surfaceContainerHigh = Color(0xFF1A1F27),
    surfaceContainerHighest = Color(0xFF232933),
    outline = Color(0xFF2A303B),
    outlineVariant = Color(0xFF1E232B)
)

val PapyrionShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PapyrionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val useAmoled = themeMode == ThemeMode.AMOLED

    val context = LocalContext.current
    val baseScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useAmoled -> AmoledColorScheme
        useDark -> DarkColorScheme
        else -> LightColorScheme
    }

    val finalScheme = if (useAmoled && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        baseScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF0A0C0F),
            surfaceContainer = Color(0xFF12151A),
            surfaceContainerHigh = Color(0xFF1A1F27),
            surfaceContainerHighest = Color(0xFF232933),
            outlineVariant = Color(0xFF1E232B)
        )
    } else {
        baseScheme
    }

    MaterialTheme(
        colorScheme = finalScheme,
        typography = PapyrionTypography,
        shapes = PapyrionShapes,
        content = content
    )
}
