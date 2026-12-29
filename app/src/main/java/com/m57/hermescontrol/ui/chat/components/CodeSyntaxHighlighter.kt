package com.m57.hermescontrol.ui.chat.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.m57.hermescontrol.theme.CodeAttribute
import com.m57.hermescontrol.theme.CodeComment
import com.m57.hermescontrol.theme.CodeKeyword
import com.m57.hermescontrol.theme.CodeNumber
import com.m57.hermescontrol.theme.CodePunctuation
import com.m57.hermescontrol.theme.CodeString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Hoisted token patterns for syntax highlighting — compiled once.
private val HASH_COMMENT_LANGUAGES =
    setOf(
        "python",
        "py",
        "bash",
        "sh",
        "shell",
        "zsh",
        "yaml",
        "yml",
        "toml",
        "ruby",
        "rb",
        "r",
        "perl",
        "dockerfile",
        "makefile",
        "ini",
        "conf",
    )

private val HASH_COMMENT_PATTERN = TokenPattern(Regex("""#[^\n]*"""), CodeComment)

private val HIGHLIGHT_TOKENS =
    listOf(
        TokenPattern(Regex("""//[^\n]*"""), CodeComment),
        TokenPattern(Regex("""/\*[\s\S]*?\*/"""), CodeComment),
        TokenPattern(Regex("""<!DOCTYPE[^>\n]*"""), CodeKeyword),
        TokenPattern(Regex("""</?[A-Za-z][\w:-]*"""), CodeKeyword),
        TokenPattern(Regex("""\b[a-zA-Z-]+(?=\s*=\s*["'])"""), CodeAttribute),
        TokenPattern(Regex(""""[^"\\]*(\\.[^"\\]*)*"(?=\s*:)"""), CodeKeyword),
        TokenPattern(Regex(""""[^"\\]*(\\.[^"\\]*)*""""), CodeString),
        TokenPattern(Regex("""'[^'\\]*(\\.[^'\\]*)*'"""), CodeString),
        TokenPattern(Regex("""`[^`\\]*(\\.[^`\\]*)*`"""), CodeString),
        TokenPattern(Regex("""\b0[xX][0-9a-fA-F]+\b"""), CodeNumber),
        TokenPattern(Regex("""\b\d+\.?\d*(?:[eE][+-]?\d+)?\b"""), CodeNumber),
        TokenPattern(
            Regex(
                """\b(?:val|var|fun|def|class|object|interface|enum|data|sealed|open|abstract|""" +
                    """override|private|protected|public|internal|import|from|export|default|package|""" +
                    """if|elif|else|when|switch|case|for|while|do|return|yield|pass|break|continue|""" +
                    """throw|try|catch|except|finally|with|lambda|function|const|let|async|await|""" +
                    """true|false|True|False|null|None|undefined|this|self|super|is|in|not|and|or|as|""" +
                    """typealias|companion|init|constructor|by|get|set|field|value|suspend|inline|""" +
                    """infix|operator|tailrec|external|annotation|range|print|echo)\b""",
            ),
            CodeKeyword,
        ),
        TokenPattern(Regex("""[{}()\[\];:.]"""), CodePunctuation),
    )

/**
 * Builds an [AnnotatedString] from [code] with syntax highlighting colours
 * applied via token regexes. Covers keywords, strings, comments, numbers,
 * and punctuation — everything else remains the default light-grey.
 */
internal fun highlightSyntax(
    code: String,
    language: String? = null,
): AnnotatedString =
    buildAnnotatedString {
        val useHashComment = language?.trim()?.lowercase() in HASH_COMMENT_LANGUAGES
        val tokens = if (useHashComment) listOf(HASH_COMMENT_PATTERN) + HIGHLIGHT_TOKENS else HIGHLIGHT_TOKENS
        var lastIndex = 0
        val matches = mutableListOf<Pair<IntRange, Color>>()

        for (pattern in tokens) {
            for (match in pattern.regex.findAll(code)) {
                matches.add(match.range to pattern.color)
            }
        }

        matches.sortBy { it.first.first }
        // Resolve overlaps: later-in-text wins for same-pos, else first-match
        val resolved = mutableListOf<Pair<IntRange, Color>>()
        for (m in matches) {
            if (resolved.isEmpty()) {
                resolved.add(m)
            } else {
                val last = resolved.last()
                if (m.first.first >= last.first.last + 1) {
                    // Non-overlapping — safe add
                    resolved.add(m)
                } else if (m.first.first > last.first.first) {
                    // Overlap, this match starts later — it wins the overlapping portion
                    // Keep the last match's pre-overlap, then replace
                    resolved.removeAt(resolved.lastIndex)
                    // Split: keep text before overlap from last match
                    if (last.first.first < m.first.first) {
                        resolved.add(last.first.first..<m.first.first to last.second)
                    }
                    resolved.add(m)
                    // If last match extends beyond this match, add remainder
                    if (last.first.last > m.first.last) {
                        resolved.add(m.first.last + 1..last.first.last to last.second)
                    }
                }
                // else same start position — first match wins, skip this one
            }
        }

        var pos = 0
        for ((range, color) in resolved) {
            if (range.first > pos) {
                append(code.substring(pos, range.first))
            }
            withStyle(SpanStyle(color = color)) {
                append(code.substring(range.first, range.last + 1))
            }
            pos = range.last + 1
        }
        if (pos < code.length) {
            append(code.substring(pos))
        }
    }

private data class TokenPattern(
    val regex: Regex,
    val color: Color,
)

private const val HIGHLIGHT_CACHE_MAX_ENTRIES = 64
private const val HIGHLIGHT_CACHE_MAX_CODE_CHARS = 200_000

// Small LRU of finished highlights. Chat rows leave the composition when
// scrolled off-screen; without this cache every re-entry would re-run the
// regex pass and briefly flash unhighlighted source. Guarded because artifact
// source highlighting may complete on a background dispatcher.
private val highlightCache =
    object : LinkedHashMap<String, AnnotatedString>(HIGHLIGHT_CACHE_MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AnnotatedString>?): Boolean =
            size > HIGHLIGHT_CACHE_MAX_ENTRIES
    }

private fun cacheKey(
    code: String,
    language: String?,
): String = "${language.orEmpty()}:$code"

private fun cachedHighlight(
    code: String,
    language: String?,
): AnnotatedString? = synchronized(highlightCache) { highlightCache[cacheKey(code, language)] }

private fun storeHighlight(
    code: String,
    language: String?,
    highlighted: AnnotatedString,
) {
    if (code.length > HIGHLIGHT_CACHE_MAX_CODE_CHARS) return
    synchronized(highlightCache) { highlightCache[cacheKey(code, language)] = highlighted }
}

/**
 * Remembers the syntax-highlighted [AnnotatedString] for [code] across
 * recompositions and chat scrolling. The result is memoized with
 * `remember(code, language)`: a cache hit paints highlighted on the first
 * frame, while a miss starts plain and highlights off the main thread.
 */
@Composable
internal fun rememberHighlightedCode(
    code: String,
    language: String? = null,
): State<AnnotatedString> {
    val cached = remember(code, language) { cachedHighlight(code, language) }
    return produceState(
        initialValue = cached ?: AnnotatedString(code),
        key1 = code,
        key2 = language,
    ) {
        value =
            cached ?: withContext(Dispatchers.Default) {
                highlightSyntax(code, language).also { storeHighlight(code, language, it) }
            }
    }
}
