package com.m57.hermescontrol.ui.chat.fullbleed

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.ui.chat.ChatMessage
import kotlinx.coroutines.delay

/** Idle threshold after which a stalled reveal retires its caret (display-only watchdog). */
private const val STALL_WATCHDOG_MS = 15_000L

/**
 * Wraps a streaming [FullBleedAgentMessage] with a frame-paced reveal effect
 * (full-bleed counterpart to the removed bubble streaming wrapper).
 *
 * A [StreamingRevealBuffer] reveals a bounded slice of the latest buffered
 * text per tick ([StreamingRevealBuffer.tickIntervalMs] clamped from the
 * legacy per-word [typingDelayMs] setting). Fast bursts therefore stream in
 * smoothly instead of popping whole, while the catch-up step keeps lag
 * bounded. When streaming completes the buffer flushes instantly and the
 * full text is shown. The underlying [ChatMessage.content] in state is
 * never modified — this is a display-only transformation.
 *
 * The blinking caret is drawn in a separate composable layer via
 * [graphicsLayer] rather than mutating the Markdown string, so caret blinks
 * never break inline Markdown syntax or re-trigger block parsing.
 */
@Composable
internal fun StreamingFullBleedWithTypingEffect(
    streaming: ChatMessage,
    typingDelayMs: Int,
    showReasoning: Boolean = true,
    onBranch: (() -> Unit)? = null,
    onAnimationComplete: () -> Unit = {},
) {
    // Seeded with one tick against the initial content so the first frame is
    // never blank when text already exists (message.start usually precedes
    // the first token, in which case the floor below covers the gap).
    val buffer = remember(streaming.id) { StreamingRevealBuffer().apply { tick(streaming.content) } }
    var visibleLength by remember(streaming.id) { mutableIntStateOf(buffer.visibleLength) }
    // Idle watchdog (display-only): when the stream stalls with no new text
    // for [STALL_WATCHDOG_MS] while the reveal has already caught up, the
    // caret and completion callback retire without waiting for the (possibly
    // lost) end-of-turn event. New text un-stalls.
    var revealStalled by remember(streaming.id) { mutableStateOf(false) }
    val currentContent = rememberUpdatedState(streaming.content)
    val currentIsStreaming = rememberUpdatedState(streaming.isStreaming)
    val currentOnAnimationComplete = rememberUpdatedState(onAnimationComplete)
    val intervalMs = StreamingRevealBuffer.tickIntervalMs(typingDelayMs)

    LaunchedEffect(streaming.id, intervalMs) {
        var lastLength = currentContent.value.length
        var idleTicks = 0
        while (true) {
            // Hard flush FIRST: completion (or cancel/error) must show the
            // full text immediately, never one interval late.
            if (!currentIsStreaming.value) {
                visibleLength = buffer.flushAll(currentContent.value.length)
                revealStalled = false
                currentOnAnimationComplete.value()
                break
            }
            delay(intervalMs)
            val content = currentContent.value
            val length = content.length
            if (length != lastLength) {
                lastLength = length
                idleTicks = 0
                revealStalled = false
            } else if (length > 0) {
                idleTicks++
            }
            if (buffer.visibleLength >= length && idleTicks * intervalMs >= STALL_WATCHDOG_MS) {
                // Stalled with the reveal caught up: retire the animation
                // once, then keep looping (cheap) in case text resumes.
                if (!revealStalled) {
                    revealStalled = true
                    visibleLength = buffer.flushAll(length)
                    currentOnAnimationComplete.value()
                }
            } else {
                visibleLength = buffer.tick(content)
            }
        }
    }

    // Derive display text from the latest full content at each recomposition.
    // Never append a caret glyph to the Markdown source string. Once streaming
    // ends the full text is shown with no reveal lag or residual effect.
    val isStreaming = streaming.isStreaming
    val displayLength =
        when {
            !isStreaming -> {
                streaming.content.length
            }

            streaming.content.isEmpty() -> {
                0
            }

            else -> {
                maxOf(
                    visibleLength,
                    minOf(StreamingRevealBuffer.MIN_CHARS_PER_TICK, streaming.content.length),
                ).coerceAtMost(streaming.content.length)
            }
        }
    val displayText =
        remember(streaming.content, displayLength) {
            streaming.content.take(displayLength)
        }

    val displayMessage =
        remember(streaming, displayText) {
            if (streaming.content == displayText) {
                streaming
            } else {
                streaming.copy(content = displayText)
            }
        }

    Column {
        FullBleedAgentMessage(
            message = displayMessage,
            showReasoning = showReasoning,
            onBranch = onBranch,
            searchQuery = "",
            isCurrentMatch = false,
        )
        if (isStreaming && !revealStalled) {
            StreamingCaretBar(
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
            )
        }
    }
}

/**
 * Render-layer blinking caret bar. Uses [graphicsLayer] alpha animation so
 * blinking never recomposes the surrounding Markdown tree.
 */
@Composable
private fun StreamingCaretBar(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "streaming_caret")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec =
            infiniteRepeatable(
                animation = tween(durationMillis = 450, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
        label = "streaming_caret_alpha",
    )
    Box(
        modifier =
            modifier
                .size(width = 6.dp, height = 14.dp)
                .graphicsLayer { this.alpha = alpha }
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
                .testTag("streaming_caret"),
    )
}
