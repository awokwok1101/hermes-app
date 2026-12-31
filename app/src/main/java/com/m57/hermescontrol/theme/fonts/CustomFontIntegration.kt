package com.m57.hermescontrol.theme.fonts

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.data.local.CustomFontCache

/**
 * Applies a [FontTargetConfig] to a [TextStyle] without reallocating font families
 * on every scroll frame.
 */
fun applyFontConfig(
    context: Context,
    state: CustomFontsState,
    config: FontTargetConfig,
    base: TextStyle,
): TextStyle {
    val family = CustomFontCache.resolve(context, state, config.fontId)
    return base.copy(
        fontFamily = family,
        fontSize = config.fontSizeSp?.sp ?: base.fontSize,
        fontWeight = config.fontWeight?.toCompose() ?: base.fontWeight,
        lineHeight = config.lineHeightSp?.sp ?: base.lineHeight,
        letterSpacing = config.letterSpacingSp?.sp ?: base.letterSpacing,
        fontStyle = config.fontStyle.toCompose(),
    )
}

/**
 * Builds the global Material 3 [Typography] hierarchy from [CustomFontsState],
 * updating `APP_UI`, `HEADING` (`display*`/`headline*`/`title*`), `BODY` (`body*`),
 * and `METADATA` (`label*`) instantaneously without restarting the app.
 */
fun buildHermesTypography(
    context: Context,
    base: Typography,
    state: CustomFontsState,
): Typography {
    val appUi = state.effectiveConfigFor(CustomFontTarget.APP_UI)
    val heading = state.effectiveConfigFor(CustomFontTarget.HEADING)
    val body = state.effectiveConfigFor(CustomFontTarget.BODY)
    val metadata = state.effectiveConfigFor(CustomFontTarget.METADATA)

    fun styleFor(
        cfg: FontTargetConfig,
        original: TextStyle,
    ): TextStyle = applyFontConfig(context, state, cfg, original)

    return base.copy(
        displayLarge = styleFor(heading, base.displayLarge),
        displayMedium = styleFor(heading, base.displayMedium),
        displaySmall = styleFor(heading, base.displaySmall),
        headlineLarge = styleFor(heading, base.headlineLarge),
        headlineMedium = styleFor(heading, base.headlineMedium),
        headlineSmall = styleFor(heading, base.headlineSmall),
        titleLarge = styleFor(appUi, base.titleLarge),
        titleMedium = styleFor(appUi, base.titleMedium),
        titleSmall = styleFor(appUi, base.titleSmall),
        bodyLarge = styleFor(body, base.bodyLarge),
        bodyMedium = styleFor(body, base.bodyMedium),
        bodySmall = styleFor(appUi, base.bodySmall),
        labelLarge = styleFor(appUi, base.labelLarge),
        labelMedium = styleFor(metadata, base.labelMedium),
        labelSmall = styleFor(metadata, base.labelSmall),
    )
}

/** Composable helper for chat, code, composer, and timeline components. */
@Composable
fun rememberCustomTextStyle(
    target: CustomFontTarget,
    base: TextStyle,
): TextStyle {
    val context = LocalContext.current
    val state = LocalCustomFontsState.current
    return remember(state, target, base) {
        val cfg = state.effectiveConfigFor(target)
        applyFontConfig(context, state, cfg, base)
    }
}
