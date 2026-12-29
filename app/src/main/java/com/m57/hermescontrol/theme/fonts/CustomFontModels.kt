package com.m57.hermescontrol.theme.fonts

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.serialization.Serializable

/** Every UI and chat surface that supports independent custom typography. */
@Serializable
enum class CustomFontTarget(
    val displayName: String,
    val description: String,
    val defaultUseGlobal: Boolean = true,
    val defaultMonospace: Boolean = false,
) {
    APP_UI("App UI", "Seluruh antarmuka aplikasi", defaultUseGlobal = false),
    CHAT_USER("Chat User", "Bubble pesan pengguna"),
    CHAT_ASSISTANT("Chat Assistant", "Respons asisten utama"),
    HEADING("Heading (H1–H6)", "Judul Markdown di dalam obrolan"),
    BODY("Body / Paragraph", "Paragraf & teks bacaan Markdown"),
    CODE_BLOCK("Code Block", "Blok kode fenced", defaultUseGlobal = false, defaultMonospace = true),
    INLINE_CODE("Inline Code", "Kode pendek di dalam kalimat", defaultUseGlobal = false, defaultMonospace = true),
    TOOL_TIMELINE("Tool Timeline", "Bar & daftar langkah ringkasan tool"),
    TOOL_IO(
        "Tool Input & Output",
        "Kartu Permintaan & Respons tool",
        defaultUseGlobal = false,
        defaultMonospace = true,
    ),
    MESSAGE_INPUT("Message Input", "Kotak ketik pesan"),
    METADATA("Metadata", "Timestamp, label & status"),
}

@Serializable
enum class FontCatalogCategory(
    val displayName: String,
) {
    SANS_SERIF("Sans-serif"),
    MONOSPACE("Monospace"),
    SERIF("Serif"),
    ROUNDED("Rounded"),
    DISPLAY("Display"),
}

@Serializable
enum class CustomFontWeight(
    val label: String,
    val numeric: Int,
) {
    THIN("Thin", 100),
    LIGHT("Light", 300),
    NORMAL("Regular", 400),
    MEDIUM("Medium", 500),
    SEMI_BOLD("SemiBold", 600),
    BOLD("Bold", 700),
    EXTRA_BOLD("ExtraBold", 800),
    ;

    fun toCompose(): FontWeight = FontWeight(numeric)
}

@Serializable
enum class CustomFontStyleMode(
    val label: String,
) {
    NORMAL("Normal"),
    ITALIC("Italic"),
    ;

    fun toCompose(): FontStyle = if (this == ITALIC) FontStyle.Italic else FontStyle.Normal
}

/** Definition for a named built-in catalog font entry. */
data class BuiltInFontSpec(
    val id: String,
    val displayName: String,
    val category: FontCatalogCategory,
    val systemFallback: FontFamily,
    val androidTypefaceAlias: String,
)

/** Complete catalog of the 26 requested fonts grouped across 5 categories. */
object CustomFontCatalog {
    const val SYSTEM_DEFAULT_ID: String = "system_default"
    const val SYSTEM_MONO_ID: String = "system_mono"

