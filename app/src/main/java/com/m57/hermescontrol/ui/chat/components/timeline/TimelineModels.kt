package com.m57.hermescontrol.ui.chat.components.timeline

import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.ToolStatus
import com.m57.hermescontrol.ui.chat.fullbleed.AgentEntry
import com.m57.hermescontrol.ui.chat.fullbleed.hasVisibleAgentContent
import com.m57.hermescontrol.ui.chat.isToolRunning
import org.json.JSONArray
import org.json.JSONObject

/** One chronological step inside a [TimelineGroupUiModel]. */
internal sealed interface TimelineStep {
    val id: String

    data class Reasoning(
        override val id: String,
        val text: String,
        val isLive: Boolean,
    ) : TimelineStep

    data class Tool(
        override val id: String,
        val message: ChatMessage,
        val title: String,
        val requestText: String,
        val responseText: String,
        val isRunning: Boolean,
        val isFailed: Boolean,
    ) : TimelineStep
}

/** A contiguous segment of reasoning and/or tool calls separated by visible prose. */
internal data class TimelineGroupUiModel(
    val id: String,
    val steps: List<TimelineStep>,
    val isLive: Boolean,
    val summaryTitle: String,
)

internal sealed interface AgentDisplayItem {
    data class Timeline(
        val group: TimelineGroupUiModel,
    ) : AgentDisplayItem

    data class Prose(
        val message: ChatMessage,
    ) : AgentDisplayItem

    data class SystemEvent(
        val message: ChatMessage,
    ) : AgentDisplayItem
}

/**
 * Splits a single [AgentEntry] sequence into chronological display items so that:
 * - Contiguous reasoning + tool rows are grouped into ONE [TimelineGroupUiModel].
 * - Any visible [AgentEntry.Prose] closes the current timeline group.
 * - If reasoning or tool calls happen AGAIN after that prose, a NEW timeline
 *   group starts below the prose (never merged back into the earlier summary).
 */
internal fun buildTimelineDisplayItems(
    entries: List<AgentEntry>,
    isStreamingReasoning: Boolean,
): List<AgentDisplayItem> {
    val result = mutableListOf<AgentDisplayItem>()
    val pendingSteps = mutableListOf<TimelineStep>()
    var pendingId: String? = null
    var pendingLive = false

    fun flushPending() {
        if (pendingSteps.isEmpty()) return
        val groupId = pendingId ?: pendingSteps.first().id
        val title = deriveGroupSummaryTitle(pendingSteps, pendingLive)
        result.add(
            AgentDisplayItem.Timeline(
                TimelineGroupUiModel(
                    id = groupId,
                    steps = pendingSteps.toList(),
                    isLive = pendingLive,
                    summaryTitle = title,
                ),
            ),
        )
        pendingSteps.clear()
        pendingId = null
        pendingLive = false
    }

    for (entry in entries) {
        when (entry) {
            is AgentEntry.Prose -> {
                val msg = entry.message
                if (msg.reasoningText.isNotBlank()) {
                    if (pendingId == null) pendingId = "reasoning-${msg.id}"
                    val isLive = msg.isStreaming && (isStreamingReasoning || msg.content.isBlank())
                    if (isLive) pendingLive = true
                    splitReasoningIntoSteps(msg.id, msg.reasoningText, isLive).forEach {
                        pendingSteps.add(it)
                    }
                }
                if (msg.hasVisibleAgentContent()) {
                    flushPending()
                    result.add(AgentDisplayItem.Prose(msg))
                }
            }

            is AgentEntry.ToolRow -> {
                val msg = entry.message
                if (pendingId == null) pendingId = msg.id
                val step = msg.toTimelineToolStep()
                if (step.isRunning) pendingLive = true
                pendingSteps.add(step)
            }

            is AgentEntry.SystemEvent -> {
                flushPending()
                result.add(AgentDisplayItem.SystemEvent(entry.message))
            }
        }
    }
    flushPending()
    return result
}

