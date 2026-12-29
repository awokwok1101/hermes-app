package com.m57.hermescontrol.ui.chat.components.timeline

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.rememberCustomTextStyle
import com.m57.hermescontrol.ui.chat.components.EnergyCoreIndicator

/**
 * Compact elongated summary bar for a [TimelineGroupUiModel].
 * Shows a subtle dimmed dotted-clock icon when settled or the themed Orb when live,
 * real dynamic AI activity text, and a trailing chevron.
 */
@Composable
internal fun TimelineSummaryChip(
    group: TimelineGroupUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("timeline_summary_chip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (group.isLive) {
            EnergyCoreIndicator(size = 16.dp)
        } else {
            Icon(
                imageVector = LucideIcons.ClockDotted,
                contentDescription = null,
                tint = mutedColor.copy(alpha = 0.60f),
                modifier = Modifier.size(17.dp),
            )
        }
        AnimatedContent(
            targetState = group.summaryTitle,
            transitionSpec = {
                fadeIn(tween(180)) togetherWith fadeOut(tween(140))
            },
            label = "timeline_summary_title",
            modifier = Modifier.weight(1f, fill = false),
        ) { title ->
            Text(
                text = title,
                style = rememberCustomTextStyle(CustomFontTarget.TOOL_TIMELINE, MaterialTheme.typography.bodyMedium),
                color = if (group.isLive) MaterialTheme.colorScheme.onSurface else mutedColor.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = LucideIcons.ChevronRight,
            contentDescription = null,
            tint = mutedColor.copy(alpha = 0.62f),
            modifier = Modifier.size(16.dp),
        )
    }
}
