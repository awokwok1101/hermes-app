package com.m57.hermescontrol.data.local

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.m57.hermescontrol.data.remote.OkHttpProvider
import com.m57.hermescontrol.theme.fonts.CustomFontCatalog
import com.m57.hermescontrol.theme.fonts.CustomFontTarget
import com.m57.hermescontrol.theme.fonts.CustomFontsState
import com.m57.hermescontrol.theme.fonts.FontTargetConfig
import com.m57.hermescontrol.theme.fonts.ImportedFontRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

private const val MAX_FONT_BYTES = 10L * 1024L * 1024L // 10 MB safety cap
private const val CUSTOM_FONTS_DIR = "custom_fonts"

private object CustomFontsSerializer : Serializer<CustomFontsState> {
    override val defaultValue: CustomFontsState = CustomFontsState()

    override suspend fun readFrom(input: InputStream): CustomFontsState =
        try {
            OkHttpProvider.json.decodeFromString(
                CustomFontsState.serializer(),
                input.readBytes().decodeToString(),
            )
        } catch (_: Exception) {
            defaultValue
        }

    override suspend fun writeTo(
        t: CustomFontsState,
        output: OutputStream,
    ) {
        output.write(
            OkHttpProvider.json
                .encodeToString(CustomFontsState.serializer(), t)
                .toByteArray(),
        )
    }
}

private val Context.customFontsDataStore: DataStore<CustomFontsState> by dataStore(
    fileName = "custom_fonts.json",
    serializer = CustomFontsSerializer,
)

/**
 * Persistent DataStore manager for Custom Fonts settings and validated `.ttf` / `.otf`
 * font files stored inside internal app storage (`filesDir/custom_fonts/`).
 */
class CustomFontStore(
    private val context: Context,
) {
    private val appContext = context.applicationContext
    private val fontDir: File
        get() = File(appContext.filesDir, CUSTOM_FONTS_DIR).apply { mkdirs() }

    val state: Flow<CustomFontsState> =
        appContext.customFontsDataStore.data
            .catch { emit(CustomFontsState()) }

    suspend fun updateTargetConfig(
        target: CustomFontTarget,
        config: FontTargetConfig,
    ) {
        withContext(Dispatchers.IO) {
            appContext.customFontsDataStore.updateData { current ->
                current.copy(configs = current.configs + (target.name to config))
            }
        }
    }

    suspend fun resetTarget(target: CustomFontTarget) {
        withContext(Dispatchers.IO) {
            appContext.customFontsDataStore.updateData { current ->
                current.copy(configs = current.configs - target.name)
            }
        }
    }

    suspend fun resetAll() {
        withContext(Dispatchers.IO) {
            appContext.customFontsDataStore.updateData { current ->
                current.copy(configs = emptyMap())
            }
        }
    }

    /**
     * Validates extension, size, SFNT header magic bytes, and actual Android
     * [Typeface.createFromFile] decoding before persisting the imported font.
     */
    suspend fun importFontFromUri(uri: Uri): Result<ImportedFontRecord> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayNameRaw = queryDisplayName(uri) ?: "CustomFont.ttf"
                val ext = displayNameRaw.substringAfterLast('.', "").lowercase()
                require(ext == "ttf" || ext == "otf") {
                    "Format file harus .ttf atau .otf"
                }

                val bytes =
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val data = stream.readBytes()
                        require(data.size in 64..MAX_FONT_BYTES.toInt()) {
                            "Ukuran file font tidak valid (maksimal 10 MB)"
                        }
                        data
                    } ?: error("Tidak dapat membaca file font")

                require(isValidSfntHeader(bytes)) {
                    "Header file font tidak valid atau rusak"
                }

                val baseName =
                    displayNameRaw
                        .substringBeforeLast('.')
                        .replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
                        .trim()
                        .ifBlank { "Custom Font" }
                        .take(40)
                val safeFileName = "font_${System.currentTimeMillis()}.$ext"
                val dest = File(fontDir, safeFileName)
                dest.writeBytes(bytes)

                // Verify Android can actually decode the font without throwing/falling back.
                val loaded = runCatching { Typeface.createFromFile(dest) }.getOrNull()
                if (loaded == null) {
                    dest.delete()
                    error("File font tidak bisa dimuat oleh sistem Android")
                }

                val record =
                    ImportedFontRecord(
                        id = "custom:$safeFileName",
                        displayName = baseName,
                        fileName = safeFileName,
                        extension = ext,
                    )
                appContext.customFontsDataStore.updateData { current ->
                    current.copy(importedFonts = current.importedFonts + record)
                }
                CustomFontCache.put(record.id, FontFamily(loaded))
                record
            }
        }

    suspend fun deleteImportedFont(id: String) {
        withContext(Dispatchers.IO) {
            val currentFonts = mutableListOf<ImportedFontRecord>()
            appContext.customFontsDataStore.updateData { current ->
                val target = current.importedFonts.firstOrNull { it.id == id }
                if (target != null) {
                    File(fontDir, target.fileName).delete()
                }
                currentFonts.addAll(current.importedFonts.filterNot { it.id == id })
                val cleanedConfigs =
                    current.configs.mapValues { (_, cfg) ->
                        if (cfg.fontId == id) cfg.copy(fontId = CustomFontCatalog.SYSTEM_DEFAULT_ID) else cfg
                    }
                current.copy(configs = cleanedConfigs, importedFonts = currentFonts)
            }
            CustomFontCache.remove(id)
        }
    }

    private fun queryDisplayName(uri: Uri): String? =
        runCatching {
            appContext.contentResolver
                .query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()

    private fun isValidSfntHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        val tag = String(byteArrayOf(b0.toByte(), b1.toByte(), b2.toByte(), b3.toByte()), Charsets.US_ASCII)
        // TrueType (00 01 00 00 / "true" / "typ1") or OpenType CFF ("OTTO")
        return (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) ||
            tag == "OTTO" ||
            tag == "true" ||
            tag == "typ1"
    }
}

/** In-memory cache so resolving [FontFamily] during chat scrolling never hits disk. */
object CustomFontCache {
    private val cache = ConcurrentHashMap<String, FontFamily>()

    fun put(
        id: String,
        family: FontFamily,
    ) {
        cache[id] = family
    }

    fun remove(id: String) {
        cache.remove(id)
    }

    fun resolve(
        context: Context,
        state: CustomFontsState,
        fontId: String,
    ): FontFamily {
        cache[fontId]?.let { return it }
        val resolved =
            when {
                fontId == CustomFontCatalog.SYSTEM_DEFAULT_ID -> {
                    FontFamily.Default
                }

                fontId == CustomFontCatalog.SYSTEM_MONO_ID -> {
                    FontFamily.Monospace
                }

                fontId.startsWith("custom:") -> {
                    val record = state.importedFonts.firstOrNull { it.id == fontId }
                    val file =
                        record?.let {
                            File(
                                File(context.applicationContext.filesDir, CUSTOM_FONTS_DIR),
                                it.fileName,
                            )
                        }
                    if (file != null && file.exists()) {
                        runCatching { FontFamily(Typeface.createFromFile(file)) }
                            .getOrDefault(FontFamily.Default)
                    } else {
                        FontFamily.Default
                    }
                }

                else -> {
                    val spec = CustomFontCatalog.findById(fontId)
                    if (spec != null) {
                        runCatching { FontFamily(Typeface.create(spec.androidTypefaceAlias, Typeface.NORMAL)) }
                            .getOrDefault(spec.systemFallback)
                    } else {
                        FontFamily.Default
                    }
                }
            }
        cache[fontId] = resolved
        return resolved
    }
}
