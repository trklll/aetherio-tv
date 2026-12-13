package com.nuvio.tv.core.streams

import com.nuvio.tv.domain.model.Stream
import java.math.BigDecimal
import java.math.RoundingMode

internal data class StreamSourceCardMetadata(
    val fileName: String,
    val isTorrent: Boolean,
    val seeders: Int?,
    val isPriority: Boolean,
    val sizeBytes: Long?,
    val folderSizeBytes: Long?,
    val indexer: String?,
    val durationSeconds: Long?,
    val languages: List<String>,
    val subtitles: List<String>
) {
    companion object {
        val EMPTY = StreamSourceCardMetadata(
            fileName = "",
            isTorrent = false,
            seeders = null,
            isPriority = false,
            sizeBytes = null,
            folderSizeBytes = null,
            indexer = null,
            durationSeconds = null,
            languages = emptyList(),
            subtitles = emptyList()
        )
    }
}

internal object StreamSourceCardPresentation {
    private val spanishWordRegex =
        Regex("""(?i)(?:^|[^a-z0-9])(es(?:-es|-mx|-419)?|spa|spanish|espanol|español|castellano|latino|latam)(?:[^a-z0-9]|$)""")
    private val spanishAudioRegex =
        Regex("""(?i)(?:audio|dub(?:bed)?|doblaje|idioma)[\s:._-]*(?:es(?:-es|-mx|-419)?|spa|spanish|espanol|español|castellano|latino|latam)|(?:latino|castellano)[\s:._-]*(?:audio|dub(?:bed)?|doblaje)""")
    private val seederCount = "(\\d+(?:[.,]\\d+)?\\s*[kKmM]?)"
    private val seederPatterns = listOf(
        Regex("""(?:👤|🌱)\s*[:=x-]?\s*$seederCount""", RegexOption.IGNORE_CASE),
        Regex("""(?:seeders?|seeds?|semillas?)\s*[:=x-]?\s*$seederCount""", RegexOption.IGNORE_CASE),
        Regex("""$seederCount\s*(?:seeders?|seeds?|semillas?)""", RegexOption.IGNORE_CASE),
        Regex("""\bS\s*[:=]\s*$seederCount""", RegexOption.IGNORE_CASE)
    )
    private val byteSizeRegex =
        Regex("""(?i)(\d+(?:[.,]\d+)?)\s*(tib|tb|gib|gb|mib|mb|kib|kb)\b""")

    fun from(stream: Stream): StreamSourceCardMetadata {
        val parsed = stream.clientResolve?.stream?.raw?.parsed
        val sourceMetadataText = listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.behaviorHints?.filename,
            stream.clientResolve?.filename,
            stream.clientResolve?.torrentName,
            stream.clientResolve?.stream?.raw?.filename,
            stream.clientResolve?.stream?.raw?.torrentName
        ).joinToString(" ")
        val seeders = (stream.seeders ?: stream.behaviorHints?.seeders)
            ?.takeIf { it >= 0 }
            ?: reportedSeeders(sourceMetadataText)
        val isTorrent = !stream.getEffectiveInfoHash().isNullOrBlank() ||
            !stream.torrentMagnetUri().isNullOrBlank() ||
            stream.isTorrent() ||
            stream.sources.orEmpty().any { it.trimStart().startsWith("magnet:", ignoreCase = true) }
        val languages = uniqueValues(stream.languages.orEmpty() + parsed?.languages.orEmpty())
        val subtitles = uniqueValues(stream.subtitles.map { it.lang })
        val priorityText = listOfNotNull(
            stream.name,
            stream.title,
            stream.description,
            stream.behaviorHints?.filename,
            stream.behaviorHints?.audioDelayLanguage,
            parsed?.audio?.joinToString(" "),
            parsed?.languages?.joinToString(" ")
        ).joinToString(" ")
        val subtitleText = stream.subtitles.joinToString(" ") { subtitle ->
            listOf(subtitle.lang, subtitle.url).joinToString(" ")
        }
        val spanishScore = when {
            spanishAudioRegex.containsMatchIn(priorityText) -> 3
            spanishWordRegex.containsMatchIn(subtitleText) -> 2
            spanishWordRegex.containsMatchIn(priorityText) -> 1
            else -> 0
        }
        val priority = spanishScore >= 2 &&
            stream.behaviorHints?.notWebReady != true &&
            (!isTorrent || (seeders ?: 0) >= 10)

