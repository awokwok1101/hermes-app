package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.ui.chat.fullbleed.AgentEntry
import com.m57.hermescontrol.ui.chat.fullbleed.ChatTurn
import com.m57.hermescontrol.ui.chat.fullbleed.fullBleedItemKeys
import com.m57.hermescontrol.ui.chat.fullbleed.groupIntoTurns
import com.m57.hermescontrol.ui.chat.fullbleed.messageIdToLazyIndex
import com.m57.hermescontrol.ui.chat.fullbleed.searchMatchToLazyIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class FullBleedItemKeysTest {
    @Test
    fun keysIncludeReasoningToolsAndSystemButSkipEmptyProse() {
        val turns =
            groupIntoTurns(
                listOf(
                    ChatMessage("u", MessageRole.USER, "question"),
                    ChatMessage("empty", MessageRole.ASSISTANT, ""),
                    ChatMessage("t", MessageRole.TOOL, "output"),
                    ChatMessage("a", MessageRole.ASSISTANT, "answer", reasoningText = "thinking"),
                    ChatMessage("s", MessageRole.SYSTEM, "event"),
                ),
            )
        // Tool rows and the reasoning that follows them group into ONE
        // timeline row (id = first step's message id); empty prose emits none.
        assertEquals(listOf("user-u", "timeline-t", "prose-a", "sys-s"), fullBleedItemKeys(turns))
        assertEquals(mapOf("u" to 0, "a" to 2), messageIdToLazyIndex(turns))
        assertEquals(mapOf("u" to 2, "a" to 4), messageIdToLazyIndex(turns, leadingItems = 2))
    }

    @Test
    fun searchTargetsResolveTimelineGroupsAndProseRows() {
        val messages =
            listOf(
                ChatMessage("u", MessageRole.USER, "question"),
                ChatMessage("t", MessageRole.TOOL, "output", toolName = "terminal"),
                ChatMessage("a", MessageRole.ASSISTANT, "answer", reasoningText = "thinking"),
            )
        val turns = groupIntoTurns(messages)

        // Reasoning and tool hits resolve to the owning timeline row.
        assertEquals(1, searchMatchToLazyIndex(turns, messages, SearchMatch(2, 0, SearchTarget.REASONING)))
        assertEquals(1, searchMatchToLazyIndex(turns, messages, SearchMatch(1, 0, SearchTarget.TOOL)))
        assertEquals(2, searchMatchToLazyIndex(turns, messages, SearchMatch(2, 0)))
    }

    @Test
    fun secondaryReasoningResolvesToItsTimelineRow() {
        val messages =
            listOf(
                ChatMessage("a1", MessageRole.ASSISTANT, "one", reasoningText = "first"),
                ChatMessage("a2", MessageRole.ASSISTANT, "two", reasoningText = "second"),
            )
        val turns = groupIntoTurns(messages)
        val keys = fullBleedItemKeys(turns)

        assertEquals(
            keys.indexOf("timeline-reasoning-a2"),
            searchMatchToLazyIndex(turns, messages, SearchMatch(1, 0, SearchTarget.REASONING)),
        )
    }

    @Test
    fun consecutiveToolsGroupIntoOneTimelineRowWithExactIndices() {
        val messages =
            listOf(
                ChatMessage("u", MessageRole.USER, "question"),
                ChatMessage("t1", MessageRole.TOOL, "first output"),
                ChatMessage("t2", MessageRole.TOOL, "second output"),
                ChatMessage("a", MessageRole.ASSISTANT, "answer", reasoningText = "thinking"),
            )
        val turns = groupIntoTurns(messages)
        // t1 and t2 are contiguous, so they share one timeline row keyed by
        // the first tool's id; the prose row follows it directly.
        assertEquals(listOf("user-u", "timeline-t1", "prose-a"), fullBleedItemKeys(turns))
        assertEquals(1, searchMatchToLazyIndex(turns, messages, SearchMatch(2, 0, SearchTarget.TOOL)))
        assertEquals(2, messageIdToLazyIndex(turns)["a"])
    }

    @Test
    fun toolMilestonesAreUnchangedByTurns() {
        val tools = (1..12).map { ChatMessage("t$it", MessageRole.TOOL, "output") }
        val turns = groupIntoTurns(tools)
        // All twelve contiguous tools share ONE timeline row.
        assertEquals(1, fullBleedItemKeys(turns).size)
        assertEquals(mapOf("t5" to 5, "t10" to 10), toolCallMilestones(tools))
    }

    @Test
    fun toolAnchorSurvivesPrependThatExtendsItsAgentTurn() {
        val tool = ChatMessage("live-tool", MessageRole.TOOL, "output")
        val older =
            (0..149).map {
                ChatMessage("old-$it", MessageRole.ASSISTANT, "answer", reasoningText = "thinking")
            }
        assertEquals(listOf("timeline-live-tool"), fullBleedItemKeys(groupIntoTurns(listOf(tool))))
        val keys = fullBleedItemKeys(groupIntoTurns(older + tool))
        assertEquals("timeline-reasoning-old-0", keys.first())
        // 150 reasoning rows + 150 prose rows, then the tool's timeline row.
        assertEquals(300, keys.indexOf("timeline-live-tool"))
    }
}
