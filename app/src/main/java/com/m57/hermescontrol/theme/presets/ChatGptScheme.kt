package com.m57.hermescontrol.theme.presets

import androidx.compose.ui.graphics.Color
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.PaletteColors
import com.m57.hermescontrol.theme.buildTheme

// ---------------------------------------------------------------------
// ChatGPT Dark — neutral charcoal palette matching ChatGPT mobile
// ---------------------------------------------------------------------
private val CgptDarkBg0 = Color(0xFF0D0D0D)
private val CgptDarkBg1 = Color(0xFF171717)
private val CgptDarkBg2 = Color(0xFF212121)
private val CgptDarkBg3 = Color(0xFF2A2A2A)
private val CgptDarkBg4 = Color(0xFF343434)
private val CgptDarkFg1 = Color(0xFFECECEC)
private val CgptDarkFg2 = Color(0xFFD1D1D1)
private val CgptDarkFg3 = Color(0xFFB4B4B4)
private val CgptDarkOutline = Color(0xFF424242)

private val CgptDarkSuccess = Color(0xFF10A37F)
private val CgptDarkWarning = Color(0xFFE5B567)
private val CgptDarkError = Color(0xFFEF4444)
private val CgptDarkInfo = Color(0xFF60A5FA)

// ---------------------------------------------------------------------
// ChatGPT Light — crisp white neutral palette matching ChatGPT mobile
// ---------------------------------------------------------------------
private val CgptLightBg0 = Color(0xFFFFFFFF)
private val CgptLightBg1 = Color(0xFFF7F7F8)
private val CgptLightBg2 = Color(0xFFF0F0F0)
private val CgptLightBg3 = Color(0xFFE5E5E5)
private val CgptLightBg4 = Color(0xFFD9D9D9)
private val CgptLightFg1 = Color(0xFF0D0D0D)
private val CgptLightFg2 = Color(0xFF2F2F2F)
private val CgptLightFg3 = Color(0xFF5D5D5D)
private val CgptLightOutline = Color(0xFFCFCFCF)

private val CgptLightSuccess = Color(0xFF10A37F)
private val CgptLightWarning = Color(0xFFB45309)
private val CgptLightError = Color(0xFFDC2626)
private val CgptLightInfo = Color(0xFF2563EB)

