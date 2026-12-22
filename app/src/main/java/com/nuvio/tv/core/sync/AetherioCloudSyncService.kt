package com.nuvio.tv.core.sync

import android.os.Build
import android.util.Log
import com.nuvio.tv.BuildConfig
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.nuvio.tv.core.profile.ProfileManager
import com.nuvio.tv.data.local.AddonPreferences
import com.nuvio.tv.data.local.AetherioAddonPolicy
import com.nuvio.tv.data.local.LibraryPreferences
import com.nuvio.tv.data.local.ProfileDataStore
import com.nuvio.tv.data.local.WatchProgressPreferences
import com.nuvio.tv.data.local.WatchedItemsPreferences
import com.nuvio.tv.domain.model.PosterShape
import com.nuvio.tv.domain.model.SavedLibraryItem
import com.nuvio.tv.domain.model.UserProfile
import com.nuvio.tv.domain.model.WatchedItem
import com.nuvio.tv.domain.model.WatchProgress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.net.URI
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class AetherioCloudSyncStatus(
    val connected: Boolean,
    val syncing: Boolean,
    val accountId: String? = null,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null
)

/**
 * TV client for the shared Aetherio Cloud Sync v1 contract. It deliberately merges experience data
 * additively, never imports PINs/provider credentials, and binds each local TV profile to at most
 * one Aetherio account.
 */
