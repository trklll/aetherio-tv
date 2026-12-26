package com.nuvio.tv.core.player

import com.nuvio.tv.core.build.AppFeaturePolicy
import com.nuvio.tv.core.debrid.DirectDebridStreamFilter
import com.nuvio.tv.data.local.AudioLanguageOption
import com.nuvio.tv.data.local.PlayerSettings
import com.nuvio.tv.data.local.StreamAutoPlayMode
import com.nuvio.tv.data.local.StreamAutoPlaySource
import com.nuvio.tv.data.local.SUBTITLE_LANGUAGE_FORCED
import com.nuvio.tv.domain.model.AddonStreams
import com.nuvio.tv.domain.model.DebridSettings
import com.nuvio.tv.domain.model.DebridStreamQuality
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.StreamDebridCacheState
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import com.nuvio.tv.domain.model.indexOfPluginBingeMatch
import com.nuvio.tv.domain.model.scraperIdFromPluginBingeGroup

object StreamAutoPlaySelector {
    private val combiningMarks = Regex("\\p{Mn}+")

    internal data class NextEpisodePreference(
        val expectedNames: List<String>,
        val nextEpisodeTitle: String? = null,
        val previousStreamLabel: String,
        val videoWidth: Int?,
        val selectedAudioLanguage: String?,
        val bingeGroup: String?,
        val initialAddon: String? = null,
        val selectedSubtitleLanguage: String? = null
    )

    data class PreferredLanguages(
        val audio: List<String>,
        val subtitles: List<String>
    )

    fun resolvePreferredLanguages(
        settings: PlayerSettings,
        contentLanguage: String? = null,
        deviceLanguages: List<String> = listOf(Locale.getDefault().toLanguageTag())
    ): PreferredLanguages {
        val device = deviceLanguages.mapNotNull(::normalizeLanguageCode).distinct()
        val primaryAudio = when (settings.preferredAudioLanguage.trim().lowercase()) {
            AudioLanguageOption.DEFAULT -> emptyList()
            AudioLanguageOption.DEVICE -> device
            AudioLanguageOption.ORIGINAL -> listOfNotNull(normalizeLanguageCode(contentLanguage)).ifEmpty { device }
            else -> listOfNotNull(normalizeLanguageCode(settings.preferredAudioLanguage))
        }
        val audio = (primaryAudio + listOfNotNull(normalizeLanguageCode(settings.secondaryPreferredAudioLanguage)))
            .distinct()

        val preferredSubtitle = normalizeLanguageCode(settings.subtitleStyle.preferredLanguage)
        val subtitlePrimary = if (settings.subtitleStyle.isPreferredLanguageSystemDefault) {
            (device + listOfNotNull(preferredSubtitle)).distinct()
        } else {
            listOfNotNull(preferredSubtitle)
        }
        val subtitles = (subtitlePrimary + listOfNotNull(
            normalizeLanguageCode(settings.subtitleStyle.secondaryPreferredLanguage)
        )).distinct()

        return PreferredLanguages(audio = audio, subtitles = subtitles)
    }

    fun orderAddonStreams(
        streams: List<AddonStreams>,
        installedOrder: List<String>,
        preferredNames: Set<String> = emptySet(),
        preferAnimeAv1: Boolean = false
    ): List<AddonStreams> {
        if (streams.isEmpty()) return streams
        val (spanishAddons, otherAddons) = streams.partition { isSpanishAddon(it.addonName) }
        val (torrentioAddons, regularAddons) = otherAddons.partition(::isTorrentioSource)

        return orderAddonStreamsByExistingRules(
            spanishAddons, installedOrder, preferredNames, preferAnimeAv1
        ) + orderAddonStreamsByExistingRules(
            regularAddons, installedOrder, preferredNames, preferAnimeAv1
        ) + orderAddonStreamsByExistingRules(
            torrentioAddons, installedOrder, preferredNames, preferAnimeAv1
        )
    }

