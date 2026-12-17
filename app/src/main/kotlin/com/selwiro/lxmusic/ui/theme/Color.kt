package com.selwiro.lxmusic.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val BrandGreen = Color(0xFF2F6B3C)
private val BrandGreenLight = Color(0xFFA5D6AE)
private val BrandGreenDark = Color(0xFF8BCB97)

internal val LxLightColorScheme = lightColorScheme(
    primary = BrandGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F2BC),
    onPrimaryContainer = Color(0xFF00210A),
)

internal val LxDarkColorScheme = darkColorScheme(
    primary = BrandGreenDark,
    onPrimary = Color(0xFF00391A),
    primaryContainer = Color(0xFF1B4F2A),
    onPrimaryContainer = BrandGreenLight,
)