@Singleton
class AetherioCloudSyncService @Inject internal constructor(
    private val api: AetherioCloudSyncApi,
    private val store: AetherioCloudSyncStore,
    private val profileManager: ProfileManager,
    private val profileDataStore: ProfileDataStore,
    private val libraryPreferences: LibraryPreferences,
    private val watchedItemsPreferences: WatchedItemsPreferences,
    private val watchProgressPreferences: WatchProgressPreferences,
    private val addonPreferences: AddonPreferences
) {
    private val syncMutex = Mutex()
    private val gson = Gson()

    @Volatile
    private var isSyncing = false

    @Volatile
    private var lastError: String? = null

    fun status(): AetherioCloudSyncStatus {
        val session = store.readSession()
        val lastSyncedAt = session?.let { store.accountState(it.accountId).lastSyncedAt }
        return AetherioCloudSyncStatus(
            connected = session != null,
            syncing = isSyncing,
            accountId = session?.accountId,
            lastSyncedAt = lastSyncedAt?.takeIf { it > 0L },
            lastError = lastError
        )
    }

    /** Starts a device pairing; the UI that presents its code/QR is intentionally separate. */
    suspend fun startPairing(): AetherioCloudPairingStart {
        val model = Build.MODEL.trim().takeIf { it.isNotEmpty() } ?: "Android TV"
        val deviceName = "Aetherio TV · $model".take(60)
        val pairing = api.startPairing(deviceName)
        require(pairing.deviceCode.matches(DEVICE_CODE_PATTERN)) { "El servidor devolvió un código de dispositivo no válido." }
        val normalizedUserCode = pairing.userCode.replace("-", "").uppercase(Locale.ROOT)
        val verificationUri = runCatching { URI(pairing.verificationUri) }.getOrNull()
        val apiOrigin = runCatching { URI(BuildConfig.AETHERIO_API_BASE_URL) }.getOrNull()
        val verificationCode = verificationUri?.rawFragment?.replace("-", "")?.uppercase(Locale.ROOT)
        require(
            normalizedUserCode.matches(USER_CODE_PATTERN) &&
                verificationUri != null &&
                apiOrigin != null &&
                verificationUri.scheme == "https" &&
                !verificationUri.host.isNullOrBlank() &&
                verificationUri.host.equals(apiOrigin.host, ignoreCase = true) &&
                verificationUri.port == apiOrigin.port &&
                verificationUri.path == "/sync/approve" &&
                verificationUri.userInfo == null &&
                verificationUri.query == null &&
                verificationCode == normalizedUserCode
        ) {
            "El servidor devolvió datos de emparejamiento no válidos."
        }
        return pairing
    }

    /** Polls once and persists an approved device token using Android Keystore encryption. */
    suspend fun pollPairing(deviceCode: String): AetherioCloudPairingPoll {
        require(deviceCode.matches(DEVICE_CODE_PATTERN)) { "Código de dispositivo no válido." }
        val result = api.pollPairing(deviceCode)
        var approved = false
        if (result.status == "approved") {
            val accountId = result.accountId?.trim().orEmpty()
            val deviceId = result.device?.id?.trim().orEmpty()
            val token = result.sessionToken?.trim().orEmpty()
            require(accountId.isNotEmpty() && accountId.length <= MAX_ACCOUNT_ID_LENGTH) {
                "El servidor no identificó la cuenta Aetherio emparejada."
            }
            require(deviceId.isNotEmpty() && deviceId.length <= MAX_ACCOUNT_ID_LENGTH) {
                "El servidor devolvió un dispositivo no válido."
            }
            require(token.matches(DEVICE_CODE_PATTERN)) { "El servidor devolvió una sesión de dispositivo no válida." }
            syncMutex.withLock {
                store.writeSession(AetherioCloudSession(accountId, deviceId, token))
            }
            lastError = null
            approved = true
        }
        if (approved) syncIfConnected()
        return result
    }

    suspend fun cancelPairing(deviceCode: String) {
        require(deviceCode.matches(DEVICE_CODE_PATTERN)) { "Código de dispositivo no válido." }
        api.cancelPairing(deviceCode)
    }

    /** Wait helper for the future account-linking screen. Cancellation stops polling immediately. */
    suspend fun awaitPairing(
        pairing: AetherioCloudPairingStart,
        onStatus: suspend (AetherioCloudPairingPoll) -> Unit = {}
    ): AetherioCloudPairingPoll {
        val deadline = System.currentTimeMillis() + pairing.expiresIn.coerceAtLeast(1) * 1_000L
        var result: AetherioCloudPairingPoll
        do {
            delay(pairing.pollIntervalSeconds.coerceIn(2, 30) * 1_000L)
            result = pollPairing(pairing.deviceCode)
            onStatus(result)
            if (result.status != "pending") return result
        } while (System.currentTimeMillis() < deadline)
        return result.copy(status = "expired")
    }

    suspend fun disconnect(revokeRemoteDevice: Boolean = true) {
        syncMutex.withLock {
            val session = store.readSession() ?: return
            try {
                if (revokeRemoteDevice) api.revokeCurrentDevice(session)
            } finally {
                store.clearSession()
            }
        }
        lastError = null
    }

    suspend fun deleteLocalProfile(profileId: Int): Boolean = syncMutex.withLock {
        withContext(Dispatchers.IO + NonCancellable) {
            if (!profileManager.deleteProfile(profileId)) return@withContext false
            store.forgetLocalProfile(profileId)
            true
        }
    }

    suspend fun syncNow() {
        val session = store.readSession() ?: throw IllegalStateException("Vincula una cuenta Aetherio antes de sincronizar.")
        runSync(session)
    }

    /** Background-safe entry point; concurrent requests are coalesced instead of queued. */
    suspend fun syncIfConnected(): Boolean {
        val session = store.readSession() ?: return false
        if (!syncMutex.tryLock()) return false
        isSyncing = true
        try {
            performSync(session)
            lastError = null
            return true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            lastError = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo sincronizar la cuenta Aetherio."
            Log.w(TAG, "Cloud sync failed (${error.javaClass.simpleName})")
            return false
        } finally {
            isSyncing = false
            syncMutex.unlock()
        }
    }

    private suspend fun runSync(session: AetherioCloudSession) {
        if (!syncMutex.tryLock()) throw IllegalStateException("Ya hay una sincronización en curso.")
        isSyncing = true
        try {
            performSync(session)
            lastError = null
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            lastError = error.message?.takeIf { it.isNotBlank() } ?: "No se pudo sincronizar la cuenta Aetherio."
            throw error
        } finally {
            isSyncing = false
            syncMutex.unlock()
        }
    }

    private suspend fun performSync(session: AetherioCloudSession) {
        assertCurrentSession(session)
        val remote = readRemoteState(session)
        var profileBindings = resolveProfileBindings(session.accountId, remote)
        mergeRemoteData(session, remote, profileBindings)

        for (conflictRound in 0 until MAX_CONFLICT_ROUNDS) {
            assertCurrentSession(session)
            profileBindings = store.accountState(session.accountId).profiles
            val desired = exportLocalEntities(session.accountId, profileBindings, remote)
            val hasConflicts = uploadDifferences(session, desired, remote)
            if (!hasConflicts) {
                finishProfileBindings(session.accountId, remote)
                store.markSynced(session.accountId, System.currentTimeMillis())
                return
            }
            if (conflictRound == MAX_CONFLICT_ROUNDS - 1) {
                throw IllegalStateException("La nube cambió repetidamente durante la sincronización. Inténtalo de nuevo.")
            }
            profileBindings = resolveProfileBindings(session.accountId, remote)
            mergeRemoteData(session, remote, profileBindings)
        }
    }

    private suspend fun readRemoteState(
        session: AetherioCloudSession
    ): MutableMap<String, AetherioCloudRecord> {
        val records = linkedMapOf<String, AetherioCloudRecord>()
        var pageToken: String? = null
        var snapshotCursor: Long? = null
        var pageCount = 0
        while (true) {
            assertCurrentSession(session)
            val page = api.snapshot(session, pageToken)
            require(page.schemaVersion == CLOUD_SYNC_SCHEMA_VERSION && page.cursor >= 0L) {
                "La instantánea de sincronización no es compatible."
            }
            if (snapshotCursor != null && snapshotCursor != page.cursor) {
                throw IllegalStateException("La instantánea cambió mientras se leía.")
            }
            snapshotCursor = page.cursor
            page.records.forEach { record -> putLatestRecord(records, validateRecord(record)) }
            if (!page.hasMore) break
            pageToken = page.nextPageToken?.takeIf { it.isNotBlank() }
                ?: throw IllegalStateException("Falta la página siguiente de la instantánea.")
            if (++pageCount >= MAX_PAGE_COUNT) throw IllegalStateException("La instantánea tiene demasiadas páginas.")
        }

        var cursor = snapshotCursor ?: 0L
        pageCount = 0
        while (true) {
            assertCurrentSession(session)
            val page = api.changes(session, cursor)
            require(page.schemaVersion == CLOUD_SYNC_SCHEMA_VERSION && page.cursor >= cursor) {
                "El servidor devolvió un cursor de sincronización no válido."
            }
            page.changes.forEach { record -> putLatestRecord(records, validateRecord(record)) }
            if (!page.hasMore) return records
            if (page.cursor <= cursor) throw IllegalStateException("El cursor de sincronización no avanzó.")
            cursor = page.cursor
            if (++pageCount >= MAX_PAGE_COUNT) throw IllegalStateException("Hay demasiados cambios pendientes.")
        }
    }

    private suspend fun resolveProfileBindings(
        accountId: String,
        remote: Map<String, AetherioCloudRecord>
    ): MutableMap<String, AetherioCloudProfileBinding> {
        val persistedProfiles = combine(profileDataStore.profilesList, profileManager.profiles) { persisted, cached ->
            persisted.takeIf { it == cached }
        }.first { it != null }.orEmpty()
        var profiles = persistedProfiles
        store.pruneMissingProfiles(profiles.mapTo(mutableSetOf()) { it.id })
        val remoteProfileRecords = remote.values
            .filter { it.category == CATEGORY_PROFILES && it.profileId == ACCOUNT_SCOPE && !it.deleted && it.payload != null }
            .associateBy(AetherioCloudRecord::entityId)
        val remoteProfileIds = linkedSetOf<String>().apply {
            addAll(remoteProfileRecords.keys)
            remote.values.asSequence()
                .filter { !it.deleted && it.profileId != ACCOUNT_SCOPE && it.category != CATEGORY_PROFILES && it.category != CATEGORY_AVATARS }
                .mapTo(this) { it.profileId }
        }
        val accountState = store.accountState(accountId)
        val hiddenRemoteProfiles = accountState.hiddenRemoteProfiles.orEmpty()
        remoteProfileIds.removeAll(hiddenRemoteProfiles)
        val bindings = accountState.profiles.toMutableMap()
        val profilesById = profiles.associateBy(UserProfile::id)

        bindings.entries.toList().forEach { (remoteId, binding) ->
            val local = profilesById[binding.localProfileId]
            if (local == null || store.ownerOfProfile(binding.localProfileId)?.let { it != accountId } == true
                || !store.claimProfile(accountId, binding.localProfileId)
            ) {
                bindings.remove(remoteId)
                return@forEach
            }
            val remoteProfile = remoteProfileRecords[remoteId]
            val remoteName = remoteProfile?.payload?.string("name")?.takeIf(String::isNotBlank)
            val remoteIsKids = remoteProfile?.payload?.boolean("isKids")
            val applyRemoteName = remoteName != null && remoteName != binding.syncedProfileName &&
                local.name == binding.localProfileName && remoteName != local.name
            val applyRemoteKids = remoteIsKids != null && remoteIsKids != binding.syncedProfileIsKids &&
                local.isKids == binding.localProfileIsKids
            if (applyRemoteName || applyRemoteKids) {
                val updated = local.copy(
                    name = if (applyRemoteName) remoteName!!.take(MAX_PROFILE_NAME_LENGTH) else local.name,
                    isKids = if (applyRemoteKids) remoteIsKids!! else local.isKids
                )
                profileManager.updateProfile(updated)
                profiles = profiles.map { if (it.id == updated.id) updated else it }
                bindings[remoteId] = binding.copy(
                    localProfileName = updated.name,
                    localProfileIsKids = updated.isKids,
                    syncedProfileName = remoteName ?: binding.syncedProfileName,
                    syncedProfileIsKids = remoteIsKids ?: binding.syncedProfileIsKids,
                    syncedProfileUpdatedAt = remoteProfile?.payload?.number("updatedAt")
                        ?: remoteProfile?.updatedAt
                        ?: 0L
                )
            }
        }

        // The shared primary profile ID is meaningful across both clients. It may only bind to TV
        // profile 1 when that local profile is not already owned by another Aetherio account.
        if (PRIMARY_PROFILE_ID in remoteProfileIds && PRIMARY_PROFILE_ID !in bindings) {
            val primary = profiles.firstOrNull { it.id == PRIMARY_LOCAL_PROFILE_ID }
            if (primary != null && store.claimProfile(accountId, primary.id)) {
                val syncedPrimary = withRemoteProfileKids(primary, remoteProfileRecords[PRIMARY_PROFILE_ID])
                profiles = profiles.map { if (it.id == syncedPrimary.id) syncedPrimary else it }
                bindings[PRIMARY_PROFILE_ID] = newBinding(PRIMARY_PROFILE_ID, syncedPrimary, remoteProfileRecords[PRIMARY_PROFILE_ID])
            }
        }

        val usedLocalIds = bindings.values.mapTo(mutableSetOf(), AetherioCloudProfileBinding::localProfileId)
        val eligibleLocalProfiles = profiles.filter { profile ->
            profile.id !in usedLocalIds && store.ownerOfProfile(profile.id).let { it == null || it == accountId }
        }
        val namesByRemoteId = remoteProfileIds.associateWith { remoteId ->
            remoteProfileRecords[remoteId]?.payload?.string("name")?.takeIf(String::isNotBlank)
        }
        val remoteNameCounts = namesByRemoteId.values.filterNotNull()
            .groupingBy { normalizeProfileName(it) }.eachCount()
        for (remoteId in remoteProfileIds) {
            if (remoteId in bindings || remoteId == PRIMARY_PROFILE_ID) continue
            val remoteName = namesByRemoteId[remoteId] ?: continue
            if (remoteNameCounts[normalizeProfileName(remoteName)] != 1) continue
            val matching = eligibleLocalProfiles.singleOrNull { normalizeProfileName(it.name) == normalizeProfileName(remoteName) }
                ?: continue
            if (store.claimProfile(accountId, matching.id)) {
                val syncedMatching = withRemoteProfileKids(matching, remoteProfileRecords[remoteId])
                profiles = profiles.map { if (it.id == syncedMatching.id) syncedMatching else it }
                bindings[remoteId] = newBinding(remoteId, syncedMatching, remoteProfileRecords[remoteId])
                usedLocalIds += matching.id
            }
        }

        // Import unmatched cloud profiles into a free TV slot rather than overwriting local data.
        for (remoteId in remoteProfileIds) {
            if (remoteId in bindings) continue
            val remoteName = namesByRemoteId[remoteId]
                ?: "Perfil de nube ${bindings.size + 1}"
            val created = profileManager.createProfile(
                name = remoteName.take(MAX_PROFILE_NAME_LENGTH),
                avatarColorHex = DEFAULT_PROFILE_COLOR,
                isKids = remoteProfileRecords[remoteId]?.payload?.boolean("isKids") ?: false
            ) ?: continue
            profiles = profiles + created
            if (store.claimProfile(accountId, created.id)) {
                bindings[remoteId] = newBinding(remoteId, created, remoteProfileRecords[remoteId])
                usedLocalIds += created.id
            }
        }

        profiles = profileManager.profiles.first()
        for (profile in profiles) {
            if (profile.id in usedLocalIds) continue
            val owner = store.ownerOfProfile(profile.id)
            if (owner != null && owner != accountId) continue
            val remoteId = if (profile.id == PRIMARY_LOCAL_PROFILE_ID &&
                PRIMARY_PROFILE_ID !in bindings && PRIMARY_PROFILE_ID !in hiddenRemoteProfiles
            ) {
                PRIMARY_PROFILE_ID
            } else {
                UUID.randomUUID().toString()
            }
            if (remoteId in bindings || !store.claimProfile(accountId, profile.id)) continue
            bindings[remoteId] = newBinding(remoteId, profile, remoteProfileRecords[remoteId])
            usedLocalIds += profile.id
        }

        val updatedState = accountState.copy(profiles = bindings)
        store.writeAccountState(accountId, updatedState)
        return bindings
    }

    private suspend fun mergeRemoteData(
        session: AetherioCloudSession,
        remote: Map<String, AetherioCloudRecord>,
        bindings: Map<String, AetherioCloudProfileBinding>
    ) {
        assertCurrentSession(session)
        val profilesById = profileManager.profiles.first().associateBy(UserProfile::id)
        val remoteProfiles = remote.values.filter {
            it.category == CATEGORY_PROFILES && it.profileId == ACCOUNT_SCOPE && !it.deleted && it.payload != null
        }.associateBy(AetherioCloudRecord::entityId)

        remote.values.asSequence()
            .filter { it.category == CATEGORY_AVATARS && !it.deleted && it.payload != null }
            .forEach { record ->
                val binding = bindings[record.profileId] ?: return@forEach
                if (store.ownerOfProfile(binding.localProfileId) != session.accountId) return@forEach
                val profile = profilesById[binding.localProfileId] ?: return@forEach
                val payload = record.payload ?: return@forEach
                val dataUrl = payload.string("dataUrl") ?: return@forEach
                if (!isPortableAvatar(dataUrl)) return@forEach
                // Preserve an existing TV avatar; cloud avatars fill an empty slot only.
                if (profile.avatarId != null || !profile.avatarUrl.isNullOrBlank()) return@forEach
                profileManager.updateProfile(profile.copy(avatarUrl = dataUrl))
            }

        val librariesByProfile = mutableMapOf<Int, MutableList<SavedLibraryItem>>()
        val watchedByProfile = mutableMapOf<Int, MutableList<WatchedItem>>()
        val progressByProfile = mutableMapOf<Int, MutableMap<String, WatchProgress>>()
        val addonsByProfile = mutableMapOf<Int, MutableMap<String, Pair<Long, Boolean>>>()
        for (record in remote.values) {
            if (record.profileId == ACCOUNT_SCOPE || record.deleted || record.payload == null) continue
            if (record.category == CATEGORY_PROFILES || record.category == CATEGORY_AVATARS) continue
            val binding = bindings[record.profileId] ?: continue
            if (store.ownerOfProfile(binding.localProfileId) != session.accountId) continue
            if (binding.localProfileId !in profilesById) continue
            val payload = record.payload
            if (record.category == CATEGORY_ADDONS) {
                val url = payload.string("url")?.let(::normalizeCloudAddonUrl) ?: continue
                val timestamp = payload.number("updatedAt") ?: record.updatedAt
                val profileAddons = addonsByProfile.getOrPut(binding.localProfileId) { mutableMapOf() }
                val current = profileAddons[url]
                if (current == null || timestamp > current.first) {
                    profileAddons[url] = timestamp to (payload.boolean("enabled") ?: true)
                }
                continue
            }
            when (record.category) {
                CATEGORY_LIBRARY -> payload.toLibraryItem()?.let { item ->
                    librariesByProfile.getOrPut(binding.localProfileId) { mutableListOf() }.add(item)
                }
                CATEGORY_WATCHED -> payload.toWatchedItem(record.updatedAt)?.let { item ->
                    watchedByProfile.getOrPut(binding.localProfileId) { mutableListOf() }.add(item)
                }
                CATEGORY_CONTINUE_WATCHING -> {
                    if (payload.boolean("completed") == true) {
                        payload.toWatchedItem(record.updatedAt)?.let { item ->
                            watchedByProfile.getOrPut(binding.localProfileId) { mutableListOf() }.add(item)
                        }
                    } else {
                        payload.toWatchProgress(record.updatedAt)?.let { progress ->
                            val key = localProgressKey(progress)
                            progressByProfile.getOrPut(binding.localProfileId) { mutableMapOf() }[key] = progress
                        }
                    }
                }
            }
        }

        librariesByProfile.forEach { (profileId, items) ->
            libraryPreferences.mergeImportedItems(profileId, items)
        }
        watchedByProfile.forEach { (profileId, items) ->
            watchedItemsPreferences.mergeImportedItems(items, profileId)
        }
        progressByProfile.forEach { (profileId, entries) ->
            watchProgressPreferences.mergeRemoteEntries(
                remoteEntries = entries,
                lastSuccessfulPushMs = 0L,
                profileId = profileId,
                removeMissingRemoteEntries = false
            )
        }
        addonsByProfile.forEach { (profileId, entries) ->
            addonPreferences.mergeImportedAddons(
                profileId = profileId,
                imported = entries.mapValues { (_, value) -> value.second }
            )
        }

        // Keep the profile display name synchronized only when the TV has not renamed it locally.
        remoteProfiles.forEach { (remoteId, record) ->
            val binding = bindings[remoteId] ?: return@forEach
            val remoteName = record.payload?.string("name")?.takeIf(String::isNotBlank) ?: return@forEach
            val profile = profileManager.profiles.first().firstOrNull { it.id == binding.localProfileId }
                ?: return@forEach
            if (profile.name == binding.localProfileName && profile.name != remoteName) {
                profileManager.updateProfile(profile.copy(name = remoteName.take(MAX_PROFILE_NAME_LENGTH)))
            }
        }
    }

    private suspend fun exportLocalEntities(
        accountId: String,
        bindings: Map<String, AetherioCloudProfileBinding>,
        remote: Map<String, AetherioCloudRecord>
    ): List<AetherioCloudEntity> {
        val profiles = profileManager.profiles.first()
        val bindingsByLocalId = bindings.entries.associate { (remoteId, binding) -> binding.localProfileId to remoteId }
        val entities = mutableListOf<AetherioCloudEntity>()
        for (profile in profiles) {
            if (store.ownerOfProfile(profile.id) != accountId) continue
            val remoteId = bindingsByLocalId[profile.id] ?: continue
            val binding = bindings[remoteId] ?: continue
            val remoteProfile = remote[entityKey(ACCOUNT_SCOPE, CATEGORY_PROFILES, remoteId)]
                ?.takeUnless(AetherioCloudRecord::deleted)
            val remotePayload = remoteProfile?.payload
            val remoteUpdatedAt = remotePayload?.number("updatedAt") ?: binding.syncedProfileUpdatedAt
            val localNameChanged = profile.name != binding.localProfileName
            val localKidsChanged = profile.isKids != binding.localProfileIsKids
            val profileUpdatedAt = when {
                localNameChanged || localKidsChanged -> maxOf(System.currentTimeMillis(), remoteUpdatedAt + 1L)
                remoteUpdatedAt > 0L -> remoteUpdatedAt
                binding.syncedProfileUpdatedAt > 0L -> binding.syncedProfileUpdatedAt
                else -> binding.createdAt
            }
            entities += AetherioCloudEntity(
                profileId = ACCOUNT_SCOPE,
                category = CATEGORY_PROFILES,
                entityId = remoteId,
                payload = linkedMapOf(
                    "id" to remoteId,
                    "name" to profile.name.take(MAX_PROFILE_NAME_LENGTH),
                    "isKids" to profile.isKids,
                    "createdAt" to binding.createdAt,
                    "updatedAt" to profileUpdatedAt
                )
            )

            val avatarUrl = profile.avatarUrl
            if (avatarUrl != null && isPortableAvatar(avatarUrl)) {
                entities += AetherioCloudEntity(
                    profileId = remoteId,
                    category = CATEGORY_AVATARS,
                    entityId = AVATAR_ENTITY_ID,
                    payload = linkedMapOf("dataUrl" to avatarUrl, "updatedAt" to profileUpdatedAt)
                )
            }

            val libraryItems = libraryPreferences.getAllItems(profile.id)
            libraryItems.forEach { item ->
                val entityId = cloudMediaRefKey(item.type, item.id) ?: return@forEach
                val payload = item.toCloudLibraryPayload() ?: return@forEach
                entities += AetherioCloudEntity(remoteId, CATEGORY_LIBRARY, entityId, payload)
            }

            watchedItemsPreferences.getAllItems(profile.id).forEach { item ->
                val playback = item.toCloudPlaybackPayload() ?: return@forEach
                entities += AetherioCloudEntity(
                    remoteId,
                    CATEGORY_WATCHED,
                    playback["key"] as String,
                    playback
                )
            }

            watchProgressPreferences.getAllRawEntries(profile.id).values.forEach { progress ->
                val playback = progress.toCloudPlaybackPayload() ?: return@forEach
                entities += AetherioCloudEntity(
                    remoteId,
                    CATEGORY_CONTINUE_WATCHING,
                    playback["key"] as String,
                    playback
                )
            }

            val remoteAddonsByUrl = remote.values.asSequence()
                .filter { it.profileId == remoteId && it.category == CATEGORY_ADDONS && !it.deleted && it.payload != null }
                .mapNotNull { record ->
                    normalizeCloudAddonUrl(record.payload?.string("url") ?: return@mapNotNull null)
                        ?.let { url -> url to record }
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, records) -> records.maxBy(AetherioCloudRecord::revision) }
            addonPreferences.getConfiguredAddonStatesForProfile(profile.id).forEach { (rawUrl, enabled) ->
                val url = normalizeCloudAddonUrl(rawUrl) ?: return@forEach
                val current = remoteAddonsByUrl[url]
                val addonId = current?.entityId ?: "aetherio-tv:$url"
                if (addonId.length > MAX_ENTITY_ID_LENGTH) return@forEach
                val name = current?.payload?.string("name")
                    ?: runCatching { URI(url).host }.getOrNull()
                    ?: "Aetherio Add-on"
                val payload = linkedMapOf<String, Any?>(
                    "id" to addonId,
                    "name" to name.take(MAX_ADDON_NAME_LENGTH),
                    "url" to url,
                    "enabled" to enabled,
                    "scope" to current?.payload?.string("scope")
                        ?.takeIf { it == "global" || it == "profile" }
                        .orEmpty().ifBlank { "profile" }
                )
                current?.payload?.string("version")?.take(MAX_ADDON_VERSION_LENGTH)?.let { payload["version"] = it }
                entities += AetherioCloudEntity(remoteId, CATEGORY_ADDONS, addonId, payload)
            }
        }
        return entities.distinctBy { entityKey(it.profileId, it.category, it.entityId) }
    }

    private suspend fun uploadDifferences(
        session: AetherioCloudSession,
        desired: List<AetherioCloudEntity>,
        remote: MutableMap<String, AetherioCloudRecord>
    ): Boolean {
        val mutations = desired.mapNotNull { entity ->
            val key = entityKey(entity.profileId, entity.category, entity.entityId)
            val current = remote[key]
            val payload = mergeAllowedRemoteFields(entity.category, current?.payload, entity.payload)
            if (current != null && !current.deleted && current.payload?.let(::stableJson) == stableJson(payload)) {
                return@mapNotNull null
            }
            AetherioCloudMutation(
                mutationId = UUID.randomUUID().toString(),
                profileId = entity.profileId,
                category = entity.category,
                entityId = entity.entityId,
                baseRevision = current?.revision ?: 0L,
                deleted = false,
                payload = payload
            )
        }
        if (mutations.isEmpty()) return false

        for (batch in chunkMutations(mutations)) {
            assertCurrentSession(session)
            val result = api.writeChanges(session, batch)
            require(result.schemaVersion == CLOUD_SYNC_SCHEMA_VERSION) {
                "El servidor devolvió una versión de sincronización no compatible."
            }
            if (result.idempotencyConflicts.isNotEmpty()) {
                throw IllegalStateException("El servidor rechazó una mutación repetida de sincronización.")
            }
            val expectedMutationIds = batch.mapTo(mutableSetOf(), AetherioCloudMutation::mutationId)
            val receivedMutationIds = buildList {
                addAll(result.applied.map(AetherioCloudWriteRevision::mutationId))
                addAll(result.duplicates.map(AetherioCloudWriteRevision::mutationId))
                addAll(result.conflicts.map(AetherioCloudConflict::mutationId))
            }
            require(receivedMutationIds.size == batch.size
                && receivedMutationIds.toSet() == expectedMutationIds
                && (result.applied + result.duplicates).all { it.revision > 0L }
            ) {
                "El servidor no confirmó todos los cambios de sincronización."
            }
            val byMutationId = batch.associateBy(AetherioCloudMutation::mutationId)
            (result.applied + result.duplicates).forEach { applied ->
                val mutation = byMutationId[applied.mutationId] ?: return@forEach
                putLatestRecord(
                    remote,
                    AetherioCloudRecord(
                        revision = applied.revision,
                        profileId = mutation.profileId,
                        category = mutation.category,
                        entityId = mutation.entityId,
                        schemaVersion = CLOUD_SYNC_SCHEMA_VERSION,
                        payload = mutation.payload,
                        deleted = false,
                        updatedAt = System.currentTimeMillis(),
                        deviceId = session.deviceId
                    )
                )
            }
            result.conflicts.forEach { conflict ->
                val mutation = byMutationId[conflict.mutationId] ?: return@forEach
                val key = entityKey(mutation.profileId, mutation.category, mutation.entityId)
                val current = conflict.current?.let(::validateRecord)
                if (current == null) remote.remove(key) else putLatestRecord(remote, current)
            }
            if (result.conflicts.isNotEmpty()) return true
        }
        return false
    }

    private fun chunkMutations(mutations: List<AetherioCloudMutation>): List<List<AetherioCloudMutation>> {
        if (mutations.isEmpty()) return emptyList()
        val envelopeBytes = gson.toJson(mapOf("schemaVersion" to CLOUD_SYNC_SCHEMA_VERSION, "mutations" to emptyList<Any>()))
            .toByteArray(Charsets.UTF_8).size
        val batches = mutableListOf<List<AetherioCloudMutation>>()
        var batch = mutableListOf<AetherioCloudMutation>()
        var batchBytes = envelopeBytes
        for (mutation in mutations) {
            val encodedBytes = gson.toJson(mutation).toByteArray(Charsets.UTF_8).size + 1
            require(encodedBytes + envelopeBytes <= MAX_MUTATION_REQUEST_BYTES) {
                "Una entidad supera el tamaño máximo de sincronización."
            }
            if (batch.isNotEmpty() && (batch.size >= MAX_MUTATIONS_PER_REQUEST
                    || batchBytes + encodedBytes > MAX_MUTATION_REQUEST_BYTES)
            ) {
                batches += batch
                batch = mutableListOf()
                batchBytes = envelopeBytes
            }
            batch += mutation
            batchBytes += encodedBytes
        }
        if (batch.isNotEmpty()) batches += batch
        return batches
    }

    private suspend fun finishProfileBindings(
        accountId: String,
        remote: Map<String, AetherioCloudRecord>
    ) {
        val profiles = profileManager.profiles.first().associateBy(UserProfile::id)
        val accountState = store.accountState(accountId)
        val bindings = accountState.profiles.mapValues { (remoteId, binding) ->
            val local = profiles[binding.localProfileId]
            val record = remote[entityKey(ACCOUNT_SCOPE, CATEGORY_PROFILES, remoteId)]
                ?.takeUnless(AetherioCloudRecord::deleted)
            val remoteName = record?.payload?.string("name") ?: binding.syncedProfileName
            val remoteUpdatedAt = record?.payload?.number("updatedAt") ?: binding.syncedProfileUpdatedAt
            if (local == null) binding else binding.copy(
                localProfileName = local.name,
                localProfileIsKids = local.isKids,
                syncedProfileName = remoteName,
                syncedProfileIsKids = record?.payload?.boolean("isKids") ?: binding.syncedProfileIsKids,
                syncedProfileUpdatedAt = remoteUpdatedAt
            )
        }.toMutableMap()
        store.writeAccountState(accountId, accountState.copy(profiles = bindings))
    }

    private fun newBinding(
        remoteId: String,
        profile: UserProfile,
        remoteRecord: AetherioCloudRecord?
    ): AetherioCloudProfileBinding {
        val remoteName = remoteRecord?.payload?.string("name").orEmpty()
        val remoteUpdatedAt = remoteRecord?.payload?.number("updatedAt") ?: 0L
        return AetherioCloudProfileBinding(
            localProfileId = profile.id,
            localProfileName = profile.name,
            localProfileIsKids = profile.isKids,
            syncedProfileName = remoteName,
            syncedProfileIsKids = remoteRecord?.payload?.boolean("isKids") ?: profile.isKids,
            syncedProfileUpdatedAt = remoteUpdatedAt,
            createdAt = remoteRecord?.payload?.number("createdAt")
                ?: if (remoteId == PRIMARY_PROFILE_ID) 0L else System.currentTimeMillis()
        )
    }

    private suspend fun withRemoteProfileKids(
        profile: UserProfile,
        remoteRecord: AetherioCloudRecord?
    ): UserProfile {
        val remoteIsKids = remoteRecord?.payload?.boolean("isKids") ?: return profile
        if (profile.isKids == remoteIsKids) return profile
        val updated = profile.copy(isKids = remoteIsKids)
        profileManager.updateProfile(updated)
        return updated
    }

    private fun validateRecord(record: AetherioCloudRecord): AetherioCloudRecord {
        require(record.schemaVersion == CLOUD_SYNC_SCHEMA_VERSION && record.revision > 0L) {
            "El servidor devolvió un registro de sincronización no válido."
        }
        require(record.profileId.isNotBlank() && record.profileId.length <= MAX_PROFILE_ID_LENGTH) {
            "El servidor devolvió un perfil de sincronización no válido."
        }
        require(record.category in CLOUD_SYNC_CATEGORIES && record.entityId.isNotBlank()
            && record.entityId.length <= MAX_ENTITY_ID_LENGTH
        ) { "El servidor devolvió una entidad de sincronización no válida." }
        require(record.deleted || record.payload != null) {
            "El servidor devolvió un registro sin contenido."
        }
        return record
    }

    private fun putLatestRecord(
        records: MutableMap<String, AetherioCloudRecord>,
        record: AetherioCloudRecord
    ) {
        val key = entityKey(record.profileId, record.category, record.entityId)
        if (records[key]?.revision?.let { it >= record.revision } != true) records[key] = record
    }

    private fun assertCurrentSession(expected: AetherioCloudSession) {
        val current = store.readSession()
        check(current != null && current.accountId == expected.accountId && current.deviceId == expected.deviceId
            && current.sessionToken == expected.sessionToken
        ) { "La cuenta Aetherio vinculada cambió durante la sincronización." }
    }

    private fun entityKey(profileId: String, category: String, entityId: String): String =
        gson.toJson(listOf(profileId, category, entityId))

    private data class AetherioCloudEntity(
        val profileId: String,
        val category: String,
        val entityId: String,
        val payload: Map<String, Any?>
    )

    private companion object {
        const val TAG = "AetherioCloudSync"
        const val CLOUD_SYNC_SCHEMA_VERSION = 1
        const val ACCOUNT_SCOPE = "\$account"
        const val PRIMARY_PROFILE_ID = "__primary__"
        const val PRIMARY_LOCAL_PROFILE_ID = 1
        const val AVATAR_ENTITY_ID = "avatar"
        const val CATEGORY_PROFILES = "profiles"
        const val CATEGORY_AVATARS = "avatars"
        const val CATEGORY_ADDONS = "addons"
        const val CATEGORY_LIBRARY = "library"
        const val CATEGORY_WATCHED = "watched"
        const val CATEGORY_CONTINUE_WATCHING = "continue_watching"
        const val DEFAULT_PROFILE_COLOR = "#1E88E5"
        const val MAX_PROFILE_NAME_LENGTH = 48
        const val MAX_PROFILE_ID_LENGTH = 128
        const val MAX_ENTITY_ID_LENGTH = 256
        const val MAX_ACCOUNT_ID_LENGTH = 128
        const val MAX_ADDON_NAME_LENGTH = 160
        const val MAX_ADDON_VERSION_LENGTH = 40
        const val MAX_MUTATIONS_PER_REQUEST = 20
        const val MAX_MUTATION_REQUEST_BYTES = 900 * 1024
        const val MAX_PAGE_COUNT = 1_000
        const val MAX_CONFLICT_ROUNDS = 5
        val DEVICE_CODE_PATTERN = Regex("^[A-Za-z0-9_-]{43}$")
        val USER_CODE_PATTERN = Regex("^[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}$")
        val SENSITIVE_URL_PATTERN = Regex(
            "(?i)(token|secret|password|passwd|credential|authorization|auth|api[_-]?key|client[_-]?secret|access[_-]?key|signature|jwt|bearer)"
        )
        val JWT_PATTERN = Regex("eyJ[A-Za-z0-9_-]{16,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")
        val CLOUD_SYNC_CATEGORIES = setOf(
            CATEGORY_PROFILES,
            CATEGORY_AVATARS,
            CATEGORY_ADDONS,
            CATEGORY_WATCHED,
            CATEGORY_LIBRARY,
            CATEGORY_CONTINUE_WATCHING
        )
    }
}

