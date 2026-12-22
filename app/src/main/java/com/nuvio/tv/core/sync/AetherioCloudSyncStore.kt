package com.nuvio.tv.core.sync

import android.content.Context
import com.google.gson.Gson
import com.nuvio.tv.core.profile.ProtectedProfilePreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

internal data class AetherioCloudSession(
    val accountId: String = "",
    val deviceId: String = "",
    val sessionToken: String = ""
)

internal data class AetherioCloudProfileBinding(
    val localProfileId: Int = 1,
    val localProfileName: String = "",
    val syncedProfileName: String = "",
    val syncedProfileUpdatedAt: Long = 0L,
    val createdAt: Long = 0L,
    val localProfileIsKids: Boolean = false,
    val syncedProfileIsKids: Boolean = false
)

internal data class AetherioCloudAccountState(
    val profiles: MutableMap<String, AetherioCloudProfileBinding> = mutableMapOf(),
    val lastSyncedAt: Long = 0L,
    val hiddenRemoteProfiles: Set<String>? = null
)

private data class AetherioCloudMetadata(
    val version: Int = 1,
    val profileOwners: MutableMap<String, String> = mutableMapOf(),
    val accounts: MutableMap<String, AetherioCloudAccountState> = mutableMapOf()
)

/** Stores the device credential encrypted; account/profile mappings contain no credentials. */
@Singleton
internal class AetherioCloudSyncStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val lock = Any()
    private val gson = Gson()
    private val credentials = ProtectedProfilePreferences(
        context = context,
        name = "aetherio_cloud_sync_credentials_v1",
        keyAlias = "aetherio_cloud_sync_key_v1"
    )
    private val metadataPreferences = context.getSharedPreferences(
        "aetherio_cloud_sync_metadata_v1",
        Context.MODE_PRIVATE
    )

    fun readSession(): AetherioCloudSession? = synchronized(lock) {
        val serialized = credentials.read(1) ?: return@synchronized null
        runCatching { gson.fromJson(serialized, AetherioCloudSession::class.java) }
            .getOrNull()
            ?.takeIf { it.accountId.isNotBlank() && it.deviceId.isNotBlank() && it.sessionToken.isNotBlank() }
    }

    fun writeSession(session: AetherioCloudSession) = synchronized(lock) {
        credentials.write(1, gson.toJson(session))
    }

    fun clearSession() = synchronized(lock) {
        credentials.write(1, null)
    }

    fun accountState(accountId: String): AetherioCloudAccountState = synchronized(lock) {
        readMetadata().accounts[accountId] ?: AetherioCloudAccountState()
    }

    fun writeAccountState(accountId: String, accountState: AetherioCloudAccountState) = synchronized(lock) {
        val metadata = readMetadata()
        metadata.accounts[accountId] = accountState
        writeMetadata(metadata)
    }

    fun ownerOfProfile(profileId: Int): String? = synchronized(lock) {
        readMetadata().profileOwners[profileId.toString()]
    }

    /** Claims a TV profile once. A profile owned by another Aetherio account is never reassigned. */
    fun claimProfile(accountId: String, profileId: Int): Boolean = synchronized(lock) {
        val metadata = readMetadata()
        val key = profileId.toString()
        val existingOwner = metadata.profileOwners[key]
        if (existingOwner != null && existingOwner != accountId) return@synchronized false
        metadata.profileOwners[key] = accountId
        writeMetadata(metadata)
        true
    }

    /** Do not import the same cloud profile again after it is deleted from this TV. */
    fun forgetLocalProfile(profileId: Int) = synchronized(lock) {
        val metadata = readMetadata()
        val accountId = metadata.profileOwners.remove(profileId.toString()) ?: return@synchronized
        val account = metadata.accounts[accountId] ?: return@synchronized
        val hidden = account.profiles.filterValues { it.localProfileId == profileId }.keys
        metadata.accounts[accountId] = account.copy(
            profiles = account.profiles.filterKeys { it !in hidden }.toMutableMap(),
            hiddenRemoteProfiles = account.hiddenRemoteProfiles.orEmpty() + hidden
        )
        writeMetadata(metadata)
    }

    /** Drops mappings only after a local profile is gone; unrelated account data is retained. */
    fun pruneMissingProfiles(validProfileIds: Set<Int>) = synchronized(lock) {
        val metadata = readMetadata()
        val valid = validProfileIds.mapTo(mutableSetOf(), Int::toString)
        var changed = metadata.profileOwners.keys.removeAll { it !in valid }
        metadata.accounts.values.forEach { account ->
            changed = account.profiles.entries.removeAll { (_, binding) ->
                binding.localProfileId !in validProfileIds
            } || changed
        }
        if (changed) writeMetadata(metadata)
    }

    fun markSynced(accountId: String, timestampMs: Long) = synchronized(lock) {
        val metadata = readMetadata()
        val account = metadata.accounts[accountId] ?: AetherioCloudAccountState()
        metadata.accounts[accountId] = account.copy(lastSyncedAt = maxOf(account.lastSyncedAt, timestampMs))
        writeMetadata(metadata)
    }

    private fun readMetadata(): AetherioCloudMetadata {
        val serialized = metadataPreferences.getString(METADATA_KEY, null) ?: return AetherioCloudMetadata()
        val metadata = runCatching { gson.fromJson(serialized, AetherioCloudMetadata::class.java) }
            .getOrNull()
            ?: throw IllegalStateException("Cloud sync account mappings are unreadable; sync stopped to protect profile isolation.")
        check(metadata.version == METADATA_VERSION) {
            "Cloud sync account mappings use an unsupported version; sync stopped to protect profile isolation."
        }
        return metadata
    }

    private fun writeMetadata(metadata: AetherioCloudMetadata) {
        check(metadataPreferences.edit().putString(METADATA_KEY, gson.toJson(metadata)).commit()) {
            "Unable to save cloud sync metadata"
        }
    }

    private companion object {
        const val METADATA_KEY = "state_json"
        const val METADATA_VERSION = 1
    }
}
