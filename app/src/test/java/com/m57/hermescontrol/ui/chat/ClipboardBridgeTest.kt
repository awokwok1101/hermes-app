package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.ws.fakeCaller
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipboardBridgeTest {
    @Test
    fun `paste sends the session id and returns the desktop text`() =
        runTest {
            var method: String? = null
            var params: Map<String, Any>? = null
            val bridge =
                DesktopClipboardPaste(
                    fakeCaller { name, sent ->
                        method = name
                        params = sent
                        mapOf("attached" to false, "text" to "  hello  ")
                    },
                )

            assertEquals("hello", bridge.fetchText("chat-1"))
            assertEquals("clipboard.paste", method)
            // `profile` stays unset: the channel decorates profile-scoped methods, not the bridge.
            assertEquals(mapOf("session_id" to "chat-1"), params)
        }

    @Test
    fun `missing session never reaches the gateway`() =
        runTest {
            var calls = 0
            val bridge =
                DesktopClipboardPaste(
                    fakeCaller { _, _ ->
                        calls++
                        emptyMap<String, Any>()
                    },
                )

            assertNull(bridge.fetchText(null))
            assertNull(bridge.fetchText("   "))
            assertEquals(0, calls)
        }

    @Test
    fun `gateway failure or image-only answer yields no text`() =
        runTest {
            val failing = DesktopClipboardPaste(fakeCaller { _, _ -> error("offline") })
            assertNull(failing.fetchText("chat-1"))

            val imageOnly =
                DesktopClipboardPaste(
                    fakeCaller { _, _ ->
                        mapOf("attached" to true, "path" to "/tmp/shot.png", "text" to "   ")
                    },
                )
            assertNull(imageOnly.fetchText("chat-1"))
        }
}