private fun Map<String, Any?>.string(key: String): String? = (this[key] as? String)?.takeIf(String::isNotBlank)

private fun Map<String, Any?>.number(key: String): Long? {
    val value = this[key] as? Number ?: return null
    val long = value.toLong()
    return long.takeIf { value.toDouble().isFinite() && value.toDouble() == long.toDouble() && it >= 0L }
}

private fun Map<String, Any?>.decimal(key: String): Double? = (this[key] as? Number)
    ?.toDouble()
    ?.takeIf { it.isFinite() }

private fun Map<String, Any?>.boolean(key: String): Boolean? = this[key] as? Boolean

private fun Map<String, Any?>.int(key: String): Int? = number(key)?.takeIf { it <= Int.MAX_VALUE }?.toInt()

private fun Map<String, Any?>.stringList(key: String, limit: Int): List<String> =
    (this[key] as? List<*>)
        ?.filterIsInstance<String>()
        ?.map(String::trim)
        ?.filter(String::isNotEmpty)
        ?.take(limit)
        .orEmpty()

private fun Map<String, Any?>.toLibraryItem(): SavedLibraryItem? {
    val id = string("id")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    val type = cloudType(string("type") ?: return null) ?: return null
    val name = string("name")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    val addedAt = number("addedAt") ?: 0L
    val year = number("year")?.takeIf { it in 1800L..3000L }?.toString()
    return SavedLibraryItem(
        id = id,
        type = type,
        name = name,
        poster = string("poster")?.takeIf(::isSafePublicUrl),
        posterShape = PosterShape.fromString(string("posterShape")),
        background = string("background")?.takeIf(::isSafePublicUrl),
        description = string("description")?.take(MAX_DESCRIPTION_LENGTH),
        releaseInfo = year,
        imdbRating = string("imdbRating")?.toFloatOrNull()?.takeIf(Float::isFinite),
        genres = stringList("genres", MAX_GENRES),
        addonBaseUrl = null,
        logo = string("logo")?.takeIf(::isSafePublicUrl),
        addedAt = addedAt
    )
}

