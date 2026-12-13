package com.nuvio.tv.core.streams

import android.content.Context
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamBadge
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

internal data class StreamFormatTechnicalMetadata(
    val resolution: String? = null,
    val videoCodec: String? = null,
    val audioCodec: String? = null,
    val audioChannels: Int? = null,
    val dynamicRange: String? = null,
    val audioProfile: String? = null,
    val bitDepth: String? = null
)

/**
 * Big Picture's built-in format badges, backed by the same manifest and image
 * assets as Aetherio PC.
 */
internal object StreamFormatBadgeCatalog {
    private const val ASSET_PREFIX = "file:///android_asset/stream-tags/"

    @Serializable
    private data class Manifest(val entries: List<ManifestEntry> = emptyList())

    @Serializable
    private data class ManifestEntry(
        val pattern: String = "",
        val file: String? = null,
        val status: String? = null
    )

    private data class BadgeDefinition(
        val id: String,
        val label: String,
        val assetFileName: String,
        val order: Int
    )

    private data class CompiledBadgeRule(val pattern: Regex, val badge: BadgeDefinition)

    private val json = Json { ignoreUnknownKeys = true }

    private val badgeDefinitions = listOf(
        BadgeDefinition("remux-tier-1", "REMUX T1", "remux-tier-1.png", 10),
        BadgeDefinition("remux-tier-2", "REMUX T2", "remux-tier-2.png", 11),
        BadgeDefinition("remux-tier-3", "REMUX T3", "remux-tier-3.png", 12),
        BadgeDefinition("bluray-tier-1", "Blu-ray T1", "bluray-tier-1.png", 20),
        BadgeDefinition("bluray-tier-2", "Blu-ray T2", "bluray-tier-2.png", 21),
        BadgeDefinition("bluray-tier-3", "Blu-ray T3", "bluray-tier-3.png", 22),
        BadgeDefinition("web-scene", "WEB Scene", "web-scene.png", 30),
        BadgeDefinition("web-tier-1", "WEB T1", "web-tier-1.png", 31),
        BadgeDefinition("web-tier-2", "WEB T2", "web-tier-2.png", 32),
        BadgeDefinition("web-tier-3", "WEB T3", "web-tier-3.png", 33),
        BadgeDefinition("anime-web-t1", "Anime WEB T1", "anime-web-t1.png", 40),
        BadgeDefinition("anime-web-t2", "Anime WEB T2", "anime-web-t2.png", 41),
        BadgeDefinition("anime-web-t3", "Anime WEB T3", "anime-web-t3.png", 42),
        BadgeDefinition("anime-web-t4", "Anime WEB T4", "anime-web-t4.png", 43),
        BadgeDefinition("anime-web-t5", "Anime WEB T5", "anime-web-t5.png", 44),
        BadgeDefinition("anime-web-t6", "Anime WEB T6", "anime-web-t6.png", 45),
        BadgeDefinition("resolution-2160p", "2160p", "2160p.png", 100),
        BadgeDefinition("resolution-1080p", "1080p", "1080p.png", 101),
        BadgeDefinition("resolution-720p", "720p", "720p.png", 102),
        BadgeDefinition("imax", "IMAX", "imax.png", 110),
        BadgeDefinition("dolby-vision", "Dolby Vision", "dolby-vision.png", 120),
        BadgeDefinition("hdr10-plus", "HDR10+", "hdr10-plus.png", 121),
        BadgeDefinition("hdr10", "HDR10", "hdr10.png", 122),
        BadgeDefinition("hdr", "HDR", "hdr.png", 123),
        BadgeDefinition("sdr", "SDR", "sdr.png", 124),
        BadgeDefinition("atmos", "Dolby Atmos", "atmos-ddp.png", 200),
        BadgeDefinition("atmos", "Dolby Atmos", "atmos.png", 201),
        BadgeDefinition("truehd", "Dolby TrueHD", "truehd.png", 210),
        BadgeDefinition("dts-x", "DTS:X", "dts-x.png", 220),
        BadgeDefinition("dts-hd-ma", "DTS-HD MA", "dts-hd-ma.png", 221),
        BadgeDefinition("dts-hd", "DTS-HD", "dts-hd.png", 222),
        BadgeDefinition("dts", "DTS", "dts.png", 223),
        BadgeDefinition("dolby-digital-plus", "Dolby Digital Plus", "dolby-digital-plus.png", 230),
        BadgeDefinition("dolby-digital", "Dolby Digital", "dolby-digital.png", 231),
        BadgeDefinition("channels-7.1", "7.1 canales", "audio-7.1.png", 300),
        BadgeDefinition("channels-6.1", "6.1 canales", "audio-6.1.png", 301),
        BadgeDefinition("channels-5.1", "5.1 canales", "audio-5.1.png", 302),
        BadgeDefinition("seadex-release", "SEADEX", "seadex-release.png", 5),
        BadgeDefinition("edition-directors-cut", "DIR CUT", "edition-directors-cut.png", 6),
        BadgeDefinition("edition-extended", "EXTENDED", "edition-extended.png", 7),
        BadgeDefinition("edition-true-hue", "TRUE-HUE", "edition-true-hue.png", 8),
        BadgeDefinition("edition-bw", "B&W", "edition-bw.png", 9),
        BadgeDefinition("gs-crave", "CRAVE", "gs-crave.png", 46),
        BadgeDefinition("s-nflx", "NETFLIX", "s-nflx.png", 47),
        BadgeDefinition("s-amzn", "PRIME", "s-amzn.png", 48),
        BadgeDefinition("s-atvp", "APPLE TV+", "s-atvp.png", 49),
        BadgeDefinition("s-dsnp", "DISNEY+", "s-dsnp.png", 50),
        BadgeDefinition("s-hmax", "MAX", "s-hmax.png", 51),
        BadgeDefinition("s-hulu", "HULU", "s-hulu.png", 52),
        BadgeDefinition("s-pcok", "PEACOCK", "s-pcok.png", 53),
        BadgeDefinition("s-pamp", "PARAMOUNT+", "s-pamp.png", 54),
        BadgeDefinition("s-croll", "CRUNCHYROLL", "s-croll.png", 55),
        BadgeDefinition("web-unranked", "WEB Unranked", "web-unranked.png", 56),
        BadgeDefinition("web-6", "WEB 6", "web-6.png", 57),
        BadgeDefinition("web-5", "WEB 5", "web-5.png", 58),
        BadgeDefinition("web-4", "WEB 4", "web-4.png", 59),
        BadgeDefinition("web-3", "WEB 3", "web-3.png", 60),
        BadgeDefinition("web-2", "WEB 2", "web-2.png", 61),
        BadgeDefinition("web-1", "WEB 1", "web-1.png", 62),
        BadgeDefinition("blu-ray-unranked", "BLU-RAY Unranked", "blu-ray-unranked.png", 63),
        BadgeDefinition("blu-ray-8", "BLU-RAY 8", "blu-ray-8.png", 64),
        BadgeDefinition("blu-ray-7", "BLU-RAY 7", "blu-ray-7.png", 65),
        BadgeDefinition("blu-ray-6", "BLU-RAY 6", "blu-ray-6.png", 66),
        BadgeDefinition("blu-ray-5", "BLU-RAY 5", "blu-ray-5.png", 67),
        BadgeDefinition("blu-ray-4", "BLU-RAY 4", "blu-ray-4.png", 68),
        BadgeDefinition("blu-ray-3", "BLU-RAY 3", "blu-ray-3.png", 69),
        BadgeDefinition("blu-ray-2", "BLU-RAY 2", "blu-ray-2.png", 70),
        BadgeDefinition("blu-ray-1", "BLU-RAY 1", "blu-ray-1.png", 71),
        BadgeDefinition("remux-unranked", "REMUX Unranked", "remux-unranked.png", 72),
        BadgeDefinition("remux-3", "REMUX 3", "remux-3.png", 73),
        BadgeDefinition("remux-2", "REMUX 2", "remux-2.png", 74),
        BadgeDefinition("remux-1", "REMUX 1", "remux-1.png", 75),
        BadgeDefinition("q-br", "Best Remux", "q-br.png", 76),
        BadgeDefinition("q-bb", "Best BluRay", "q-bb.png", 77),
        BadgeDefinition("q-bw", "Best WebDL", "q-bw.png", 78),
        BadgeDefinition("q-gr", "Good Remux", "q-gr.png", 79),
        BadgeDefinition("q-gb", "Good BluRay", "q-gb.png", 80),
        BadgeDefinition("q-gw", "Good WebDL", "q-gw.png", 81),
        BadgeDefinition("q-or", "OK Remux", "q-or.png", 82),
        BadgeDefinition("q-ob", "OK BluRay", "q-ob.png", 83),
        BadgeDefinition("q-ow", "OK WebDL", "q-ow.png", 84),
        BadgeDefinition("grl-hdtv", "HDTV", "grl-hdtv.png", 85),
        BadgeDefinition("q-b", "BluRay", "q-b.png", 86),
        BadgeDefinition("q-w", "WebDL", "q-w.png", 87),
        BadgeDefinition("q-wr", "WebRip", "q-wr.png", 88),
        BadgeDefinition("q-r", "Remux", "q-r.png", 89),
        BadgeDefinition("gr-480p-sd", "480p", "gr-480p-sd.png", 103),
        BadgeDefinition("gv-dvd-rip", "DVD RIP", "gv-dvd-rip.png", 125),
        BadgeDefinition("v-imax-e", "IMAX Enhanced", "v-imax-e.png", 126),
        BadgeDefinition("v-3d", "3D", "v-3d.png", 127),
        BadgeDefinition("a-at-dv", "Atmos+DV", "a-at-dv.png", 128),
        BadgeDefinition("a-th-dv", "TrueHD+DV", "a-th-dv.png", 129),
        BadgeDefinition("a-dp-dv", "DD++DV", "a-dp-dv.png", 130),
        BadgeDefinition("a-dd-dv", "DD+DV", "a-dd-dv.png", 131),
        BadgeDefinition("video-codec-avc", "AVC", "video-codec-avc.png", 140),
        BadgeDefinition("video-codec-hevc", "HEVC", "video-codec-hevc.png", 141),
        BadgeDefinition("bit-depth-8bit", "8-Bit", "bit-depth-8bit.png", 142),
        BadgeDefinition("bit-depth-10bit", "10-Bit", "bit-depth-10bit.png", 143),
        BadgeDefinition("a-aac", "AAC", "a-aac.png", 232),
        BadgeDefinition("a-flac", "FLAC", "a-flac.png", 233),
        BadgeDefinition("a-opus", "OPUS", "a-opus.png", 234),
        BadgeDefinition("a-mp3", "MP3", "a-mp3.png", 235),
        BadgeDefinition("a-pcm", "PCM", "a-pcm.png", 236),
        BadgeDefinition("ch-20", "2.0 canales", "ch-20.png", 303),
        BadgeDefinition("l-en", "Inglés", "l-en.png", 400),
        BadgeDefinition("l-es", "Español", "l-es.png", 401),
        BadgeDefinition("l-fr", "Francés", "l-fr.png", 402),
        BadgeDefinition("l-de", "Alemán", "l-de.png", 403),
        BadgeDefinition("l-it", "Italiano", "l-it.png", 404),
        BadgeDefinition("l-pt-br", "Portugués BR", "l-pt-br.png", 405),
        BadgeDefinition("l-pt-pt", "Portugués", "l-pt-pt.png", 406),
        BadgeDefinition("l-tr", "Turco", "l-tr.png", 407),
        BadgeDefinition("l-pl", "Polaco", "l-pl.png", 408),
        BadgeDefinition("l-uk", "Ucraniano", "l-uk.png", 409),
        BadgeDefinition("l-id", "Indonesio", "l-id.png", 410),
        BadgeDefinition("l-th", "Tailandés", "l-th.png", 411),
        BadgeDefinition("l-vi", "Vietnamita", "l-vi.png", 412),
        BadgeDefinition("l-ja", "Japonés", "l-ja.png", 413),
        BadgeDefinition("l-ko", "Coreano", "l-ko.png", 414),
        BadgeDefinition("l-zh", "Chino", "l-zh.png", 415),
        BadgeDefinition("l-hi", "Hindi", "l-hi.png", 416),
        BadgeDefinition("l-ar", "Árabe", "l-ar.png", 417),
        BadgeDefinition("l-ru", "Ruso", "l-ru.png", 418),
        BadgeDefinition("l-el", "Griego", "l-el.png", 419),
        BadgeDefinition("l-mu", "Multi-Audio", "l-mu.png", 420),
    )

