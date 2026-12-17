package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HillRushColorScheme = darkColorScheme(
    primary = SunsetOrange,
    onPrimary = InkLight,
    primaryContainer = SunsetOrangeDark,
    onPrimaryContainer = InkLight,
    secondary = TurboCyan,
    onSecondary = AsphaltDeep,
    secondaryContainer = AsphaltCard,
    onSecondaryContainer = TurboCyan,
    tertiary = TrophyGold,
    onTertiary = AsphaltDeep,
    background = AsphaltDeep,
    onBackground = InkLight,
    surface = AsphaltSurface,
    onSurface = InkLight,
    surfaceVariant = AsphaltCard,
    onSurfaceVariant = InkMuted,
    outline = AsphaltBorder,
    error = DangerCrimson,
    onError = InkLight
)

val HillRushShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun HillRushTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HillRushColorScheme,
        typography = HillRushTypography,
        shapes = HillRushShapes,
        content = content
    )
}