private fun Map<String, Any?>.toWatchedItem(recordUpdatedAt: Long): WatchedItem? {
    val id = string("id")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    val type = cloudType(string("type") ?: return null) ?: return null
    val title = string("name")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    return WatchedItem(
        contentId = id,
        contentType = type,
        title = title,
        season = int("season"),
        episode = int("episode"),
        watchedAt = number("updatedAt") ?: recordUpdatedAt,
        poster = string("poster")?.takeIf(::isSafePublicUrl)
    )
}

private fun Map<String, Any?>.toWatchProgress(recordUpdatedAt: Long): WatchProgress? {
    val id = string("id")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    val type = cloudType(string("type") ?: return null) ?: return null
    val name = string("name")?.take(MAX_MEDIA_TEXT_LENGTH) ?: return null
    val position = secondsToMillis(this["currentTime"]) ?: 0L
    val duration = secondsToMillis(this["duration"]) ?: 0L
    return WatchProgress(
        contentId = id,
        contentType = type,
        name = name,
        poster = string("poster")?.takeIf(::isSafePublicUrl),
        backdrop = string("background")?.takeIf(::isSafePublicUrl),
        logo = string("logo")?.takeIf(::isSafePublicUrl),
        // Cloud `key` is a deduplication key, not the provider's episode/video ID.
        videoId = string("videoId") ?: id,
        season = int("season"),
        episode = int("episode"),
        episodeTitle = string("episodeName")?.take(MAX_MEDIA_TEXT_LENGTH),
        position = position,
        duration = duration,
        lastWatched = number("updatedAt") ?: recordUpdatedAt,
        progressPercent = decimal("remoteProgressPercent")?.toFloat()?.takeIf(Float::isFinite),
        source = WatchProgress.SOURCE_LOCAL
    )
}

