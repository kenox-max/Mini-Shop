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
import com.example.core.i18n.AppLanguage

private val MiniShopLightColorScheme = lightColorScheme(
    primary = ShopGreenPrimary,
    onPrimary = ShopPureWhite,
    primaryContainer = ShopGreenMint,
    onPrimaryContainer = ShopGreenDeep,
    secondary = ShopBlack,
    onSecondary = ShopPureWhite,
    secondaryContainer = Color(0xFFE4E7E5),
    onSecondaryContainer = ShopBlack,
    tertiary = ProfitGreen,
    onTertiary = ShopPureWhite,
    tertiaryContainer = ProfitGreenContainer,
    onTertiaryContainer = ShopGreenDeep,
    error = DangerCrimson,
    onError = ShopPureWhite,
    errorContainer = DangerCrimsonContainer,
    onErrorContainer = Color(0xFF7F1D1D),
    background = ShopOffWhite,
    onBackground = ShopBlack,
    surface = ShopPureWhite,
    onSurface = ShopBlack,
    surfaceVariant = ShopLightVariant,
    onSurfaceVariant = ShopSlateMuted,
    outline = ShopLightOutline,
    outlineVariant = Color(0xFFE2E8E4)
)

private val MiniShopDarkColorScheme = darkColorScheme(
    primary = ShopGreenBright,
    onPrimary = ShopGreenDeep,
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = ShopGreenMint,
    secondary = Color(0xFFE4E7E5),
    onSecondary = ShopBlack,
    secondaryContainer = Color(0xFF272C29),
    onSecondaryContainer = ShopPureWhite,
    tertiary = Color(0xFF4ADE80),
    onTertiary = ShopGreenDeep,
    tertiaryContainer = Color(0xFF14532D),
    onTertiaryContainer = ShopGreenMint,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = ShopDarkBg,
    onBackground = ShopPureWhite,
    surface = ShopDarkSurface,
    onSurface = ShopPureWhite,
    surfaceVariant = ShopDarkVariant,
    onSurfaceVariant = Color(0xFFB3BEB8),
    outline = ShopDarkOutline,
    outlineVariant = Color(0xFF1F2622)
)

val MiniShopShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MiniShopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    language: AppLanguage = AppLanguage.ENGLISH,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> MiniShopDarkColorScheme
        else -> MiniShopLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typographyForLanguage(language),
        shapes = MiniShopShapes,
        content = content
    )
}