    private fun orderAddonStreamsByExistingRules(
        streams: List<AddonStreams>,
        installedOrder: List<String>,
        preferredNames: Set<String>,
        preferAnimeAv1: Boolean
    ): List<AddonStreams> {
        if (streams.isEmpty()) return streams
        if (preferredNames.isNotEmpty()) {
            val (preferred, rest) = streams.partition { it.addonName in preferredNames }
            val orderedPreferred = if (preferAnimeAv1) {
                preferred.map { group ->
                    group.copy(streams = AnimeSourceOrder.orderStreams(group.streams, group.addonName))
                }
            } else {
                preferred
            }
            return orderedPreferred + orderAddonStreamsByExistingRules(
                rest, installedOrder, emptySet(), preferAnimeAv1
            )
        }

        val addonRankByName = HashMap<String, Int>(installedOrder.size)
        installedOrder.forEachIndexed { index, addonName ->
            if (addonName !in addonRankByName) {
                addonRankByName[addonName] = index
            }
        }

        val sourceOrderedStreams = if (preferAnimeAv1) {
            streams.map { group ->
                group.copy(streams = AnimeSourceOrder.orderStreams(group.streams, group.addonName))
            }
        } else {
            streams
        }
        val animePriorityEntries = if (preferAnimeAv1) {
            sourceOrderedStreams.filter(AnimeSourceOrder::isKnownAnimeSource)
                .sortedBy { group -> AnimeSourceOrder.sourcePriority(group) }
        } else {
            emptyList()
        }
        val otherEntries = if (preferAnimeAv1) {
            sourceOrderedStreams.filterNot(AnimeSourceOrder::isKnownAnimeSource)
        } else {
            streams
        }
        val (directDebridEntries, remainingEntries) = otherEntries.partition {
            it.streams.any { stream -> stream.isDirectDebrid() }
        }
        if (installedOrder.isEmpty()) return animePriorityEntries + directDebridEntries + remainingEntries
        val (addonEntries, pluginEntries) = remainingEntries.partition { it.addonName in addonRankByName }
        val orderedAddons = addonEntries.sortedBy { addonRankByName.getValue(it.addonName) }
        return animePriorityEntries + directDebridEntries + orderedAddons + pluginEntries
    }

    private fun isSpanishAddon(addonName: String): Boolean =
        "espanol" in normalizedSourceName(addonName)

    private fun isTorrentioSource(group: AddonStreams): Boolean =
        sequenceOf(group.addonName)
            .plus(group.streams.asSequence().mapNotNull { it.pluginSourceName })
            .any { "torrentio" in normalizedSourceName(it) }

    private fun normalizedSourceName(value: String): String = Normalizer
        .normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(combiningMarks, "")

    private fun isPlayable(stream: Stream): Boolean {
        // External URL streams (e.g. error pages, web links) are not playable.
        if (stream.isExternal()) return false
        if (stream.serverTarget != null) return true
        // Streams with a direct URL are always playable regardless of debrid cache status.
        if (stream.getStreamUrl() != null) return true
        when (stream.debridCacheStatus?.state) {
            StreamDebridCacheState.CHECKING,
            StreamDebridCacheState.NOT_CACHED,
            StreamDebridCacheState.UNKNOWN -> return false
            StreamDebridCacheState.CACHED,
            null -> Unit
        }
        return stream.isTorrent() ||
            stream.isDirectDebrid() ||
            // A YouTube id is resolved to a playable URL on the device when the stream is played.
            // Builds without in-app YouTube playback open the watch page instead, an external link.
            (AppFeaturePolicy.inAppTrailerPlaybackEnabled && stream.youTubeIdToResolve() != null)
    }

    /**
     * Exact binge group for addons. For a local plugin, the stream whose identity tokens
     * still match after the next episode's own shared words are removed.
     * Only playable streams are considered, matching the autoplay selector.
     */
    fun selectBingeGroupMatch(streams: List<Stream>, targetBingeGroup: String): Stream? {
        if (targetBingeGroup.isBlank()) return null
        val playableStreams = streams.filter { !it.isExternal() && isPlayable(it) }
        if (playableStreams.isEmpty()) return null

        val exact = playableStreams.firstOrNull { it.behaviorHints?.bingeGroup == targetBingeGroup }
        if (exact != null) return exact
        if (scraperIdFromPluginBingeGroup(targetBingeGroup) == null) return null

        val index = indexOfPluginBingeMatch(
            targetBingeGroup,
            playableStreams.map { it.behaviorHints?.bingeGroup }
        )
        return index?.let { playableStreams[it] }
    }

