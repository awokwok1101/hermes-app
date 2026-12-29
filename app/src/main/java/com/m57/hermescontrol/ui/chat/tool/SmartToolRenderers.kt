package com.m57.hermescontrol.ui.chat.tool

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.R
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.theme.CodeKeyword
import com.m57.hermescontrol.theme.CodeNumber
import com.m57.hermescontrol.theme.CodePunctuation
import com.m57.hermescontrol.theme.CodeString
import com.m57.hermescontrol.theme.CodeTerminalBg
import com.m57.hermescontrol.theme.CodeTerminalBorder
import com.m57.hermescontrol.theme.CodeTerminalMuted
import com.m57.hermescontrol.theme.CodeTerminalText
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.rememberCustomTextStyle
import com.m57.hermescontrol.ui.chat.components.CodeTerminalCard
import com.m57.hermescontrol.ui.chat.components.rememberHighlightedCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

private const val INITIAL_PREVIEW_LINES = 16
private const val SHOW_MORE_LINE_STEP = 60
private const val INITIAL_PREVIEW_CHARS = 4_000
private const val MAX_JSON_TREE_NODES = 300

private val SEARCH_CODE_LINE_REGEX = Regex("""^(.+?):(\d+|\?):\s?(.*)$""")

/** `Tool Input & Output` custom-font mapping for tool IO text (Settings → Chat). */
@Composable
private fun toolIoTextStyle(base: TextStyle): TextStyle =
    rememberCustomTextStyle(CustomFontTarget.TOOL_IO, base)

