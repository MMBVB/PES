package com.pes.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.pes.designsystem.R

private val NotoSansArabicUI = FontFamily(
    Font(R.font.noto_sans_arabic_ui_regular, FontWeight.Normal),
    Font(R.font.noto_sans_arabic_ui_bold, FontWeight.Bold)
)

private fun pesTextStyle(size: Int, weight: FontWeight, lineHeight: Int) = TextStyle(
    fontFamily = NotoSansArabicUI,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.Both
    )
)

val PESTypography = Typography(
    displayLarge = pesTextStyle(38, FontWeight.Bold, 52),
    headlineLarge = pesTextStyle(28, FontWeight.Bold, 40),
    headlineMedium = pesTextStyle(24, FontWeight.Bold, 36),
    headlineSmall = pesTextStyle(20, FontWeight.Bold, 32),
    titleLarge = pesTextStyle(18, FontWeight.Bold, 30),
    titleMedium = pesTextStyle(16, FontWeight.Bold, 28),
    titleSmall = pesTextStyle(14, FontWeight.Bold, 24),
    bodyLarge = pesTextStyle(16, FontWeight.Normal, 28),
    bodyMedium = pesTextStyle(14, FontWeight.Normal, 24),
    bodySmall = pesTextStyle(12, FontWeight.Normal, 20),
    labelLarge = pesTextStyle(14, FontWeight.Bold, 22),
    labelMedium = pesTextStyle(12, FontWeight.Bold, 20),
    labelSmall = pesTextStyle(11, FontWeight.Bold, 18)
)