    /**
     * Filename and info-hash binge matches run as soon as a stream arrives, before a
     * torrent's debrid check finishes. Addon groups stay an exact string and are not
     * required to be playable yet. Plugin groups fall back to identity tokens, and
     * that fallback only considers streams that are already playable.
     */
    fun selectEarlyBingeGroupMatch(
        streams: List<Stream>,
        targetBingeGroup: String,
        preferredAudioLanguages: List<String> = emptyList()
    ): Stream? {
        if (targetBingeGroup.isBlank()) return null
        val visible = streams.filter { !it.isExternal() }
            .preferredLanguageFirst(preferredAudioLanguages, emptyList())
        val exact = visible.firstOrNull { it.behaviorHints?.bingeGroup == targetBingeGroup }
        if (exact != null) return exact
        if (scraperIdFromPluginBingeGroup(targetBingeGroup) == null) return null
        return selectBingeGroupMatch(visible, targetBingeGroup)
    }

    fun selectAutoPlayStream(
        streams: List<Stream>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredBingeGroup: String? = null,
        preferBingeGroupInSelection: Boolean = false,
        bingeGroupOnly: Boolean = false,
        preferredAudioLanguages: List<String> = emptyList(),
        preferredSubtitleLanguages: List<String> = emptyList()
    ): Stream? {
        if (streams.isEmpty()) return null

        val targetBingeGroup = preferredBingeGroup?.trim().orEmpty()
        if (preferBingeGroupInSelection && targetBingeGroup.isNotEmpty()) {
            val bingeGroupMatch = selectBingeGroupMatch(
                streams.preferredLanguageFirst(preferredAudioLanguages, preferredSubtitleLanguages),
                targetBingeGroup
            )
            if (bingeGroupMatch != null) return bingeGroupMatch
        }
        if (bingeGroupOnly) return null

        return autoPlayCandidates(streams, mode, regexPattern, source, installedAddonNames, selectedAddons, selectedPlugins)
            .preferredLanguageFirst(preferredAudioLanguages, preferredSubtitleLanguages)
            .firstOrNull()
    }

    private fun autoPlayCandidates(
        streams: List<Stream>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>
    ): List<Stream> {
        if (mode == StreamAutoPlayMode.MANUAL) return emptyList()
        val candidates = allowedStreams(streams, source, installedAddonNames, selectedAddons, selectedPlugins)
        return when (mode) {
            StreamAutoPlayMode.MANUAL -> emptyList()
            StreamAutoPlayMode.FIRST_STREAM -> candidates.filter(::isPlayable)
            StreamAutoPlayMode.REGEX_MATCH -> regexCandidates(candidates, regexPattern)
        }
    }

    private fun allowedStreams(
        streams: List<Stream>,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>
    ): List<Stream> {
        val effectiveSource = if (!AppFeaturePolicy.pluginsEnabled && source == StreamAutoPlaySource.ENABLED_PLUGINS_ONLY) {
            StreamAutoPlaySource.INSTALLED_ADDONS_ONLY
        } else {
            source
        }

        val sourceScopedStreams = when (effectiveSource) {
            StreamAutoPlaySource.ALL_SOURCES -> streams
            StreamAutoPlaySource.INSTALLED_ADDONS_ONLY -> streams.filter { it.serverTarget != null || it.addonName in installedAddonNames }
            StreamAutoPlaySource.ENABLED_PLUGINS_ONLY -> streams.filter { it.addonName !in installedAddonNames }
        }
        return sourceScopedStreams.filter { stream ->
            val isAddonStream = stream.addonName in installedAddonNames
            if (stream.serverTarget != null) {
                true
            } else if (isAddonStream) {
                selectedAddons.isEmpty() || stream.addonName in selectedAddons
            } else {
                selectedPlugins.isEmpty() || stream.addonName in selectedPlugins
            }
        }
    }

    private fun regexCandidates(streams: List<Stream>, regexPattern: String): List<Stream> {
        val pattern = regexPattern.trim()

        // Try to compile the user regex
        val userRegex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }.getOrNull()
        if (userRegex == null) return emptyList()

        // Auto-extract exclusion patterns from negative lookaheads
        val exclusionMatches = Regex("\\(\\?![^)]*?\\(([^)]+)\\)").findAll(pattern)

