package com.m57.hermescontrol.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import com.m57.hermescontrol.theme.searchHighlightColors
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactKind
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactWebView
import com.m57.hermescontrol.ui.chat.artifacts.detectArtifact
import com.m57.hermescontrol.ui.common.HermesTooltip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Dedicated fenced-code-block presentation (ChatGPT-style): a rounded elevated
 * card with a space-between language/actions header, icon-only Copy, rich
 * syntax highlighting, and soft-wrapped code. Long previewable blocks (HTML /
 * SVG / web) show a bounded live preview in-card by default, with an expand
 * action that opens the fullscreen Kode/Pratinjau dialog via [onPreview].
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
    onPreview: ((ArtifactModel) -> Unit)? = null,
    codeFontSize: TextUnit = 13.sp,
) {
    val highlights = searchHighlightColors(LocalHermesStatusColors.current)
    val highlighted by produceState(
        initialValue = remember(code) { AnnotatedString(code) },
        key1 = code,
    ) {
        value =
            withContext(Dispatchers.Default) {
                highlightSyntax(code)
            }
    }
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
    // source and the live preview; tapping the preview opens fullscreen.
    val headerLabel = artifact?.kind?.name?.uppercase() ?: displayLanguage
    var showingPreview by remember(code, artifact) { mutableStateOf(showInlinePreview) }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("code_block"),
        shape = RoundedCornerShape(12.dp),
        color = CodeBlockBg,
        border = BorderStroke(1.dp, CodeTerminalBorder),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (headerLabel != null) {
                        Icon(
                            imageVector = Icons.Filled.Code,
                            contentDescription = null,
                            tint = CodeTerminalMuted,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = headerLabel,
                            style =
                                MaterialTheme.typography.labelLarge.copy(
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
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(CodeTerminalMuted.copy(alpha = 0.16f))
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
                        Spacer(Modifier.width(2.dp))
                    }
                    TextButton(
                        onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            clipboard?.setPrimaryClip(ClipData.newPlainText(null, code))
                            copied = true
                            onCopy(code)
                        },
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription =
                                stringResource(
                                    if (copied) R.string.content_desc_copied else R.string.content_desc_copy,
                                ),
                            tint = CodeTerminalMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            if (showingPreview && artifact != null && onPreview != null) {
                HorizontalDivider(color = CodeTerminalBorder.copy(alpha = 0.6f))
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                            .clickable { onPreview(artifact) },
                ) {
                    ArtifactWebView(
                        artifact = artifact,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                // Code is inherently LTR: force it so RTL layouts neither reorder
                // the text nor mirror the wrapped lines. Soft-wraps inside the
                // card (no horizontal scroll, no gutter) so long lines stay in
                // the chat column on narrow screens.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = displayCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = codeFontSize,
                        lineHeight = 20.sp,
                        color = CodeTerminalText,
                        softWrap = true,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                    )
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
