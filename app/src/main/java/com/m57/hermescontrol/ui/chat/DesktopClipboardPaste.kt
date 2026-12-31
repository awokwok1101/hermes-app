package com.m57.hermescontrol.ui.chat

import com.m57.hermescontrol.data.ws.contract.ClipboardPasteParams
import com.m57.hermescontrol.data.ws.contract.RpcMethods
import com.m57.hermescontrol.data.ws.contract.SilentHermesRpcCaller
import com.m57.hermescontrol.data.ws.contract.TypedRpcCaller
import kotlinx.coroutines.CancellationException

/**
 * Desktop clipboard bridge: Hermes runs on the desktop, so the phone cannot read that clipboard itself.
 * `clipboard.paste` returns the text for the composer, or a path when the desktop clipboard held an image.
 *
 * Failures stay silent — a paste attempt must never interrupt typing or surface a gateway error bubble.
 */
internal class DesktopClipboardPaste(
    private val rpc: TypedRpcCaller = SilentHermesRpcCaller,
) {
    suspend fun fetchText(sessionId: String?): String? {
        if (sessionId.isNullOrBlank()) return null
        val result =
            try {
                rpc.call(RpcMethods.CLIPBOARD_PASTE, ClipboardPasteParams(sessionId = sessionId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return null
            }
        return result.text?.trim()?.takeIf { it.isNotEmpty() }
    }
}