    private val badgeDefinitionsById = badgeDefinitions.distinctBy { it.id }.associateBy { it.id }
    @Volatile private var cachedRules: List<CompiledBadgeRule>? = null

    fun detect(
        context: Context,
        stream: Stream,
        technicalMetadata: StreamFormatTechnicalMetadata? = null
    ): List<StreamBadge> = detectWithRules(stream, technicalMetadata, compiledRules(context))

    fun detectFromText(
        context: Context,
        candidates: List<String?>,
        technicalMetadata: StreamFormatTechnicalMetadata? = null
    ): List<StreamBadge> = detectTextWithRules(
        candidates.filterNotNull().filter(String::isNotBlank).joinToString(" "),
        technicalMetadata,
        compiledRules(context)
    )

    internal fun detectWithManifest(
        stream: Stream,
        technicalMetadata: StreamFormatTechnicalMetadata? = null,
        manifestJson: String
    ): List<StreamBadge> = detectWithRules(stream, technicalMetadata, compileRules(manifestJson))

    internal fun detectTextWithManifest(
        candidates: List<String?>,
        technicalMetadata: StreamFormatTechnicalMetadata? = null,
        manifestJson: String
    ): List<StreamBadge> = detectTextWithRules(
        candidates.filterNotNull().filter(String::isNotBlank).joinToString(" "),
        technicalMetadata,
        compileRules(manifestJson)
    )