/** Authentic ChatGPT-style neutral light & dark preset theme. */
val ChatGptTheme =
    buildTheme(
        dark =
            PaletteColors(
                primary = CgptDarkFg1,
                onPrimary = CgptDarkBg0,
                primaryContainer = CgptDarkBg3,
                onPrimaryContainer = CgptDarkFg1,
                secondary = CgptDarkFg2,
                onSecondary = CgptDarkBg0,
                secondaryContainer = CgptDarkBg2,
                onSecondaryContainer = CgptDarkFg1,
                tertiary = CgptDarkSuccess,
                onTertiary = CgptDarkBg0,
                tertiaryContainer = CgptDarkBg3,
                onTertiaryContainer = CgptDarkFg1,
                background = CgptDarkBg0,
                onBackground = CgptDarkFg1,
                surface = CgptDarkBg0,
                onSurface = CgptDarkFg1,
                surfaceVariant = CgptDarkBg2,
                onSurfaceVariant = CgptDarkFg3,
                surfaceDim = CgptDarkBg0,
                surfaceBright = CgptDarkBg4,
                primaryFixed = CgptDarkFg1,
                primaryFixedDim = CgptDarkFg2,
                onPrimaryFixed = CgptDarkBg0,
                onPrimaryFixedVariant = CgptDarkBg1,
                secondaryFixed = CgptDarkFg2,
                secondaryFixedDim = CgptDarkFg3,
                onSecondaryFixed = CgptDarkBg0,
                onSecondaryFixedVariant = CgptDarkBg1,
                tertiaryFixed = CgptDarkSuccess,
                tertiaryFixedDim = CgptDarkSuccess,
                onTertiaryFixed = CgptDarkBg0,
                onTertiaryFixedVariant = CgptDarkBg1,
                surfaceContainerLowest = CgptDarkBg0,
                surfaceContainerLow = CgptDarkBg1,
                surfaceContainer = CgptDarkBg2,
                surfaceContainerHigh = CgptDarkBg3,
                surfaceContainerHighest = CgptDarkBg4,
                inverseSurface = CgptDarkFg1,
                inverseOnSurface = CgptDarkBg0,
                inversePrimary = CgptLightFg1,
                outline = CgptDarkOutline,
                outlineVariant = CgptDarkBg3,
                scrim = Color.Black,
                status =
                    HermesStatusColors(
                        success = CgptDarkSuccess,
                        successContainer = CgptDarkBg3,
                        onSuccess = CgptDarkBg0,
                        warning = CgptDarkWarning,
                        warningContainer = CgptDarkBg3,
                        onWarning = CgptDarkBg0,
                        error = CgptDarkError,
                        errorContainer = CgptDarkBg3,
                        onError = CgptDarkBg0,
                        onErrorContainer = CgptDarkError,
                        info = CgptDarkInfo,
                        infoContainer = CgptDarkBg3,
                        onInfo = CgptDarkBg0,
                    ),
            ),
        light =
            PaletteColors(
                primary = CgptLightFg1,
                onPrimary = CgptLightBg0,
                primaryContainer = CgptLightBg2,
                onPrimaryContainer = CgptLightFg1,
                secondary = CgptLightFg2,
                onSecondary = CgptLightBg0,
                secondaryContainer = CgptLightBg2,
                onSecondaryContainer = CgptLightFg1,
                tertiary = CgptLightSuccess,
                onTertiary = CgptLightBg0,
                tertiaryContainer = CgptLightBg2,
                onTertiaryContainer = CgptLightFg1,
                background = CgptLightBg0,
                onBackground = CgptLightFg1,
                surface = CgptLightBg0,
                onSurface = CgptLightFg1,
                surfaceVariant = CgptLightBg1,
                onSurfaceVariant = CgptLightFg3,
                surfaceDim = CgptLightBg1,
                surfaceBright = CgptLightBg0,
                primaryFixed = CgptLightFg1,
                primaryFixedDim = CgptLightFg2,
                onPrimaryFixed = CgptLightBg0,
                onPrimaryFixedVariant = CgptLightBg1,
                secondaryFixed = CgptLightFg2,
                secondaryFixedDim = CgptLightFg3,
                onSecondaryFixed = CgptLightBg0,
                onSecondaryFixedVariant = CgptLightBg1,
                tertiaryFixed = CgptLightSuccess,
                tertiaryFixedDim = CgptLightSuccess,
                onTertiaryFixed = CgptLightBg0,
                onTertiaryFixedVariant = CgptLightBg1,
                surfaceContainerLowest = CgptLightBg0,
                surfaceContainerLow = CgptLightBg1,
                surfaceContainer = CgptLightBg2,
                surfaceContainerHigh = CgptLightBg3,
                surfaceContainerHighest = CgptLightBg4,
                inverseSurface = CgptLightFg1,
                inverseOnSurface = CgptLightBg0,
                inversePrimary = CgptDarkFg1,
                outline = CgptLightOutline,
                outlineVariant = CgptLightBg3,
                scrim = Color.Black,
                status =
                    HermesStatusColors(
                        success = CgptLightSuccess,
                        successContainer = CgptLightBg2,
                        onSuccess = CgptLightBg0,
                        warning = CgptLightWarning,
                        warningContainer = CgptLightBg2,
                        onWarning = CgptLightBg0,
                        error = CgptLightError,
                        errorContainer = CgptLightBg2,
                        onError = CgptLightBg0,
                        onErrorContainer = CgptLightError,
                        info = CgptLightInfo,
                        infoContainer = CgptLightBg2,
                        onInfo = CgptLightBg0,
                    ),
            ),
    )
