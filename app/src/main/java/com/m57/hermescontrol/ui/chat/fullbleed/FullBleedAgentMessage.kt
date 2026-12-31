package com.m57.hermescontrol.ui.chat.fullbleed

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.model.Attachment
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ImageViewerModel
import com.m57.hermescontrol.ui.chat.InlineAttachment
import com.m57.hermescontrol.ui.chat.MarkdownText
import com.m57.hermescontrol.ui.chat.MessageSegment
import com.m57.hermescontrol.ui.chat.TokenEstimator
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactModel
import com.m57.hermescontrol.ui.chat.artifacts.ArtifactTab
import com.m57.hermescontrol.ui.chat.components.MessageReactionChips
import com.m57.hermescontrol.ui.chat.components.ReasoningCard
import com.m57.hermescontrol.ui.chat.components.SpeechPlaybackButton
import com.m57.hermescontrol.ui.chat.components.rememberCopyFeedback
import com.m57.hermescontrol.ui.chat.splitByMedia
import kotlinx.coroutines.launch
import com.m57.hermescontrol.ui.common.ExpressiveIconButton as IconButton

/**
 * Full-bleed renderer for ONE agent (assistant) message (issue #866).
 *
 * Unlike [com.m57.hermescontrol.ui.chat.UserBubble], agent prose renders
 * directly on the background — no bubble container, no width cap — with a
 * trailing copy affordance on the newest output only ([showActionRow]). User
 * messages keep their bubbles; this composable is only used for ASSISTANT
 * messages.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FullBleedAgentMessage(
    message: ChatMessage,
    modifier: Modifier = Modifier,
    isCurrentMatch: Boolean = false,
    reasoningSearchQuery: String = "",
    isCurrentReasoningMatch: Boolean = false,
    reasoningSearchOffset: Int = 0,
    showReasoning: Boolean = true,
    onOpenAttachment: (Attachment) -> Unit = {},
    onSaveAttachment: (Attachment) -> Unit = {},
    savingAttachmentPath: String? = null,
    openingAttachmentPath: String? = null,
    canSaveAttachment: Boolean = true,
    onImageClick: (ImageViewerModel) -> Unit = {},
    onArtifactClick: ((ArtifactModel, ArtifactTab) -> Unit)? = null,
    isSpeaking: Boolean = false,
    isPreparingSpeech: Boolean = false,
    onToggleSpeak: (() -> Unit)? = null,
    onReply: (() -> Unit)? = null,
    onBranch: (() -> Unit)? = null,
    showActionRow: Boolean = true,
    messageStatsEnabled: Boolean = false,
    showAssistantMessageTokens: Boolean = true,
    showTokensPerSecond: Boolean = true,
    searchQuery: String = "",
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    // Copy feedback: briefly show ✓ then revert
    var copied by rememberCopyFeedback()

    // Cap prose measure at 720dp and center it, so paragraphs stay readable
    // on wide/tablet screens instead of stretching edge to edge.
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("fullbleed_agent_message"),
        ) {
            if (showReasoning && message.reasoningText.isNotBlank()) {
                ReasoningCard(
                    reasoningText = message.reasoningText,
                    isStreaming = message.isStreaming && message.content.isBlank(),
                    searchQuery = reasoningSearchQuery,
                    isCurrentMatch = isCurrentReasoningMatch,
                    searchOffset = reasoningSearchOffset,
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Defense-in-depth: never render an empty prose block (blank bubble +
            // lone Copy button). Blank rows are tool-call placeholders that slipped
            // through upstream mapping; the parent list renders the live status
            // indicator until the first visible delta lands.
            // Issue #1367: agent media renders where its `MEDIA:` directive sat in the
            // prose; attachments without a recorded position trail the text.
            val segments =
                remember(message.content, message.attachments) {
                    splitByMedia(message.content, message.attachments)
                }
            segments.forEach { segment ->
                when (segment) {
                    is MessageSegment.Text -> {
                        SelectionContainer {
                            MarkdownText(
                                text = segment.text,
                                textColor = textColor,
                                isStreaming = message.isStreaming,
                                searchQuery = searchQuery,
                                isCurrentMatch = isCurrentMatch,
                                onImageClick = onImageClick,
                                onArtifactClick = onArtifactClick,
                            )
                        }
                    }

                    is MessageSegment.Media -> {
                        Spacer(modifier = Modifier.height(6.dp))
                        InlineAttachment(
                            attachment = segment.attachment,
                            textColor = textColor,
                            onOpen = onOpenAttachment,
                            onSave = onSaveAttachment,
                            savingPath = savingAttachmentPath,
                            openingPath = openingAttachmentPath,
                            canSave = canSaveAttachment,
                            onImageClick = onImageClick,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            if (!message.isStreaming) {
                MessageReactionChips(message.reactions, Modifier.padding(top = 2.dp))
            }

            // Copy/Branch/Reply/Speaker and token/tps stats belong to the newest
            // assistant output only (showActionRow); earlier outputs keep just
            // their content. The row only appears once streaming has finished,
            // so it never pops in mid-stream and gets pushed around by the
            // next reveal tick.
            val showTokenStat =
                messageStatsEnabled && showAssistantMessageTokens &&
                    message.tokenCount != null && message.tokenCount > 0
            val showTpsStat =
                messageStatsEnabled && showTokensPerSecond &&
                    TokenEstimator.isDisplayableTps(message.tps)
            AnimatedVisibility(
                visible = showActionRow && !message.isStreaming && message.content.isNotBlank(),
                enter =
                    fadeIn(animationSpec = tween(durationMillis = 180)) +
                        expandVertically(
                            animationSpec = tween(durationMillis = 180),
                            expandFrom = Alignment.Top,
                        ),
                exit = fadeOut(animationSpec = tween(durationMillis = 120)),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showActionRow) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, message.content)))
                                }
                                copied = true
                            },
                            modifier = Modifier.size(48.dp).testTag("fullbleed_copy"),
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.content_desc_copy),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (onBranch != null) {
                            IconButton(
                                onClick = onBranch,
                                modifier = Modifier.size(48.dp).testTag("fullbleed_branch"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.CallSplit,
                                    contentDescription = stringResource(R.string.content_desc_branch),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (onReply != null && message.content.isNotBlank()) {
                            IconButton(
                                onClick = onReply,
                                modifier = Modifier.size(48.dp).testTag("fullbleed_reply"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Reply,
                                    contentDescription = stringResource(R.string.content_desc_reply),
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (onToggleSpeak != null) {
                            SpeechPlaybackButton(
                                isActive = isSpeaking,
                                isPreparing = isPreparingSpeech,
                                onClick = onToggleSpeak,
                            )
                        }
                    }
                    if (showActionRow && showTokenStat) {
                        AssistantStatItem(
                            value =
                                stringResource(
                                    R.string.chat_msg_tokens,
                                    TokenEstimator.formatTokenCount(message.tokenCount),
                                ),
                            testTag = "fullbleed_token_count",
                        )
                    }
                    if (showActionRow && showTpsStat) {
                        AssistantStatItem(
                            value =
                                stringResource(
                                    R.string.chat_msg_tps,
                                    TokenEstimator.formatTps(message.tps ?: 0.0),
                                ),
                            testTag = "fullbleed_tps",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantStatItem(
    value: String,
    testTag: String,
) {
    Text(
        text = value,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag(testTag),
    )
}
