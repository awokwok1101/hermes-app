package com.m57.hermescontrol.ui.chat.tool

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ToolKindDetectorTest {
    @Test
    fun detectsErrorWhenStatusIsError() {
        val call =
            ToolCall.of(
                name = "terminal",
                rawArgs = null,
                rawResult = JsonObject(mapOf("error" to JsonPrimitive("boom"))),
            )
        val kind = ToolKindDetector.detect(call, ToolViewStatus.ERROR, "boom", ToolViewExtras.NONE)
        assertEquals(ToolContentKind.ERROR, kind)
    }

    @Test
    fun detectsTerminalByToolNameAndExtras() {
        val call =
            ToolCall.of(
                name = "terminal",
                rawArgs = JsonObject(mapOf("command" to JsonPrimitive("ls -la"))),
                rawResult = JsonObject(mapOf("output" to JsonPrimitive("file.txt"), "exit_code" to JsonPrimitive(0))),
            )
        val kind =
            ToolKindDetector.detect(
                call = call,
                status = ToolViewStatus.SUCCESS,
                detail = "file.txt",
                extras = ToolViewExtras(stdout = "file.txt", exitCode = 0, terminalCommand = "ls -la"),
            )
        assertEquals(ToolContentKind.TERMINAL, kind)
    }

    @Test
    fun detectsSearchByToolName() {
        val call =
            ToolCall.of(
                name = "search_files",
                rawArgs = JsonObject(mapOf("pattern" to JsonPrimitive("TODO"))),
                rawResult = JsonObject(mapOf("matches_text" to JsonPrimitive("a.kt:1: // TODO"))),
            )
        val kind = ToolKindDetector.detect(call, ToolViewStatus.SUCCESS, "a.kt:1: // TODO", ToolViewExtras.NONE)
        assertEquals(ToolContentKind.SEARCH, kind)
    }

    @Test
    fun detectsUnknownToolJsonArrayAsJson() {
        val call =
            ToolCall.of(
                name = "custom_mcp_list",
                rawArgs = null,
                rawResult = JsonArray(listOf(JsonObject(mapOf("id" to JsonPrimitive(1))))),
            )
        val kind = ToolKindDetector.detect(call, ToolViewStatus.SUCCESS, "", ToolViewExtras.NONE)
        assertEquals(ToolContentKind.JSON, kind)
    }

    @Test
    fun fallsBackToRawTextForPlainUnstructuredOutput() {
        val call =
            ToolCall.of(
                name = "custom_unknown",
                rawArgs = null,
                rawResult = null,
            )
        val kind =
            ToolKindDetector.detect(
                call,
                ToolViewStatus.SUCCESS,
                "just plain status output",
                ToolViewExtras.NONE,
            )
        assertEquals(ToolContentKind.RAW_TEXT, kind)
    }

    @Test
    fun detectsLanguageFromFilePath() {
        assertEquals("kotlin", ToolKindDetector.detectLanguageFromPath("src/Main.kt"))
        assertEquals("python", ToolKindDetector.detectLanguageFromPath("/tmp/script.py"))
        assertEquals("bash", ToolKindDetector.detectLanguageFromPath("run.sh"))
        assertNull(ToolKindDetector.detectLanguageFromPath("README"))
    }
}
