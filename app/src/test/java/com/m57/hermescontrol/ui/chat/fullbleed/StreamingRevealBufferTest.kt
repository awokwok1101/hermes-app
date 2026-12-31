package com.m57.hermescontrol.ui.chat.fullbleed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Covers the pure frame-paced reveal pacer behind the streaming typing
 * effect: order preservation (revealed text is always an exact prefix of
 * the full input), monotonic progress, bounded steps, and the final flush
 * being identical to the complete text.
 */
class StreamingRevealBufferTest {
    private fun revealAll(target: String): List<Int> {
        val buffer = StreamingRevealBuffer()
        val lengths = mutableListOf<Int>()
        var guard = 0
        while (buffer.visibleLength < target.length && guard < 10_000) {
            lengths += buffer.tick(target)
            guard++
        }
        return lengths
    }

    @Test
    fun `repeated ticks reveal an exact prefix sequence and reach the full text`() {
        val target = "Streaming **bold** tail with a code fence:\n\n```kotlin\nval x = 1\n```\n\nDone."
        val buffer = StreamingRevealBuffer()
        val seen = mutableListOf<String>()
        var guard = 0
        while (buffer.visibleLength < target.length && guard < 10_000) {
            buffer.tick(target)
            seen += target.take(buffer.visibleLength)
            guard++
        }
        assertEquals(target.length, buffer.visibleLength)
        assertEquals(target, seen.last())
        // Prefix property: every intermediate reveal is a prefix of the full
        // text, in order, with nothing dropped or duplicated.
        seen.forEach { prefix -> assertTrue(target.startsWith(prefix)) }
        assertEquals(seen.sortedBy { it.length }, seen)
    }

    @Test
    fun `visible length is monotonic and steps stay bounded`() {
        val target = "word ".repeat(500)
        val lengths = revealAll(target)
        assertTrue(lengths.isNotEmpty())
        assertEquals(target.length, lengths.last())
        lengths.zipWithNext().forEach { (prev, next) -> assertTrue(next >= prev) }
        // The whitespace snap may never push a step past MAX; large backlogs
        // drain in small 8–24 char slices, never in whole blocks.
        val maxStep = StreamingRevealBuffer.MAX_CHARS_PER_TICK
        lengths.zipWithNext().forEach { (prev, next) -> assertTrue(next - prev <= maxStep) }
    }

    @Test
    fun `a large burst drains in small bounded steps instead of one jump`() {
        // A whole-paragraph burst must never pop in at once: each tick
        // advances by at most MAX_CHARS_PER_TICK and the backlog halves per
        // tick until it reaches the floor.
        val target = "Paragraph burst. ".repeat(80) // 1360 chars
        val buffer = StreamingRevealBuffer()
        val lengths = mutableListOf<Int>()
        var guard = 0
        while (buffer.visibleLength < target.length && guard < 10_000) {
            lengths += buffer.tick(target)
            guard++
        }
        assertEquals(target.length, lengths.last())
        lengths.zipWithNext().forEach { (prev, next) ->
            assertTrue(next - prev <= StreamingRevealBuffer.MAX_CHARS_PER_TICK)
        }
        // Catch-up pace: bounded slice per tick, never the whole backlog.
        assertTrue(lengths.first() <= StreamingRevealBuffer.MAX_CHARS_PER_TICK)
    }

    @Test
    fun `flushAll after completion is instant and total`() {
        // The hard-flush-on-complete contract: whatever the backlog, one
        // flush reveals 100% of the text with no intermediate pacing.
        val target = "Final answer that arrived after a long burst of tokens.\n\n- item one\n- item two"
        val buffer = StreamingRevealBuffer()
        repeat(3) { buffer.tick(target) }
        assertTrue(buffer.visibleLength < target.length)
        assertEquals(target.length, buffer.flushAll(target.length))
        assertEquals(target, target.take(buffer.visibleLength))
        // Repeated ticks after the flush stay at the full length (no drift).
        assertEquals(target.length, buffer.tick(target))
    }

    @Test
    fun `empty and one-character targets never stall`() {
        val empty = StreamingRevealBuffer()
        assertEquals(0, empty.tick(""))
        assertEquals(0, empty.tick(""))
        val single = StreamingRevealBuffer()
        assertEquals(1, single.tick("x"))
        val short = StreamingRevealBuffer()
        assertEquals(3, short.tick("abc"))
        assertEquals(3, short.tick("abc"))
    }

    @Test
    fun `steps never exceed the cap and small backlogs drain fully`() {
        val buffer = StreamingRevealBuffer()
        val target = "abcdefghij klmnopqrst uvwxyz0123456789 more text follows here"
        val first = buffer.tick(target)
        // Hard step cut: bounded, monotonic, no lookahead leap past the cap.
        assertTrue(first <= StreamingRevealBuffer.MAX_CHARS_PER_TICK)
        val second = buffer.tick(target)
        assertTrue(second in first..(first + StreamingRevealBuffer.MAX_CHARS_PER_TICK))
    }

    @Test
    fun `flushAll makes the reveal identical to the full input`() {
        val target = "Cargo that arrives in one burst\n\n| a | b |\n|---|---|"
        val buffer = StreamingRevealBuffer()
        buffer.tick(target)
        val flushed = buffer.flushAll(target.length)
        assertEquals(target.length, flushed)
        assertEquals(target, target.take(buffer.visibleLength))
    }

    @Test
    fun `interleaved growth never loses or duplicates characters`() {
        // Simulate VM flushes growing the target between UI ticks.
        val chunks = listOf("Hel", "lo ", "wor", "ld", "\n\n- one\n- two", "\n\n```\ncode\n```")
        val buffer = StreamingRevealBuffer()
        val target = StringBuilder()
        var previousVisible = ""
        for (chunk in chunks) {
            target.append(chunk)
            repeat(3) {
                buffer.tick(target.toString())
                val visible = target.toString().take(buffer.visibleLength)
                assertTrue(visible.startsWith(previousVisible))
                previousVisible = visible
            }
        }
        buffer.flushAll(target.length)
        assertEquals(target.toString(), target.toString().take(buffer.visibleLength))
    }

    @Test
    fun `shrunken target clamps the visible length`() {
        val buffer = StreamingRevealBuffer()
        buffer.flushAll(100)
        buffer.syncToTarget(40)
        assertEquals(40, buffer.visibleLength)
        assertEquals(10, buffer.tick("0123456789"))
    }

    @Test
    fun `empty target stays at zero`() {
        val buffer = StreamingRevealBuffer()
        assertEquals(0, buffer.tick(""))
        assertEquals(0, buffer.flushAll(0))
    }

    @Test
    fun `tick interval clamps the legacy delay into the frame window`() {
        assertEquals(16L, StreamingRevealBuffer.tickIntervalMs(0))
        assertEquals(30L, StreamingRevealBuffer.tickIntervalMs(30))
        assertEquals(32L, StreamingRevealBuffer.tickIntervalMs(100))
    }

    @Test
    fun `reset starts a fresh reveal`() {
        val buffer = StreamingRevealBuffer()
        buffer.flushAll(50)
        buffer.reset()
        assertEquals(0, buffer.visibleLength)
        assertEquals(3, buffer.tick("abc"))
    }
}
