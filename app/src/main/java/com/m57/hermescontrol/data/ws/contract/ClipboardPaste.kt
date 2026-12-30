package com.m57.hermescontrol.data.ws.contract

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ClipboardPasteParams(
    @SerialName("session_id") val sessionId: String,
    @SerialName("profile") val profile: String? = null,
)

/**
 * The gateway answers `clipboard.paste` with `AttachedImageResult`, narrowed to what the composer consumes.
 * `text` carries the desktop clipboard text; `path` is set when the clipboard held an image that the backend
 * queued as a prompt attachment instead.
 */
@Serializable
data class ClipboardPasteResult(
    @SerialName("attached") val attached: Boolean = false,
    @SerialName("text") val text: String? = null,
    @SerialName("path") val path: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("message") val message: String? = null,
)