private fun SavedLibraryItem.toCloudLibraryPayload(): Map<String, Any?>? {
    val normalizedType = cloudType(type) ?: return null
    val identity = cloudMediaRefKey(type, id) ?: return null
    if (identity.length > 256 || id.isBlank() || name.isBlank()) return null
    val payload = linkedMapOf<String, Any?>(
        "id" to id.take(MAX_MEDIA_TEXT_LENGTH),
        "type" to normalizedType,
        "name" to name.take(MAX_MEDIA_TEXT_LENGTH),
        "addedAt" to addedAt.coerceAtLeast(0L)
    )
    description?.takeIf(String::isNotBlank)?.let { payload["description"] = it.take(MAX_DESCRIPTION_LENGTH) }
    imdbRating?.takeIf(Float::isFinite)?.let { payload["imdbRating"] = it.toString() }
    releaseInfo?.toIntOrNull()?.takeIf { it in 1800..3000 }?.let { payload["year"] = it }
    safeArtwork(poster)?.let { payload["poster"] = it }
    safeArtwork(background)?.let { payload["background"] = it }
    safeArtwork(logo)?.let { payload["logo"] = it }
    if (genres.isNotEmpty()) payload["genres"] = genres.map { it.take(80) }.take(MAX_GENRES)
    return payload
}

