package com.m57.hermescontrol.ui.chat.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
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
import com.m57.hermescontrol.theme.CodeTerminalBg
import com.m57.hermescontrol.theme.CodeTerminalBorder
import com.m57.hermescontrol.theme.CodeTerminalMuted
import com.m57.hermescontrol.theme.CodeTerminalText
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.theme.searchHighlightColors
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactKind
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.detectArtifact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.m57.hermescontrol.ui.common.ExpressiveTextButton as TextButton

/**
 * Dedicated fenced-code-block presentation (ChatGPT-style): a rounded terminal
 * card with a language header, labeled Copy action, line-number gutter, syntax
 * highlighting, and horizontal scrolling contained inside the card so long
 * lines never widen the chat layout.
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
    val lineNumbers =
        remember(code) {
            val count = code.count { it == '\n' } + 1
            (1..count).joinToString("\n")
        }
    val displayCode =
        remember(highlighted, searchQuery, isCurrentMatch, highlights) {
            highlighted.withSearchHighlights(searchQuery, isCurrentMatch, highlights)
        }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("code_block"),
        shape = RoundedCornerShape(12.dp),
        color = CodeTerminalBg,
        border = BorderStroke(1.dp, CodeTerminalBorder),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (displayLanguage != null) {
                    Text(
                        text = displayLanguage,
                        style =
                            MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                color = CodeTerminalText,
                            ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (artifact != null && onPreview != null) {
                    PreviewAction(artifact = artifact, onPreview = onPreview)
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
                        contentDescription = null,
                        tint = CodeTerminalMuted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text =
                            stringResource(
                                if (copied) R.string.content_desc_copied else R.string.content_desc_copy,
                            ),
                        style =
                            MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = CodeTerminalMuted,
                    )
                }
            }
            // Code is inherently LTR: force it so RTL layouts neither reorder the
            // text nor start the horizontal scroll at the right edge. The gutter
            // shares the code's font and line height so numbers align per line.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Text(
                        text = lineNumbers,
                        fontFamily = FontFamily.Monospace,
                        fontSize = codeFontSize,
                        lineHeight = 20.sp,
                        color = CodeTerminalMuted.copy(alpha = 0.75f),
                        softWrap = false,
                        modifier = Modifier.padding(start = 14.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                    )
                    Text(
                        text = displayCode,
                        fontFamily = FontFamily.Monospace,
                        fontSize = codeFontSize,
                        lineHeight = 20.sp,
                        color = CodeTerminalText,
                        softWrap = false,
                        modifier = Modifier.padding(end = 16.dp, top = 8.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

/** Preview button shown in the header of previewable code blocks. */
@Composable
private fun PreviewAction(
    artifact: ArtifactModel,
    onPreview: (ArtifactModel) -> Unit,
) {
    TextButton(
        onClick = { onPreview(artifact) },
        modifier = Modifier.testTagForArtifactKind(artifact.kind),
    ) {
        Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text =
                when (artifact.kind) {
                    ArtifactKind.MERMAID -> stringResource(R.string.artifact_preview_diagram)
                    else -> stringResource(R.string.artifact_preview)
                },
            style = MaterialTheme.typography.labelSmall,
        )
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
