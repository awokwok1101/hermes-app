package com.m57.hermescontrol.ui.chat.fullbleed

/**
 * Pure frame-paced reveal pacer for streaming prose (display only).
 *
 * The ViewModel already throttles raw deltas into [com.m57.hermescontrol.ui.chat.ChatUiState]
 * via StreamingBuffer (~33 ms). This pacer shapes how much of the latest,
 * already-buffered text the UI reveals per frame tick so fast token bursts do
 * not pop in whole: each tick reveals a bounded, catch-up-proportional slice.
 *
 * Invariants (covered by StreamingRevealBufferTest):
 * - [visibleLength] is monotonic non-decreasing for a growing target and
 *   never exceeds the target length.
 * - The revealed text is always a prefix of the target: no characters are
 *   dropped, duplicated, or reordered.
 * - Repeated ticks always reach the full target; [flushAll] reaches it in
 *   one step (used when streaming ends so the final message is complete).
 * - [tick] only reads prefixes; it never mutates the target/input text.
 *
 * Not thread-safe by design: driven from the Compose main thread.
 */
internal class StreamingRevealBuffer {
    var visibleLength: Int = 0
        private set

    /** Clamp after the target shrank (e.g. a sealed segment replacement). */
    fun syncToTarget(targetLength: Int) {
        val clamped = targetLength.coerceAtLeast(0)
        if (visibleLength > clamped) visibleLength = clamped
    }

    /** Reveal everything immediately; returns the full length. */
    fun flushAll(targetLength: Int): Int {
        visibleLength = targetLength.coerceAtLeast(0)
        return visibleLength
    }

    fun reset() {
        visibleLength = 0
    }

    /**
     * Advance one tick toward [target] and return the new visible length.
     *
     * Pure bounded drain: each tick reveals a slice of the backlog — the full
     * backlog when it fits in [MIN_CHARS_PER_TICK], otherwise backlog/2
     * clamped to [MIN_CHARS_PER_TICK]..[MAX_CHARS_PER_TICK]. No lookahead or
     * boundary snapping: at a 16–32 ms cadence a step landing mid-word is
     * imperceptible, while any snap/lookahead was what let a tick leap
     * several words (the "jumps in big blocks" artifact). Long unbroken runs
     * and dense text alike therefore advance at a steady, bounded rate.
     */
    fun tick(target: String): Int {
        val targetLength = target.length
        if (visibleLength >= targetLength) {
            visibleLength = targetLength
            return visibleLength
        }
        val backlog = targetLength - visibleLength
        val step =
            if (backlog <= MIN_CHARS_PER_TICK) {
                backlog
            } else {
                (backlog / CATCH_UP_DIVISOR).coerceIn(MIN_CHARS_PER_TICK, MAX_CHARS_PER_TICK)
            }
        visibleLength = (visibleLength + step).coerceAtMost(targetLength)
        return visibleLength
    }

    companion object {
        const val MIN_CHARS_PER_TICK = 8
        const val MAX_CHARS_PER_TICK = 24
        const val CATCH_UP_DIVISOR = 2
        const val MIN_TICK_INTERVAL_MS = 16L
        const val MAX_TICK_INTERVAL_MS = 32L

        /** Frame pacing window (16–32 ms typical); the legacy per-word delay is clamped into it. */
        fun tickIntervalMs(requestedMs: Int): Long =
            requestedMs.toLong().coerceIn(MIN_TICK_INTERVAL_MS, MAX_TICK_INTERVAL_MS)
    }
}