private fun WatchedItem.toCloudPlaybackPayload(): Map<String, Any?>? {
    val playback = cloudPlaybackIdentity(contentType, contentId, season, episode) ?: return null
    if (title.isBlank()) return null
    val payload = linkedMapOf<String, Any?>(
        "key" to playback.first,
        "mediaKey" to playback.second,
        "id" to contentId.take(MAX_MEDIA_TEXT_LENGTH),
        "type" to cloudType(contentType),
        "name" to title.take(MAX_MEDIA_TEXT_LENGTH),
        "updatedAt" to watchedAt.coerceAtLeast(0L),
        "completed" to true,
        "currentTime" to 0.0,
        "duration" to 0.0
    )
    season?.takeIf { it >= 0 }?.let { payload["season"] = it }
    episode?.takeIf { it >= 0 }?.let { payload["episode"] = it }
    safeArtwork(poster)?.let { payload["poster"] = it }
    return payload
}

private fun WatchProgress.toCloudPlaybackPayload(): Map<String, Any?>? {
    val playback = cloudPlaybackIdentity(contentType, contentId, season, episode) ?: return null
    if (name.isBlank()) return null
    val payload = linkedMapOf<String, Any?>(
        "key" to playback.first,
        "mediaKey" to playback.second,
        "id" to contentId.take(MAX_MEDIA_TEXT_LENGTH),
        "type" to cloudType(contentType),
        "name" to name.take(MAX_MEDIA_TEXT_LENGTH),
        // PC stores playback positions in seconds; TV WatchProgress stores milliseconds.
        "currentTime" to (position.coerceAtLeast(0L) / 1_000.0),
        "duration" to (duration.coerceAtLeast(0L) / 1_000.0),
        "updatedAt" to lastWatched.coerceAtLeast(0L),
        "completed" to isCompleted()
    )
    season?.takeIf { it >= 0 }?.let { payload["season"] = it }
    episode?.takeIf { it >= 0 }?.let { payload["episode"] = it }
    episodeTitle?.takeIf(String::isNotBlank)?.let { payload["episodeName"] = it.take(MAX_MEDIA_TEXT_LENGTH) }
    progressPercent?.takeIf { it.isFinite() && it >= 0f }?.let { payload["remoteProgressPercent"] = it.coerceAtMost(100f) }
    safeArtwork(poster)?.let { payload["poster"] = it }
    safeArtwork(backdrop)?.let { payload["background"] = it }
    safeArtwork(logo)?.let { payload["logo"] = it }
    return payload
}

