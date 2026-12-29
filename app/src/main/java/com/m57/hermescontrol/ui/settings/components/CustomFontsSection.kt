package com.m57.hermescontrol.ui.settings.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.applock.ModalBottomSheet
import com.m57.hermescontrol.data.local.CustomFontStore
import com.m57.hermescontrol.theme.LocalHermesStatusColors
import com.m57.hermescontrol.theme.fonts.CustomFontCatalog
import com.m57.hermescontrol.theme.fonts.CustomFontStyleMode
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.CustomFontWeight
import com.m57.hermescontrol.theme.fonts.FontCatalogCategory
import com.m57.hermescontrol.theme.fonts.LocalCustomFontsState
import com.m57.hermescontrol.theme.fonts.applyFontConfig
import com.m57.hermescontrol.ui.common.ExpressiveButton
import com.m57.hermescontrol.ui.common.ExpressiveOutlinedButton
import com.m57.hermescontrol.ui.common.ExpressiveSwitch
import com.m57.hermescontrol.ui.common.HermesIconButton
import com.m57.hermescontrol.ui.common.rememberControlledSliderState
import kotlinx.coroutines.launch

/** Entry row inside Setting → Obrolan opening the Custom Fonts editor sheet. */
@Composable
internal fun CustomFontsSettingsRow(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state = LocalCustomFontsState.current
    val store = remember(context) { CustomFontStore(context) }
    var showSheet by remember { mutableStateOf(false) }

    val globalName = state.fontDisplayName(state.configFor(CustomFontTarget.APP_UI).fontId)
    val customCount = state.configs.count { (key, cfg) -> key != CustomFontTarget.APP_UI.name && !cfg.useGlobalFont }

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable { showSheet = true }
                .testTag("settings_custom_fonts_row"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.TextFields,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Custom Fonts",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        if (customCount > 0) {
                            "Global: $globalName • $customCount kategori kustom"
                        } else {
                            "Global: $globalName • Atur font tiap bagian obrolan"
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (showSheet) {
        CustomFontsEditorSheet(
            store = store,
            onDismiss = { showSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CustomFontsEditorSheet(
    store: CustomFontStore,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val persistedState = LocalCustomFontsState.current
    val scope = rememberCoroutineScope()
    val statusColors = LocalHermesStatusColors.current
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden)

    var selectedTarget by remember { mutableStateOf(CustomFontTarget.APP_UI) }
    var draftConfig by remember(selectedTarget, persistedState) {
        mutableStateOf(persistedState.configFor(selectedTarget))
    }
    var importFeedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    val fontPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                scope.launch {
                    val result = store.importFontFromUri(uri)
                    result
                        .onSuccess { record ->
                            draftConfig = draftConfig.copy(useGlobalFont = false, fontId = record.id)
                            importFeedback = true to "Font \"${record.displayName}\" berhasil diimpor"
                        }.onFailure { err ->
                            importFeedback = false to (err.message ?: "File font tidak valid")
                        }
                }
            }
        }

    val effectivePreviewConfig =
        remember(selectedTarget, draftConfig, persistedState) {
            if (selectedTarget != CustomFontTarget.APP_UI && draftConfig.useGlobalFont) {
                val global = persistedState.configFor(CustomFontTarget.APP_UI)
                draftConfig.copy(fontId = global.fontId)
            } else {
                draftConfig
            }
        }
    val previewBaseStyle =
        if (selectedTarget.defaultMonospace) {
            MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
        } else if (selectedTarget == CustomFontTarget.HEADING) {
            MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        } else {
            MaterialTheme.typography.bodyMedium
        }
    val previewStyle =
        remember(effectivePreviewConfig, persistedState, previewBaseStyle) {
            applyFontConfig(context, persistedState, effectivePreviewConfig, previewBaseStyle)
        }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
                    .padding(bottom = 16.dp),
        ) {
            // Pinned Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom Fonts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Atur font berbeda untuk setiap bagian UI & obrolan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HermesIconButton(
                    imageVector = Icons.Outlined.RestartAlt,
                    label = "Reset target",
                    onClick = {
                        scope.launch {
                            store.resetTarget(selectedTarget)
                            draftConfig = persistedState.configFor(selectedTarget)
                        }
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Target selector chips (all 11 categories)
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CustomFontTarget.entries.forEach { target ->
                    FilterChip(
                        selected = selectedTarget == target,
                        onClick = {
                            selectedTarget = target
                            importFeedback = null
                        },
                        label = { Text(target.displayName) },
                    )
                }
            }

            // Scrollable Editor Body
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Live Preview Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "PRATINJAU LANGSUNG • ${selectedTarget.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val sampleText =
                            when (selectedTarget) {
                                CustomFontTarget.CODE_BLOCK,
                                CustomFontTarget.INLINE_CODE,
                                CustomFontTarget.TOOL_IO,
                                -> "fun greet(name: String) = \"Halo, \$name!\""

                                CustomFontTarget.HEADING -> "Ringkasan Arsitektur & Performa"

                                CustomFontTarget.METADATA -> "12:48 • Terkirim • 2.4k token"

                                CustomFontTarget.TOOL_TIMELINE -> "Membaca file Theme.kt • selesai"

                                else -> "AaBbCc 123 — Tipografi nyaman untuk membaca percakapan panjang."
                            }
                        Text(
                            text = sampleText,
                            style = previewStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Use Global Font toggle
                if (selectedTarget != CustomFontTarget.APP_UI) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Gunakan Font Global",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = "Ikuti font utama App UI (${persistedState.fontDisplayName(
                                    persistedState.configFor(CustomFontTarget.APP_UI).fontId,
                                )})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExpressiveSwitch(
                            checked = draftConfig.useGlobalFont,
                            onCheckedChange = { draftConfig = draftConfig.copy(useGlobalFont = it) },
                        )
                    }
                }

                // Import Custom Font (.ttf / .otf)
                ExpressiveOutlinedButton(
                    onClick = { fontPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FontDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Import Custom Font (.ttf / .otf)")
                }
                AnimatedVisibility(visible = importFeedback != null) {
                    importFeedback?.let { (ok, msg) ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) statusColors.success else statusColors.error,
                        )
                    }
                }

                // Font Family Picker (only when not following global)
                AnimatedVisibility(visible = selectedTarget == CustomFontTarget.APP_UI || !draftConfig.useGlobalFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Font Family",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FilterChip(
                                selected = draftConfig.fontId == CustomFontCatalog.SYSTEM_DEFAULT_ID,
                                onClick = {
                                    draftConfig =
                                        draftConfig.copy(
                                            fontId = CustomFontCatalog.SYSTEM_DEFAULT_ID,
                                        )
                                },
                                label = { Text("System Default") },
                            )
                            FilterChip(
                                selected = draftConfig.fontId == CustomFontCatalog.SYSTEM_MONO_ID,
                                onClick = { draftConfig = draftConfig.copy(fontId = CustomFontCatalog.SYSTEM_MONO_ID) },
                                label = { Text("System Mono") },
                            )
                        }

                        if (persistedState.importedFonts.isNotEmpty()) {
                            Text(
                                text = "Font Impor (.ttf / .otf)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                persistedState.importedFonts.forEach { rec ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        FilterChip(
                                            selected = draftConfig.fontId == rec.id,
                                            onClick = { draftConfig = draftConfig.copy(fontId = rec.id) },
                                            label = { Text("${rec.displayName} (.${rec.extension})") },
                                            modifier = Modifier.weight(1f),
                                        )
                                        HermesIconButton(
                                            imageVector = Icons.Outlined.Delete,
                                            label = "Hapus font",
                                            onClick = { scope.launch { store.deleteImportedFont(rec.id) } },
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        FontCatalogCategory.entries.forEach { category ->
                            Text(
                                text = category.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                CustomFontCatalog.byCategory(category).forEach { spec ->
                                    FilterChip(
                                        selected = draftConfig.fontId == spec.id,
                                        onClick = { draftConfig = draftConfig.copy(fontId = spec.id) },
                                        label = { Text(spec.displayName) },
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Size, Line Height, Letter Spacing sliders
                FontMetricSlider(
                    label = "Font Size",
                    valueLabel = draftConfig.fontSizeSp?.let { "${it.toInt()} sp" } ?: "Default",
                    value = draftConfig.fontSizeSp ?: 15f,
                    range = 10f..28f,
                    onChange = { draftConfig = draftConfig.copy(fontSizeSp = it) },
                )
                FontMetricSlider(
                    label = "Line Height",
                    valueLabel = draftConfig.lineHeightSp?.let { "${it.toInt()} sp" } ?: "Default",
                    value = draftConfig.lineHeightSp ?: 22f,
                    range = 14f..38f,
                    onChange = { draftConfig = draftConfig.copy(lineHeightSp = it) },
                )
                FontMetricSlider(
                    label = "Letter Spacing",
                    valueLabel = draftConfig.letterSpacingSp?.let { "%.2f sp".format(it) } ?: "Default",
                    value = draftConfig.letterSpacingSp ?: 0f,
                    range = -1f..2f,
                    onChange = { draftConfig = draftConfig.copy(letterSpacingSp = it) },
                )

                // Font Weight
                Text(
                    text = "Font Weight",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    CustomFontWeight.entries.forEach { weight ->
                        FilterChip(
                            selected = draftConfig.fontWeight == weight,
                            onClick = {
                                draftConfig =
                                    draftConfig.copy(
                                        fontWeight = if (draftConfig.fontWeight == weight) null else weight,
                                    )
                            },
                            label = { Text(weight.label) },
                        )
                    }
                }

                // Font Style (Normal / Italic)
                Text(
                    text = "Font Style",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomFontStyleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draftConfig.fontStyle == mode,
                            onClick = { draftConfig = draftConfig.copy(fontStyle = mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
            }

            // Pinned Action Bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExpressiveOutlinedButton(
                    onClick = {
                        scope.launch {
                            store.resetAll()
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Reset Semua")
                }
                ExpressiveButton(
                    onClick = {
                        scope.launch {
                            store.updateTargetConfig(selectedTarget, draftConfig)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Terapkan")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontMetricSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val sliderState =
            rememberControlledSliderState(
                value = value.coerceIn(range.start, range.endInclusive),
                valueRange = range,
            )
        Slider(
            state = sliderState,
            onValueChange = onChange,
        )
    }
}
