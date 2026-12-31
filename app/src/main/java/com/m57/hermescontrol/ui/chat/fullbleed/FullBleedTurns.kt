package com.m57.hermescontrol.ui.chat.fullbleed

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.DisplayKind
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.SearchMatch
import com.m57.hermescontrol.ui.chat.SearchTarget
import com.m57.hermescontrol.ui.chat.components.timeline.AgentDisplayItem
import com.m57.hermescontrol.ui.chat.components.timeline.TimelineStep
import com.m57.hermescontrol.ui.chat.components.timeline.buildTimelineDisplayItems

/**
 * Turn model for the full-bleed chat renderer (issue #866).
 *
 * A turn is a unit of conversation for spacing + header purposes:
 * - [ChatTurn.User]: one user message — always its own turn (bubble anchor).
 * - [ChatTurn.Agent]: everything between user messages — assistant prose,
 *   tool rows, and system events, in original order.
 */
sealed interface ChatTurn {
    /** User message — always its own turn (bubble anchor). */
    data class User(
        val message: ChatMessage,
    ) : ChatTurn

    /** One agent turn: prose, tool rows, and system events in order. */
    data class Agent(
        val entries: List<AgentEntry>,
    ) : ChatTurn
}

sealed interface AgentEntry {
    data class Prose(
        val message: ChatMessage,
    ) : AgentEntry

    data class ToolRow(
        val message: ChatMessage,
    ) : AgentEntry

    data class SystemEvent(
        val message: ChatMessage,
    ) : AgentEntry
}

/** Empty assistant placeholders carry no user-visible prose and need no list item. */
internal fun ChatMessage.hasVisibleAgentContent(): Boolean = content.isNotBlank() || !attachments.isNullOrEmpty()

/**
 * Stable content prefix the backend uses for its max-iterations runtime nudge
 * (`handle_max_iterations` in run_agent.py → chat_completion_helpers.py, text
 * sourced from `agent.context_compressor.MAX_ITERATIONS_SUMMARY_REQUEST`). The
 * backend persists it as a plain `role="user"` row with NO `display_kind`
 * (SessionDB projection strips underscore metadata flags), so on the mobile
 * side it would otherwise render as a fake user bubble. Treat it as a system
 * event so it gets the distinct system design instead.
 */
private const val MAX_ITERATIONS_SYSTEM_MARKER =
    "You've reached the maximum number of tool-calling iterations allowed."

internal fun ChatMessage.isSyntheticSystemRow(): Boolean =
    role == MessageRole.USER &&
        displayKind == null &&
        content.startsWith(MAX_ITERATIONS_SYSTEM_MARKER)

private const val HIDDEN_TOOL_NAME = "react_to_message"

/** Tool rows that never get a transcript bubble. */
internal fun ChatMessage.isHiddenTool(): Boolean = role == MessageRole.TOOL && toolName == HIDDEN_TOOL_NAME

internal fun ChatMessage.isTimelineMarker(): Boolean = displayKind != null && displayKind !in DisplayKind.nonMarkerKinds

/**
 * Split a flat message list into turns for the full-bleed renderer.
 *
 * Each USER message closes the current agent turn (if any) and opens a User
 * turn; all non-user messages belong to the surrounding agent turn. A new
 * agent turn starts after each user turn or at the start of the list.
 */
fun groupIntoTurns(messages: List<ChatMessage>): List<ChatTurn> {
    val turns = mutableListOf<ChatTurn>()
    val agentEntries = mutableListOf<AgentEntry>()

    val toolEntries = mutableListOf<AgentEntry.ToolRow>()

    fun flushTools() {
        agentEntries.addAll(toolEntries)
        toolEntries.clear()
    }

    fun flushAgent() {
        flushTools()
        if (agentEntries.isNotEmpty()) {
            turns += ChatTurn.Agent(agentEntries.toList())
            agentEntries.clear()
        }
    }

    messages.forEach { message ->
        when {
            // Timeline markers (display_kind) ride as role=user rows but are
            // NOT user turns — group them as system-style timeline entries so
            // they render as centered chips, not fake user bubbles (issue #904).
            // Steer messages (display_kind == "steer") are genuine user turns.
            // The backend's max-iterations nudge is a role=user row with NO
            // display_kind (it's stripped on persistence); detect it by its
            // stable content prefix and route it as a system event too, tagging
            // it so the timeline chip can name it.
            message.isTimelineMarker() -> {
                flushTools()
                agentEntries += AgentEntry.SystemEvent(message)
            }

            message.isSyntheticSystemRow() -> {
                flushTools()
                agentEntries +=
                    AgentEntry.SystemEvent(message.copy(displayKind = DisplayKind.MAX_ITERATIONS_REACHED))
            }

            message.role == MessageRole.USER -> {
                flushAgent()
                turns += ChatTurn.User(message)
            }

            MessageRole.ASSISTANT == message.role -> {
                flushTools()
                agentEntries += AgentEntry.Prose(message)
            }

            message.isHiddenTool() -> {
                // Reaction tool calls have no useful bubble; the reaction itself is the feedback.
            }

            MessageRole.TOOL == message.role -> {
                toolEntries += AgentEntry.ToolRow(message)
            }

            MessageRole.SYSTEM == message.role -> {
                flushTools()
                agentEntries += AgentEntry.SystemEvent(message)
            }
        }
    }
    flushAgent()
    return turns
}