private fun localProgressKey(progress: WatchProgress): String = if (progress.season != null && progress.episode != null) {
    "${progress.contentId}_s${progress.season}e${progress.episode}"
} else {
    progress.contentId
}

private fun cloudPlaybackIdentity(
    rawType: String,
    id: String,
    season: Int?,
    episode: Int?
): Pair<String, String>? {
    val type = cloudType(rawType) ?: return null
    val cleanId = id.trim()
    if (cleanId.isEmpty() || cleanId.length > MAX_MEDIA_TEXT_LENGTH) return null
    val mediaKey = "$type:$cleanId"
    // Match buildContinueWatchingKey on PC: movies use the media key directly, while
    // episodes and series-level entries append season/episode. TV's DataStore key is
    // different and is derived separately when remote progress is imported.
    val key = if (type == "movie") mediaKey else {
        "$mediaKey:${season?.coerceAtLeast(0) ?: 0}:${episode?.coerceAtLeast(0) ?: 0}"
    }
    return key.takeIf { it.length <= 256 }?.let { it to mediaKey }
}

private fun cloudMediaRefKey(rawType: String, rawId: String): String? {
    val originalType = rawType
    val originalId = rawId
    val kind = when (rawType.trim().lowercase(Locale.ROOT)) {
        "movie" -> "movie"
        "tv", "show", "series" -> "series"
        "anime" -> "anime"
        else -> return null
    }
    if (originalId.trim().isEmpty()) return null
    val prefixMatch = Regex("^([a-z][a-z0-9_-]*):(.*)$", RegexOption.IGNORE_CASE).matchEntire(originalId)
    val prefix = prefixMatch?.groupValues?.get(1)?.lowercase(Locale.ROOT)
    val namespace: String
    val normalizedId: String
    if (prefixMatch != null && prefix != null && prefix in KNOWN_MEDIA_ID_PREFIXES) {
        namespace = prefix
        val providerId = prefixMatch.groupValues[2].trim()
        if (providerId.isBlank()) return null
        if (prefix == "imdb" && !IMDB_ID_PATTERN.matches(providerId)) return null
        if (prefix in NUMERIC_MEDIA_ID_PREFIXES && !POSITIVE_INT_PATTERN.matches(providerId)) return null
        normalizedId = if (prefix == "imdb") providerId.lowercase(Locale.ROOT) else providerId
    } else if (prefixMatch == null && IMDB_ID_PATTERN.matches(originalId)) {
        namespace = "imdb"
        normalizedId = originalId.lowercase(Locale.ROOT)
    } else {
        namespace = "legacy"
        normalizedId = jsonArrayString(originalType, originalId)
    }
    return jsonArrayString(kind, namespace, "", normalizedId)
}

