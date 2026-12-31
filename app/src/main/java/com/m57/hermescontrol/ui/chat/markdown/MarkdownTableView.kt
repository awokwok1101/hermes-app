package com.m57.hermescontrol.ui.chat.markdown

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hrm.latex.renderer.measure.LatexMeasurerState
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.util.BidiUtils

@Composable
fun MarkdownTable(
    block: MdBlock.Table,
    textColor: Color,
    latexMeasurer: LatexMeasurerState,
    searchQuery: String,
    isCurrentMatch: Boolean,
    linkColor: Color,
    highlights: SearchHighlightColors,
    modifier: Modifier = Modifier,
    requestedCellStyle: TextStyle? = null,
) {
    val cellStyle = requestedCellStyle ?: MaterialTheme.typography.bodySmall
    val isRtl =
        remember(block) {
            block.header.any { BidiUtils.isRtlText(it) } ||
                block.rows.any { row -> row.any { BidiUtils.isRtlText(it) } }
        }
    val tableDirection = if (isRtl) LayoutDirection.Rtl else LocalLayoutDirection.current
    val alignments = block.alignments
    // Header cells render bold, so their intrinsic width must be measured with
    // the same weight; measuring everything as body text under-sizes headers.
    val headerStyle = cellStyle.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val intrinsicWidths =
        remember(block, cellStyle, headerStyle, density, textMeasurer) {
            val padding = with(density) { MarkdownTableLayout.CELL_PADDING.roundToPx() }
            val minimum = with(density) { MarkdownTableLayout.MIN_CELL_WIDTH.roundToPx() }
            val maximum = with(density) { MarkdownTableLayout.MAX_CELL_WIDTH.roundToPx() }
            val columnCount = maxOf(block.header.size, block.rows.maxOfOrNull { it.size } ?: 0)
            List(columnCount) { column ->
                val headerWidth =
                    block.header.getOrNull(column)?.let { cell ->
                        textMeasurer.measure(text = cell.take(128), style = headerStyle, maxLines = 1).size.width
                    } ?: 0
                val bodyWidth =
                    block.rows
                        .mapNotNull { it.getOrNull(column) }
                        .maxOfOrNull { cell ->
                            textMeasurer.measure(text = cell.take(128), style = cellStyle, maxLines = 1).size.width
                        } ?: 0
                val contentWidth = maxOf(headerWidth, bodyWidth)
                with(density) { (contentWidth + padding).coerceIn(minimum, maximum).toDp() }
            }
        }
    CompositionLocalProvider(LocalLayoutDirection provides tableDirection) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val layoutResult =
                remember(intrinsicWidths, maxWidth) {
                    MarkdownTableLayout.computeColumnWidths(
                        columnCount = intrinsicWidths.size,
                        contentWidths = intrinsicWidths,
                        availableWidth = maxWidth,
                    )
                }
            val columnWidths = layoutResult.widths
            val scrollState = rememberScrollState()
            val scrollModifier =
                if (layoutResult.requiresScroll) {
                    Modifier.horizontalScroll(scrollState)
                } else {
                    Modifier
                }
            // Stable intrinsic column widths above; the inline-end edge fade
            // is viewport-level (outside the scrolling content) and only
            // shows while more content sits beyond that edge.
            val canScrollForward by remember(scrollState) { derivedStateOf { scrollState.canScrollForward } }
            val fadeDensity = LocalDensity.current
            val fadeWidthPx =
                remember(fadeDensity) { with(fadeDensity) { MarkdownTableLayout.RIGHT_EDGE_FADE_WIDTH.toPx() } }
            val fadeModifier =
                if (layoutResult.requiresScroll && canScrollForward) {
                    Modifier.tableInlineEndFade(
                        fadeColor = textColor,
                        fadeWidthPx = fadeWidthPx,
                        fadeAtLeft = tableDirection == LayoutDirection.Rtl,
                    )
                } else {
                    Modifier
                }

            Box(modifier = Modifier.fillMaxWidth().then(fadeModifier)) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .then(scrollModifier),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        block.header.forEachIndexed { idx, cell ->
                            MarkdownInlineText(
                                text = cell,
                                textColor = textColor,
                                latexMeasurer = latexMeasurer,
                                style =
                                    headerStyle.copy(
                                        textAlign = tableTextAlign(alignments.getOrNull(idx)),
                                    ),
                                searchQuery = searchQuery,
                                isCurrentMatch = isCurrentMatch,
                                linkColor = linkColor,
                                highlights = highlights,
                                modifier =
                                    Modifier
                                        .width(columnWidths[idx])
                                        .testTag("markdown_table_header_$idx")
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                    HorizontalDivider(thickness = 0.8.dp, color = textColor.copy(alpha = 0.28f))
                    // Body rows
                    block.rows.forEachIndexed { rowIndex, row ->
                        Row(verticalAlignment = Alignment.Top) {
                            row.forEachIndexed { idx, cell ->
                                MarkdownInlineText(
                                    text = cell,
                                    textColor = textColor,
                                    latexMeasurer = latexMeasurer,
                                    style =
                                        cellStyle.copy(
                                            textAlign = tableTextAlign(alignments.getOrNull(idx)),
                                        ),
                                    searchQuery = searchQuery,
                                    isCurrentMatch = isCurrentMatch,
                                    linkColor = linkColor,
                                    highlights = highlights,
                                    modifier =
                                        Modifier
                                            .width(columnWidths[idx])
                                            .testTag("markdown_table_cell_${rowIndex}_$idx")
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                        if (rowIndex < block.rows.lastIndex) {
                            HorizontalDivider(thickness = 0.6.dp, color = textColor.copy(alpha = 0.18f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Inline-end viewport fade ([BlendMode.DstIn] mask on an offscreen layer).
 * Applied to the non-scrolling viewport box so the gradient is sized to the
 * visible width, not the (wider) scrolling content. [fadeAtLeft] mirrors it
 * for RTL tables, whose inline end is the left edge.
 */
private fun Modifier.tableInlineEndFade(
    fadeColor: Color,
    fadeWidthPx: Float,
    fadeAtLeft: Boolean,
): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (size.width > 0f && fadeWidthPx > 0f) {
                val opaque = fadeColor.copy(alpha = 1f)
                val clear = fadeColor.copy(alpha = 0f)
                if (fadeAtLeft) {
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colors = listOf(clear, opaque),
                                startX = 0f,
                                endX = fadeWidthPx.coerceAtMost(size.width),
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                } else {
                    drawRect(
                        brush =
                            Brush.horizontalGradient(
                                colors = listOf(opaque, clear),
                                startX = (size.width - fadeWidthPx).coerceAtLeast(0f),
                                endX = size.width,
                            ),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
        }

private fun tableTextAlign(align: TableAlign?): TextAlign =
    when (align) {
        TableAlign.CENTER -> TextAlign.Center
        TableAlign.RIGHT -> TextAlign.End
        else -> TextAlign.Start
    }
