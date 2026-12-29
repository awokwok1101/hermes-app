package com.m57.hermescontrol.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import com.m57.hermescontrol.data.model.SessionListResponse
import com.m57.hermescontrol.data.remote.OkHttpProvider
import java.io.File

/**
 * Lightweight disk cache for the initial page of sessions.
 * Persists the first page JSON to SharedPreferences so the History screen
 * can render instantly even after app kill / process death.
 */
object SessionListCacheStore {
    private const val PREFS_NAME = "hermes_sessions_cache"
    private const val KEY_PREFIX = "sessions_page_"

    @Volatile
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            synchronized(this) {
                if (prefs == null) {
                    prefs = encryptedCachePrefs(context.applicationContext)
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun encryptedCachePrefs(context: Context): SharedPreferences? =
        try {
            val masterKey = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences
                .create(
                    "hermes_sessions_cache_enc",
                    masterKey,
                    context,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                ).also {
                    // The old plaintext cache is superseded; drop it best-effort.
                    runCatching { File(context.dataDir, "shared_prefs/$PREFS_NAME.xml").delete() }
                }
        } catch (_: Exception) {
            // Cache is best-effort: disable it rather than crash on Keystore failure.
            null
        }

    fun get(key: String): SessionListResponse? {
        val p = prefs ?: return null
        val raw =
            try {
                p.getString(KEY_PREFIX + key, null)
            } catch (_: Exception) {
                null
            } ?: return null
        return try {
            OkHttpProvider.json.decodeFromString<SessionListResponse>(raw)
        } catch (_: Exception) {
            null
        }
    }

    fun put(
        key: String,
        data: SessionListResponse,
    ) {
        val p = prefs ?: return
        try {
            val json = OkHttpProvider.json.encodeToString(SessionListResponse.serializer(), data)
            p.edit { putString(KEY_PREFIX + key, json) }
        } catch (_: Exception) {
            // Ignore serialization issues on cache save
        }
    }

    fun remove(key: String) {
        prefs?.edit { remove(KEY_PREFIX + key) }
    }

    fun clear() {
        prefs?.edit { clear() }
    }

    @VisibleForTesting
    internal fun resetForTesting(testPrefs: SharedPreferences? = null) {
        synchronized(this) {
            prefs = testPrefs
        }
    }
}
