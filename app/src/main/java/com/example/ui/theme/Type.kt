package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.i18n.AppLanguage

val PlusJakartaSans = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.Normal))
val NotoSansEthiopic = FontFamily(Font(R.font.noto_sans_ethiopic, FontWeight.Normal))
val JetBrainsMono = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))

fun typographyForLanguage(language: AppLanguage): Typography {
    val bodyFamily = if (language == AppLanguage.AMHARIC) NotoSansEthiopic else PlusJakartaSans
    val lineHeightScale = if (language == AppLanguage.AMHARIC) 1.15f else 1.0f

    return Typography(
        displaySmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = (38 * lineHeightScale).sp,
            letterSpacing = (-0.5).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = (30 * lineHeightScale).sp,
            letterSpacing = (-0.25).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = (26 * lineHeightScale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = (24 * lineHeightScale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = (22 * lineHeightScale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = (22 * lineHeightScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = (19 * lineHeightScale).sp
        ),
        labelLarge = TextStyle(
            fontFamily = bodyFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = (18 * lineHeightScale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = if (language == AppLanguage.AMHARIC) NotoSansEthiopic else JetBrainsMono,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = (17 * lineHeightScale).sp
        ),
        labelSmall = TextStyle(
            fontFamily = if (language == AppLanguage.AMHARIC) NotoSansEthiopic else JetBrainsMono,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = (15 * lineHeightScale).sp
        )
    )
}

val MiniShopTypography = typographyForLanguage(AppLanguage.ENGLISH)
