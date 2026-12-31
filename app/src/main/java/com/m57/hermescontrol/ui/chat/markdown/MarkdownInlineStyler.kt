package com.m57.hermescontrol.ui.chat.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.m57.hermescontrol.theme.SearchHighlightColors
import com.m57.hermescontrol.util.BidiUtils

object MarkdownInlineStyler {
    /** String-annotation tag marking link ranges so the renderer can draw dotted underlines. */
    const val LINK_ANNOTATION_TAG: String = "hermes_link"

    private val URL_PATTERN =
        Regex(
            """https?://[^\s<>'"\)\],;]+(?<![.\),;])""",
            RegexOption.IGNORE_CASE,
        )

    private val AUTOLINK_PATTERN =
        Regex(
            """<(https?://[^\s<>]+|mailto:[^\s<>]+)>""",
            RegexOption.IGNORE_CASE,
        )

    private val HTML_ENTITY_PATTERN =
        Regex("""&(#x[0-9a-fA-F]+|#\d+|[a-zA-Z]+);""")

    private val NAMED_ENTITIES =
        mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to "\u00A0",
            "copy" to "©",
            "reg" to "®",
            "trade" to "™",
            "mdash" to "—",
            "ndash" to "–",
            "hellip" to "…",
            "rarr" to "→",
            "larr" to "←",
            "uarr" to "↑",
            "darr" to "↓",
        )

    private fun isEscapablePunctuation(ch: Char): Boolean = ch in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"

    private fun decodeHtmlEntity(match: MatchResult): String? {
        val body = match.groupValues[1]
        return when {
            body.startsWith("#x", ignoreCase = true) -> {
                body.substring(2).toIntOrNull(16)?.let { code ->
                    if (code in 0..0x10FFFF) String(Character.toChars(code)) else null
                }
            }

            body.startsWith("#") -> {
                body.substring(1).toIntOrNull(10)?.let { code ->
                    if (code in 0..0x10FFFF) String(Character.toChars(code)) else null
                }
            }

            else -> {
                NAMED_ENTITIES[body] ?: NAMED_ENTITIES[body.lowercase()]
            }
        }
    }

    fun parseInline(
        text: String,
        textColor: Color,
        searchQuery: String,
        isCurrentMatch: Boolean,
        linkColor: Color,
        highlights: SearchHighlightColors,
        isRtl: Boolean = BidiUtils.isRtlText(text),
    ): AnnotatedString =
        parseInlineSource(
            text =
                splitInlineMath(text).joinToString(separator = "") { segment ->
                    when (segment) {
                        is InlineMathSegment.Math -> segment.latex
                        is InlineMathSegment.Text -> segment.value
                    }
                },
            textColor = textColor,
            searchQuery = searchQuery,
            isCurrentMatch = isCurrentMatch,
            linkColor = linkColor,
            highlights = highlights,
            isRtl = isRtl,
        )

    fun parseInlineSource(
        text: String,
        textColor: Color,
        searchQuery: String,
        isCurrentMatch: Boolean,
        linkColor: Color,
        highlights: SearchHighlightColors,
        isRtl: Boolean = BidiUtils.isRtlText(text),
    ): AnnotatedString {
        val searchHighlightColor =
            if (isCurrentMatch) {
                highlights.currentSearchBackground to highlights.currentSearchForeground
            } else {
                highlights.searchBackground to highlights.searchForeground
            }

        return buildAnnotatedString {
            var i = 0
            val src = text

            while (i < src.length) {
                // Cheap prefix gates so regexes only run where a match can start.
                val urlMatch =
                    if (src.startsWith("http", i, ignoreCase = true)) URL_PATTERN.matchAt(src, i) else null
                val autolinkMatch =
                    if (src[i] == '<') AUTOLINK_PATTERN.matchAt(src, i) else null
                val entityMatch =
                    if (src[i] == '&') HTML_ENTITY_PATTERN.matchAt(src, i) else null
                when {
                    // CommonMark backslash escape for ASCII punctuation: \* \_ \` \[ \# etc.
                    src[i] == '\\' && i + 1 < src.length && isEscapablePunctuation(src[i + 1]) -> {
                        append(src[i + 1])
                        i += 2
                    }

                    // Inline code is opaque to emphasis parsing, and delimiters must match by run length.
                    src[i] == '`' -> {
                        var runEnd = i
                        while (runEnd < src.length && src[runEnd] == '`') runEnd++
                        val runLength = runEnd - i
                        var end = runEnd
                        var matchingEnd = -1
                        while (end < src.length) {
                            if (src[end] == '`') {
                                var candidateEnd = end
                                while (candidateEnd < src.length && src[candidateEnd] == '`') candidateEnd++
                                if (candidateEnd - end == runLength) {
                                    matchingEnd = end
                                    break
                                }
                                end = candidateEnd
                            } else {
                                end++
                            }
                        }
                        if (matchingEnd >= 0) {
                            val raw = src.substring(runEnd, matchingEnd)
                            val content = if (isRtl) BidiUtils.wrapLtrIsolate(raw) else raw
                            withStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.5.sp,
                                    background = textColor.copy(alpha = 0.12f),
                                ),
                            ) {
                                appendSearchable(content, searchQuery, searchHighlightColor)
                            }
                            i = matchingEnd + runLength
                        } else {
                            append(src.substring(i, runEnd))
                            i = runEnd
                        }
                    }

                    // Combined / nested emphasis delimiters.
                    src.startsWith("***", i) -> {
                        val end = src.indexOf("***", i + 3)
                        if (end >= 0) {
                            val raw = src.substring(i + 3, end)
                            val content = if (isRtl) BidiUtils.wrapLtrIsolate(raw) else raw
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                                appendSearchable(content, searchQuery, searchHighlightColor)
                            }
                            i = end + 3
                        } else {
                            append("***")
                            i += 3
                        }
                    }

                    src.startsWith("**", i) -> {
                        var end = src.indexOf("**", i + 2)
                        if (end >= 0 && src.startsWith("***", end) &&
                            src.substring(i + 2, end).count { it == '*' } % 2 == 1
                        ) {
                            end++ // Inner italic closes with the first star of the trailing run.
                        }
                        if (end != -1) {
                            val raw = src.substring(i + 2, end)
                            val nested =
                                parseInlineSource(
                                    raw,
                                    textColor,
                                    searchQuery,
                                    isCurrentMatch,
                                    linkColor,
                                    highlights,
                                    isRtl,
                                )
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(nested) }
                            i = end + 2
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // ~~strike~~
                    src.startsWith("~~", i) -> {
                        val end = src.indexOf("~~", i + 2)
                        if (end != -1) {
                            val raw = src.substring(i + 2, end)
                            val toAppend = if (isRtl) BidiUtils.wrapLtrIsolate(raw) else raw
                            withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                                appendSearchable(toAppend, searchQuery, searchHighlightColor)
                            }
                            i = end + 2
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // *italic*; bold spans keep their styles while nested text is appended.
                    src.startsWith("*", i) -> {
                        val close = src.indexOf('*', i + 1)
                        if (close > i + 1) {
                            val raw = src.substring(i + 1, close)
                            val italic = SpanStyle(fontStyle = FontStyle.Italic)
                            val nested =
                                parseInlineSource(
                                    raw,
                                    textColor,
                                    searchQuery,
                                    isCurrentMatch,
                                    linkColor,
                                    highlights,
                                    isRtl,
                                )
                            withStyle(italic) { append(nested) }
                            i = close + 1
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // _italic_ (only at non-alphanumeric boundaries so snake_case_var stays intact)
                    src[i] == '_' &&
                        (i == 0 || !src[i - 1].isLetterOrDigit()) &&
                        i + 1 < src.length && !src[i + 1].isWhitespace() -> {
                        val close = src.indexOf('_', i + 1)
                        val validClose =
                            close > i + 1 &&
                                !src[close - 1].isWhitespace() &&
                                (close + 1 >= src.length || !src[close + 1].isLetterOrDigit())
                        if (validClose) {
                            val raw = src.substring(i + 1, close)
                            val nested =
                                parseInlineSource(
                                    raw,
                                    textColor,
                                    searchQuery,
                                    isCurrentMatch,
                                    linkColor,
                                    highlights,
                                    isRtl,
                                )
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(nested) }
                            i = close + 1
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // <u>underline</u>
                    src.startsWith("<u>", i, ignoreCase = true) -> {
                        val end = src.indexOf("</u>", i + 3, ignoreCase = true)
                        if (end != -1) {
                            val raw = src.substring(i + 3, end)
                            val nested =
                                parseInlineSource(
                                    raw,
                                    textColor,
                                    searchQuery,
                                    isCurrentMatch,
                                    linkColor,
                                    highlights,
                                    isRtl,
                                )
                            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(nested) }
                            i = end + 4
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // ==highlight==
                    src.startsWith("==", i) -> {
                        val end = src.indexOf("==", i + 2)
                        if (end != -1) {
                            val raw = src.substring(i + 2, end)
                            val toAppend = if (isRtl) BidiUtils.wrapLtrIsolate(raw) else raw
                            withStyle(SpanStyle(background = highlights.markupBackground)) {
                                appendSearchable(toAppend, searchQuery, searchHighlightColor)
                            }
                            i = end + 2
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // ^superscript^
                    src.startsWith("^", i) -> {
                        val end = src.indexOf('^', i + 1)
                        if (end != -1 && end > i + 1) {
                            withStyle(SpanStyle(baselineShift = BaselineShift.Superscript)) {
                                appendSearchable(src.substring(i + 1, end), searchQuery, searchHighlightColor)
                            }
                            i = end + 1
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // ~subscript~ (single tilde; ~~ handled above)
                    src.startsWith("~", i) -> {
                        val end = src.indexOf('~', i + 1)
                        if (end != -1 && end > i + 1) {
                            withStyle(SpanStyle(baselineShift = BaselineShift.Subscript)) {
                                appendSearchable(src.substring(i + 1, end), searchQuery, searchHighlightColor)
                            }
                            i = end + 1
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // <kbd>key</kbd>
                    src.startsWith("<kbd>", i) -> {
                        val end = src.indexOf("</kbd>", i)
                        if (end != -1) {
                            val raw = src.substring(i + 5, end)
                            val toAppend = if (isRtl) BidiUtils.wrapLtrIsolate(raw) else raw
                            withStyle(
                                SpanStyle(
                                    fontFamily = FontFamily.Monospace,
                                    background = textColor.copy(alpha = 0.12f),
                                ),
                            ) {
                                appendSearchable(toAppend, searchQuery, searchHighlightColor)
                            }
                            i = end + 6
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // [^ref] footnote marker -> superscript
                    src.startsWith("[^", i) -> {
                        val close = src.indexOf(']', i)
                        if (close != -1) {
                            val id = src.substring(i + 2, close)
                            withStyle(
                                SpanStyle(
                                    baselineShift = BaselineShift.Superscript,
                                    fontSize = 11.sp,
                                    color = linkColor.copy(alpha = 0.8f),
                                    fontWeight = FontWeight.Medium,
                                ),
                            ) {
                                append("[$id]")
                            }
                            i = close + 1
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // [text](url)
                    src.startsWith("[", i) -> {
                        val close = src.indexOf(']', i)
                        if (close != -1 && close + 1 < src.length && src[close + 1] == '(') {
                            val urlEnd = src.indexOf(')', close + 2)
                            if (urlEnd != -1) {
                                val label = src.substring(i + 1, close)
                                val url = src.substring(close + 2, urlEnd)
                                pushLink(
                                    LinkAnnotation.Url(
                                        url,
                                        styles =
                                            TextLinkStyles(
                                                style =
                                                    SpanStyle(
                                                        color = linkColor,
                                                        textDecoration = TextDecoration.None,
                                                    ),
                                            ),
                                    ),
                                )
                                pushStringAnnotation(LINK_ANNOTATION_TAG, url)
                                val labelText =
                                    parseInlineSource(
                                        label,
                                        textColor,
                                        searchQuery,
                                        isCurrentMatch,
                                        linkColor,
                                        highlights,
                                        isRtl,
                                    )
                                withStyle(SpanStyle(color = linkColor)) {
                                    append(labelText)
                                }
                                pop()
                                pop()
                                i = urlEnd + 1
                            } else {
                                append(src[i])
                                i++
                            }
                        } else {
                            append(src[i])
                            i++
                        }
                    }

                    // Angle-bracket autolink: <https://example.com> or <mailto:a@b.com>
                    autolinkMatch != null -> {
                        val rawUrl = autolinkMatch.groupValues[1]
                        val display = rawUrl.removePrefix("mailto:")
                        val displayText = if (isRtl) BidiUtils.wrapLtrIsolate(display) else display
                        pushLink(
                            LinkAnnotation.Url(
                                rawUrl,
                                styles =
                                    TextLinkStyles(
                                        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.None),
                                    ),
                            ),
                        )
                        pushStringAnnotation(LINK_ANNOTATION_TAG, rawUrl)
                        withStyle(SpanStyle(color = linkColor)) {
                            append(displayText)
                        }
                        pop()
                        pop()
                        i = autolinkMatch.range.last + 1
                    }

                    // HTML entity: &amp; &lt; &gt; &quot; etc.
                    entityMatch != null && decodeHtmlEntity(entityMatch) != null -> {
                        append(decodeHtmlEntity(entityMatch)!!)
                        i = entityMatch.range.last + 1
                    }

                    // bare URL
                    urlMatch != null -> {
                        val url = urlMatch.value
                        val urlToAppend = if (isRtl) BidiUtils.wrapLtrIsolate(url) else url
                        pushLink(
                            LinkAnnotation.Url(
                                url,
                                styles =
                                    TextLinkStyles(
                                        style = SpanStyle(color = linkColor, textDecoration = TextDecoration.None),
                                    ),
                            ),
                        )
                        pushStringAnnotation(LINK_ANNOTATION_TAG, url)
                        withStyle(SpanStyle(color = linkColor)) {
                            append(urlToAppend)
                        }
                        pop()
                        pop()
                        i = urlMatch.range.last + 1
                    }

                    // Plain text / words in RTL
                    isRtl && Character.isLetterOrDigit(src.codePointAt(i)) &&
                        Character.getDirectionality(src.codePointAt(i)) == Character.DIRECTIONALITY_LEFT_TO_RIGHT -> {
                        var end = i + Character.charCount(src.codePointAt(i))
                        while (end < src.length) {
                            val cp = src.codePointAt(end)
                            val dir = Character.getDirectionality(cp)
                            if (dir == Character.DIRECTIONALITY_LEFT_TO_RIGHT ||
                                dir == Character.DIRECTIONALITY_EUROPEAN_NUMBER ||
                                dir == Character.DIRECTIONALITY_EUROPEAN_NUMBER_SEPARATOR ||
                                dir == Character.DIRECTIONALITY_EUROPEAN_NUMBER_TERMINATOR ||
                                (
                                    dir == Character.DIRECTIONALITY_WHITESPACE && end + 1 < src.length &&
                                        Character.getDirectionality(src.codePointAt(end + 1)) ==
                                        Character.DIRECTIONALITY_LEFT_TO_RIGHT
                                )
                            ) {
                                end += Character.charCount(cp)
                            } else {
                                break
                            }
                        }
                        val ltrSnippet = src.substring(i, end)
                        append(BidiUtils.wrapLtrIsolate(ltrSnippet))
                        i = end
                    }

                    // search highlight
                    searchQuery.isNotEmpty() &&
                        src.regionMatches(i, searchQuery, 0, searchQuery.length, ignoreCase = true) -> {
                        withStyle(
                            SpanStyle(
                                background = searchHighlightColor.first,
                                color = searchHighlightColor.second,
                            ),
                        ) {
                            append(src.substring(i, i + searchQuery.length))
                        }
                        i += searchQuery.length
                    }

                    else -> {
                        append(src[i])
                        i++
                    }
                }
            }
        }
    }

    /** Append [text], highlighting every [query] hit so styled spans (inline code, sub/sup, ...) stay searchable. */
    private fun AnnotatedString.Builder.appendSearchable(
        text: String,
        query: String,
        highlight: Pair<Color, Color>,
    ) {
        if (query.isEmpty()) {
            append(text)
            return
        }
        var from = 0
        while (from < text.length) {
            val hit = text.indexOf(query, from, ignoreCase = true)
            if (hit < 0) break
            append(text.substring(from, hit))
            withStyle(SpanStyle(background = highlight.first, color = highlight.second)) {
                append(text.substring(hit, hit + query.length))
            }
            from = hit + query.length
        }
        append(text.substring(from))
    }
}