/**
 * Like [groupIntoTurns] but folds the in-flight streaming assistant message
 * into the current agent turn, so it renders as part of the turn (reasoning
 * hoist, turn headers, spacing) instead of as a detached tail item.
 *
 * Defensive: if the streaming message's id is already present in [messages]
 * (commit race — the message landed while the UI still held the streaming
 * copy), it is not appended again; a duplicate prose entry would produce a
 * LazyColumn duplicate-key crash.
 */
fun groupIntoTurnsWithStreaming(
    messages: List<ChatMessage>,
    streamingMessage: ChatMessage?,
): List<ChatTurn> =
    appendStreamingTurn(
        groupIntoTurns(messages),
        messages.mapTo(HashSet()) { it.id },
        streamingMessage,
    )

/** Reuse every settled turn; only the last agent turn needs a changing streaming entry. */
internal fun appendStreamingTurn(
    settled: List<ChatTurn>,
    settledIds: Set<String>,
    streamingMessage: ChatMessage?,
): List<ChatTurn> {
    if (streamingMessage == null || streamingMessage.id in settledIds) return settled
    val prose = AgentEntry.Prose(streamingMessage)
    val last = settled.lastOrNull()
    return if (last is ChatTurn.Agent) {
        settled.dropLast(1) + ChatTurn.Agent(last.entries + prose)
    } else {
        settled + ChatTurn.Agent(listOf(prose))
    }
}

/**
 * Id of the newest visible assistant prose output, for action-row placement.
 *
 * Only this message renders its Copy/Reply/Speaker row; earlier outputs render
 * content only. Blank placeholders (e.g. a streaming row before its first
 * token) never claim the slot, and tool/system entries never do either.
 */
internal fun latestAssistantMessageId(turns: List<ChatTurn>): String? =
    turns
        .asReversed()
        .firstNotNullOfOrNull { turn ->
            (turn as? ChatTurn.Agent)
                ?.entries
                ?.asReversed()
                ?.firstNotNullOfOrNull { entry ->
                    (entry as? AgentEntry.Prose)
                        ?.message
                        ?.takeIf { it.hasVisibleAgentContent() }
                        ?.id
                }
        }

/**
 * One-shot scroll target emitted by sheets (such as Artifacts) to jump to a
 * specific message row in [FullBleedChatList]. [nonce] ensures repeated jumps
 * to the same message still trigger.
 */
data class JumpToMessageRequest(
    val messageId: String,
    val nonce: Long = System.nanoTime(),
)

/**
 * Resolves any message id (user, assistant prose, reasoning, tool, or system)
 * to its lazy-list item index.
 */
fun anyMessageIdToLazyIndex(
    turns: List<ChatTurn>,
    messageId: String,
): Int? = FullBleedKeyIndex.of(turns).indexOfMessage(messageId).takeIf { it >= 0 }

/**
 * Map every visible chat message id to its LazyColumn item index in the
 * full-bleed renderer.
 *
 * The lazy list does NOT have one item per message: tool rows group into a
 * single `timeline-<groupId>` row per contiguous segment, empty assistant
 * placeholders emit no prose item, and system events are items too. Scrolling
 * a search match by raw message index therefore lands on the WRONG item
 * whenever tool rows or reasoning precede the target.
 *
 * Mirrors the item emission order in [FullBleedChatList] exactly:
 * user turn → 1 item; agent turn → one item per display item (timeline group,
 * visible prose, system event). [leadingItems] accounts for fixed items
 * emitted before the turns. The history spinner is an overlay and consumes
 * no index.
 *
 * @return messageId → LazyColumn item index of the message's content item
 *   (prose items for agent messages; user items for user messages).
 */
fun messageIdToLazyIndex(
    turns: List<ChatTurn>,
    leadingItems: Int = 0,
): Map<String, Int> =
    FullBleedKeyIndex
        .of(turns)
        .keys
        .mapIndexedNotNull { index, key ->
            if (key.startsWith("user-") || key.startsWith("prose-")) {
                key.substringAfter('-') to index + leadingItems
            } else {
                null
            }
        }.toMap()

fun searchMatchToLazyIndex(
    turns: List<ChatTurn>,
    messages: List<ChatMessage>,
    match: SearchMatch,
): Int? {
    val message = messages.getOrNull(match.messageIndex) ?: return null
    val index = FullBleedKeyIndex.of(turns)
    return when (match.target) {
        SearchTarget.CONTENT -> {
            index.indexOfMessage(message.id)
        }

        SearchTarget.REASONING -> {
            // Reasoning renders inside a timeline group's sheet; jump to that
            // group's row, falling back to the owning message's own row.
            index.indexOfReasoningOwner(message.id).takeIf { it >= 0 }
                ?: index.indexOfMessage(message.id).takeIf {
                    it >= 0 &&
                        index.keyForMessage(message.id).orEmpty().startsWith("prose-")
                }
        }

        SearchTarget.TOOL -> {
            index.indexOfMessage(message.id)
        }
    }.takeIf { it != null && it >= 0 }
}

