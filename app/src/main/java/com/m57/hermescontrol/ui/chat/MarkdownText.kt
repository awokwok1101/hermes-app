package com.m57.hermescontrol.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hrm.latex.renderer.LatexAutoWrap
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.measure.rememberLatexMeasurer
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.m57.hermescontrol.data.local.AuthManager
import com.m57.hermescontrol.data.remote.GatewayFileClient
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.theme.searchHighlightColors
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactTab
import com.m57.hermescontrol.ui.chat.markdown.BulletRun
import com.m57.hermescontrol.ui.chat.markdown.FnNote
import com.m57.hermescontrol.ui.chat.markdown.InlineMathSegment
import com.m57.hermescontrol.ui.chat.markdown.MarkdownInlineStyler
import com.m57.hermescontrol.ui.chat.markdown.MarkdownInlineText
import com.m57.hermescontrol.ui.chat.markdown.MarkdownMediaResolver
import com.m57.hermescontrol.ui.chat.markdown.MarkdownTable
import com.m57.hermescontrol.ui.chat.markdown.MdBlock
import com.m57.hermescontrol.ui.chat.markdown.TableAlign
import com.m57.hermescontrol.ui.chat.markdown.buildBulletRunText
import com.m57.hermescontrol.ui.chat.markdown.coalesceBulletRuns
import com.m57.hermescontrol.ui.chat.markdown.parseBlocks
import com.m57.hermescontrol.ui.chat.markdown.splitInlineMath
import com.m57.hermescontrol.ui.chat.markdown.splitStreamingMarkdown
import com.m57.hermescontrol.util.BidiUtils

private val URL_PATTERN = Regex("""https?://[^\s)>\[\]"'‘’]+""")

private fun bidiTextDirection(isRtl: Boolean): TextDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr

/** Height of the streaming tail fade zone: roughly the last two body lines. */
private val STREAMING_TAIL_FADE_HEIGHT = 56.dp

/** Minimum character growth before re-parsing a streaming tail; prevents
 * recomposition on every single token while keeping settled blocks stable. */
private const val MIN_CHARS_PER_STREAMING_FLUSH = 12

/**
 * Bottom-edge fade for the live streaming tail ([BlendMode.DstIn] mask on an
 * offscreen [graphicsLayer]).
 *
 * Newest lines enter through the transparent bottom of the zone and reach
 * full opacity as further tokens push them up, so trailing text flows in
 * (~2 lines of travel) instead of popping. This is a single draw pass over
 * the already-composed tail: no per-frame AnnotatedString rebuild and no
 * per-block animation objects. Callers only apply it while streaming, so a
 * finished message always renders fully opaque.
 */
