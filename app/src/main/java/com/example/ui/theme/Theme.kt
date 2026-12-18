package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.model.ShapeType

@Immutable
data class ShapeColorPair(
    val fill: Color,
    val border: Color,
)

@Immutable
data class FlowchartExtendedColors(
    val canvasBackground: Color,
    val dotGrid: Color,
    val chromeSurface: Color,
    val chromeBorder: Color,
    val connectorStroke: Color,
    val edgeLabelBackground: Color,
    val selectionAccent: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val isDark: Boolean,
    val ovalColors: ShapeColorPair,
    val rectColors: ShapeColorPair,
    val diamondColors: ShapeColorPair,
    val parallelogramColors: ShapeColorPair,
    val circleColors: ShapeColorPair,
) {
    fun colorsForShape(type: ShapeType): ShapeColorPair = when (type) {
        ShapeType.OVAL -> ovalColors
        ShapeType.RECTANGLE -> rectColors
        ShapeType.DIAMOND -> diamondColors
        ShapeType.PARALLELOGRAM -> parallelogramColors
        ShapeType.CIRCLE -> circleColors
    }
}

val LightFlowchartColors = FlowchartExtendedColors(
    canvasBackground = CanvasBgLight,
    dotGrid = DotGridLight,
    chromeSurface = SurfaceLight,
    chromeBorder = BorderSubtleLight,
    connectorStroke = Color(0xFF334155),
    edgeLabelBackground = SurfaceLight,
    selectionAccent = SagePrimaryLight,
    inkPrimary = InkPrimaryLight,
    inkSecondary = InkSecondaryLight,
    isDark = false,
    ovalColors = ShapeColorPair(OvalFillLight, OvalBorderLight),
    rectColors = ShapeColorPair(RectFillLight, RectBorderLight),
    diamondColors = ShapeColorPair(DiamondFillLight, DiamondBorderLight),
    parallelogramColors = ShapeColorPair(ParallelogramFillLight, ParallelogramBorderLight),
    circleColors = ShapeColorPair(CircleFillLight, CircleBorderLight),
)

val DarkFlowchartColors = FlowchartExtendedColors(
    canvasBackground = CanvasBgDark,
    dotGrid = DotGridDark,
    chromeSurface = SurfaceDark,
    chromeBorder = BorderSubtleDark,
    connectorStroke = Color(0xFFCBD5E1),
    edgeLabelBackground = SurfaceDark,
    selectionAccent = SagePrimaryDark,
    inkPrimary = InkPrimaryDark,
    inkSecondary = InkSecondaryDark,
    isDark = true,
    ovalColors = ShapeColorPair(OvalFillDark, OvalBorderDark),
    rectColors = ShapeColorPair(RectFillDark, RectBorderDark),
    diamondColors = ShapeColorPair(DiamondFillDark, DiamondBorderDark),
    parallelogramColors = ShapeColorPair(ParallelogramFillDark, ParallelogramBorderDark),
    circleColors = ShapeColorPair(CircleFillDark, CircleBorderDark),
)

val LocalFlowchartColors = staticCompositionLocalOf { LightFlowchartColors }

private val LightColorScheme = lightColorScheme(
    primary = SagePrimaryLight,
    onPrimary = SageOnPrimaryLight,
    primaryContainer = SageContainerLight,
    onPrimaryContainer = SageOnContainerLight,
    secondary = InkSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = SurfaceVariantLight,
    onSecondaryContainer = InkPrimaryLight,
    background = CanvasBgLight,
    onBackground = InkPrimaryLight,
    surface = SurfaceLight,
    onSurface = InkPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = InkSecondaryLight,
    outline = BorderSubtleLight,
    outlineVariant = DotGridLight,
    error = DangerLight,
    onError = Color.White,
)

private val DarkColorScheme = darkColorScheme(
    primary = SagePrimaryDark,
    onPrimary = SageOnPrimaryDark,
    primaryContainer = SageContainerDark,
    onPrimaryContainer = SageOnContainerDark,
    secondary = InkSecondaryDark,
    onSecondary = CanvasBgDark,
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = InkPrimaryDark,
    background = CanvasBgDark,
    onBackground = InkPrimaryDark,
    surface = SurfaceDark,
    onSurface = InkPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = InkSecondaryDark,
    outline = BorderSubtleDark,
    outlineVariant = DotGridDark,
    error = DangerDark,
    onError = CanvasBgDark,
)

@Composable
fun FlowchartMakerTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkFlowchartColors else LightFlowchartColors

    CompositionLocalProvider(LocalFlowchartColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            content = content,
        )
    }
}
