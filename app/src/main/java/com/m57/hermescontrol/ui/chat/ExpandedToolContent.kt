package com.m57.hermescontrol.ui.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.m57.hermescontrol.R
import com.m57.hermescontrol.theme.HermesStatusColors
import com.m57.hermescontrol.ui.chat.components.DiffViewCard
import com.m57.hermescontrol.ui.chat.components.FileViewCard
import com.m57.hermescontrol.ui.chat.markdown.MarkdownMediaResolver
import com.m57.hermescontrol.ui.chat.tool.CodeToolSection
import com.m57.hermescontrol.ui.chat.tool.ErrorPanel
import com.m57.hermescontrol.ui.chat.tool.RawTextToolRenderer
import com.m57.hermescontrol.ui.chat.tool.SearchResultViewer
import com.m57.hermescontrol.ui.chat.tool.StructuredJsonViewer
import com.m57.hermescontrol.ui.chat.tool.TerminalToolSection
import com.m57.hermescontrol.ui.chat.tool.ToolContentKind
import com.m57.hermescontrol.ui.chat.tool.ToolInputArgsSection
import com.m57.hermescontrol.ui.chat.tool.ToolKindDetector
import com.m57.hermescontrol.ui.chat.tool.ToolMetadataBar
import com.m57.hermescontrol.ui.chat.tool.ToolView

/**
 * Renders the engine's [ToolView] — the expanded body of a tool card — using
 * dedicated smart renderers separated from metadata and optional tool input.
 */
@Composable
internal fun ExpandedToolContent(
    view: ToolView,
    contentColor: Color,
    statusColors: HermesStatusColors,
    onImageClick: ((ImageViewerModel) -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // ── Separated metadata header (status, exit code, duration, count, kind) ──
        ToolMetadataBar(
            status = view.status,
            exitCode = view.exitCode,
            durationLabel = view.durationLabel,
            countLabel = view.countLabel,
            contentKind = view.contentKind,
            statusColors = statusColors,
        )

        // ── Generated/resolved image preview ──
        view.imageUrl?.let { rawUrl ->
            // #459: host paths from tool.complete resolve to the same
            // authenticated gateway media URL that `MEDIA:` uses.
            val url = remember(rawUrl) { MarkdownMediaResolver.resolveImageUrl(rawUrl) }
            val imageModifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .let { base ->
                        if (onImageClick != null) {
                            base.clickable(role = Role.Image) {
                                onImageClick(
                                    ImageViewerModel(
                                        model = url,
                                        name = mediaNameFromPath(rawUrl).ifBlank { view.title },
                                        mimeType = mediaMimeForPath(rawUrl),
                                    ),
                                )
                            }
                        } else {
                            base
                        }
                    }
            AsyncImage(
                model = url,
                contentDescription = view.title,
                contentScale = ContentScale.Crop,
                modifier = imageModifier,
            )
        }

        // ── Primary smart renderer by detected kind ──
        when {
            view.contentKind == ToolContentKind.ERROR || view.error != null -> {
                val errorText = view.error ?: view.detail.ifBlank { stringResource(R.string.chat_tool_error_title) }
                // Keep both streams visible: a failed terminal can carry stdout the
                // old UI showed alongside stderr; detail is only a fallback.
                val streams =
                    listOfNotNull(
                        view.stdout?.takeIf { it.isNotBlank() },
                        view.stderr?.takeIf { it.isNotBlank() },
                    ).joinToString("\n\n")
                ErrorPanel(
                    errorMessage = errorText,
                    exitCode = view.exitCode,
                    details =
                        streams.ifBlank {
                            view.detail.takeIf { it.isNotBlank() && it != errorText }
                        },
                    statusColors = statusColors,
                )
            }

            view.contentKind == ToolContentKind.TERMINAL ||
                view.stdout != null ||
                view.stderr != null ||
                view.exitCode != null ||
                view.terminalCommand != null -> {
                TerminalToolSection(
                    command = view.terminalCommand,
                    stdout = view.stdout ?: view.detail.takeIf { it.isNotBlank() },
                    stderr = view.stderr,
                    exitCode = view.exitCode,
                    statusColors = statusColors,
                )
            }

            view.inlineDiff != null -> {
                DiffViewCard(
                    diffText = view.inlineDiff,
                    filePath = view.diffPath,
                )
            }

            view.fileContent != null -> {
                FileViewCard(
                    content = view.fileContent,
                    filePath = view.filePath,
                )
            }

            view.contentKind == ToolContentKind.SEARCH || !view.searchHits.isNullOrEmpty() -> {
                SearchResultViewer(
                    hits = view.searchHits,
                    rawMatchesText = view.detail,
                    query = view.searchQuery,
                    label = view.detailLabel,
                    contentColor = contentColor,
                )
            }

            view.contentKind == ToolContentKind.CODE && view.detail.isNotBlank() -> {
                CodeToolSection(
                    code = view.detail,
                    language = view.codeLanguage,
                )
            }

            view.contentKind == ToolContentKind.JSON -> {
                val jsonSource =
                    view.rawOutput?.takeIf { ToolKindDetector.looksLikeJson(it) }
                        ?: view.detail.takeIf { ToolKindDetector.looksLikeJson(it) }
                if (jsonSource != null) {
                    StructuredJsonViewer(rawJson = jsonSource)
                } else if (view.detail.isNotBlank()) {
                    RawTextToolRenderer(text = view.detail)
                }
            }

            view.detail.isNotBlank() -> {
                if (ToolKindDetector.looksLikeJson(view.detail)) {
                    StructuredJsonViewer(rawJson = view.detail)
                } else {
                    RawTextToolRenderer(text = view.detail)
                }
            }
        }

        // ── Optional separated Input (Args) disclosure ──
        view.formattedArgs?.takeIf { it.isNotBlank() }?.let { argsJson ->
            ToolInputArgsSection(formattedArgs = argsJson)
        }

        view.outputCut?.let { omitted ->
            Text(
                text = stringResource(R.string.chat_tool_output_omitted, omitted),
                style = MaterialTheme.typography.labelSmall.copy(color = statusColors.warning),
            )
        }
    }
}