        val exclusionWords = exclusionMatches
            .flatMap { match -> match.groupValues[1].split("|") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()

        val excludeRegex = if (exclusionWords.isNotEmpty()) {
            Regex("\\b(${exclusionWords.joinToString("|")})\\b", RegexOption.IGNORE_CASE)
        } else null

        return streams.filter { stream ->
            if (!isPlayable(stream)) return@filter false

            val searchableText = buildString {
                append(stream.addonName).append(' ')
                append(stream.name.orEmpty()).append(' ')
                append(stream.title.orEmpty()).append(' ')
                append(stream.description.orEmpty()).append(' ')
                append(stream.getStreamUrl().orEmpty())
                if (stream.isTorrent()) append(' ').append(stream.infoHash.orEmpty())
            }

            // Must match include pattern
            if (!userRegex.containsMatchIn(searchableText)) return@filter false

            // Must NOT match exclusion pattern
            if (excludeRegex != null && excludeRegex.containsMatchIn(searchableText)) {
                return@filter false
            }

            true
        }
    }

    internal fun rankNextEpisodeStreams(
        streams: List<Stream>,
        mode: StreamAutoPlayMode,
        regexPattern: String,
        source: StreamAutoPlaySource,
        installedAddonNames: Set<String>,
        selectedAddons: Set<String>,
        selectedPlugins: Set<String>,
        preferredLanguages: PreferredLanguages,
        preference: NextEpisodePreference,
        bingeGroupOnly: Boolean
    ): List<Stream> {
        val candidates = autoPlayCandidates(streams, mode, regexPattern, source, installedAddonNames, selectedAddons, selectedPlugins)
        val group = preference.bingeGroup.orEmpty()
        val groupMatch = selectBingeGroupMatch(candidates, group)
        val selectedAudio = normalizeKnownLanguage(preference.selectedAudioLanguage)
        val selectedSubtitle = normalizeKnownLanguage(preference.selectedSubtitleLanguage)
        val preferredAudio = selectedAudio ?: preferredLanguages.audio.firstOrNull()
        val subtitleFirst = selectedSubtitle?.substringBefore('-') == "es" &&
            selectedAudio?.substringBefore('-') != "es"
        val targetResolution = DirectDebridStreamFilter.streamResolution(preference.previousStreamLabel).value
            .takeIf { it > 0 } ?: resolutionForWidth(preference.videoWidth)
        val targetQuality = DirectDebridStreamFilter.streamQuality(null, preference.previousStreamLabel)
        val expectedNames = preference.expectedNames.mapTo(mutableSetOf(), ::releaseNameKey)
        val nextTitle = preference.nextEpisodeTitle?.let(::releaseNameKey)?.takeIf { it.length >= 6 }
        val debridSettings = DebridSettings()

        return candidates.mapNotNull { stream ->
            val matchesGroup = group.isNotBlank() &&
                (stream.behaviorHints?.bingeGroup == group || stream == groupMatch)
            if (bingeGroupOnly && !matchesGroup) return@mapNotNull null
            val facts = DirectDebridStreamFilter.facts(stream, debridSettings)
            val declaredAudio = declaredAudioLanguages(stream)
            val audio = declaredAudio.ifEmpty { facts.languages.mapNotNull { normalizeLanguageCode(it.code) } }
            val audioRank = audioContinuityRank(audio, preferredAudio)
            val subtitles = stream.subtitles.mapNotNull { normalizeKnownLanguage(it.lang) }
            val subtitleRank = audioContinuityRank(subtitles, selectedSubtitle)
            if (subtitleFirst && subtitleRank == 3 || !subtitleFirst && selectedAudio != null && audioRank == 3) {
                return@mapNotNull null
            }

            val candidateNames = listOfNotNull(
                stream.behaviorHints?.filename, stream.clientResolve?.stream?.raw?.filename,
                stream.title, stream.name
            )
            val matchesName = candidateNames.any { releaseNameKey(it) in expectedNames }
            if (!subtitleFirst && selectedAudio != null && audioRank == 2 && !matchesName && !matchesGroup) {
                return@mapNotNull null
            }
            val resolution = facts.resolution.value.takeIf { it > 0 }
                ?: DirectDebridStreamFilter.streamResolution(*candidateNames.toTypedArray()).value
            val quality = facts.quality.takeUnless { it == DebridStreamQuality.UNKNOWN }
                ?: DirectDebridStreamFilter.streamQuality(null, candidateNames.joinToString(" "))
            RankedNextEpisodeStream(
                stream = stream,
                primaryLanguageRank = if (subtitleFirst) subtitleRank else audioRank,
                secondaryLanguageRank = if (subtitleFirst) audioRank else subtitleRank,
                initialAddon = stream.addonName.equals(preference.initialAddon, ignoreCase = true),
                transportRank = when {
                    stream.getStreamUrl()?.startsWith("https://", ignoreCase = true) == true -> 0
                    stream.isTorrent() -> 2
                    else -> 1
                },
                languageScore = preferredLanguageScore(stream, preferredLanguages.audio, preferredLanguages.subtitles, audio),
                matchesName = matchesName,
                matchesTitle = nextTitle != null && candidateNames.any { releaseNameKey(it).contains(nextTitle) },
                resolutionDistance = when {
                    targetResolution == 0 -> -resolution
                    resolution == 0 -> Int.MAX_VALUE
                    else -> abs(resolution - targetResolution)
                },
                exceedsResolution = targetResolution > 0 && resolution > targetResolution,
                matchesQuality = targetQuality != DebridStreamQuality.UNKNOWN && quality == targetQuality,
                qualityRank = quality.ordinal,
                matchesGroup = matchesGroup
            )
        }.sortedWith(
            compareBy<RankedNextEpisodeStream> { it.primaryLanguageRank }
                .thenBy { it.secondaryLanguageRank }
                .thenByDescending { it.initialAddon }
                .thenBy { it.transportRank }
                .thenBy { it.languageScore }
                .thenBy { it.resolutionDistance }
                .thenBy { it.exceedsResolution }
                .thenByDescending { it.matchesQuality }
                .thenByDescending { it.matchesName }
                .thenByDescending { it.matchesTitle }
                .thenBy { it.qualityRank }
                .thenByDescending { it.matchesGroup }
        ).map { it.stream }
    }