    val all: List<BuiltInFontSpec> =
        listOf(
            // Sans-serif (8)
            BuiltInFontSpec("inter", "Inter", FontCatalogCategory.SANS_SERIF, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec("roboto", "Roboto", FontCatalogCategory.SANS_SERIF, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec(
                "plus_jakarta_sans",
                "Plus Jakarta Sans",
                FontCatalogCategory.SANS_SERIF,
                FontFamily.SansSerif,
                "sans-serif",
            ),
            BuiltInFontSpec(
                "noto_sans",
                "Noto Sans",
                FontCatalogCategory.SANS_SERIF,
                FontFamily.SansSerif,
                "sans-serif",
            ),
            BuiltInFontSpec(
                "ibm_plex_sans",
                "IBM Plex Sans",
                FontCatalogCategory.SANS_SERIF,
                FontFamily.SansSerif,
                "sans-serif",
            ),
            BuiltInFontSpec(
                "source_sans_3",
                "Source Sans 3",
                FontCatalogCategory.SANS_SERIF,
                FontFamily.SansSerif,
                "sans-serif",
            ),
            BuiltInFontSpec("manrope", "Manrope", FontCatalogCategory.SANS_SERIF, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec(
                "space_grotesk",
                "Space Grotesk",
                FontCatalogCategory.SANS_SERIF,
                FontFamily.SansSerif,
                "sans-serif-medium",
            ),
            // Monospace (6)
            BuiltInFontSpec(
                "jetbrains_mono",
                "JetBrains Mono",
                FontCatalogCategory.MONOSPACE,
                FontFamily.Monospace,
                "monospace",
            ),
            BuiltInFontSpec("fira_code", "Fira Code", FontCatalogCategory.MONOSPACE, FontFamily.Monospace, "monospace"),
            BuiltInFontSpec(
                "ibm_plex_mono",
                "IBM Plex Mono",
                FontCatalogCategory.MONOSPACE,
                FontFamily.Monospace,
                "monospace",
            ),
            BuiltInFontSpec(
                "source_code_pro",
                "Source Code Pro",
                FontCatalogCategory.MONOSPACE,
                FontFamily.Monospace,
                "monospace",
            ),
            BuiltInFontSpec(
                "roboto_mono",
                "Roboto Mono",
                FontCatalogCategory.MONOSPACE,
                FontFamily.Monospace,
                "monospace",
            ),
            BuiltInFontSpec(
                "google_sans_code",
                "Google Sans Code",
                FontCatalogCategory.MONOSPACE,
                FontFamily.Monospace,
                "monospace",
            ),
            // Serif (5)
            BuiltInFontSpec("lora", "Lora", FontCatalogCategory.SERIF, FontFamily.Serif, "serif"),
            BuiltInFontSpec("merriweather", "Merriweather", FontCatalogCategory.SERIF, FontFamily.Serif, "serif"),
            BuiltInFontSpec("source_serif_4", "Source Serif 4", FontCatalogCategory.SERIF, FontFamily.Serif, "serif"),
            BuiltInFontSpec("roboto_serif", "Roboto Serif", FontCatalogCategory.SERIF, FontFamily.Serif, "serif"),
            BuiltInFontSpec(
                "libre_baskerville",
                "Libre Baskerville",
                FontCatalogCategory.SERIF,
                FontFamily.Serif,
                "serif",
            ),
            // Rounded (4)
            BuiltInFontSpec("nunito", "Nunito", FontCatalogCategory.ROUNDED, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec("rubik", "Rubik", FontCatalogCategory.ROUNDED, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec("quicksand", "Quicksand", FontCatalogCategory.ROUNDED, FontFamily.SansSerif, "sans-serif"),
            BuiltInFontSpec("comfortaa", "Comfortaa", FontCatalogCategory.ROUNDED, FontFamily.SansSerif, "sans-serif"),
            // Display (3)
            BuiltInFontSpec("sora", "Sora", FontCatalogCategory.DISPLAY, FontFamily.SansSerif, "sans-serif-medium"),
            BuiltInFontSpec("outfit", "Outfit", FontCatalogCategory.DISPLAY, FontFamily.SansSerif, "sans-serif-medium"),
            BuiltInFontSpec(
                "playfair_display",
                "Playfair Display",
                FontCatalogCategory.DISPLAY,
                FontFamily.Serif,
                "serif",
            ),
        )

    private val byId = all.associateBy { it.id }

    fun findById(id: String): BuiltInFontSpec? = byId[id]

    fun byCategory(category: FontCatalogCategory): List<BuiltInFontSpec> = all.filter { it.category == category }
}

@Serializable
data class FontTargetConfig(
    val useGlobalFont: Boolean = true,
    val fontId: String = CustomFontCatalog.SYSTEM_DEFAULT_ID,
    val fontSizeSp: Float? = null,
    val fontWeight: CustomFontWeight? = null,
    val lineHeightSp: Float? = null,
    val letterSpacingSp: Float? = null,
    val fontStyle: CustomFontStyleMode = CustomFontStyleMode.NORMAL,
)

@Serializable
data class ImportedFontRecord(
    val id: String,
    val displayName: String,
    val fileName: String,
    val extension: String,
)

@Serializable
data class CustomFontsState(
    val configs: Map<String, FontTargetConfig> = emptyMap(),
    val importedFonts: List<ImportedFontRecord> = emptyList(),
) {
    fun configFor(target: CustomFontTarget): FontTargetConfig =
        configs[target.name]
            ?: FontTargetConfig(
                useGlobalFont = target.defaultUseGlobal,
                fontId =
                    if (target.defaultMonospace) {
                        CustomFontCatalog.SYSTEM_MONO_ID
                    } else {
                        CustomFontCatalog.SYSTEM_DEFAULT_ID
                    },
            )

    fun effectiveConfigFor(target: CustomFontTarget): FontTargetConfig {
        val raw = configFor(target)
        return if (target != CustomFontTarget.APP_UI && raw.useGlobalFont) {
            val global = configFor(CustomFontTarget.APP_UI)
            raw.copy(
                fontId = global.fontId,
                fontWeight = raw.fontWeight ?: global.fontWeight,
                fontStyle = if (raw.fontStyle == CustomFontStyleMode.NORMAL) global.fontStyle else raw.fontStyle,
            )
        } else {
            raw
        }
    }

    fun fontDisplayName(fontId: String): String =
        when (fontId) {
            CustomFontCatalog.SYSTEM_DEFAULT_ID -> {
                "System Default"
            }

            CustomFontCatalog.SYSTEM_MONO_ID -> {
                "System Monospace"
            }

            else -> {
                CustomFontCatalog.findById(fontId)?.displayName
                    ?: importedFonts.firstOrNull { it.id == fontId }?.displayName
                    ?: "System Default"
            }
        }
}

val LocalCustomFontsState = compositionLocalOf { CustomFontsState() }
