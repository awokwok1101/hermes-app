package com.m57.hermescontrol.shortcuts

import android.content.Context
import android.util.Log
import androidx.core.content.pm.ShortcutManagerCompat
import com.m57.hermescontrol.data.local.DataScope
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The reported id must match what [SessionShortcutPublisher] published, otherwise the launcher silently ignores
 * the report and the ranking stays flat. A launcher/OEM failure must also never break navigation.
 */
class ShortcutUsageReportTest {
    private val context = mockk<Context>()
    private val scope = DataScope("connection", "http://localhost:8080", "default", 3)

    @Before
    fun setUp() {
        mockkStatic(ShortcutManagerCompat::class)
        mockkStatic(Log::class)
        every { ShortcutManagerCompat.reportShortcutUsed(any(), any()) } just Runs
        every { Log.w(any(), any<String>()) } returns 0
    }

    @After
    fun tearDown() {
        unmockkStatic(ShortcutManagerCompat::class)
        unmockkStatic(Log::class)
    }

    @Test
    fun `reports the published session shortcut id`() {
        LauncherShortcuts.reportUsage(context, scope, "chat-1")

        verify(exactly = 1) {
            ShortcutManagerCompat.reportShortcutUsed(context, sessionShortcutId(scope, "chat-1"))
        }
    }

    @Test
    fun `blank or missing session id reports nothing`() {
        LauncherShortcuts.reportUsage(context, scope, null)
        LauncherShortcuts.reportUsage(context, scope, "")
        LauncherShortcuts.reportUsage(context, scope, "   ")

        verify(exactly = 0) { ShortcutManagerCompat.reportShortcutUsed(any(), any()) }
    }

    @Test
    fun `launcher failure does not propagate`() {
        every { ShortcutManagerCompat.reportShortcutUsed(any(), any()) } throws SecurityException("no launcher")

        LauncherShortcuts.reportUsage(context, scope, "chat-1")

        verify(exactly = 1) { Log.w(any(), "Could not report launcher shortcut usage") }
    }
}
