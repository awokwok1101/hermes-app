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
    // Items entering the viewport after recycling start with fresh remember
    // slots; a process-wide memo keyed by the full inputs (including the
    // application context, never the activity, to avoid leaks) makes
    // re-entry a hit instead of re-running applyFontConfig (and its Typeface
    // resolution) on the main thread.
    val memoKey = ResolvedStyleKey(context.applicationContext, state, target, base)
    return remember(context, state, target, base) {
        synchronized(resolvedStyles) { resolvedStyles[memoKey] }
            ?: applyFontConfig(context, state, state.effectiveConfigFor(target), base).also { resolved ->
                synchronized(resolvedStyles) { resolvedStyles[memoKey] = resolved }
            }
    }
}

/** Bounded memo of resolved styles per (context, state, target, base) combination. */
private val resolvedStyles =
    object : LinkedHashMap<ResolvedStyleKey, TextStyle>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ResolvedStyleKey, TextStyle>): Boolean =
            size > MAX_RESOLVED_STYLES
    }

private const val MAX_RESOLVED_STYLES = 256

private data class ResolvedStyleKey(
    val context: Context,
    val state: CustomFontsState,
    val target: CustomFontTarget,
    val base: TextStyle,
)
