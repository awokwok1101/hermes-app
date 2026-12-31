package com.m57.hermescontrol.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.CodeBlockBg
import com.m57.hermescontrol.theme.CodeTerminalBorder
import com.m57.hermescontrol.theme.CodeTerminalMuted
import com.m57.hermescontrol.theme.CodeTerminalText
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.rememberCustomTextStyle
import com.m57.hermescontrol.theme.searchHighlightColors
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactKind
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactTab
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactWebView
import com.m57.hermescontrol.ui.chat.artifacts.detectArtifact
import com.m57.hermescontrol.ui.common.HermesTooltip
import kotlinx.coroutines.delay
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/**
 * Dedicated fenced-code-block presentation (ChatGPT-style): a rounded elevated
 * card with a space-between language/actions header, rich syntax highlighting,
 * and soft-wrapped code. Previewable blocks show only the Code/Preview pill in
 * the header (Copy lives in the fullscreen toolbar); plain blocks keep an
 * icon-only Copy. Tapping the card body opens the fullscreen dialog.
 *
 * Previewable blocks (HTML / SVG / Mermaid — Claude-artifact style) also get
 * a Preview button that opens [onPreview] with the detected artifact.
 */
@Composable
fun CodeBlockCard(
    code: String,
    language: String?,
    onCopy: (String) -> Unit,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    isCurrentMatch: Boolean = false,
    onPreview: ((ArtifactModel, ArtifactTab) -> Unit)? = null,
    codeFontSize: TextUnit = 13.sp,
) {
    val highlights = searchHighlightColors(LocalHermesStatusColors.current)
    val highlighted by rememberHighlightedCode(code, language)
    // Detection is a cheap string scan — no need to offload. Remembered per
    // block so recompositions don't rescan.
    val artifact = remember(code, language) { detectArtifact(language, code) }
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    val displayLanguage =
        remember(language) {
            language
                ?.takeIf { it.isNotBlank() }
                ?.trim()
                ?.lowercase()
                ?.replaceFirstChar { it.uppercase() }
        }
    val displayCode =
        remember(highlighted, searchQuery, isCurrentMatch, highlights) {
            highlighted.withSearchHighlights(searchQuery, isCurrentMatch, highlights)
        }
    // Long previewable blocks (HTML/SVG/web) default to a bounded live preview
    // in-card; everything else renders as a plain soft-wrapped code block.
    val isLongCode = remember(code) { code.count { it == '\n' } >= 16 }
    val showInlinePreview = artifact != null && onPreview != null && isLongCode
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Previewable blocks label with their kind (HTML/SVG/...); other code with
    // its capitalized language. The pill toggles the in-card view between the
    // source and the live preview; tapping the body in either mode opens
    // fullscreen, where the full source and the Copy action live.
    val headerLabel = artifact?.kind?.name?.uppercase() ?: displayLanguage
    // Keep the user's chosen in-card tab if the row is recycled by the chat
    // list: returning to Code does not recreate/reload the inline WebView.
    var showingPreview by rememberSaveable(code) { mutableStateOf(showInlinePreview) }
    val isPreviewable = artifact != null && onPreview != null
    // Preview/Code cards get the rounder artifact-card radius; plain code
    // blocks keep the tighter code radius.
    val cornerRadius = if (isPreviewable) 16.dp else 12.dp
    val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val bodyShape = remember(cornerRadius) { RoundedCornerShape(bottomStart = cornerRadius, bottomEnd = cornerRadius) }
    val cardBorder = remember { BorderStroke(1.dp, CodeTerminalBorder) }
    val pillShape = remember { RoundedCornerShape(50.dp) }
    val pillBackground = remember { CodeTerminalMuted.copy(alpha = 0.16f) }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("code_block"),
        shape = cardShape,
        color = CodeBlockBg,
        border = cardBorder,
    ) {
        val showHeaderRow = isPreviewable || headerLabel != null
        val triggerCopy: () -> Unit = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(null, code))
            copied = true
            onCopy(code)
        }
        Column {
            if (showHeaderRow) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (headerLabel != null) {
                            Icon(
                                imageVector = Icons.Filled.Code,
                                contentDescription = null,
                                tint = CodeTerminalMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = headerLabel,
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CodeTerminalMuted,
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (artifact != null && onPreview != null) {
                            Row(
                                modifier =
                                    Modifier
                                        .clip(pillShape)
                                        .background(pillBackground)
                                        .padding(3.dp)
                                        .testTagForArtifactKind(artifact.kind),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PillToggleButton(
                                    selected = !showingPreview,
                                    onClick = { showingPreview = false },
                                    icon = Icons.Filled.Code,
                                    label = stringResource(R.string.artifact_tab_source),
                                )
                                PillToggleButton(
                                    selected = showingPreview,
                                    onClick = { showingPreview = true },
                                    icon = Icons.Filled.PlayArrow,
                                    label = stringResource(R.string.artifact_tab_preview),
                                )
                            }
                        }
                        if (!isPreviewable) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = triggerCopy),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription =
                                        stringResource(
                                            if (copied) R.string.content_desc_copied else R.string.content_desc_copy,
                                        ),
                                    tint = CodeTerminalMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (isPreviewable) {
                HorizontalDivider(color = CodeTerminalBorder.copy(alpha = 0.6f))
            }
            // Preview and Code share one fixed body height so toggling the
            // pill never resizes the card; the full source is only reachable
            // in fullscreen. Switching modes fades/slides the body content.
            AnimatedContent(
                targetState = showingPreview,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 8 }) togetherWith
                        (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -it / 8 })
                },
                label = "codeBlockBody",
            ) { preview ->
                if (preview && artifact != null && onPreview != null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(360.dp)
                                .clip(bodyShape),
                    ) {
                        // Stable per-artifact key so unrelated recompositions
                        // reuse the same WebView instance instead of recreating
                        // and reloading the document.
                        key(artifact) {
                            ArtifactWebView(
                                artifact = artifact,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        // Transparent tap layer above the WebView so a tap in
                        // the preview opens fullscreen instead of being
                        // swallowed by the web view.
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .clickable { onPreview(artifact, ArtifactTab.PREVIEW) },
                        )
                    }
                } else {
                    // Code is inherently LTR: force it so RTL layouts neither
                    // reorder the text nor mirror the wrapped lines. Soft-wraps
                    // inside the card (no horizontal scroll, no gutter). On
                    // previewable cards the body is height-locked and clipped;
                    // tapping it opens fullscreen.
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(bodyShape)
                                .then(if (isPreviewable) Modifier.height(360.dp) else Modifier)
                                .clickable(enabled = isPreviewable) {
                                    artifact?.let { item -> onPreview?.invoke(item, ArtifactTab.SOURCE) }
                                },
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = displayCode,
                                style =
                                    run {
                                        // Built once per composition; an inline
                                        // copy in the remember key would defeat
                                        // the style memo on every recomposition.
                                        val typography = MaterialTheme.typography
                                        val base =
                                            remember(typography, codeFontSize) {
                                                typography.bodySmall.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = codeFontSize,
                                                    lineHeight = 17.5.sp,
                                                    color = CodeTerminalText,
                                                    lineBreak = LineBreak.Simple,
                                                )
                                            }
                                        rememberCustomTextStyle(
                                            target = CustomFontTarget.CODE_BLOCK,
                                            base = base,
                                        )
                                    },
                                softWrap = true,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = 16.dp,
                                            end = if (showHeaderRow) 16.dp else 44.dp,
                                            top = if (showHeaderRow) 6.dp else 12.dp,
                                            bottom = 14.dp,
                                        ),
                            )
                        }
                        if (!showHeaderRow && !isPreviewable) {
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(CodeBlockBg.copy(alpha = 0.85f))
                                        .clickable(onClick = triggerCopy),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                    contentDescription =
                                        stringResource(
                                            if (copied) R.string.content_desc_copied else R.string.content_desc_copy,
                                        ),
                                    tint = CodeTerminalMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        if (isPreviewable) {
                            // Bottom fade: hints the source continues below the
                            // fixed inline height and the card body expands it.
                            // drawWithCache keeps the Brush off the per-draw path
                            // and draws directly (no offscreen compositing layer).
                            Box(
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(56.dp)
                                        .drawWithCache {
                                            val fade =
                                                Brush.verticalGradient(
                                                    colors = listOf(Color.Transparent, CodeBlockBg),
                                                    startY = 0f,
                                                    endY = size.height,
                                                )
                                            onDrawBehind { drawRect(brush = fade) }
                                        },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One compact segment of the in-card Code/Preview pill; tooltip + label per ratchet (#1651). */
@Composable
private fun PillToggleButton(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
) {
    HermesTooltip(label) {
        IconButton(
            onClick = onClick,
            modifier =
                Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (selected) CodeTerminalText.copy(alpha = 0.22f) else Color.Transparent),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) CodeTerminalText else CodeTerminalMuted,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

private fun Modifier.testTagForArtifactKind(kind: ArtifactKind): Modifier =
    when (kind) {
        ArtifactKind.HTML -> this.testTag("artifact_preview_html")
        ArtifactKind.SVG -> this.testTag("artifact_preview_svg")
        ArtifactKind.MERMAID -> this.testTag("artifact_preview_mermaid")
    }

/** Overlay search-hit spans on an already syntax-highlighted string, keeping its existing styles. */
private fun AnnotatedString.withSearchHighlights(
    query: String,
    isCurrent: Boolean,
    highlights: SearchHighlightColors,
): AnnotatedString {
    if (query.isEmpty()) return this
    val (bg, fg) =
        if (isCurrent) {
            highlights.currentSearchBackground to highlights.currentSearchForeground
        } else {
            highlights.searchBackground to highlights.searchForeground
        }
    return buildAnnotatedString {
        append(this@withSearchHighlights)
        var from = 0
        while (true) {
            val hit = text.indexOf(query, from, ignoreCase = true)
            if (hit < 0) break
            addStyle(SpanStyle(background = bg, color = fg), hit, hit + query.length)
            from = hit + query.length
        }
    }
}
