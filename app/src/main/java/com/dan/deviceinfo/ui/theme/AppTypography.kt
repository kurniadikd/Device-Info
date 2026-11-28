package com.dan.deviceinfo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.dan.deviceinfo.R

/**
 * Google Sans Flex Font Family (Rounded 100)
 * Di-bundle offline dari res/font untuk performa instan dan konsistensi native 100% offline.
 */
val GoogleSansFlexFamily = FontFamily(
    Font(R.font.google_sans_flex_thin, FontWeight.Thin, FontStyle.Normal),
    Font(R.font.google_sans_flex_light, FontWeight.Light, FontStyle.Normal),
    Font(R.font.google_sans_flex_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.google_sans_flex_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.google_sans_flex_bold, FontWeight.Bold, FontStyle.Normal)
)

// Tipografi M3 Expressive
val AppTypography = Typography(fontFamily = GoogleSansFlexFamily)