private fun splitReasoningIntoSteps(
    messageId: String,
    reasoningText: String,
    isLive: Boolean,
): List<TimelineStep.Reasoning> {
    val lines =
        reasoningText
            .split(Regex("\n\\s*\n|\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    if (lines.isEmpty()) return emptyList()
    return lines.mapIndexed { idx, line ->
        TimelineStep.Reasoning(
            id = "reason-$messageId-$idx",
            text = line,
            isLive = isLive && idx == lines.lastIndex,
        )
    }
}

private fun ChatMessage.toTimelineToolStep(): TimelineStep.Tool {
    val (req, res, label) = TimelineStepMemo.project(this)
    val failed = toolStatus == ToolStatus.FAILED
    val running = isToolRunning
    return TimelineStep.Tool(
        id = id,
        message = this,
        title = if (failed) "Failed: $label" else label,
        requestText = req,
        responseText = res,
        isRunning = running,
        isFailed = failed,
    )
}

/**
 * Per-message memo for the expensive timeline step projection.
 *
 * [extractToolRequestAndResponse] parses the payload with `org.json` and
 * reformats it recursively, and [formatToolDisplayTitle] scans the request —
 * [buildTimelineDisplayItems] re-runs on every streaming flush while a turn
 * is live, so without this memo every flush re-parses every tool message on
 * the main thread. Keyed by the full inputs (id, tool name, content,
 * progress preview), so a hit is always the projection the same inputs would
 * produce; LRU-bounded like ToolViewCache.
 */
internal object TimelineStepMemo {
    private const val MAX_ENTRIES = 256

    private data class Key(
        val id: String,
        val toolName: String?,
        val content: String,
        val progressPreview: String?,
    )

    private class Entry(
        val req: String,
        val res: String,
        val label: String,
    )

    private val entries =
        object : LinkedHashMap<Key, Entry>(32, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Entry>): Boolean = size > MAX_ENTRIES
        }

    /** Returns (request text, response text, display label) for [message]. */
    fun project(message: ChatMessage): Triple<String, String, String> {
        val key = Key(message.id, message.toolName, message.content, message.progressPreview)
        synchronized(entries) { entries[key] }?.let { return Triple(it.req, it.res, it.label) }
        val (req, res) = extractToolRequestAndResponse(message.content, message.progressPreview)
        val label = formatToolDisplayTitle(message.toolName, req)
        val entry = Entry(req, res, label)
        synchronized(entries) { entries[key] = entry }
        return Triple(entry.req, entry.res, entry.label)
    }
}

private fun deriveGroupSummaryTitle(
    steps: List<TimelineStep>,
    isLive: Boolean,
): String {
    val lastTool = steps.filterIsInstance<TimelineStep.Tool>().lastOrNull()
    val lastReasoning = steps.filterIsInstance<TimelineStep.Reasoning>().lastOrNull()
    val runningTool = steps.filterIsInstance<TimelineStep.Tool>().lastOrNull { it.isRunning }
    return when {
        runningTool != null -> runningTool.title
        isLive && lastReasoning != null -> lastReasoning.text
        lastReasoning != null && steps.lastOrNull() is TimelineStep.Reasoning -> lastReasoning.text
        lastTool != null -> lastTool.title
        lastReasoning != null -> lastReasoning.text
        else -> "Menganalisis konteks…"
    }
}

private fun formatToolDisplayTitle(
    toolName: String?,
    requestText: String,
): String {
    val actionLabel =
        when (toolName?.lowercase()?.trim()) {
            "terminal", "read_terminal", "bash", "shell" -> {
                "Menjalankan perintah"
            }

            "execute_code" -> {
                "Menjalankan kode"
            }

            "read_file" -> {
                "Membaca file"
            }

            "write_file" -> {
                "Menulis file"
            }

            "edit_file", "patch" -> {
                "Mengedit file"
            }

            "web_search", "x_search" -> {
                "Mencari di web"
            }

            "search_files" -> {
                "Mencari file"
            }

            "session_search" -> {
                "Mencari riwayat sesi"
            }

            "tool_search" -> {
                "Mencari alat"
            }

            "web_extract" -> {
                "Membaca halaman web"
            }

            "browser_navigate", "browser_back" -> {
                "Membuka halaman"
            }

            "browser_click", "browser_scroll", "browser_press", "browser_type", "browser_fill" -> {
                "Berinteraksi dengan halaman"
            }

            "browser_snapshot", "browser_get_images", "browser_vision" -> {
                "Memeriksa tampilan web"
            }

            "browser_console" -> {
                "Membaca konsol browser"
            }

            "memory", "fact_store" -> {
                "Memeriksa memori"
            }

            "delegate_task" -> {
                "Mendelegasikan tugas"
            }

            "image_generate" -> {
                "Membuat gambar"
            }

            "video_generate" -> {
                "Membuat video"
            }

            "vision_analyze" -> {
                "Menganalisis gambar"
            }

            "text_to_speech" -> {
                "Membuat audio"
            }

            "todo", "todo_list" -> {
                "Memperbarui daftar tugas"
            }

            "cronjob", "cronjob_manage" -> {
                "Mengatur jadwal"
            }

            "skill_view", "skills_list", "tool_describe" -> {
                "Membaca panduan"
            }

            else -> {
                toolName
                    ?.replace('_', ' ')
                    ?.trim()
                    ?.replaceFirstChar { it.uppercase() }
                    ?.ifBlank { "Memproses langkah" }
                    ?: "Memproses langkah"
            }
        }
    val preview =
        requestText
            .lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && it != "{" && it != "}" }
            ?.take(44)
    return if (!preview.isNullOrBlank() && !preview.startsWith("{")) {
        "$actionLabel: $preview"
    } else {
        actionLabel
    }
}