    private data class RankedNextEpisodeStream(
        val stream: Stream,
        val primaryLanguageRank: Int,
        val secondaryLanguageRank: Int,
        val initialAddon: Boolean,
        val transportRank: Int,
        val languageScore: LanguageScore,
        val matchesName: Boolean,
        val matchesTitle: Boolean,
        val resolutionDistance: Int,
        val exceedsResolution: Boolean,
        val matchesQuality: Boolean,
        val qualityRank: Int,
        val matchesGroup: Boolean
    )

    private val releaseNameSeparators = Regex("[^\\p{L}\\p{N}]+")
    private val videoExtension = Regex("\\.(mkv|mp4|avi|webm|ts|mov)$", RegexOption.IGNORE_CASE)

    private fun releaseNameKey(value: String): String = value.lineSequence().firstOrNull().orEmpty()
        .substringAfterLast('/').substringAfterLast('\\').trim()
        .replace(videoExtension, "").replace(releaseNameSeparators, "").lowercase(Locale.ROOT)

    private fun audioContinuityRank(languages: List<String>, preferred: String?): Int = when {
        preferred == null || preferred in languages -> 0
        languages.any { available ->
            available.substringBefore('-') == preferred.substringBefore('-') &&
                ('-' !in available || '-' !in preferred || !preferred.startsWith("es-"))
        } -> 1
        languages.isEmpty() -> 2
        else -> 3
    }

    private fun resolutionForWidth(width: Int?): Int = when {
        width == null || width <= 0 -> 0
        width >= 3600 -> 2160
        width >= 2400 -> 1440
        width >= 1700 -> 1080
        width >= 1100 -> 720
        else -> 480
    }

    private fun List<Stream>.preferredLanguageFirst(
        preferredAudioLanguages: List<String>,
        preferredSubtitleLanguages: List<String>
    ): List<Stream> {
        if (preferredAudioLanguages.isEmpty() && preferredSubtitleLanguages.isEmpty()) return this
        val audioPreferences = preferredAudioLanguages.mapNotNull(::normalizeLanguageCode)
        val subtitlePreferences = preferredSubtitleLanguages.mapNotNull(::normalizeLanguageCode)
        if (audioPreferences.isEmpty() && subtitlePreferences.isEmpty()) return this

        return map { it to preferredLanguageScore(it, audioPreferences, subtitlePreferences) }
            .sortedWith(compareBy { it.second })
            .map { it.first }
    }

    private data class LanguageScore(
        val matchTier: Int,
        val preferenceIndex: Int,
        val mediaTypeOrder: Int
    ) : Comparable<LanguageScore> {
        override fun compareTo(other: LanguageScore): Int =
            compareValuesBy(this, other, LanguageScore::matchTier, LanguageScore::preferenceIndex, LanguageScore::mediaTypeOrder)
    }

