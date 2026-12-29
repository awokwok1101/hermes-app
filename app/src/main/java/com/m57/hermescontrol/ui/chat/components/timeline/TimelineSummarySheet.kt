package com.m57.hermescontrol.ui.chat.components.timeline

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.rememberCustomTextStyle
import com.m57.hermescontrol.ui.chat.ExpandedToolContent
import com.m57.hermescontrol.ui.chat.components.EnergyCoreIndicator
import com.m57.hermescontrol.ui.chat.components.rememberHighlightedCode
import com.m57.hermescontrol.ui.chat.parseToolOutput
import com.m57.hermescontrol.ui.common.HermesIconButton

/**
 * Modal bottom sheet presenting the vertical chronological timeline (`Ringkasan`)
 * for a [TimelineGroupUiModel]:
 * - Opens at half-height (`skipPartiallyExpanded = false`) and expands to nearly
 *   full screen on swipe-up while keeping the header pinned.
 * - Uses crisp Lucide stroke icons for every tool, reasoning, and error step.
 * - Slides horizontally into plain `Permintaan` / `Respons` detail cards (no copy buttons).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimelineSummarySheet(
    group: TimelineGroupUiModel,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)
    var selectedToolId by remember(group.id) { mutableStateOf<String?>(null) }
    val selectedTool =
        selectedToolId?.let { id ->
            group.steps.filterIsInstance<TimelineStep.Tool>().firstOrNull { it.id == id }
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        AnimatedContent(
            targetState = selectedTool,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(240)) { it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(tween(240)) { -it / 3 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(tween(200)) { it / 4 } + fadeOut(tween(160)))
                }
            },
            label = "timeline_sheet_pane",
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.94f),
        ) { toolStep ->
            if (toolStep == null) {
                TimelineListPane(
                    group = group,
                    onClose = onDismiss,
                    onSelectTool = { selectedToolId = it.id },
                )
            } else {
                TimelineToolDetailPane(
                    step = toolStep,
                    onBack = { selectedToolId = null },
                )
            }
        }
    }
}

@Composable
private fun TimelineListPane(
    group: TimelineGroupUiModel,
    onClose: () -> Unit,
    onSelectTool: (TimelineStep.Tool) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(bottom = 16.dp),
    ) {
        // Pinned header
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            HermesIconButton(
                label = "Tutup",
                onClick = onClose,
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Icon(
                    imageVector = LucideIcons.Close,
                    contentDescription = "Tutup",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = "Ringkasan",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Scrollable timeline gets all remaining height
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            group.steps.forEachIndexed { index, step ->
                val isFirst = index == 0
                val isLast = index == group.steps.lastIndex
                TimelineRowItem(
                    step = step,
                    showTopLine = !isFirst,
                    showBottomLine = !isLast,
                    onClick = if (step is TimelineStep.Tool) ({ onSelectTool(step) }) else null,
                )
            }
        }
    }
}

@Composable
private fun TimelineRowItem(
    step: TimelineStep,
    showTopLine: Boolean,
    showBottomLine: Boolean,
    onClick: (() -> Unit)?,
) {
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
    val statusColors = LocalHermesStatusColors.current

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(10.dp))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left rail: continuous thin line + Lucide icon / Orb / subtle reasoning dot
        Box(
            modifier = Modifier.width(28.dp).fillMaxHeight(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier
                            .width(1.dp)
                            .weight(1f)
                            .background(if (showTopLine) lineColor else Color.Transparent),
                )
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (step) {
                        is TimelineStep.Reasoning -> {
                            if (step.isLive) {
                                EnergyCoreIndicator(size = 12.dp)
                            } else {
                                Box(
                                    modifier =
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)),
                                )
                            }
                        }

                        is TimelineStep.Tool -> {
                            if (step.isRunning) {
                                EnergyCoreIndicator(size = 16.dp)
                            } else {
                                Icon(
                                    imageVector = LucideIcons.forTool(step.message.toolName, isFailed = step.isFailed),
                                    contentDescription = null,
                                    tint =
                                        if (step.isFailed) {
                                            statusColors.warning
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                                .copy(
                                                    alpha = 0.9f,
                                                )
                                        },
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier =
                        Modifier
                            .width(1.dp)
                            .weight(1f)
                            .background(if (showBottomLine) lineColor else Color.Transparent),
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        when (step) {
            is TimelineStep.Reasoning -> {
                Text(
                    text = step.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                )
            }

            is TimelineStep.Tool -> {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp),
                )
                if (step.isFailed) {
                    Icon(
                        imageVector = LucideIcons.CircleAlert,
                        contentDescription = null,
                        tint = statusColors.warning,
                        modifier = Modifier.padding(horizontal = 4.dp).size(15.dp),
                    )
                }
                Icon(
                    imageVector = LucideIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun TimelineToolDetailPane(
    step: TimelineStep.Tool,
    onBack: () -> Unit,
) {
    val highlightedRequest by rememberHighlightedCode(
        code = step.requestText.ifBlank { "(tidak ada input)" },
        language = step.message.toolName,
    )
    val responseRaw =
        step.responseText.ifBlank {
            if (step.isRunning) "Menunggu respons…" else "(tidak ada respons)"
        }
    val statusColors = LocalHermesStatusColors.current
    val toolView =
        remember(step.message.id, step.message.content, step.message.toolName, step.isRunning) {
            parseToolOutput(step.message.content, step.message.toolName, step.isRunning)
        }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(bottom = 16.dp),
    ) {
        // Pinned detail header
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HermesIconButton(label = "Kembali", onClick = onBack) {
                Icon(
                    imageVector = LucideIcons.ArrowLeft,
                    contentDescription = "Kembali",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Icon(
                imageVector = LucideIcons.forTool(step.message.toolName, isFailed = step.isFailed),
                contentDescription = null,
                tint = if (step.isFailed) statusColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 8.dp).size(16.dp),
            )
            Text(
                text = step.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
            )
        }

        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (toolView != null) {
                // Same smart renderers as ToolBubble (metadata, streams, JSON tree, input args).
                ExpandedToolContent(
                    view = toolView,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    statusColors = statusColors,
                )
            } else {
                if (step.requestText.isNotBlank()) {
                    PlainDetailCard(
                        label = "Permintaan",
                        content = highlightedRequest,
                    )
                }
                PlainDetailCard(
                    label = "Respons",
                    plainText = responseRaw,
                    isRunning = step.isRunning,
                    isError = step.isFailed,
                )
            }
        }
    }
}

@Composable
private fun PlainDetailCard(
    label: String,
    content: AnnotatedString? = null,
    plainText: String? = null,
    isRunning: Boolean = false,
    isError: Boolean = false,
) {
    val statusColors = LocalHermesStatusColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isError) statusColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isError) {
                Icon(
                    imageVector = LucideIcons.CircleAlert,
                    contentDescription = null,
                    tint = statusColors.warning,
                    modifier = Modifier.size(14.dp),
                )
            } else if (isRunning) {
                EnergyCoreIndicator(size = 13.dp)
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border =
                BorderStroke(
                    1.dp,
                    if (isError) statusColors.warning.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                ),
        ) {
            val codeStyle =
                rememberCustomTextStyle(
                    target = CustomFontTarget.TOOL_IO,
                    base =
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.5.sp,
                            lineHeight = 17.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineBreak = LineBreak.Simple,
                        ),
                )
            if (content != null) {
                Text(
                    text = content,
                    style = codeStyle,
                    softWrap = true,
                    modifier = Modifier.padding(14.dp),
                )
            } else {
                Text(
                    text = plainText.orEmpty(),
                    style = codeStyle,
                    softWrap = true,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}
