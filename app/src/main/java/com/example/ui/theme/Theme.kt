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

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = WarmAmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = OnWarmAmberContainer,
    tertiary = SageTertiary,
    onTertiary = Color.White,
    tertiaryContainer = SageContainer,
    onTertiaryContainer = OnSageContainer,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = ParchmentBackground,
    onBackground = InkText,
    surface = CrispSurface,
    onSurface = InkText,
    surfaceVariant = SoftLedgerSurface,
    onSurfaceVariant = MutedSlateText,
    surfaceContainerLowest = CrispSurface,
    surfaceContainerLow = WarmSurfaceContainer,
    surfaceContainer = ParchmentBackground,
    surfaceContainerHigh = SoftLedgerSurface,
    outline = MutedSlateText,
    outlineVariant = StoneBorder
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmerald,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkAmberSecondary,
    onSecondary = Color(0xFF3E2300),
    secondaryContainer = DarkAmberContainer,
    onSecondaryContainer = DarkOnAmberContainer,
    tertiary = DarkEmeraldPrimary,
    onTertiary = DarkOnEmerald,
    error = DarkError,
    onError = Color(0xFF470804),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = DarkPineBackground,
    onBackground = DarkPineText,
    surface = DarkPineSurface,
    onSurface = DarkPineText,
    surfaceVariant = DarkPineSurfaceVariant,
    onSurfaceVariant = DarkPineMuted,
    surfaceContainerLowest = DarkPineBackground,
    surfaceContainerLow = DarkPineSurface,
    surfaceContainer = DarkPineSurfaceVariant,
    surfaceContainerHigh = Color(0xFF28352F),
    outline = DarkPineMuted,
    outlineVariant = DarkPineOutline
)

val TrustPosShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun TrustPosTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TrustPosTypography,
        shapes = TrustPosShapes,
        content = content
    )
}
