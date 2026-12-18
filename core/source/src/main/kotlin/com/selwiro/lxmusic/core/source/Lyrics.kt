package com.selwiro.lxmusic.core.source

data class LyricLine(
    val timeMs: Long?,
    val text: String,
    val translation: String? = null,
    val romanization: String? = null,
)

data class Lyrics(
    val lines: List<LyricLine> = emptyList(),
    val hasTranslation: Boolean = false,
    val hasRomanization: Boolean = false,
) {
    val hasTimedLines: Boolean
        get() = lines.any { it.timeMs != null }

    companion object {
        val Empty = Lyrics()
    }
}

/**
 * Lenient LRC parser. It accepts metadata tags, multiple timestamps per line,
 * optional millisecond precision, an [offset] tag, and separate translation
 * and romanization tracks. Lines without timestamps are kept as static lyrics.
 */
object LrcParser {
    private val TIMESTAMP = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val METADATA_TAG = Regex(
        """\[(ti|ar|al|by|re|ve|offset|length|kana|language):[^\]]*]""",
        RegexOption.IGNORE_CASE,
    )
    private val OFFSET = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    fun parse(
        primary: String?,
        translation: String? = null,
        romanization: String? = null,
    ): Lyrics {
        val primaryText = normalize(primary) ?: return Lyrics.Empty
        val offset = OFFSET.find(primaryText)
            ?.groupValues
            ?.getOrNull(1)
            ?.toLongOrNull()
            ?: 0L
        val primaryTimed = timedLines(primaryText, offset)
        val primaryStatic = staticLines(primaryText)

        if (primaryTimed.isNotEmpty()) {
            val translationByTime = groupedText(timedLines(normalize(translation), offset))
            val romanizationByTime = groupedText(timedLines(normalize(romanization), offset))
            val lines = primaryTimed.map { line ->
                LyricLine(
                    timeMs = line.timeMs,
                    text = line.text,
                    translation = translationByTime[line.timeMs]?.takeIf { it.isNotBlank() },
                    romanization = romanizationByTime[line.timeMs]?.takeIf { it.isNotBlank() },
                )
            }
            return Lyrics(
                lines = lines,
                hasTranslation = lines.any { !it.translation.isNullOrBlank() },
                hasRomanization = lines.any { !it.romanization.isNullOrBlank() },
            )
        }

        if (primaryStatic.isNotEmpty()) {
            val translationStatic = staticLines(normalize(translation))
            val romanizationStatic = staticLines(normalize(romanization))
            val lines = primaryStatic.mapIndexed { index, line ->
                LyricLine(
                    timeMs = null,
                    text = line.text,
                    translation = translationStatic.getOrNull(index)?.text,
                    romanization = romanizationStatic.getOrNull(index)?.text,
                )
            }
            return Lyrics(
                lines = lines,
                hasTranslation = lines.any { !it.translation.isNullOrBlank() },
                hasRomanization = lines.any { !it.romanization.isNullOrBlank() },
            )
        }
        return Lyrics.Empty
    }

    private fun normalize(raw: String?): String? =
        raw
            ?.replace("\uFEFF", "")
            ?.replace("\r\n", "\n")
            ?.replace('\r', '\n')
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    private fun timedLines(raw: String?, offsetMs: Long): List<RawLine> {
        if (raw == null) return emptyList()
        val result = mutableListOf<RawLine>()
        raw.split('\n').forEach { line ->
            val matches = TIMESTAMP.findAll(line).toList()
            if (matches.none()) return@forEach
            val content = decodeSearchEntities(TIMESTAMP.replace(line, "")).trim()
            if (content.isEmpty()) return@forEach
            for (match in matches) {
                val timeMs = parseTimestamp(match, offsetMs) ?: continue
                result += RawLine(timeMs, content)
            }
        }
        return result.sortedBy { it.timeMs }
    }

    private fun staticLines(raw: String?): List<RawLine> {
        if (raw == null) return emptyList()
        val result = mutableListOf<RawLine>()
        raw.split('\n').forEach { line ->
            val withoutMetadata = METADATA_TAG.replace(line, "").trim()
            if (withoutMetadata.isEmpty()) return@forEach
            if (TIMESTAMP.containsMatchIn(withoutMetadata)) return@forEach
            val content = decodeSearchEntities(withoutMetadata).trim()
            if (content.isNotEmpty()) result += RawLine(null, content)
        }
        return result
    }

    private fun groupedText(raw: List<RawLine>): Map<Long?, String> =
        raw.filter { it.timeMs != null }
            .groupBy { it.timeMs }
            .mapValues { (_, values) ->
                values.map { it.text }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(separator = " / ")
            }

    private fun parseTimestamp(match: MatchResult, offsetMs: Long): Long? {
        val minutes = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return null
        val seconds = match.groupValues.getOrNull(2)?.toLongOrNull() ?: return null
        val fraction = match.groupValues.getOrNull(3).orEmpty()
        val millis = when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLongOrNull()?.times(100L) ?: 0L
            2 -> fraction.toLongOrNull()?.times(10L) ?: 0L
            else -> fraction.take(3).toLongOrNull() ?: 0L
        }
        return ((minutes * 60L + seconds) * 1000L + millis + offsetMs).coerceAtLeast(0L)
    }

    private data class RawLine(
        val timeMs: Long?,
        val text: String,
    )
}