/** `Code Block` custom-font mapping; base monospace is the untouched-settings fallback. */
@Composable
private fun codeBlockTextStyle(base: TextStyle): TextStyle =
    rememberCustomTextStyle(CustomFontTarget.CODE_BLOCK, base)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ToolMetadataBar(
    status: ToolViewStatus,
    exitCode: Int?,
    durationLabel: String?,
    countLabel: String?,
    contentKind: ToolContentKind,
    statusColors: HermesStatusColors,
    modifier: Modifier = Modifier,
) {
    val (statusLabel, statusColor) =
        when (status) {
            ToolViewStatus.RUNNING -> stringResource(R.string.tool_status_running) to statusColors.info
            ToolViewStatus.SUCCESS -> stringResource(R.string.tool_status_success) to statusColors.success
            ToolViewStatus.WARNING -> stringResource(R.string.tool_status_warning) to statusColors.warning
            ToolViewStatus.ERROR -> stringResource(R.string.tool_status_error) to statusColors.error
        }

    FlowRow(
        modifier = modifier.fillMaxWidth().testTag("tool_metadata_bar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MetadataBadge(text = statusLabel, color = statusColor)

        exitCode?.let { code ->
            val codeColor = if (code == 0) statusColors.success else statusColors.warning
            MetadataBadge(
                text = stringResource(R.string.chat_tool_exit_code, code),
                color = codeColor,
            )
        }

        durationLabel?.let { duration ->
            MetadataBadge(
                text = duration,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        countLabel?.let { count ->
            MetadataBadge(
                text = count,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val kindLabel =
            when (contentKind) {
                ToolContentKind.CODE -> "CODE"
                ToolContentKind.TERMINAL -> "TERMINAL"
                ToolContentKind.JSON -> "JSON"
                ToolContentKind.FILE -> "FILE"
                ToolContentKind.SEARCH -> "SEARCH"
                ToolContentKind.ERROR -> "ERROR"
                ToolContentKind.RAW_TEXT -> "TEXT"
            }
        MetadataBadge(
            text = kindLabel,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun MetadataBadge(
    text: String,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.35f)),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style =
                toolIoTextStyle(
                    MaterialTheme.typography.labelSmall.copy(
                        color = color,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                ),
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
internal fun ToolInputArgsSection(
    formattedArgs: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(formattedArgs) { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text =
                if (expanded) {
                    stringResource(R.string.chat_tool_hide_input)
                } else {
                    stringResource(R.string.chat_tool_show_input)
                },
            style =
                MaterialTheme.typography.labelSmall.copy(
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline,
                ),
            modifier =
                Modifier
                    .testTag("tool_input_args_toggle")
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .padding(vertical = 2.dp),
        )
        AnimatedVisibility(visible = expanded) {
            CodeToolSection(
                code = formattedArgs,
                language = "json",
                title = stringResource(R.string.chat_tool_input_title),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
internal fun ErrorPanel(
    errorMessage: String,
    exitCode: Int?,
    details: String?,
    statusColors: HermesStatusColors,
    modifier: Modifier = Modifier,
) {
    var detailsExpanded by remember(details) { mutableStateOf(false) }
    val copyPayload =
        remember(errorMessage, details) {
            if (!details.isNullOrBlank() && details != errorMessage) {
                "$errorMessage\n\n$details"
            } else {
                errorMessage
            }
        }

    Surface(
        modifier = modifier.fillMaxWidth().testTag("tool_error_panel"),
        shape = RoundedCornerShape(8.dp),
        color = statusColors.error.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, statusColors.error.copy(alpha = 0.45f)),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.chat_tool_error_title),
                    style =
                        MaterialTheme.typography.labelMedium.copy(
                            color = statusColors.error,
                            fontWeight = FontWeight.Bold,
                        ),
                )
                exitCode?.let { code ->
                    MetadataBadge(
                        text = stringResource(R.string.chat_tool_exit_code, code),
                        color = statusColors.error,
                    )
                }
            }

            SelectionContainer {
                Text(
                    text = errorMessage,
                    style =
                        toolIoTextStyle(
                            MaterialTheme.typography.bodySmall.copy(
                                color = statusColors.error,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                            ),
                        ),
                )
            }

            if (!details.isNullOrBlank() && details.trim() != errorMessage.trim()) {
                Text(
                    text =
                        if (detailsExpanded) {
                            stringResource(R.string.chat_tool_hide_details)
                        } else {
                            stringResource(R.string.chat_tool_show_details)
                        },
                    style =
                        MaterialTheme.typography.labelSmall.copy(
                            color = statusColors.error.copy(alpha = 0.85f),
                            textDecoration = TextDecoration.Underline,
                        ),
                    modifier =
                        Modifier
                            .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded }
                            .padding(vertical = 2.dp),
                )
                AnimatedVisibility(visible = detailsExpanded) {
                    RawTextToolRenderer(
                        text = details,
                        title = stringResource(R.string.chat_tool_error_details_title),
                        textToCopy = copyPayload,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TerminalToolSection(
    command: String?,
    stdout: String?,
    stderr: String?,
    exitCode: Int?,
    statusColors: HermesStatusColors,
    modifier: Modifier = Modifier,
) {
    val combinedForCopy =
        remember(command, stdout, stderr) {
            buildString {
                if (!command.isNullOrBlank()) {
                    append("$ ")
                    append(command)
                }
                if (!stdout.isNullOrEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(stdout)
                }
                if (!stderr.isNullOrEmpty()) {
                    if (isNotEmpty()) append('\n')
                    append(stderr)
                }
            }
        }
    var cardExpanded by remember(combinedForCopy) { mutableStateOf(false) }
    val totalLines =
        remember(command, stdout, stderr) {
            val cmdLines = if (!command.isNullOrBlank()) command.count { it == '\n' } + 1 else 0
            val outLines = if (!stdout.isNullOrEmpty()) stdout.count { it == '\n' } + 1 else 0
            val errLines = if (!stderr.isNullOrEmpty()) stderr.count { it == '\n' } + 1 else 0
            cmdLines + outLines + errLines
        }

    CodeTerminalCard(
        textToCopy = combinedForCopy,
        modifier = modifier,
        testTag = "tool_terminal_card",
        title = stringResource(R.string.chat_tool_terminal_title),
        copyContentDescription = stringResource(R.string.content_desc_copy),
        totalLines = totalLines,
        collapsibleThreshold = INITIAL_PREVIEW_LINES,
        isExpanded = cardExpanded,
        onToggleExpand = { cardExpanded = !cardExpanded },
        expandLabel = stringResource(R.string.chat_tool_show_more),
        collapseLabel = stringResource(R.string.chat_tool_show_less),
        headerActions = {
            exitCode?.let { code ->
                Spacer(Modifier.width(6.dp))
                MetadataBadge(
                    text = "exit $code",
                    color = if (code == 0) statusColors.success else statusColors.warning,
                )
            }
        },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!command.isNullOrBlank()) {
                SelectionContainer {
                    Text(
                        text = "$ $command",
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        style =
                            toolIoTextStyle(
                                MaterialTheme.typography.bodySmall.copy(
                                    color = CodeKeyword,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                ),
                            ),
                        softWrap = false,
                    )
                }
            }

            if (!stdout.isNullOrEmpty()) {
                ProgressiveTextBlock(
                    text = stdout,
                    textColor = CodeTerminalText,
                    expandedByParent = cardExpanded,
                    softWrap = false,
                )
            }

            if (!stderr.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.chat_tool_stderr_label),
                        style =
                            toolIoTextStyle(
                                MaterialTheme.typography.labelSmall.copy(
                                    color = statusColors.warning,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            ),
                    )
                    ProgressiveTextBlock(
                        text = stderr,
                        textColor = statusColors.warning.copy(alpha = 0.92f),
                        expandedByParent = cardExpanded,
                        softWrap = false,
                    )
                }
            }

            if (stdout.isNullOrEmpty() && stderr.isNullOrEmpty() && !command.isNullOrBlank()) {
                Text(
                    text = stringResource(R.string.chat_tool_no_output),
                    style =
                        toolIoTextStyle(
                            MaterialTheme.typography.bodySmall.copy(
                                color = CodeTerminalMuted,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
internal fun CodeToolSection(
    code: String,
    language: String?,
    title: String? = null,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(code) { mutableStateOf(false) }
    var visibleLines by remember(code) { mutableIntStateOf(INITIAL_PREVIEW_LINES) }
    val allLines = remember(code) { code.split('\n') }
    val effectiveLimit = if (expanded) allLines.size else visibleLines
    val displaySlice =
        remember(code, effectiveLimit) {
            if (allLines.size <= effectiveLimit) {
                code.take(ToolJson.MAX_TOOL_RENDER_CHARS)
            } else {
                allLines.take(effectiveLimit).joinToString("\n").take(ToolJson.MAX_TOOL_RENDER_CHARS)
            }
        }
    val hasMore = allLines.size > effectiveLimit || code.length > displaySlice.length
    val highlighted by rememberHighlightedCode(code = displaySlice, language = language)
    val label = title ?: language?.uppercase() ?: stringResource(R.string.chat_tool_code_title)

    CodeTerminalCard(
        textToCopy = code,
        modifier = modifier,
        testTag = "tool_code_card",
        title = label,
        copyContentDescription = stringResource(R.string.content_desc_copy),
        totalLines = allLines.size,
        collapsibleThreshold = INITIAL_PREVIEW_LINES,
        isExpanded = expanded,
        onToggleExpand = { expanded = !expanded },
        expandLabel = stringResource(R.string.chat_tool_show_more),
        collapseLabel = stringResource(R.string.chat_tool_show_less),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SelectionContainer {
                Text(
                    text = highlighted,
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    style =
                        codeBlockTextStyle(
                            MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = CodeTerminalText,
                            ),
                        ),
                    softWrap = false,
                )
            }
            if (hasMore && !expanded) {
                ShowMoreLinesAction(
                    remainingLines = (allLines.size - effectiveLimit).coerceAtLeast(1),
                    onClick = { visibleLines += SHOW_MORE_LINE_STEP },
                )
            }
        }
    }
}

@Composable
internal fun StructuredJsonViewer(
    rawJson: String,
    title: String = "JSON",
    modifier: Modifier = Modifier,
) {
    var compactMode by remember(rawJson) { mutableStateOf(false) }
    var cardExpanded by remember(rawJson) { mutableStateOf(false) }
    val parsed by produceState<JsonElement?>(initialValue = null, key1 = rawJson) {
        value =
            withContext(Dispatchers.Default) {
                try {
                    OkHttpProvider.json.parseToJsonElement(rawJson.trim())
                } catch (_: Exception) {
                    null
                }
            }
    }

    if (parsed == null) {
        // Safe fallback while parsing or if text is malformed JSON.
        RawTextToolRenderer(
            text = rawJson,
            title =
                if (ToolKindDetector.looksLikeJson(
                        rawJson,
                    )
                ) {
                    title
                } else {
                    stringResource(R.string.chat_tool_raw_text_title)
                },
            modifier = modifier,
        )
        return
    }

    val copyText by produceState(initialValue = rawJson, key1 = rawJson, key2 = compactMode) {
        value =
            withContext(Dispatchers.Default) {
                if (compactMode) rawJson.trim() else ToolJson.prettyPrintJson(rawJson)
            }
    }

    CodeTerminalCard(
        textToCopy = copyText,
        modifier = modifier,
        testTag = "tool_structured_json",
        title = title,
        copyContentDescription = stringResource(R.string.content_desc_copy),
        headerActions = {
            Text(
                text =
                    if (compactMode) {
                        stringResource(R.string.chat_tool_format_json)
                    } else {
                        stringResource(R.string.chat_tool_compact_json)
                    },
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                    ),
                modifier =
                    Modifier
                        .clickable(role = Role.Button) { compactMode = !compactMode }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        },
        isExpanded = cardExpanded,
        onToggleExpand = { cardExpanded = !cardExpanded },
        expandLabel = stringResource(R.string.chat_tool_show_more),
        collapseLabel = stringResource(R.string.chat_tool_show_less),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            if (compactMode) {
                val displayText =
                    remember(rawJson, cardExpanded) {
                        if (cardExpanded) {
                            ToolJson.clampForDisplay(
                                rawJson.trim(),
                            )
                        } else {
                            rawJson.trim().take(INITIAL_PREVIEW_CHARS)
                        }
                    }
                SelectionContainer {
                    Text(
                        text = displayText,
                        style =
                            toolIoTextStyle(
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    color = CodeTerminalText,
                                ),
                            ),
                        softWrap = true,
                    )
                }
            } else {
                val budget =
                    remember(rawJson, cardExpanded) { NodeBudget(if (cardExpanded) MAX_JSON_TREE_NODES else 80) }
                JsonTreeNode(
                    key = null,
                    element = parsed!!,
                    depth = 0,
                    budget = budget,
                    initiallyExpanded = true,
                )
            }
        }
    }
}

private class NodeBudget(
    var remaining: Int,
) {
    fun tryConsume(): Boolean {
        if (remaining <= 0) return false
        remaining -= 1
        return true
    }
}

@Composable
private fun JsonTreeNode(
    key: String?,
    element: JsonElement,
    depth: Int,
    budget: NodeBudget,
    initiallyExpanded: Boolean,
) {
    if (!budget.tryConsume()) {
        Text(
            text = "…",
            style =
                toolIoTextStyle(
                    MaterialTheme.typography.bodySmall.copy(
                        color = CodeTerminalMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    ),
                ),
            modifier = Modifier.padding(start = (depth * 12).dp),
        )
        return
    }

    val indent = (depth * 12).dp
    when (element) {
        is JsonObject -> {
            var expanded by remember(key, depth, element.size) { mutableStateOf(initiallyExpanded && depth <= 1) }
            val label =
                buildAnnotatedString {
                    if (key != null) {
                        withStyle(SpanStyle(color = CodeKeyword)) { append("\"$key\"") }
                        withStyle(SpanStyle(color = CodePunctuation)) { append(": ") }
                    }
                    withStyle(SpanStyle(color = CodePunctuation)) {
                        append(if (expanded) "{" else "{ ${element.size} keys }")
                    }
                }
            Text(
                text = label,
                modifier =
                    Modifier
                        .padding(start = indent)
                        .clickable(role = Role.Button) { expanded = !expanded },
                style =
                    toolIoTextStyle(
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                        ),
                    ),
            )
            if (expanded) {
                element.entries.forEach { (childKey, childValue) ->
                    JsonTreeNode(
                        key = childKey,
                        element = childValue,
                        depth = depth + 1,
                        budget = budget,
                        initiallyExpanded = depth < 1,
                    )
                }
                Text(
                    text = "}",
                    style =
                        toolIoTextStyle(
                            MaterialTheme.typography.bodySmall.copy(
                                color = CodePunctuation,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                            ),
                        ),
                    modifier = Modifier.padding(start = indent),
                )
            }
        }

        is JsonArray -> {
            var expanded by remember(key, depth, element.size) {
                mutableStateOf(initiallyExpanded && depth <= 1 && element.size <= 20)
            }
            val label =
                buildAnnotatedString {
                    if (key != null) {
                        withStyle(SpanStyle(color = CodeKeyword)) { append("\"$key\"") }
                        withStyle(SpanStyle(color = CodePunctuation)) { append(": ") }
                    }
                    withStyle(SpanStyle(color = CodePunctuation)) {
                        append(if (expanded) "[" else "[ ${element.size} items ]")
                    }
                }
            Text(
                text = label,
                modifier =
                    Modifier
                        .padding(start = indent)
                        .clickable(role = Role.Button) { expanded = !expanded },
                style =
                    toolIoTextStyle(
                        MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                        ),
                    ),
            )
            if (expanded) {
                element.forEachIndexed { index, childValue ->
                    JsonTreeNode(
                        key = index.toString(),
                        element = childValue,
                        depth = depth + 1,
                        budget = budget,
                        initiallyExpanded = depth < 1,
                    )
                }
                Text(
                    text = "]",
                    style =
                        toolIoTextStyle(
                            MaterialTheme.typography.bodySmall.copy(
                                color = CodePunctuation,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                            ),
                        ),
                    modifier = Modifier.padding(start = indent),
                )
            }
        }

        is JsonNull -> {
            JsonLeafText(key = key, value = "null", valueColor = CodeTerminalMuted, indent = indent)
        }

        is JsonPrimitive -> {
            val valueColor =
                when {
                    element.isString -> CodeString
                    element.content == "true" || element.content == "false" -> CodeKeyword
                    else -> CodeNumber
                }
            val displayValue = if (element.isString) "\"${element.content.take(300)}\"" else element.content
            JsonLeafText(key = key, value = displayValue, valueColor = valueColor, indent = indent)
        }
    }
}

@Composable
private fun JsonLeafText(
    key: String?,
    value: String,
    valueColor: Color,
    indent: androidx.compose.ui.unit.Dp,
) {
    val line =
        buildAnnotatedString {
            if (key != null) {
                withStyle(SpanStyle(color = CodeKeyword)) { append("\"$key\"") }
                withStyle(SpanStyle(color = CodePunctuation)) { append(": ") }
            }
            withStyle(SpanStyle(color = valueColor)) { append(value) }
        }
    SelectionContainer {
        Text(
            text = line,
            modifier = Modifier.padding(start = indent),
            style =
                toolIoTextStyle(
                    MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                    ),
                ),
            softWrap = true,
        )
    }
}

@Composable
internal fun SearchResultViewer(
    hits: List<SearchHit>?,
    rawMatchesText: String,
    query: String?,
    label: String?,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    var visibleCount by remember(hits, rawMatchesText) { mutableIntStateOf(10) }

    Column(
        modifier = modifier.fillMaxWidth().testTag("tool_search_viewer"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!label.isNullOrBlank() || !query.isNullOrBlank()) {
            val headerText =
                listOfNotNull(
                    label?.takeIf { it.isNotBlank() },
                    query?.takeIf { it.isNotBlank() }?.let { "“$it”" },
                ).joinToString(" · ")
            Text(
                text = headerText,
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        color = contentColor.copy(alpha = 0.7f),
                        fontWeight = FontWeight.Bold,
                    ),
            )
        }

        if (!hits.isNullOrEmpty()) {
            hits.take(visibleCount).forEach { hit ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = contentColor.copy(alpha = 0.05f),
                    border = BorderStroke(0.5.dp, contentColor.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (hit.title.isNotEmpty()) {
                            Text(
                                text = hit.title,
                                style =
                                    MaterialTheme.typography.bodySmall.copy(
                                        color = contentColor.copy(alpha = 0.95f),
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                            )
                        }
                        if (hit.snippet.isNotEmpty()) {
                            Text(
                                text = hit.snippet,
                                style =
                                    MaterialTheme.typography.bodySmall.copy(
                                        color = contentColor.copy(alpha = 0.72f),
                                        fontSize = 11.sp,
                                    ),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (hit.url.isNotEmpty()) {
                            Text(
                                text = hit.url,
                                style =
                                    MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp,
                                    ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (hits.size > visibleCount) {
                ShowMoreLinesAction(
                    remainingLines = hits.size - visibleCount,
                    onClick = { visibleCount += 20 },
                )
            }
        } else if (rawMatchesText.isNotBlank()) {
            val lines = remember(rawMatchesText) { rawMatchesText.split('\n') }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = CodeTerminalBg,
                border = BorderStroke(1.dp, CodeTerminalBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    lines.take(visibleCount).forEach { line ->
                        val match = SEARCH_CODE_LINE_REGEX.matchEntire(line)
                        if (match != null) {
                            val (path, lineNum, content) = match.destructured
                            SelectionContainer {
                                Text(
                                    text =
                                        buildAnnotatedString {
                                            withStyle(SpanStyle(color = CodeKeyword)) { append(path) }
                                            withStyle(SpanStyle(color = CodeNumber)) { append(":$lineNum: ") }
                                            withStyle(SpanStyle(color = CodeTerminalText)) { append(content) }
                                        },
                                    style =
                                        toolIoTextStyle(
                                            MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                            ),
                                        ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = line,
                                style =
                                    toolIoTextStyle(
                                        MaterialTheme.typography.bodySmall.copy(
                                            color = CodeTerminalText,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp,
                                        ),
                                    ),
                            )
                        }
                    }
                    if (lines.size > visibleCount) {
                        ShowMoreLinesAction(
                            remainingLines = lines.size - visibleCount,
                            onClick = { visibleCount += SHOW_MORE_LINE_STEP },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RawTextToolRenderer(
    text: String,
    title: String? = null,
    textToCopy: String = text,
    modifier: Modifier = Modifier,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    val allLines = remember(text) { text.split('\n') }
    val label = title ?: stringResource(R.string.chat_tool_raw_text_title)

    CodeTerminalCard(
        textToCopy = textToCopy,
        modifier = modifier,
        testTag = "tool_raw_text",
        title = label,
        copyContentDescription = stringResource(R.string.content_desc_copy),
        totalLines = allLines.size,
        collapsibleThreshold = INITIAL_PREVIEW_LINES,
        isExpanded = expanded,
        onToggleExpand = { expanded = !expanded },
        expandLabel = stringResource(R.string.chat_tool_show_more),
        collapseLabel = stringResource(R.string.chat_tool_show_less),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            ProgressiveTextBlock(
                text = text,
                textColor = CodeTerminalText,
                expandedByParent = expanded,
                softWrap = true,
            )
        }
    }
}

@Composable
private fun ProgressiveTextBlock(
    text: String,
    textColor: Color,
    expandedByParent: Boolean,
    softWrap: Boolean,
) {
    var visibleLines by remember(text) { mutableIntStateOf(INITIAL_PREVIEW_LINES) }
    val lines = remember(text) { text.split('\n') }
    val effectiveLimit = if (expandedByParent) lines.size else visibleLines
    val slice =
        remember(text, effectiveLimit) {
            if (lines.size <= effectiveLimit) {
                text.take(ToolJson.MAX_TOOL_RENDER_CHARS)
            } else {
                lines.take(effectiveLimit).joinToString("\n").take(ToolJson.MAX_TOOL_RENDER_CHARS)
            }
        }
    val hasMore = lines.size > effectiveLimit || text.length > slice.length

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SelectionContainer {
            Text(
                text = slice,
                modifier =
                    if (softWrap) {
                        Modifier.fillMaxWidth()
                    } else {
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    },
                style =
                    toolIoTextStyle(
                        MaterialTheme.typography.bodySmall.copy(
                            color = textColor,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                        ),
                    ),
                softWrap = softWrap,
            )
        }
        if (hasMore && !expandedByParent) {
            ShowMoreLinesAction(
                remainingLines = (lines.size - effectiveLimit).coerceAtLeast(1),
                onClick = { visibleLines += SHOW_MORE_LINE_STEP },
            )
        }
    }
}

@Composable
private fun ShowMoreLinesAction(
    remainingLines: Int,
    onClick: () -> Unit,
) {
    Text(
        text = stringResource(R.string.chat_tool_show_more_count, remainingLines),
        modifier =
            Modifier
                .background(Color.Transparent)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 2.dp),
        style =
            MaterialTheme.typography.labelSmall.copy(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline,
            ),
    )
}
