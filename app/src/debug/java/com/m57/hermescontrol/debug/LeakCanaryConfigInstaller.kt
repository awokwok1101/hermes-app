package com.m57.hermescontrol.debug

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import leakcanary.LeakCanary
import shark.AndroidReferenceMatchers
import shark.LibraryLeakReferenceMatcher
import shark.ReferencePattern

/**
 * Debug-only initializer that registers the known OEM Android framework leak
 * where `android.content.res.ResourcesImpl.mAppContext` retains a destroyed
 * Service (seen on Xiaomi/MIUI/HyperOS, Realme/OPPO, and HMD Global ROMs).
 */
internal class LeakCanaryConfigInstaller : ContentProvider() {
    override fun onCreate(): Boolean {
        val resourcesImplMatcher =
            LibraryLeakReferenceMatcher(
                pattern =
                    ReferencePattern.StaticFieldPattern(
                        className = "android.content.res.ResourcesImpl",
                        fieldName = "mAppContext",
                    ),
                description =
                    "Known OEM Android framework bug: static ResourcesImpl.mAppContext " +
                        "retains a destroyed Service context " +
                        "(see square/leakcanary#2539 and #2560).",
                patternApplies = { true },
            )
        LeakCanary.config =
            LeakCanary.config.copy(
                referenceMatchers = AndroidReferenceMatchers.appDefaults + resourcesImplMatcher,
            )
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