    /** The exact source/video badges Aetherio PC places in the Big Picture title row. */
    internal fun bigPictureVideoBadges(badges: List<StreamBadge>): List<StreamBadge> =
        badges.filter { it.imageURL.badgeAssetName() in BIG_PICTURE_VIDEO_BADGE_FILES }

    /** Audio marks for the Audio context-menu header, in Aetherio PC's priority order. */
    internal fun audioHeaderBadges(
        badges: List<StreamBadge>,
        limit: Int = 2
    ): List<StreamBadge> {
        if (limit <= 0) return emptyList()
        val byAsset = badges.filter { it.imageURL.isNotBlank() }
            .groupBy { it.imageURL.badgeAssetName() }
        return AUDIO_HEADER_BADGE_FILE_ORDER
            .flatMap { fileName -> byAsset[fileName].orEmpty() }
            .distinctBy { it.imageURL }
            .take(limit)
    }

    private fun detectWithRules(
        stream: Stream,
        technicalMetadata: StreamFormatTechnicalMetadata?,
        rules: List<CompiledBadgeRule>
    ): List<StreamBadge> = detectTextWithRules(
        streamText(stream),
        technicalMetadata ?: technicalMetadata(stream),
        rules
    )

    private fun detectTextWithRules(
        text: String,
        technicalMetadata: StreamFormatTechnicalMetadata?,
        rules: List<CompiledBadgeRule>
    ): List<StreamBadge> {
        val matched = linkedMapOf<String, BadgeDefinition>()

        rules.forEach { rule ->
            if (rule.pattern.containsMatchIn(text)) {
                matched.putIfAbsent(rule.badge.id, rule.badge)
            }
        }
        technicalMetadata?.let(::metadataBadges).orEmpty().forEach { badge ->
            matched.putIfAbsent(badge.id, badge)
        }

        return matched.values
            .sortedBy { it.order }
            .map { badge ->
                StreamBadge(
                    name = badge.label,
                    imageURL = "$ASSET_PREFIX${badge.assetFileName}"
                )
            }
    }