/**
 * Lazy row identities and message-id lookups that mirror the exact keys
 * [com.m57.hermescontrol.ui.chat.fullbleed.FullBleedChatList] emits:
 * `user-<id>` rows, one `timeline-<groupId>` row per contiguous reasoning/tool
 * segment, `prose-<id>` rows for visible prose, and `sys-<id>` system rows.
 *
 * The previous hand-rolled key list emitted `tool-<id>`/`reasoning-<id>` rows
 * that no longer exist, so anchor compensation, search jumps and jump-to-item
 * resolved indices that drifted from the real list once tools were grouped.
 */
internal class FullBleedKeyIndex
    private constructor(
        val keys: List<String>,
        private val ownerToKey: Map<String, String>,
        private val reasoningOwnerToKey: Map<String, String>,
    ) {
        /** Index of an exact lazy key (e.g. the live layout's anchor key), or -1. */
        fun indexOfKey(key: Any?): Int = if (key == null) -1 else keys.indexOf(key)

        /** Item key owning [messageId] (prose wins over its reasoning group), or null. */
        fun keyForMessage(messageId: String): String? = ownerToKey[messageId]

        /** Lazy index of the row owning [messageId], or -1. */
        fun indexOfMessage(messageId: String): Int = keyForMessage(messageId)?.let { keys.indexOf(it) } ?: -1

        /** Lazy index of the timeline group holding [messageId]'s reasoning steps, or -1. */
        fun indexOfReasoningOwner(messageId: String): Int =
            reasoningOwnerToKey[messageId]?.let { keys.indexOf(it) } ?: -1

        companion object {
            fun of(
                turns: List<ChatTurn>,
                isStreamingReasoning: Boolean = false,
            ): FullBleedKeyIndex {
                val keys = mutableListOf<String>()
                val ownerToKey = mutableMapOf<String, String>()
                val reasoningOwnerToKey = mutableMapOf<String, String>()

                fun register(
                    owner: String?,
                    key: String,
                ) {
                    keys += key
                    if (owner != null) ownerToKey[owner] = key
                }
                turns.forEach { turn ->
                    when (turn) {
                        is ChatTurn.User -> {
                            register(turn.message.id, "user-${turn.message.id}")
                        }

                        is ChatTurn.Agent -> {
                            buildTimelineDisplayItems(turn.entries, isStreamingReasoning).forEach { item ->
                                when (item) {
                                    is AgentDisplayItem.Timeline -> {
                                        val group = item.group
                                        register(null, "timeline-${group.id}")
                                        group.steps.forEach { step ->
                                            when (step) {
                                                is TimelineStep.Tool -> {
                                                    ownerToKey.put(step.message.id, "timeline-${group.id}")
                                                }

                                                is TimelineStep.Reasoning -> {
                                                    // Reasoning step ids are "reason-<messageId>-<idx>".
                                                    reasoningOwnerToKey.put(
                                                        step.id.removePrefix("reason-").substringBeforeLast('-'),
                                                        "timeline-${group.id}",
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    is AgentDisplayItem.Prose -> {
                                        if (item.message.hasVisibleAgentContent()) {
                                            register(item.message.id, "prose-${item.message.id}")
                                        }
                                    }

                                    is AgentDisplayItem.SystemEvent -> {
                                        register(item.message.id, "sys-${item.message.id}")
                                    }
                                }
                            }
                        }
                    }
                }
                return FullBleedKeyIndex(keys.toList(), ownerToKey, reasoningOwnerToKey)
            }
        }
    }

/**
 * Back-compat key list for callers/tests that only need the identities; the
 * lookup functions use [FullBleedKeyIndex] for message-id resolution.
 */
internal fun fullBleedItemKeys(turns: List<ChatTurn>): List<String> = FullBleedKeyIndex.of(turns).keys

/**
 * Resolve the message id of the CURRENT search match once, so per-item
 * highlight lookups are O(1) id comparisons instead of O(n) linear scans
 * (`messages.indexOfFirst` per rendered bubble was O(n²) per search update).
 */
fun currentMatchMessageId(
    messages: List<ChatMessage>,
    searchMatchIndices: List<Int>,
    currentSearchMatchIndex: Int,
): String? {
    if (currentSearchMatchIndex < 0 || currentSearchMatchIndex >= searchMatchIndices.size) return null
    val messageIndex = searchMatchIndices[currentSearchMatchIndex]
    if (messageIndex < 0 || messageIndex >= messages.size) return null
    return messages[messageIndex].id
}

/**
 * Message ids that contain at least one search match. Bubbles outside this
 * set skip their highlight scan entirely (they used to re-run it on every
 * search-state change even with zero hits).
 */
fun matchedMessageIds(
    messages: List<ChatMessage>,
    searchMatchIndices: List<Int>,
): Set<String> =
    searchMatchIndices
        .mapNotNull { messages.getOrNull(it)?.id }
        .toSet()