        val raw = stream.clientResolve?.stream?.raw
        val detectedByteSizes = extractByteSizes(sourceMetadataText)
        return StreamSourceCardMetadata(
            fileName = firstNonBlank(
                stream.behaviorHints?.filename,
                stream.clientResolve?.filename,
                raw?.filename,
                stream.title,
                stream.name,
                stream.description
            ) ?: "",
            isTorrent = isTorrent,
            seeders = seeders,
            isPriority = priority,
            sizeBytes = positiveOrNull(
                stream.size,
                stream.behaviorHints?.videoSize,
                stream.behaviorHints?.size,
                raw?.size,
                detectedByteSizes.getOrNull(0)
            ),
            folderSizeBytes = positiveOrNull(
                stream.folderSize,
                stream.behaviorHints?.folderSize,
                raw?.folderSize,
                detectedByteSizes.getOrNull(1)
            ),
            indexer = firstNonBlank(
                stream.indexer,
                stream.behaviorHints?.indexer,
                raw?.indexer,
                extractIndexer(sourceMetadataText)
            ),
            durationSeconds = positiveOrNull(
                stream.duration,
                stream.behaviorHints?.duration,
                parsed?.duration
            ) ?: extractDuration(sourceMetadataText),
            languages = languages,
            subtitles = subtitles
        )
    }

    private fun reportedSeeders(text: String): Int? {
        for (pattern in seederPatterns) {
            val raw = pattern.find(text)?.groupValues?.getOrNull(1) ?: continue
            parseSeederCount(raw)?.let { return it }
        }
        return null
    }

    private fun parseSeederCount(value: String): Int? {
        val match = Regex("""^(\d+(?:[.,]\d+)?)\s*([kKmM])?$""")
            .matchEntire(value.trim()) ?: return null
        val numericText = match.groupValues[1]
        val suffix = match.groupValues[2].lowercase()
        val parsed = if (suffix.isNotEmpty()) {
            numericText.replace(',', '.').toDoubleOrNull()
                ?.times(if (suffix == "m") 1_000_000.0 else 1_000.0)
        } else {
            val normalized = numericText.replace(Regex("[.,](?=\\d{3}$)"), "")
            normalized.toDoubleOrNull()
        } ?: return null
        return parsed.takeIf { it.isFinite() && it >= 0.0 }?.toInt()
    }

    private fun extractByteSizes(text: String): List<Long> =
        byteSizeRegex.findAll(text).mapNotNull { match ->
            val amount = match.groupValues[1].replace(',', '.').toBigDecimalOrNull() ?: return@mapNotNull null
            val multiplier = when (match.groupValues[2].lowercase()) {
                "tib" -> 1024.0 * 1024 * 1024 * 1024
                "tb" -> 1e12
                "gib" -> 1024.0 * 1024 * 1024
                "gb" -> 1e9
                "mib" -> 1024.0 * 1024
                "mb" -> 1e6
                "kib" -> 1024.0
                "kb" -> 1e3
                else -> return@mapNotNull null
            }
            runCatching {
                amount.multiply(BigDecimal.valueOf(multiplier))
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
            }.getOrNull()?.takeIf { it > 0L }
        }
            .distinct()
            .toList()

    private fun extractIndexer(text: String): String? =
        Regex("""(?i)(?:source|indexer|📡|⚙️?)\s*:?\s*([^|\n·]+)""")
            .find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf(String::isNotEmpty)

    private fun extractDuration(text: String): Long? {
        val value = Regex("""(?i)(?:duration|⏱️)\s*:?\s*(\d{1,2}:\d{2}(?::\d{2})?|\d+\s*h(?:\s*\d+\s*m)?|\d+\s*m(?:\s*\d+\s*s)?|\d+\s*s|\d+)""")
            .find(text)?.groupValues?.getOrNull(1)?.trim()?.lowercase() ?: return null
        val clock = value.split(':').mapNotNull(String::toLongOrNull)
        if (clock.size == 2) return clock[0] * 60 + clock[1]
        if (clock.size == 3) return clock[0] * 3600 + clock[1] * 60 + clock[2]
        val hours = Regex("""(\d+)\s*h""").find(value)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val minutes = Regex("""(\d+)\s*m""").find(value)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val seconds = Regex("""(\d+)\s*s""").find(value)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val duration = hours * 3600 + minutes * 60 + seconds
        if (duration > 0L) return duration
        return value.toLongOrNull()?.takeIf { it > 0L }
    }

    private fun positiveOrNull(vararg values: Long?): Long? =
        values.firstOrNull { it != null && it > 0L }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    private fun uniqueValues(values: List<String>): List<String> =
        values.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
}