private fun Modifier.streamingTailFade(
    fadeColor: Color,
    fadeHeightPx: Float,
): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (size.height > 0f && fadeHeightPx > 0f) {
                val fadeTop = (size.height - fadeHeightPx).coerceAtLeast(0f)
                drawRect(
                    brush =
                        Brush.verticalGradient(
                            colors = listOf(fadeColor.copy(alpha = 1f), fadeColor.copy(alpha = 0f)),
                            startY = fadeTop,
                            endY = size.height,
                        ),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

/**
 * Block rhythm for CJK-script responses. Latin prose reads comfortably at the
 * assistant body size, but Han/Kana/Hangul glyphs carry no inter-word spaces and
 * fill their em box, so the same size looks crowded on a narrow phone — bump the
 * scale for those blocks only.
 */
private const val CJK_SCRIPT_SCALE = 1.06f

/** Distinguishes a heading from body copy with air above it, the way ChatGPT does. */
private fun headingTopInset(level: Int): Dp =
    when (level) {
        1 -> 28.dp
        2 -> 26.dp
        3 -> 24.dp
        4 -> 22.dp
        else -> 20.dp
    }

private fun headingBottomInset(level: Int): Dp = if (level <= 2) 12.dp else 10.dp

/**
 * Assistant typography hierarchy: body 16sp over a 1.5 line height, headings
 * stepping down 26/22/19/17sp, inline code sized to match the prose it sits in.
 *
 * Derived from `MaterialTheme.typography.bodyLarge` (family, weight, direction)
 * so chat font zoom and system font scaling keep applying; only the assistant
 * prose sizes are re-shaped here.
 */
private data class AssistantTextStyles(
    val body: TextStyle,
    val headings: List<TextStyle>,
    val quote: TextStyle,
    val tableCell: TextStyle,
    val codeFontSize: TextUnit,
)

@Composable
private fun rememberAssistantTextStyles(): AssistantTextStyles {
    val typography = MaterialTheme.typography
    return remember(typography) {
        val base = typography.bodyLarge
        AssistantTextStyles(
            body =
                base.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    letterSpacing = 0.2.sp,
                    fontWeight = FontWeight.Normal,
                ),
            headings =
                listOf(
                    base.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
                    base.copy(
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.sp,
                    ),
                    base.copy(
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    base.copy(
                        fontSize = 17.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    base.copy(
                        fontSize = 16.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.1.sp,
                    ),
                    base.copy(
                        fontSize = 15.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                    ),
                ),
            quote = base.copy(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.2.sp),
            tableCell = base.copy(fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.15.sp),
            codeFontSize = 14.sp,
        )
    }
}

/** Nudges a block's type size up, keeping its line-height ratio, for dense scripts. */
private fun TextStyle.forScript(text: String): TextStyle {
    if (!CJK_CHAR.containsMatchIn(text)) return this
    val size = fontSize * CJK_SCRIPT_SCALE
    val lineHeightRatio = lineHeight.value / fontSize.value
    return copy(fontSize = size, lineHeight = (size.value * lineHeightRatio).sp)
}

private val CJK_CHAR = Regex("""[\u3040-\u30ff\u3400-\u4dbf\u4e00-\u9fff\uac00-\ud7af\uf900-\ufaff]""")

/**
 * Renders chat assistant text as Markdown, including while it streams. The
 * upstream token buffer coalesces deltas; parsing is memoized for identical text
 * so completion does not swap a plain-text row for a differently sized block tree.
 *
 * Supports: fenced ```code``` blocks (horizontal scroll + copy), inline `code`, **bold**, *italic*,
 * ***bold italic***, ~~strike~~, ==highlight==, ^sup^ / ~sub~, <kbd>keys</kbd>, headings,
 * bullet/ordered/task lists, > blockquotes, definition lists, tables, --- rules, footnotes, and
 * [links](url) / bare URLs, and inline/display LaTeX math using `$…$` / `$$…$$`.
 */
@Composable
fun MarkdownText(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    isCurrentMatch: Boolean = false,
    isStreaming: Boolean = false,
    onImageClick: (ImageViewerModel) -> Unit = {},
    onArtifactClick: ((ArtifactModel, ArtifactTab) -> Unit)? = null,
) {
    val statusColors = LocalHermesStatusColors.current
    val highlights = searchHighlightColors(statusColors)
    val linkColor = textColor
    // Coalesce streaming updates: only re-split when the tail has grown by at
    // least MIN_CHARS_PER_STREAMING_FLUSH characters, preventing recomposition
    // on every single token while keeping the settled block tree stable.
    val streamingSplit =
        remember(text, isStreaming) {
            if (!isStreaming) return@remember null
            if (text.length < MIN_CHARS_PER_STREAMING_FLUSH) return@remember null
            splitStreamingMarkdown(text)
        }
    val settledBlocks =
        remember(streamingSplit?.settled) {
            val settled = streamingSplit?.settled
            if (!settled.isNullOrEmpty()) coalesceBulletRuns(parseBlocks(settled)) else emptyList()
        }
    val activeBlocks =
        remember(if (isStreaming) streamingSplit?.tail else text, isStreaming) {
            val source = if (isStreaming) streamingSplit?.tail.orEmpty() else text
            if (source.isNotEmpty()) coalesceBulletRuns(parseBlocks(source)) else emptyList()
        }
    val latexMeasurer = rememberLatexMeasurer()
    val styles = rememberAssistantTextStyles()
    val density = LocalDensity.current
    val tailFadeHeightPx = remember(density) { with(density) { STREAMING_TAIL_FADE_HEIGHT.toPx() } }

    Column(modifier = modifier.fillMaxWidth()) {
        if (settledBlocks.isNotEmpty()) {
            MarkdownBlockList(
                blocks = settledBlocks,
                textColor = textColor,
                styles = styles,
                latexMeasurer = latexMeasurer,
                searchQuery = searchQuery,
                isCurrentMatch = isCurrentMatch,
                linkColor = linkColor,
                highlights = highlights,
                onImageClick = onImageClick,
                onArtifactClick = onArtifactClick,
            )
        }
        if (activeBlocks.isNotEmpty()) {
            MarkdownBlockList(
                blocks = activeBlocks,
                textColor = textColor,
                styles = styles,
                latexMeasurer = latexMeasurer,
                searchQuery = searchQuery,
                isCurrentMatch = isCurrentMatch,
                linkColor = linkColor,
                highlights = highlights,
                onImageClick = onImageClick,
                onArtifactClick = onArtifactClick,
                tailFade = isStreaming,
                tailFadeColor = textColor,
                tailFadeHeightPx = tailFadeHeightPx,
            )
        }
    }
}

@Composable
private fun MarkdownBlockList(
    blocks: List<MdBlock>,
    textColor: Color,
    styles: AssistantTextStyles,
    latexMeasurer: LatexMeasurerState,
    searchQuery: String,
    isCurrentMatch: Boolean,
    linkColor: Color,
    highlights: SearchHighlightColors,
    onImageClick: (ImageViewerModel) -> Unit,
    onArtifactClick: ((ArtifactModel, ArtifactTab) -> Unit)?,
    tailFade: Boolean = false,
    tailFadeColor: Color = Color.Transparent,
    tailFadeHeightPx: Float = 0f,
) {
    // Settled blocks render opaque and stable. The live tail optionally gets
    // the bottom-edge gradient mask; composing every block in one Column
    // keeps settled-above / tail-below order identical when a block settles.
    val fadeModifier = if (tailFade) Modifier.streamingTailFade(tailFadeColor, tailFadeHeightPx) else Modifier
    Column(modifier = fadeModifier) {
        for (block in blocks) {
            when (block) {
                is MdBlock.Code -> {
                    com.m57.hermescontrol.ui.chat.components.CodeBlockCard(
                        code = block.code,
                        language = block.language,
                        codeFontSize = styles.codeFontSize,
                        onCopy = { /* clipboard handled internally */ },
                        modifier = Modifier.padding(vertical = 6.dp),
                        searchQuery = searchQuery,
                        isCurrentMatch = isCurrentMatch,
                        onPreview = onArtifactClick,
                    )
                }

                is MdBlock.Math -> {
                    val mathConfig =
                        remember(textColor) {
                            LatexConfig(
                                fontSize = 18.sp,
                                theme = LatexTheme.light(color = textColor, backgroundColor = Color.Transparent),
                                accessibilityEnabled = true,
                            )
                        }
                    LatexAutoWrap(
                        latex = block.latex,
                        config = mathConfig,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }

                is MdBlock.Hr -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }

                is MdBlock.Heading -> {
                    val headingStyle = styles.headings[(block.level - 1).coerceIn(0, styles.headings.lastIndex)]
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        MarkdownInlineText(
                            text = block.text,
                            isRtlOverride = isRtl,
                            textColor = textColor,
                            latexMeasurer = latexMeasurer,
                            style =
                                headingStyle
                                    .forScript(block.text)
                                    .copy(
                                        fontWeight = headingStyle.fontWeight ?: FontWeight.Bold,
                                        textDirection = bidiTextDirection(isRtl),
                                    ),
                            searchQuery = searchQuery,
                            isCurrentMatch = isCurrentMatch,
                            linkColor = linkColor,
                            highlights = highlights,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = headingTopInset(block.level),
                                        bottom = headingBottomInset(block.level),
                                    ),
                        )
                    }
                }

                is BulletRun -> {
                    val density = LocalDensity.current
                    val bodyStyle = styles.body.copy(textDirection = TextDirection.Ltr)
                    val textMeasurer = rememberTextMeasurer()
                    val runText =
                        remember(
                            block,
                            density,
                            bodyStyle,
                            textColor,
                            searchQuery,
                            isCurrentMatch,
                            linkColor,
                            highlights,
                        ) {
                            buildBulletRunText(
                                run = block,
                                density = density,
                                textColor = textColor,
                                searchQuery = searchQuery,
                                isCurrentMatch = isCurrentMatch,
                                linkColor = linkColor,
                                highlights = highlights,
                                prefixWidth = { prefix ->
                                    with(density) {
                                        textMeasurer
                                            .measure(prefix, bodyStyle)
                                            .size.width
                                            .toSp()
                                    }
                                },
                            )
                        }
                    Text(
                        text = runText,
                        color = textColor,
                        style = bodyStyle,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    )
                }

                is MdBlock.Bullet -> {
                    val indent = (block.level * 20).dp
                    val bodyStyle = styles.body.forScript(block.text)
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    val density = LocalDensity.current
                    val textMeasurer = rememberTextMeasurer()
                    val resolvedBodyStyle = bodyStyle.copy(textDirection = bidiTextDirection(isRtl))
                    // Center the dot on the first line's x-height centre (where a
                    // text bullet glyph sits), derived from the measured first
                    // baseline so line-height trim and bold lead-ins can't shift it.
                    val dotTopPadding =
                        remember(block.text, resolvedBodyStyle, density) {
                            val safeFontSize =
                                resolvedBodyStyle.fontSize.takeIf { it != TextUnit.Unspecified } ?: 16.sp
                            val firstBaselinePx =
                                textMeasurer.measure(AnnotatedString(block.text), resolvedBodyStyle).firstBaseline
                            val centerAboveBaselinePx = with(density) { (safeFontSize * 0.27f).toPx() }
                            val dotSizePx = with(density) { 6.dp.toPx() }
                            val topPx = (firstBaselinePx - centerAboveBaselinePx - dotSizePx / 2f).coerceAtLeast(0f)
                            with(density) { topPx.toDp() }
                        }
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = indent)
                                    .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            // Solid dot in the body text color, optically centered
                            // on the first line via its measured baseline; nesting
                            // depth is shown by indentation, not glyph swaps.
                            Box(
                                modifier =
                                    Modifier
                                        .padding(top = dotTopPadding, end = 12.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(textColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                MarkdownInlineText(
                                    text = block.text,
                                    isRtlOverride = isRtl,
                                    textColor = textColor,
                                    latexMeasurer = latexMeasurer,
                                    style =
                                        bodyStyle.copy(
                                            textDirection = bidiTextDirection(isRtl),
                                        ),
                                    searchQuery = searchQuery,
                                    isCurrentMatch = isCurrentMatch,
                                    linkColor = linkColor,
                                    highlights = highlights,
                                )
                                if (block.nestedSource.isNotEmpty()) {
                                    MarkdownText(
                                        text = block.nestedSource,
                                        textColor = textColor,
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        onImageClick = onImageClick,
                                        onArtifactClick = onArtifactClick,
                                    )
                                }
                            }
                        }
                    }
                }

                is MdBlock.Task -> {
                    val indent = (block.level * 20).dp
                    val bodyStyle = styles.body.forScript(block.text)
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = indent)
                                    .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector =
                                    if (block.checked) {
                                        Icons.Outlined.CheckBox
                                    } else {
                                        Icons.Outlined.CheckBoxOutlineBlank
                                    },
                                contentDescription = null,
                                tint =
                                    if (block.checked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        textColor.copy(
                                            alpha = 0.6f,
                                        )
                                    },
                                modifier = Modifier.padding(top = 3.dp, end = 10.dp).size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                MarkdownInlineText(
                                    text = block.text,
                                    isRtlOverride = isRtl,
                                    textColor = textColor,
                                    latexMeasurer = latexMeasurer,
                                    style =
                                        bodyStyle.copy(
                                            textDirection = bidiTextDirection(isRtl),
                                        ),
                                    searchQuery = searchQuery,
                                    isCurrentMatch = isCurrentMatch,
                                    linkColor = linkColor,
                                    highlights = highlights,
                                )
                                if (block.nestedSource.isNotEmpty()) {
                                    MarkdownText(
                                        text = block.nestedSource,
                                        textColor = textColor,
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        onImageClick = onImageClick,
                                        onArtifactClick = onArtifactClick,
                                    )
                                }
                            }
                        }
                    }
                }

                is MdBlock.Ordered -> {
                    val indent = (block.level * 20).dp
                    val bodyStyle = styles.body.forScript(block.text)
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = indent)
                                    .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            // Fixed-width marker column so wrapped lines hang-align
                            // under the item text instead of under the number.
                            Text(
                                text = "${block.index}.",
                                color = textColor,
                                style = bodyStyle.copy(fontWeight = FontWeight.Normal),
                                modifier = Modifier.width(26.dp).padding(end = 6.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                MarkdownInlineText(
                                    text = block.text,
                                    isRtlOverride = isRtl,
                                    textColor = textColor,
                                    latexMeasurer = latexMeasurer,
                                    style =
                                        bodyStyle.copy(
                                            textDirection = bidiTextDirection(isRtl),
                                        ),
                                    searchQuery = searchQuery,
                                    isCurrentMatch = isCurrentMatch,
                                    linkColor = linkColor,
                                    highlights = highlights,
                                )
                                if (block.nestedSource.isNotEmpty()) {
                                    MarkdownText(
                                        text = block.nestedSource,
                                        textColor = textColor,
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        onImageClick = onImageClick,
                                        onArtifactClick = onArtifactClick,
                                    )
                                }
                            }
                        }
                    }
                }

                is MdBlock.Quote -> {
                    val quoteStyle = styles.quote.forScript(block.text)
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        // Hairline rail only — no card fill, no dimming: the quote
                        // reads as ordinary upright prose set off by the rule.
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min)
                                    .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(textColor.copy(alpha = 0.28f)),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            val nestedBlocks = remember(block.text) { parseBlocks(block.text) }
                            if (nestedBlocks.size == 1 && nestedBlocks.single() is MdBlock.Paragraph) {
                                MarkdownInlineText(
                                    text = block.text,
                                    isRtlOverride = isRtl,
                                    textColor = textColor,
                                    latexMeasurer = latexMeasurer,
                                    style =
                                        quoteStyle.copy(
                                            textDirection = bidiTextDirection(isRtl),
                                        ),
                                    searchQuery = searchQuery,
                                    isCurrentMatch = isCurrentMatch,
                                    linkColor = linkColor,
                                    highlights = highlights,
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Column(modifier = Modifier.weight(1f)) {
                                    MarkdownText(
                                        text = block.text,
                                        textColor = textColor,
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        onImageClick = onImageClick,
                                        onArtifactClick = onArtifactClick,
                                    )
                                }
                            }
                        }
                    }
                }

                is MdBlock.Video -> {
                    val resolvedUri = remember(block.uri) { MarkdownMediaResolver.resolveImageUrl(block.uri) }
                    var showVideoDialog by remember(block.uri) { mutableStateOf(false) }
                    androidx.compose.foundation.layout.Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                    ) {
                        com.m57.hermescontrol.ui.chat.components.InlineMediaPlayer(
                            uri = resolvedUri,
                            onFullScreenClick = { showVideoDialog = true },
                        )
                        if (showVideoDialog) {
                            com.m57.hermescontrol.ui.chat.components.MediaViewerDialog(
                                mediaUri = resolvedUri,
                                onDismissRequest = { showVideoDialog = false },
                            )
                        }
                    }
                }

                is MdBlock.Image -> {
                    val model: Any = remember(block.uri) { MarkdownMediaResolver.resolveImageUrl(block.uri) }
                    val isGif =
                        remember(block.uri) {
                            block.uri.contains(".gif", ignoreCase = true) ||
                                block.uri.startsWith("data:image/gif", ignoreCase = true)
                        }
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                    ) {
                        com.m57.hermescontrol.ui.chat.components.GifImageThumbnail(
                            model = model,
                            contentDescription = block.alt.ifBlank { null },
                            isGif = isGif,
                            onClick = {
                                onImageClick(
                                    ImageViewerModel(
                                        model = block.uri,
                                        name = block.alt,
                                        mimeType = if (isGif) "image/gif" else "image/*",
                                    ),
                                )
                            },
                        )
                    }
                }

                is MdBlock.DefList -> {
                    val isRtl =
                        remember(block.items) {
                            block.items.any { item ->
                                BidiUtils.isRtlText(item.term) ||
                                    item.definitions.any { BidiUtils.isRtlText(it) }
                            }
                        }
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            block.items.forEach { item ->
                                val itemRtl = BidiUtils.isRtlText(item.term)
                                Text(
                                    text = if (itemRtl) BidiUtils.anchorTrailingRtl(item.term) else item.term,
                                    color = textColor,
                                    style =
                                        styles.body.forScript(item.term).copy(
                                            fontWeight = FontWeight.Bold,
                                            textDirection = bidiTextDirection(itemRtl),
                                        ),
                                )
                                item.definitions.forEach { def ->
                                    val defRtl = BidiUtils.isRtlText(def)
                                    Text(
                                        text = if (defRtl) BidiUtils.anchorTrailingRtl(def) else def,
                                        color = textColor,
                                        style =
                                            styles.body.forScript(def).copy(
                                                textDirection = bidiTextDirection(defRtl),
                                            ),
                                        modifier = Modifier.padding(start = 16.dp, bottom = 2.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                    }
                }

                is MdBlock.Table -> {
                    MarkdownTable(
                        block = block,
                        textColor = textColor,
                        latexMeasurer = latexMeasurer,
                        requestedCellStyle = styles.tableCell,
                        searchQuery = searchQuery,
                        isCurrentMatch = isCurrentMatch,
                        linkColor = linkColor,
                        highlights = highlights,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }

                is MdBlock.Footnotes -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                        color = textColor.copy(alpha = 0.2f),
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Footnotes",
                            color = textColor,
                            style = styles.body.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        block.notes.forEach { note ->
                            val isRtl = remember(note.text) { BidiUtils.isRtlText(note.text) }
                            val noteDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                            CompositionLocalProvider(LocalLayoutDirection provides noteDirection) {
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(
                                        text = "[${note.id}] ",
                                        color = textColor,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                    MarkdownInlineText(
                                        text = note.text,
                                        isRtlOverride = isRtl,
                                        textColor = textColor.copy(alpha = 0.85f),
                                        latexMeasurer = latexMeasurer,
                                        style =
                                            MaterialTheme.typography.bodySmall.copy(
                                                lineHeight = 18.sp,
                                                textDirection = bidiTextDirection(isRtl),
                                            ),
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        linkColor = linkColor,
                                        highlights = highlights,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                is MdBlock.Paragraph -> {
                    val isRtl = remember(block.text) { BidiUtils.isRtlText(block.text) }
                    val bodyStyle = styles.body.forScript(block.text)
                    val blockDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides blockDirection) {
                        MarkdownInlineText(
                            text = block.text,
                            isRtlOverride = isRtl,
                            textColor = textColor,
                            latexMeasurer = latexMeasurer,
                            style =
                                bodyStyle.copy(
                                    textDirection = bidiTextDirection(isRtl),
                                ),
                            searchQuery = searchQuery,
                            isCurrentMatch = isCurrentMatch,
                            linkColor = linkColor,
                            highlights = highlights,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

internal fun parseInline(
    text: String,
    textColor: Color,
    searchQuery: String,
    isCurrentMatch: Boolean,
    linkColor: Color,
    highlights: SearchHighlightColors,
    isRtl: Boolean = BidiUtils.isRtlText(text),
): AnnotatedString =
    MarkdownInlineStyler.parseInline(
        text = text,
        textColor = textColor,
        searchQuery = searchQuery,
        isCurrentMatch = isCurrentMatch,
        linkColor = linkColor,
        highlights = highlights,
        isRtl = isRtl,
    )
