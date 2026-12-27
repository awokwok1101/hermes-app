package com.m57.hermescontrol.ui.chat.markdown

import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.hrm.latex.renderer.model.LatexConfig
import com.hrm.latex.renderer.model.LatexTheme
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.util.BidiUtils

/**
 * Dotted underline under every link range, drawn from the live text layout so
 * wrapped links get one dotted segment per line. Compose's [androidx.compose.ui.text.style.TextDecoration]
 * only offers a solid underline, hence the dashed drawBehind pass.
 */
private fun Modifier.dottedLinkUnderline(
    annotated: AnnotatedString,
    layoutState: MutableState<TextLayoutResult?>,
    color: Color,
): Modifier =
    drawBehind {
        val layout = layoutState.value ?: return@drawBehind
        val ranges = annotated.getStringAnnotations(MarkdownInlineStyler.LINK_ANNOTATION_TAG, 0, annotated.length)
        if (ranges.isEmpty()) return@drawBehind
        val effect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 4.dp.toPx()))
        val strokeWidth = 1.dp.toPx()
        val dropBelowBaseline = 2.dp.toPx()
        for (range in ranges) {
            if (range.end <= range.start) continue
            try {
                val firstLine = layout.getLineForOffset(range.start)
                val lastLine = layout.getLineForOffset(range.end - 1)
                for (line in firstLine..lastLine) {
                    val xStart =
                        if (line == firstLine) {
                            layout.horizontalPositionFor(range.start, line)
                        } else {
                            layout.getLineLeft(line)
                        }
                    val xEnd =
                        if (line == lastLine) {
                            layout.horizontalPositionFor(range.end, line)
                        } else {
                            layout.getLineRight(line)
                        }
                    val y = layout.getLineBaseline(line) + dropBelowBaseline
                    drawLine(
                        color = color,
                        start = Offset(xStart, y),
                        end = Offset(xEnd, y),
                        strokeWidth = strokeWidth,
                        pathEffect = effect,
                        cap = StrokeCap.Round,
                    )
                }
            } catch (e: Exception) {
                // Stale layout from the previous text during a streaming
                // update; the next layout pass redraws with fresh metrics.
            }
        }
    }

/**
 * Horizontal position of [offset] within [line], found by binary-searching the
 * inverse mapping ([TextLayoutResult.getOffsetForPosition]) — this Compose
 * version exposes no direct offset-to-position query on the layout result.
 */
private fun TextLayoutResult.horizontalPositionFor(
    offset: Int,
    line: Int,
): Float {
    val y = (getLineTop(line) + getLineBottom(line)) / 2f
    var low = getLineLeft(line)
    var high = getLineRight(line)
    repeat(20) {
        val mid = (low + high) / 2f
        if (getOffsetForPosition(Offset(mid, y)) < offset) {
            low = mid
        } else {
            high = mid
        }
    }
    return low
}

@Composable
fun MarkdownInlineText(
    text: String,
    textColor: Color,
    latexMeasurer: LatexMeasurerState,
    style: TextStyle,
    searchQuery: String,
    isCurrentMatch: Boolean,
    linkColor: Color,
    highlights: SearchHighlightColors,
    modifier: Modifier = Modifier,
    isRtlOverride: Boolean? = null,
) {
    val isRtl = isRtlOverride ?: remember(text) { BidiUtils.isRtlText(text) }
    val direction = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
    val resolvedStyle =
        style.copy(
            textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr,
        )
    val processedText =
        remember(text, isRtl) {
            if (isRtl) BidiUtils.anchorTrailingRtl(text) else text
        }
    val linkLayoutState = remember { mutableStateOf<TextLayoutResult?>(null) }
    LaunchedEffect(processedText) { linkLayoutState.value = null }

    CompositionLocalProvider(LocalLayoutDirection provides direction) {
        val segments = remember(processedText) { splitInlineMath(processedText) }
        if (segments.none { it is InlineMathSegment.Math }) {
            val annotatedText =
                remember(processedText, searchQuery, isCurrentMatch, textColor, linkColor, isRtl) {
                    MarkdownInlineStyler.parseInlineSource(
                        text = processedText,
                        textColor = textColor,
                        searchQuery = searchQuery,
                        isCurrentMatch = isCurrentMatch,
                        linkColor = linkColor,
                        highlights = highlights,
                        isRtl = isRtl,
                    )
                }
            Text(
                text = annotatedText,
                color = textColor,
                style = resolvedStyle,
                modifier = modifier.dottedLinkUnderline(annotatedText, linkLayoutState, linkColor),
                onTextLayout = { linkLayoutState.value = it },
            )
            return@CompositionLocalProvider
        }

        val config =
            remember(style.fontSize, textColor) {
                LatexConfig(
                    fontSize = style.fontSize,
                    theme = LatexTheme.light(color = textColor, backgroundColor = Color.Transparent),
                    accessibilityEnabled = true,
                )
            }
        val inlineContent =
            remember(segments, latexMeasurer, config) {
                val map = mutableMapOf<String, InlineTextContent>()
                segments.forEachIndexed { index, segment ->
                    if (segment is InlineMathSegment.Math) {
                        latexMeasurer.inlineContent(segment.latex, config)?.let { map["latex-$index"] = it }
                    }
                }
                map
            }
        val annotated =
            remember(
                segments,
                inlineContent,
                textColor,
                searchQuery,
                isCurrentMatch,
                linkColor,
                highlights,
                isRtl,
            ) {
                buildAnnotatedString {
                    segments.forEachIndexed { index, segment ->
                        when (segment) {
                            is InlineMathSegment.Math -> {
                                val id = "latex-$index"
                                val measured = id in inlineContent
                                if (measured) appendInlineContent(id, segment.latex) else append(segment.latex)
                            }

                            is InlineMathSegment.Text -> {
                                append(
                                    MarkdownInlineStyler.parseInlineSource(
                                        text = segment.value,
                                        textColor = textColor,
                                        searchQuery = searchQuery,
                                        isCurrentMatch = isCurrentMatch,
                                        linkColor = linkColor,
                                        highlights = highlights,
                                        isRtl = isRtl,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        Text(
            text = annotated,
            inlineContent = inlineContent,
            color = textColor,
            style = resolvedStyle,
            modifier = modifier.dottedLinkUnderline(annotated, linkLayoutState, linkColor),
            onTextLayout = { linkLayoutState.value = it },
        )
    }
}