private fun cloudType(value: String): String? = when (value.trim().lowercase(Locale.ROOT)) {
    "movie" -> "movie"
    "tv", "show", "series" -> "series"
    "anime" -> "anime"
    else -> null
}

private val mediaIdentityGson = GsonBuilder().disableHtmlEscaping().create()

private fun jsonArrayString(vararg values: String): String = mediaIdentityGson.toJson(values)

private fun mergeAllowedRemoteFields(
    category: String,
    remotePayload: Map<String, Any?>?,
    localPayload: Map<String, Any?>
): Map<String, Any?> {
    val allowed = when (category) {
        "profiles" -> setOf("id", "name", "createdAt", "updatedAt")
        "avatars" -> setOf("dataUrl", "updatedAt")
        "library" -> setOf(
            "id", "type", "name", "description", "imdbRating", "addedAt", "libraryStatus", "year",
            "poster", "originalPoster", "background", "logo", "genres", "genreIds"
        )
        "watched", "continue_watching" -> setOf(
            "key", "mediaKey", "id", "type", "name", "episodeName", "currentTime", "duration", "updatedAt",
            "season", "episode", "remoteProgressPercent", "completed", "entryKind", "poster", "originalPoster",
            "background", "logo", "episodeStill", "genres", "genreIds"
        )
        "addons" -> setOf("id", "name", "url", "enabled", "scope", "version", "updatedAt")
        else -> emptySet()
    }
    val result = linkedMapOf<String, Any?>()
    remotePayload.orEmpty().forEach { (key, value) -> if (key in allowed) result[key] = value }
    localPayload.forEach { (key, value) -> if (key in allowed) result[key] = value }
    return result
}

private fun stableJson(value: Any?): String = when (value) {
    null -> "null"
    is String -> Gson().toJson(value)
    is Boolean -> value.toString()
    is Number -> runCatching { BigDecimal(value.toString()).stripTrailingZeros().toPlainString() }.getOrElse { value.toString() }
    is Map<*, *> -> value.entries
        .filter { it.key is String }
        .sortedBy { it.key as String }
        .joinToString(prefix = "{", postfix = "}") { (key, child) -> "${Gson().toJson(key)}:${stableJson(child)}" }
    is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]") { stableJson(it) }
    else -> Gson().toJson(value)
}

private fun isPortableAvatar(value: String): Boolean =
    value.startsWith("data:image/") && value.toByteArray(Charsets.UTF_8).size <= MAX_AVATAR_BYTES

private fun safeArtwork(value: String?): String? = value?.takeIf(::isSafePublicUrl)?.take(MAX_ARTWORK_URL_LENGTH)

private fun isSafePublicUrl(value: String): Boolean {
    if (value.length > MAX_ARTWORK_URL_LENGTH || JWT_PATTERN.containsMatchIn(value)) return false
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    if ((scheme != "http" && scheme != "https") || uri.host.isNullOrBlank() || uri.userInfo != null) return false
    return runCatching {
        val hasSensitiveQuery = uri.rawQuery.orEmpty().split('&').filter(String::isNotBlank).any { pair ->
            val key = pair.substringBefore('=').urlDecoded()
            val queryValue = pair.substringAfter('=', "").urlDecoded()
            SENSITIVE_URL_PATTERN.containsMatchIn(key) || JWT_PATTERN.containsMatchIn(queryValue)
        }
        val path = uri.rawPath.orEmpty().urlDecoded()
        val fragment = uri.rawFragment.orEmpty().urlDecoded()
        !hasSensitiveQuery
            && !CREDENTIAL_PATH_PATTERN.containsMatchIn(path)
            && !JWT_PATTERN.containsMatchIn(path)
            && !SENSITIVE_URL_PATTERN.containsMatchIn(fragment)
            && !JWT_PATTERN.containsMatchIn(fragment)
    }.getOrDefault(false)
}

private fun String.urlDecoded(): String =
    java.net.URLDecoder.decode(this, Charsets.UTF_8.name())

private fun normalizeProfileName(value: String): String = value.trim().lowercase(Locale.ROOT)

private fun secondsToMillis(value: Any?): Long? {
    val seconds = (value as? Number)?.toDouble() ?: return null
    if (!seconds.isFinite() || seconds < 0.0) return null
    val millis = seconds * 1_000.0
    if (!millis.isFinite() || millis > Long.MAX_VALUE.toDouble()) return null
    return millis.toLong()
}

private fun normalizeCloudAddonUrl(value: String): String? {
    return AetherioAddonPolicy.canonicalizeUrl(value).takeIf(AetherioAddonPolicy::isCloudAddonUrl)
}

private const val MAX_MEDIA_TEXT_LENGTH = 500
private const val MAX_DESCRIPTION_LENGTH = 4_000
private const val MAX_ARTWORK_URL_LENGTH = 2_048
private const val MAX_AVATAR_BYTES = 180 * 1024
private const val MAX_GENRES = 30
private val KNOWN_MEDIA_ID_PREFIXES = setOf("tmdb", "imdb", "mal", "anilist")
private val NUMERIC_MEDIA_ID_PREFIXES = setOf("tmdb", "mal", "anilist")
private val POSITIVE_INT_PATTERN = Regex("^[1-9]\\d*$")
private val IMDB_ID_PATTERN = Regex("^tt\\d+$", RegexOption.IGNORE_CASE)
private val SENSITIVE_URL_PATTERN = Regex(
    "(?i)(token|secret|password|passwd|credential|authorization|auth|api[_-]?key|client[_-]?secret|access[_-]?key|signature|jwt|bearer)"
)
private val JWT_PATTERN = Regex("eyJ[A-Za-z0-9_-]{16,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")
private val CREDENTIAL_PATH_PATTERN = Regex("(?i)(?:^|/)(?:configure|configuration|token|secret|api[_-]?key|apikey)/[^/]{4,}(?:/|$)")
