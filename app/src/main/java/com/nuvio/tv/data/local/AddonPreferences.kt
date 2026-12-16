package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class AddonPreferences @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager
) {
    companion object {
        private const val FEATURE = "addon_preferences"
    }

    private fun effectiveProfileId(profileId: Int = profileManager.activeProfileId.value): Int {
        val selected = profileManager.profiles.value.firstOrNull { it.id == profileId }
        return if (selected?.usesPrimaryAddons == true) 1 else profileId
    }

    private fun store(profileId: Int = effectiveProfileId()) =
        factory.get(profileId, FEATURE)

    private val effectiveProfileIdFlow: Flow<Int> = combine(
        profileManager.activeProfileId,
        profileManager.profiles
    ) { activeProfileId, profiles ->
        val activeProfile = profiles.firstOrNull { it.id == activeProfileId }
        if (activeProfile?.usesPrimaryAddons == true) 1 else activeProfileId
    }.distinctUntilChanged()

    private val gson = Gson()
    private val orderedUrlsKey = stringPreferencesKey("installed_addon_urls_ordered")
    private val legacyUrlsKey = stringSetPreferencesKey("installed_addon_urls")
    private val userSetNamesKey = stringPreferencesKey("addon_user_set_names")
    private val addonEnabledStatesKey = stringPreferencesKey("installed_addon_enabled_states")
    private val manifestSuffix = "/manifest.json"

    private fun canonicalizeUrl(url: String): String {
        val trimmed = url.trim().trimEnd('/')
        val queryStart = trimmed.indexOf('?')
        val path = if (queryStart >= 0) trimmed.substring(0, queryStart) else trimmed
        val query = if (queryStart >= 0) trimmed.substring(queryStart) else ""
        val cleanPath = if (path.endsWith(manifestSuffix, ignoreCase = true)) {
            path.dropLast(manifestSuffix.length).trimEnd('/')
        } else {
            path.trimEnd('/')
        }
        return cleanPath + query
    }

    val installedAddonUrls: Flow<List<String>> = effectiveProfileIdFlow.flatMapLatest { pid ->
        factory.get(pid, FEATURE).data
            .onStart { ensureMigrated(pid) }
            .map { preferences ->
                val json = preferences[orderedUrlsKey]
                val configuredUrls = if (json != null) {
                    parseUrlList(json)
                } else {
                    val legacySet = preferences[legacyUrlsKey] ?: getDefaultAddons()
                    legacySet.toList()
                }
                AetherioAddonPolicy.normalizeConfiguredUrls(configuredUrls)
            }
    }

    val addonEnabledStates: Flow<Map<String, Boolean>> = effectiveProfileIdFlow.flatMapLatest { pid ->
        factory.get(pid, FEATURE).data.map { preferences ->
            preferences[addonEnabledStatesKey]
                ?.let(::parseEnabledStateMap)
                .orEmpty()
        }
    }

    suspend fun ensureMigrated() {
        ensureMigrated(effectiveProfileId())
    }

    suspend fun getConfiguredUrlsForProfile(profileId: Int): List<String> {
        val targetProfileId = effectiveProfileId(profileId)
        ensureMigrated(targetProfileId)
        return getCurrentList(store(targetProfileId).data.first())
    }

    /** Returns safe configured addon URLs and their enabled state for an explicit profile. */
    suspend fun getConfiguredAddonStatesForProfile(profileId: Int): Map<String, Boolean> {
        val targetProfileId = effectiveProfileId(profileId)
        ensureMigrated(targetProfileId)
        val preferences = store(targetProfileId).data.first()
        val states = getCurrentEnabledStates(preferences)
        return getCurrentList(preferences).associateWith { url ->
            states[canonicalizeUrl(url)] ?: true
        }
    }

    /** Returns whether a profile's add-on list or enabled state differs from a fresh install. */
    suspend fun hasNonDefaultConfigurationForProfile(profileId: Int): Boolean {
        val targetProfileId = effectiveProfileId(profileId)
        val preferences = store(targetProfileId).data.first()
        val defaults = AetherioAddonPolicy.defaultUrls.map(::canonicalizeUrl)
        if (getCurrentList(preferences).map(::canonicalizeUrl) != defaults) return true
        if (getCurrentEnabledStates(preferences).any { (url, enabled) ->
                !enabled && canonicalizeUrl(url) in defaults
            }
        ) return true
        return preferences[userSetNamesKey]?.let(::parseNameMap).orEmpty().isNotEmpty()
    }

    /** Merges compatible imported URLs without replacing order or explicit local toggles. */
    suspend fun mergeImportedAddons(profileId: Int, imported: Map<String, Boolean>): Int {
        if (imported.isEmpty()) return 0
        val targetProfileId = effectiveProfileId(profileId)
        val targetStore = store(targetProfileId)
        var added = 0
        targetStore.edit { preferences ->
            val current = getCurrentList(preferences)
            val currentKeys = current.mapTo(mutableSetOf(), ::canonicalizeUrl)
            val enabledByCanonicalUrl = imported.entries
                .filter { (url, _) -> AetherioAddonPolicy.isAllowedAddonUrl(url) }
                .associate { (url, enabled) -> canonicalizeUrl(url) to enabled }
            val candidates = AetherioAddonPolicy.normalizeConfiguredUrls(enabledByCanonicalUrl.keys.toList())
            val additions = candidates.filter { canonicalizeUrl(it) !in currentKeys }
            val states = getCurrentEnabledStates(preferences).toMutableMap()
            var statesChanged = false
            candidates.forEach { url ->
                val key = canonicalizeUrl(url)
                if (key !in states) {
                    states[key] = enabledByCanonicalUrl[key] ?: true
                    statesChanged = true
                }
            }

            if (additions.isNotEmpty()) {
                preferences[orderedUrlsKey] = gson.toJson(AetherioAddonPolicy.normalizeConfiguredUrls(current + additions))
                preferences.remove(legacyUrlsKey)
            }
            if (statesChanged) preferences[addonEnabledStatesKey] = gson.toJson(states)
            added = additions.size
        }
        return added
    }

    private suspend fun ensureMigrated(profileId: Int) {
        val ds = store(profileId)
        val prefs = ds.data.first()
        val storedJson = prefs[orderedUrlsKey]
        val configuredUrls = if (storedJson != null) {
            parseUrlList(storedJson)
        } else {
            (prefs[legacyUrlsKey] ?: getDefaultAddons()).toList()
        }
        val normalizedUrls = AetherioAddonPolicy.normalizeConfiguredUrls(configuredUrls)
        if (storedJson == null || normalizedUrls != configuredUrls || prefs[legacyUrlsKey] != null) {
            ds.edit { preferences ->
                preferences[orderedUrlsKey] = gson.toJson(normalizedUrls)
                preferences.remove(legacyUrlsKey)
            }
        }
    }

    suspend fun addAddon(url: String): Boolean {
           val active = profileManager.activeProfile
           if (active != null && !active.isPrimary && active.usesPrimaryAddons) return false
        val normalizedUrl = canonicalizeUrl(url)
        if (!AetherioAddonPolicy.isAllowedAddonUrl(normalizedUrl)) return false
        var changed = false
        store().edit { preferences ->
            val current = getCurrentList(preferences)
            if (current.any { canonicalizeUrl(it).equals(normalizedUrl, ignoreCase = true) }) return@edit
            preferences[orderedUrlsKey] = gson.toJson(current + normalizedUrl)
            val states = getCurrentEnabledStates(preferences).toMutableMap()
            states[normalizedUrl] = true
            preferences[addonEnabledStatesKey] = gson.toJson(states)
            changed = true
        }
        return changed
    }

    suspend fun removeAddon(url: String): Boolean {
           val active = profileManager.activeProfile
           if (active != null && !active.isPrimary && active.usesPrimaryAddons) return false
        var changed = false
        store().edit { preferences ->
            val current = getCurrentList(preferences).toMutableList()
            val normalizedUrl = canonicalizeUrl(url)

            val indexToRemove = current.indexOfFirst {
                canonicalizeUrl(it).equals(normalizedUrl, ignoreCase = true)
            }
            if (indexToRemove != -1) {
                current.removeAt(indexToRemove)
            }
            if (indexToRemove == -1) return@edit
            preferences[orderedUrlsKey] = gson.toJson(current)
            val states = getCurrentEnabledStates(preferences).toMutableMap()
            states.remove(normalizedUrl)
            preferences[addonEnabledStatesKey] = gson.toJson(states)
            changed = true
        }
        return changed
    }

    suspend fun setAddonOrder(urls: List<String>): Boolean {
            val active = profileManager.activeProfile
            if (active != null && !active.isPrimary && active.usesPrimaryAddons) return false
        var changed = false
        store().edit { preferences ->
            val orderedUrls = AetherioAddonPolicy.normalizeConfiguredUrls(urls)
            val currentUrls = getCurrentList(preferences).map(::canonicalizeUrl)
            if (orderedUrls == currentUrls) return@edit
            preferences[orderedUrlsKey] = gson.toJson(orderedUrls)
            val currentStates = getCurrentEnabledStates(preferences)
            preferences[addonEnabledStatesKey] = gson.toJson(
                orderedUrls.associateWith { url -> currentStates[url] ?: true }
            )
            changed = true
        }
        return changed
    }

    suspend fun setAddonEnabled(url: String, enabled: Boolean): Boolean {
        val active = profileManager.activeProfile
        if (active != null && !active.isPrimary && active.usesPrimaryAddons) return false
        val normalizedUrl = canonicalizeUrl(url)
        if (!AetherioAddonPolicy.isAllowedAddonUrl(normalizedUrl)) return false
        var changed = false
        store().edit { preferences ->
            val states = getCurrentEnabledStates(preferences).toMutableMap()
            if ((states[normalizedUrl] ?: true) == enabled) return@edit
            states[normalizedUrl] = enabled
            preferences[addonEnabledStatesKey] = gson.toJson(states)
            changed = true
        }
        return changed
    }

    suspend fun setAddonEnabledStates(states: Map<String, Boolean>) {
        val active = profileManager.activeProfile
        if (active != null && !active.isPrimary && active.usesPrimaryAddons) return
        store().edit { preferences ->
            preferences[addonEnabledStatesKey] = gson.toJson(
                states.filterKeys { url -> AetherioAddonPolicy.isAllowedAddonUrl(url) }
                    .mapKeys { (url, _) -> canonicalizeUrl(url) }
            )
        }
    }

    private fun getCurrentList(preferences: Preferences): List<String> {
        val json = preferences[orderedUrlsKey]
        val configuredUrls = if (json != null) {
            parseUrlList(json)
        } else {
            val legacySet = preferences[legacyUrlsKey] ?: getDefaultAddons()
            legacySet.toList()
        }
        return AetherioAddonPolicy.normalizeConfiguredUrls(configuredUrls)
    }

    private fun parseUrlList(json: String): List<String> {
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(json, type) ?: getDefaultAddons().toList()
        } catch (e: Exception) {
            getDefaultAddons().toList()
        }
    }

    val userSetNames: Flow<Map<String, String>> = effectiveProfileIdFlow.flatMapLatest { pid ->
        factory.get(pid, FEATURE).data.map { preferences ->
            val json = preferences[userSetNamesKey]
            if (json != null) parseNameMap(json) else emptyMap()
        }
    }

    suspend fun setUserSetNames(names: Map<String, String>) {
        store().edit { preferences ->
            preferences[userSetNamesKey] = gson.toJson(
                names.filterKeys { url -> AetherioAddonPolicy.isAllowedAddonUrl(url) }
                    .mapKeys { (url, _) -> canonicalizeUrl(url) }
            )
        }
    }

    private fun parseNameMap(json: String): Map<String, String> {
        return try {
            val type = object : TypeToken<Map<String, String>>() {}.type
            val parsed: Map<String, String> = gson.fromJson(json, type) ?: emptyMap()
            parsed.filterKeys { url -> AetherioAddonPolicy.isAllowedAddonUrl(url) }
                .mapKeys { (url, _) -> canonicalizeUrl(url) }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun getCurrentEnabledStates(preferences: Preferences): Map<String, Boolean> {
        val json = preferences[addonEnabledStatesKey] ?: return emptyMap()
        return parseEnabledStateMap(json)
    }

    private fun parseEnabledStateMap(json: String): Map<String, Boolean> {
        return try {
            val type = object : TypeToken<Map<String, Boolean>>() {}.type
            val parsed: Map<String, Boolean> = gson.fromJson(json, type) ?: emptyMap()
            parsed.filterKeys { url -> AetherioAddonPolicy.isAllowedAddonUrl(url) }
                .mapKeys { (url, _) -> canonicalizeUrl(url) }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun getDefaultAddons(): Set<String> = AetherioAddonPolicy.defaultUrls.toSet()
}