/**
 * Best-effort extraction of `Permintaan` (request/arguments) and `Respons`
 * (output/result) from a [ChatMessage.content] payload without mutating raw data.
 */
internal fun extractToolRequestAndResponse(
    rawContent: String,
    progressPreview: String?,
): Pair<String, String> {
    val trimmed = rawContent.trim()
    if (trimmed.isEmpty()) {
        return "" to formatHumanReadablePayload(progressPreview?.trim().orEmpty())
    }
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
        runCatching {
            val json = JSONObject(trimmed)
            val reqKeys = listOf("command", "input", "arguments", "args", "query", "path", "url")
            val resKeys = listOf("output", "result", "response", "stdout", "error", "stderr")
            val req =
                reqKeys.firstNotNullOfOrNull { key ->
                    json.opt(key)?.takeIf {
                        it.toString().isNotBlank() &&
                            it != JSONObject.NULL
                    }
                }
            val res =
                resKeys.firstNotNullOfOrNull { key ->
                    json.opt(key)?.takeIf {
                        it.toString().isNotBlank() &&
                            it != JSONObject.NULL
                    }
                }
            if (req != null || res != null) {
                val reqFormatted = req?.let { formatJsonValueHuman(it, indent = 0) }.orEmpty()
                val resFormatted =
                    res?.let { formatJsonValueHuman(it, indent = 0) }
                        ?: formatHumanReadablePayload(progressPreview?.trim().orEmpty())
                return reqFormatted.trim() to resFormatted.trim()
            }
            return formatJsonObjectHuman(json, indent = 0) to
                formatHumanReadablePayload(progressPreview?.trim().orEmpty())
        }
    }
    val separatorIdx = trimmed.indexOf("\n---\n")
    if (separatorIdx >= 0) {
        val req = trimmed.substring(0, separatorIdx).trim()
        val res = trimmed.substring(separatorIdx + 5).trim()
        return formatHumanReadablePayload(req) to formatHumanReadablePayload(res.ifBlank { progressPreview.orEmpty() })
    }
    return formatHumanReadablePayload(trimmed) to formatHumanReadablePayload(progressPreview?.trim().orEmpty())
}

/** Converts JSON objects/arrays into readable key-value text; keeps plain text intact. */
private fun formatHumanReadablePayload(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
        runCatching { return formatJsonObjectHuman(JSONObject(trimmed), indent = 0) }
    }
    if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
        runCatching { return formatJsonArrayHuman(JSONArray(trimmed), indent = 0) }
    }
    return trimmed
}

private fun formatJsonObjectHuman(
    obj: JSONObject,
    indent: Int,
): String {
    val pad = "  ".repeat(indent)
    val keys = obj.keys().asSequence().toList()
    if (keys.isEmpty()) return "(kosong)"
    return keys.joinToString(separator = "\n") { key ->
        val label = key.replace('_', ' ').replaceFirstChar { it.uppercase() }
        val value = obj.opt(key)
        when (value) {
            null, JSONObject.NULL -> {
                "$pad$label: -"
            }

            is JSONObject -> {
                "$pad$label:\n${formatJsonObjectHuman(value, indent + 1)}"
            }

            is JSONArray -> {
                "$pad$label:\n${formatJsonArrayHuman(value, indent + 1)}"
            }

            else -> {
                val str = value.toString().trim()
                if (str.contains("\n")) {
                    val indented = str.lines().joinToString("\n") { "$pad  $it" }
                    "$pad$label:\n$indented"
                } else {
                    "$pad$label: $str"
                }
            }
        }
    }
}

private fun formatJsonArrayHuman(
    arr: JSONArray,
    indent: Int,
): String {
    val pad = "  ".repeat(indent)
    if (arr.length() == 0) return "$pad(kosong)"
    return (0 until arr.length()).joinToString(separator = "\n") { idx ->
        val value = arr.opt(idx)
        when (value) {
            null, JSONObject.NULL -> "$pad• -"
            is JSONObject -> "$pad•\n${formatJsonObjectHuman(value, indent + 1)}"
            is JSONArray -> "$pad•\n${formatJsonArrayHuman(value, indent + 1)}"
            else -> "$pad• ${value.toString().trim()}"
        }
    }
}

private fun formatJsonValueHuman(
    value: Any,
    indent: Int,
): String =
    when (value) {
        is JSONObject -> formatJsonObjectHuman(value, indent)
        is JSONArray -> formatJsonArrayHuman(value, indent)
        else -> formatHumanReadablePayload(value.toString())
    }
