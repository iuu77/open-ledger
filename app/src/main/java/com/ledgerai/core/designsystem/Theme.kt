package com.ledgerai.core.designsystem

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val Mint = Color(0xFF8DCDBB)
val MintLight = Color(0xFFDFF3EC)
val Blush = Color(0xFFE78FA1)
val Apricot = Color(0xFFD8A45F)
val ExpenseColor = Blush
val IncomeColor = Mint
val BalanceColor = Apricot
val Ink = Color(0xFF263331)
val SoftBackground = Color(0xFFF5FAF7)
val CardWhite = Color(0xFFFFFFFF)
val Muted = Color(0xFF7C8A86)
val FrostedSurface = Color(0xFFF7FBF8)
val FrostedStroke = Color(0x99FFFFFF)

private val LedgerColorScheme: ColorScheme = lightColorScheme(
    primary = Mint,
    onPrimary = Color.White,
    primaryContainer = MintLight,
    onPrimaryContainer = Ink,
    secondary = Apricot,
    onSecondary = Color.White,
    tertiary = Blush,
    background = SoftBackground,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFDFB),
    surfaceContainer = Color(0xFFF3FAF6),
    surfaceContainerHigh = Color(0xFFEAF3EF),
    surfaceContainerHighest = Color(0xFFE4EEE9),
    surfaceVariant = Color(0xFFEAF3EF),
    onSurfaceVariant = Muted,
    error = Color(0xFFB94C64),
)

private val LedgerShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun LedgerAiTheme(
    useDynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme =
        if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicLightColorScheme(context)
        } else {
            LedgerColorScheme
        }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        shapes = LedgerShapes,
        content = content,
    )
}
