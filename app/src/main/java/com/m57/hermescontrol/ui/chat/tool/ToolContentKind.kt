package com.m57.hermescontrol.ui.chat.tool

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Semantic display category for a tool invocation's expanded output.
 *
 * Resolved in two stages by [ToolKindDetector]:
 * 1. Explicit tool name family (from [ToolCatalog] conventions).
 * 2. Payload structure inspection (for unknown/MCP/generic tools).
 */
enum class ToolContentKind {
    CODE,
    TERMINAL,
    JSON,
    FILE,
    SEARCH,
    ERROR,
    RAW_TEXT,
}

/**
 * Detects [ToolContentKind] and optional code language for a [ToolCall]
 * without mutating original payloads.
 */
internal object ToolKindDetector {
    private val TERMINAL_TOOLS = setOf("terminal", "read_terminal", "process", "process_manage")
    private val CODE_TOOLS = setOf("execute_code")
    private val FILE_TOOLS = setOf("read_file", "write_file", "edit_file", "patch")
    private val SEARCH_TOOLS = setOf("search_files", "web_search", "session_search", "tool_search", "x_search")

    private val EXTENSION_TO_LANGUAGE =
        mapOf(
            "kt" to "kotlin",
            "kts" to "kotlin",
            "java" to "java",
            "py" to "python",
            "js" to "javascript",
            "mjs" to "javascript",
            "cjs" to "javascript",
            "ts" to "typescript",
            "tsx" to "typescript",
            "jsx" to "javascript",
            "rs" to "rust",
            "go" to "go",
            "sh" to "bash",
            "bash" to "bash",
            "zsh" to "bash",
            "json" to "json",
            "xml" to "xml",
            "html" to "html",
            "htm" to "html",
            "css" to "css",
            "scss" to "css",
            "yaml" to "yaml",
            "yml" to "yaml",
            "toml" to "toml",
            "sql" to "sql",
            "c" to "c",
            "h" to "c",
            "cpp" to "cpp",
            "hpp" to "cpp",
            "cc" to "cpp",
            "cs" to "csharp",
            "rb" to "ruby",
            "php" to "php",
            "swift" to "swift",
            "md" to "markdown",
            "gradle" to "groovy",
            "ini" to "ini",
            "cfg" to "ini",
            "conf" to "ini",
        )

    private val CODE_HINT_REGEX =
        Regex(
            "(?m)^\\s*(?:fun |class |object |interface |data class |def |import |from \\S+ import |" +
                "export |const |let |var |function |package |#include |fn |pub fn |async def |SELECT |CREATE TABLE )",
        )

    private val ERROR_KEYS = setOf("error", "exception", "traceback", "stack", "stack_trace", "stderr_error")
    private val SEARCH_KEYS = setOf("matches", "matches_text", "results", "hits", "files")
    private val TERMINAL_KEYS = setOf("stdout", "stderr", "exit_code")
    private val FILE_KEYS = setOf("inline_diff", "diff")

    fun detect(
        call: ToolCall,
        status: ToolViewStatus,
        detail: String,
        extras: ToolViewExtras,
    ): ToolContentKind {
        if (status == ToolViewStatus.ERROR) {
            return ToolContentKind.ERROR
        }

        val normalizedName = call.name.trim().lowercase()

        // Stage 1: explicit tool name family
        when {
            normalizedName in TERMINAL_TOOLS ||
                extras.stdout != null ||
                extras.stderr != null ||
                extras.exitCode != null ||
                extras.terminalCommand != null -> return ToolContentKind.TERMINAL

            normalizedName in FILE_TOOLS ||
                extras.inlineDiff != null ||
                extras.fileContent != null -> return ToolContentKind.FILE

            normalizedName in SEARCH_TOOLS ||
                !extras.searchHits.isNullOrEmpty() -> return ToolContentKind.SEARCH

            normalizedName in CODE_TOOLS -> return ToolContentKind.CODE
        }

        // Stage 2: payload structure inspection for unknown/MCP/generic tools
        val resultObj = call.result
        if (resultObj != null) {
            if (ERROR_KEYS.any { key -> resultObj.containsKey(key) && isNonEmptyValue(resultObj[key]) }) {
                return ToolContentKind.ERROR
            }
            if (TERMINAL_KEYS.any { key -> resultObj.containsKey(key) && resultObj[key] != null }) {
                return ToolContentKind.TERMINAL
            }
            if (FILE_KEYS.any { key -> resultObj.containsKey(key) && isNonEmptyValue(resultObj[key]) }) {
                return ToolContentKind.FILE
            }
            if (resultObj.containsKey("path") && resultObj.containsKey("content") &&
                isNonEmptyValue(resultObj["content"])
            ) {
                return ToolContentKind.FILE
            }
            if (resultObj.containsKey("code") && isNonEmptyValue(resultObj["code"])) {
                return ToolContentKind.CODE
            }
            if (SEARCH_KEYS.any { key -> resultObj.containsKey(key) && isNonEmptyValue(resultObj[key]) }) {
                return ToolContentKind.SEARCH
            }
            if (resultObj.isNotEmpty()) {
                return ToolContentKind.JSON
            }
        }

        if (call.rawResult is JsonArray && call.rawResult.isNotEmpty()) {
            return ToolContentKind.JSON
        }

        val trimmedDetail = detail.trim()
        if (trimmedDetail.isEmpty()) {
            return if (call.args != null && call.args.isNotEmpty()) ToolContentKind.JSON else ToolContentKind.RAW_TEXT
        }
        if (looksLikeJson(trimmedDetail)) {
            return ToolContentKind.JSON
        }
        if (looksLikeCode(trimmedDetail)) {
            return ToolContentKind.CODE
        }
        return ToolContentKind.RAW_TEXT
    }

    fun detectLanguage(
        call: ToolCall,
        filePath: String?,
        detail: String,
    ): String? {
        val explicit =
            ToolJson
                .firstString(call.args, listOf("language", "lang"))
                .ifEmpty { ToolJson.firstString(call.result, listOf("language", "lang")) }
        if (explicit.isNotEmpty()) {
            return explicit.lowercase()
        }

        val path =
            filePath?.takeIf { it.isNotBlank() }
                ?: ToolJson
                    .firstString(call.args, listOf("path", "file", "filepath"))
                    .ifEmpty { ToolJson.firstString(call.result, listOf("path", "file", "filepath")) }

        detectLanguageFromPath(path)?.let { return it }

        if (call.name.trim().lowercase() == "execute_code") {
            return "python"
        }

        return if (looksLikeJson(detail.trim())) "json" else null
    }

    fun detectLanguageFromPath(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val fileName = path.replace('\\', '/').substringAfterLast('/')
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (ext.isEmpty()) return null
        return EXTENSION_TO_LANGUAGE[ext]
    }

    fun looksLikeJson(text: String): Boolean {
        val t = text.trim()
        return (t.startsWith("{") && t.endsWith("}")) || (t.startsWith("[") && t.endsWith("]"))
    }

    fun looksLikeCode(text: String): Boolean {
        if (text.length < 16 || !text.contains('\n')) return false
        return CODE_HINT_REGEX.containsMatchIn(text)
    }

    private fun isNonEmptyValue(element: JsonElement?): Boolean =
        when (element) {
            null -> false
            is JsonPrimitive -> element.contentOrNull?.isNotBlank() == true && element.contentOrNull != "null"
            is JsonArray -> element.isNotEmpty()
            is JsonObject -> element.isNotEmpty()
        }
}