    private fun preferredLanguageScore(
        stream: Stream,
        preferredAudioLanguages: List<String>,
        preferredSubtitleLanguages: List<String>,
        knownAudioLanguages: List<String>? = null
    ): LanguageScore {
        // Structured language metadata may preserve a region (e.g. es-419). The release-name
        // classifier intentionally reduces that to a base language, so only use it when the
        // stream has no usable structured language metadata.
        val audioLanguages = knownAudioLanguages ?: declaredAudioLanguages(stream).ifEmpty {
            DirectDebridStreamFilter.facts(stream, DebridSettings()).languages
                .mapNotNull { normalizeLanguageCode(it.code) }
                .distinct()
        }
        val subtitleLanguages = stream.subtitles.mapNotNull { normalizeLanguageCode(it.lang) }.distinct()
        val scores = buildList {
            addLanguageScores(audioLanguages, preferredAudioLanguages, mediaTypeOrder = 0)
            addLanguageScores(subtitleLanguages, preferredSubtitleLanguages, mediaTypeOrder = 1)
        }
        return scores.minOrNull() ?: LanguageScore(
            matchTier = 2,
            preferenceIndex = Int.MAX_VALUE,
            mediaTypeOrder = Int.MAX_VALUE
        )
    }

    private fun declaredAudioLanguages(stream: Stream): List<String> =
        (stream.languages.orEmpty() + stream.clientResolve?.stream?.raw?.parsed?.languages.orEmpty())
            .mapNotNull(::normalizeKnownLanguage)
            .distinct()

    private fun normalizeKnownLanguage(language: String?): String? =
        normalizeLanguageCode(language)?.takeUnless { it in setOf("und", "mul", "zxx", "unknown") }

    private fun MutableList<LanguageScore>.addLanguageScores(
        availableLanguages: List<String>,
        preferredLanguages: List<String>,
        mediaTypeOrder: Int
    ) {
        if (availableLanguages.isEmpty() || preferredLanguages.isEmpty()) return
        availableLanguages.forEach { available ->
            preferredLanguages.forEachIndexed { index, preferred ->
                val tier = when {
                    available == preferred -> 0
                    available.substringBefore('-') == preferred.substringBefore('-') -> 1
                    else -> null
                }
                if (tier != null) add(LanguageScore(tier, index, mediaTypeOrder))
            }
        }
    }

    private val languageAliases = mapOf(
        "eng" to "en", "english" to "en",
        "spa" to "es", "esp" to "es", "spanish" to "es", "espanol" to "es", "español" to "es", "castellano" to "es",
        "latino" to "es-419", "latam" to "es-419", "la" to "es-419",
        "fre" to "fr", "fra" to "fr", "french" to "fr",
        "ger" to "de", "deu" to "de", "german" to "de", "deutsch" to "de",
        "ita" to "it", "italian" to "it", "italiano" to "it",
        "por" to "pt", "portuguese" to "pt", "portugues" to "pt",
        "pob" to "pt-br", "hin" to "hi", "hindi" to "hi",
        "jpn" to "ja", "japanese" to "ja", "kor" to "ko", "korean" to "ko",
        "chi" to "zh", "zho" to "zh", "chinese" to "zh", "heb" to "he", "hebrew" to "he"
    )
    private val iso3ToIso2 by lazy {
        Locale.getAvailableLocales().mapNotNull { locale ->
            val language = locale.language.takeIf { it.length == 2 } ?: return@mapNotNull null
            val iso3 = runCatching { locale.isO3Language.lowercase() }.getOrNull()
                ?.takeIf { it.length == 3 } ?: return@mapNotNull null
            iso3 to language
        }.toMap()
    }

    private fun normalizeLanguageCode(language: String?): String? {
        val normalized = language?.trim()?.lowercase(Locale.ROOT)
            ?.replace('_', '-')
            ?.takeIf { it.isNotBlank() && it != SUBTITLE_LANGUAGE_FORCED }
            ?: return null
        languageAliases[normalized]?.let { return it }
        val parts = normalized.split('-').filter(String::isNotBlank)
        val rawBase = parts.firstOrNull() ?: return null
        val base = languageAliases[rawBase] ?: iso3ToIso2[rawBase] ?: rawBase
        if (base == "es" && parts.any { it == "419" || it == "la" || it == "latam" }) return "es-419"
        val region = parts.drop(1).firstOrNull { it.length == 2 || it == "419" }
        return if (region == null) base else "$base-$region"
    }
}
