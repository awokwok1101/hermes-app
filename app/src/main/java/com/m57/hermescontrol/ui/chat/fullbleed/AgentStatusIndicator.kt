package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.StreamingState
import com.m57.hermescontrol.ui.chat.components.EnergyCoreIndicator
import com.m57.hermescontrol.ui.chat.components.timeline.LucideIcons
import com.m57.hermescontrol.ui.chat.isToolRunning
import com.m57.hermescontrol.ui.chat.isUserTurnBoundary
import kotlinx.coroutines.delay

/** Live status for an agent turn before visible assistant prose is available. */
internal sealed interface AgentStatus {
    data object Typing : AgentStatus

    data class Thinking(
        val livePreview: String? = null,
    ) : AgentStatus

    data class Tool(
        val name: String?,
        val preview: String? = null,
    ) : AgentStatus
}

/**
 * Derives the one status that should occupy the agent turn's live tail.
 *
 * Keeps strictly one live signal on screen at a time without duplicating an
 * already-visible running tool row, an already-streaming reasoning card, or
 * visible streaming prose:
 * - A running *hidden* tool (no visible ToolRow) surfaces [AgentStatus.Tool].
 * - A running *visible* tool row already renders its own live indicator -> null.
 * - Visible streaming prose already shows live output -> null.
 * - Streaming reasoning with a visible reasoning card already pulses on the
 *   card itself -> null.
 * - Thinking/reasoning before any card text arrives -> [AgentStatus.Thinking].
 * - Any remaining live gap (post-send or between tool completion and next token)
 *   -> [AgentStatus.Typing].
 */
internal fun deriveAgentStatus(
    isAgentTyping: Boolean,
    streamingState: StreamingState,
    messages: List<ChatMessage>,
): AgentStatus? {
    if (!isAgentTyping) return null

    val currentTurnStart = messages.indexOfLast { it.isUserTurnBoundary() }
    val currentTurnMessages =
        if (currentTurnStart >= 0) {
            messages.drop(currentTurnStart + 1)
        } else {
            emptyList()
        }
    val activeTool =
        currentTurnMessages
            .asReversed()
            .firstOrNull {
                it.role == MessageRole.TOOL &&
                    it.isToolRunning
            }
    val hasVisibleStreamingContent = streamingState.streamingMessage?.content?.isNotBlank() == true
    val hasVisibleReasoningCard = streamingState.streamingMessage?.reasoningText?.isNotBlank() == true

    return when {
        activeTool != null -> {
            if (activeTool.isHiddenTool()) {
                AgentStatus.Tool(
                    name = activeTool.toolName,
                    preview =
                        activeTool.progressPreview
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?.take(60),
                )
            } else {
                null
            }
        }

        hasVisibleStreamingContent -> {
            null
        }

        (streamingState.isThinking || streamingState.isReasoning) && hasVisibleReasoningCard -> {
            null
        }

        streamingState.isThinking || streamingState.isReasoning -> {
            AgentStatus.Thinking()
        }

        isAgentTyping -> {
            AgentStatus.Typing
        }

        else -> {
            null
        }
    }
}

/** Maps existing canonical tool names to compact, user-facing activity text. */
internal fun toolStatusLabelRes(toolName: String?): Int =
    when (toolName?.lowercase()) {
        "web_search",
        "search_files",
        "session_search",
        "tool_search",
        "x_search",
        -> R.string.chat_agent_status_searching

        "read_file",
        -> R.string.chat_agent_status_reading

        "web_extract",
        "browser_navigate",
        "browser_click",
        "browser_type",
        "browser_scroll",
        "browser_back",
        "browser_press",
        "browser_snapshot",
        "browser_get_images",
        "browser_console",
        "browser_cdp",
        "browser_dialog",
        "browser_vision",
        -> R.string.chat_agent_status_browsing

        "terminal",
        "execute_code",
        "process",
        "process_manage",
        -> R.string.chat_agent_status_running_command

        else -> R.string.chat_agent_status_using_tool
    }

private val WAITING_ACTIVITY_PHASES =
    listOf(
        "Memahami permintaan…",
        "Menganalisis konteks…",
        "Menyusun jawaban…",
        "Memproses detail…",
    )

@Composable
internal fun AgentStatusIndicator(
    status: AgentStatus,
    modifier: Modifier = Modifier,
) {
    when (status) {
        AgentStatus.Typing,
        is AgentStatus.Thinking,
        -> {
            val liveText = (status as? AgentStatus.Thinking)?.livePreview
            var phaseIndex by remember { mutableIntStateOf(0) }
            LaunchedEffect(liveText == null) {
                if (liveText == null) {
                    while (true) {
                        delay(2200)
                        phaseIndex = (phaseIndex + 1) % WAITING_ACTIVITY_PHASES.size
                    }
                }
            }
            val displayText = liveText ?: WAITING_ACTIVITY_PHASES[phaseIndex]
            Row(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag(if (status is AgentStatus.Thinking) "agent_status_thinking" else "typing_indicator"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EnergyCoreIndicator(size = 18.dp)
                AnimatedContent(
                    targetState = displayText,
                    transitionSpec = {
                        (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 3 }) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                    },
                    label = "live_activity_status",
                    modifier = Modifier.weight(1f, fill = false),
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        is AgentStatus.Tool -> {
            val fallbackLabel = stringResource(toolStatusLabelRes(status.name))
            val label = status.preview ?: fallbackLabel
            StatusText(
                text = label,
                icon = LucideIcons.forTool(status.name),
                showOrb = true,
                modifier = modifier.testTag("agent_status_tool"),
            )
        }
    }
}

@Composable
private fun StatusText(
    text: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    showOrb: Boolean = false,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showOrb) {
            EnergyCoreIndicator(size = 16.dp)
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(140))
            },
            label = "tool_live_status",
        ) { current ->
            Text(
                text = current,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