    private fun compiledRules(context: Context): List<CompiledBadgeRule> {
        cachedRules?.let { return it }
        return synchronized(this) {
            cachedRules?.let { return@synchronized it }
            val manifestText = context.applicationContext.assets
                .open("stream-tags/manifest.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            compileRules(manifestText).also { cachedRules = it }
        }
    }

    private fun compileRules(manifestJson: String): List<CompiledBadgeRule> {
        val entries = json.decodeFromString<Manifest>(manifestJson).entries
        return entries.mapNotNull { entry ->
            if (entry.status == "generated") return@mapNotNull null
            val fileName = entry.file?.removePrefix("./") ?: return@mapNotNull null
            val definition = badgeDefinitions.firstOrNull { it.assetFileName == fileName }
                ?: return@mapNotNull null
            val pattern = compilePattern(entry.pattern) ?: return@mapNotNull null
            CompiledBadgeRule(pattern, definition)
        }
    }

    private fun streamText(stream: Stream): String = buildList {
        addNotNull(stream.name)
        addNotNull(stream.title)
        addNotNull(stream.description)
        addNotNull(stream.behaviorHints?.filename)
        addNotNull(stream.clientResolve?.filename)
        addNotNull(stream.clientResolve?.torrentName)
        addNotNull(stream.clientResolve?.stream?.raw?.filename)
        addNotNull(stream.clientResolve?.stream?.raw?.torrentName)
        val parsed = stream.clientResolve?.stream?.raw?.parsed
        addNotNull(parsed?.rawTitle)
        addNotNull(parsed?.parsedTitle)
        addNotNull(parsed?.resolution)
        addNotNull(parsed?.quality)
        addNotNull(parsed?.codec)
        addNotNull(parsed?.edition)
        addNotNull(parsed?.bitDepth)
        addNotNull(parsed?.audio?.joinToString(" "))
        addNotNull(parsed?.channels?.joinToString(" "))
        addNotNull(parsed?.hdr?.joinToString(" "))
        addNotNull(parsed?.languages?.joinToString(" "))
        addNotNull(parsed?.group)
        addAll(stream.sources.orEmpty())
    }.joinToString(" ")

    private fun technicalMetadata(stream: Stream): StreamFormatTechnicalMetadata {
        val parsed = stream.clientResolve?.stream?.raw?.parsed
        val channelsText = parsed?.channels.orEmpty().joinToString(" ")
        val channelMatch = CHANNEL_LAYOUT_REGEX.find(channelsText)
        val channels = channelMatch?.let { match ->
            val speakers = match.groupValues[1].toIntOrNull() ?: return@let null
            val subwoofer = match.groupValues[2].toIntOrNull() ?: return@let null
            speakers + subwoofer
        } ?: if (STEREO_REGEX.containsMatchIn(channelsText)) 2 else null

        return StreamFormatTechnicalMetadata(
            resolution = parsed?.resolution ?: parsed?.quality ?: stream.quality,
            videoCodec = parsed?.codec,
            audioCodec = parsed?.audio?.joinToString(" "),
            audioChannels = channels,
            dynamicRange = parsed?.hdr?.joinToString(" "),
            bitDepth = parsed?.bitDepth
        )
    }

    private fun metadataBadges(metadata: StreamFormatTechnicalMetadata): List<BadgeDefinition> {
        val result = mutableListOf<BadgeDefinition>()
        fun add(id: String) {
            badgeDefinitionsById[id]?.let(result::add)
        }

        val height = RESOLUTION_REGEX.find(metadata.resolution.orEmpty())
            ?.groupValues?.getOrNull(1)?.toIntOrNull()
        when {
            height != null && height >= 2160 -> add("resolution-2160p")
            height != null && height >= 1080 -> add("resolution-1080p")
            height != null && height >= 720 -> add("resolution-720p")
            height != null && height >= 480 -> add("gr-480p-sd")
        }

        val videoCodec = metadata.videoCodec.orEmpty()
        when {
            HEVC_REGEX.containsMatchIn(videoCodec) -> add("video-codec-hevc")
            AVC_REGEX.containsMatchIn(videoCodec) -> add("video-codec-avc")
        }

        val bitDepth = metadata.bitDepth.orEmpty()
        when {
            TEN_BIT_REGEX.containsMatchIn(bitDepth) -> add("bit-depth-10bit")
            EIGHT_BIT_REGEX.containsMatchIn(bitDepth) -> add("bit-depth-8bit")
        }

        val audioCodec = metadata.audioCodec.orEmpty()
        if (ATMOS_REGEX.containsMatchIn(audioCodec)) add("atmos")
        when {
            DOLBY_DIGITAL_PLUS_REGEX.containsMatchIn(audioCodec) -> add("dolby-digital-plus")
            DOLBY_DIGITAL_REGEX.containsMatchIn(audioCodec) -> add("dolby-digital")
            TRUEHD_REGEX.containsMatchIn(audioCodec) -> add("truehd")
            DTS_X_REGEX.containsMatchIn(audioCodec) -> add("dts-x")
            DTS_HD_MA_REGEX.containsMatchIn(audioCodec) -> add("dts-hd-ma")
            DTS_HD_REGEX.containsMatchIn(audioCodec) -> add("dts-hd")
            DTS_REGEX.containsMatchIn(audioCodec) -> add("dts")
            AAC_REGEX.containsMatchIn(audioCodec) -> add("a-aac")
            FLAC_REGEX.containsMatchIn(audioCodec) -> add("a-flac")
            OPUS_REGEX.containsMatchIn(audioCodec) -> add("a-opus")
            MP3_REGEX.containsMatchIn(audioCodec) -> add("a-mp3")
            PCM_REGEX.containsMatchIn(audioCodec) -> add("a-pcm")
        }

        val dynamicRange = metadata.dynamicRange.orEmpty()
        if (ATMOS_REGEX.containsMatchIn(dynamicRange)) add("atmos")
        if (ATMOS_REGEX.containsMatchIn(metadata.audioProfile.orEmpty())) add("atmos")
        when {
            DOLBY_VISION_REGEX.containsMatchIn(dynamicRange) -> add("dolby-vision")
            HDR10_PLUS_REGEX.containsMatchIn(dynamicRange) -> add("hdr10-plus")
            HDR10_REGEX.containsMatchIn(dynamicRange) -> add("hdr10")
            HDR_REGEX.containsMatchIn(dynamicRange) -> add("hdr")
            SDR_REGEX.containsMatchIn(dynamicRange) -> add("sdr")
        }

        when (metadata.audioChannels) {
            8 -> add("channels-7.1")
            7 -> add("channels-6.1")
            6 -> add("channels-5.1")
            2 -> add("ch-20")
        }
        return result
    }

    private fun compilePattern(pattern: String): Regex? = runCatching {
        var source = pattern.trim()
        var ignoreCase = false

        REGEX_LITERAL.matchEntire(source)?.let { literal ->
            source = literal.groupValues[1]
            ignoreCase = literal.groupValues[2].contains('i', ignoreCase = true)
        }
        if (source.startsWith("(?i)")) {
            source = source.removePrefix("(?i)")
            ignoreCase = true
        }
        if (source.contains("(?i:")) {
            source = source.replace("(?i:", "(?:")
            ignoreCase = true
        }
        if (source.endsWith("/i")) {
            source = source.removeSuffix("/i")
            ignoreCase = true
        }
        source = DOUBLE_ESCAPED_BOUNDARY.replace(source, "\\\\$1")
        if (source.startsWith("^ ")) source = stripExtendedWhitespace(source)

        Regex(source, if (ignoreCase) setOf(RegexOption.IGNORE_CASE) else emptySet())
    }.getOrNull()

    private fun stripExtendedWhitespace(source: String): String {
        val result = StringBuilder(source.length)
        var inCharacterClass = false
        var escaped = false
        source.forEach { character ->
            when {
                escaped -> {
                    result.append(character)
                    escaped = false
                }
                character == '\\' -> {
                    result.append(character)
                    escaped = true
                }
                character == '[' -> {
                    inCharacterClass = true
                    result.append(character)
                }
                character == ']' -> {
                    inCharacterClass = false
                    result.append(character)
                }
                !inCharacterClass && character.isWhitespace() -> Unit
                else -> result.append(character)
            }
        }
        return result.toString()
    }

    private fun MutableList<String>.addNotNull(value: String?) {
        if (!value.isNullOrBlank()) add(value)
    }

    private val REGEX_LITERAL = Regex("""^/([\s\S]+)/([a-z]*)$""", RegexOption.IGNORE_CASE)
    private val DOUBLE_ESCAPED_BOUNDARY = Regex("""\\\\([bd])""")
    private val RESOLUTION_REGEX = Regex("""(?i)(?<!\d)(2160|1440|1080|720|480|360|240)\s*p?(?!\d)""")
    private val CHANNEL_LAYOUT_REGEX = Regex("""(?i)(?<!\d)([1-8])\s*[.]\s*([0-1])(?!\d)""")
    private val STEREO_REGEX = Regex("""(?i)\b(?:stereo|2\s*\.\s*0)\b""")
    private val HEVC_REGEX = Regex("""(?i)\b(?:hevc|h[ ._-]?265|x265)\b""")
    private val AVC_REGEX = Regex("""(?i)\b(?:avc|h[ ._-]?264|x264)\b""")
    private val TEN_BIT_REGEX = Regex("""(?i)hi10p|\b10([\s._-]?bit|b)?\b""")
    private val EIGHT_BIT_REGEX = Regex("""(?i)\b8([\s._-]?bit|b)\b""")
    private val ATMOS_REGEX = Regex("""(?i)\b(?:atmos|joc)\b""")
    private val DOLBY_DIGITAL_PLUS_REGEX = Regex("""(?i)\b(?:e-?ac-?3|ec-3|ddp|dolby digital plus)\b""")
    private val DOLBY_DIGITAL_REGEX = Regex("""(?i)\b(?:ac-?3|ac3|dd|dolby digital)\b""")
    private val TRUEHD_REGEX = Regex("""(?i)\btrue[ ._-]?hd\b""")
    private val DTS_X_REGEX = Regex("""(?i)\bdts[ ._-]?x\b""")
    private val DTS_HD_MA_REGEX = Regex("""(?i)\bdts[ ._-]?hd[ ._-]?ma\b""")
    private val DTS_HD_REGEX = Regex("""(?i)\bdts[ ._-]?hd\b""")
    private val DTS_REGEX = Regex("""(?i)\bdts\b""")
    private val AAC_REGEX = Regex("""(?i)\baac\b""")
    private val FLAC_REGEX = Regex("""(?i)\bflac\b""")
    private val OPUS_REGEX = Regex("""(?i)\bopus\b""")
    private val MP3_REGEX = Regex("""(?i)\bmp3\b""")
    private val PCM_REGEX = Regex("""(?i)\b(?:pcm|lpcm)\b""")
    private val DOLBY_VISION_REGEX = Regex("""(?i)\bdolby[ ._-]?vision|dovi|\bdv\b""")
    private val HDR10_PLUS_REGEX = Regex("""(?i)hdr10[ ._-]?(?:plus|\+)|hdr10p""")
    private val HDR10_REGEX = Regex("""(?i)hdr10""")
    private val HDR_REGEX = Regex("""(?i)\bhdr\b|hlg""")
    private val SDR_REGEX = Regex("""(?i)\bsdr\b""")

    private val BIG_PICTURE_VIDEO_BADGE_FILES = setOf(
        "2160p.png", "1080p.png", "720p.png", "imax.png", "dolby-vision.png",
        "hdr10-plus.png", "hdr10.png", "hdr.png", "sdr.png", "q-b.png", "q-r.png",
        "remux-tier-1.png"
    )

    private val AUDIO_HEADER_BADGE_FILE_ORDER = listOf(
        "atmos-ddp.png", "atmos.png", "dolby-digital-plus.png", "dolby-digital.png",
        "truehd.png", "dts-x.png", "dts-hd-ma.png", "dts-hd.png", "dts.png", "a-flac.png",
        "audio-7.1.png", "audio-6.1.png", "audio-5.1.png", "ch-20.png"
    )
}

private fun String.badgeAssetName(): String = substringAfterLast('/')
