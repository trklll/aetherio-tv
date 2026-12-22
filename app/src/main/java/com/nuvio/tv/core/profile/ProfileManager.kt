package com.nuvio.tv.core.profile

import android.content.Context
import com.nuvio.tv.R
import com.nuvio.tv.data.local.ProfileDataStore
import com.nuvio.tv.data.local.ProfileDataStoreFactory
import com.nuvio.tv.domain.model.UserProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileManager @Inject constructor(
    private val profileDataStore: ProfileDataStore,
    private val factory: ProfileDataStoreFactory,
    private val credentialStores: Set<@JvmSuppressWildcards ProfileScopedCredentialStore>,
    @ApplicationContext private val context: Context
) {
    companion object {
        const val MAX_PROFILES = 6
    }

    private val profileMutationMutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val activeProfileId: StateFlow<Int> = profileDataStore.activeProfileId
        .stateIn(scope, SharingStarted.Eagerly, 1)

    val activeProfileReady: StateFlow<Boolean> = profileDataStore.activeProfileId
        .map { true }
        .stateIn(scope, SharingStarted.Eagerly, false)

    val hasEverSelectedProfile: StateFlow<Boolean> = profileDataStore.hasEverSelectedProfile
        .stateIn(scope, SharingStarted.Eagerly, false)

    val rememberLastProfileEnabled: StateFlow<Boolean> = profileDataStore.rememberLastProfileEnabled
        .stateIn(scope, SharingStarted.Eagerly, false)

    val confirmExitEnabled: StateFlow<Boolean> = profileDataStore.confirmExitEnabled
        .stateIn(scope, SharingStarted.Eagerly, false)

    val startupSplashEnabled: StateFlow<Boolean> = profileDataStore.startupSplashEnabled
        .stateIn(scope, SharingStarted.Eagerly, true)

    val profiles: StateFlow<List<UserProfile>> = profileDataStore.profilesList
        .stateIn(scope, SharingStarted.Eagerly, listOf(
            UserProfile(id = 1, name = context.getString(R.string.profile_default_name, 1), avatarColorHex = "#1E88E5")
        ))

    val activeProfile: UserProfile?
        get() = profiles.value.find { it.id == activeProfileId.value }

    val isPrimaryProfileActive: Boolean
        get() = activeProfileId.value == 1

    val canCreateProfile: Boolean
        get() = profiles.value.size < MAX_PROFILES

    suspend fun setActiveProfile(id: Int): Unit = profileMutationMutex.withLock {
        if (profileDataStore.profilesList.first().any { it.id == id }) {
            profileDataStore.setActiveProfile(id)
        }
    }

    suspend fun setRememberLastProfileEnabled(enabled: Boolean) {
        profileDataStore.setRememberLastProfileEnabled(enabled)
    }

    suspend fun setConfirmExitEnabled(enabled: Boolean) {
        profileDataStore.setConfirmExitEnabled(enabled)
    }

    suspend fun setStartupSplashEnabled(enabled: Boolean) {
        profileDataStore.setStartupSplashEnabled(enabled)
    }

    suspend fun createProfile(
        name: String,
        avatarColorHex: String,
        usesPrimaryAddons: Boolean = false,
        usesPrimaryPlugins: Boolean = false,
        avatarId: String? = null,
        avatarUrl: String? = null,
        isKids: Boolean = false
    ): UserProfile? = profileMutationMutex.withLock {
        val current = profileDataStore.profilesList.first()
        if (current.size >= MAX_PROFILES) return@withLock null

        val usedIds = current.map { it.id }.toSet()
        val nextId = if (current.isEmpty()) 1
        else (2..MAX_PROFILES).firstOrNull { it !in usedIds } ?: 1

        val canSharePrimarySettings = current.any { it.isPrimary }
        val profile = UserProfile(
            id = nextId,
            name = name.trim().ifEmpty { context.getString(R.string.profile_default_name, nextId) },
            avatarColorHex = avatarColorHex,
            isKids = isKids,
            usesPrimaryAddons = canSharePrimarySettings && usesPrimaryAddons,
            usesPrimaryPlugins = canSharePrimarySettings && usesPrimaryPlugins,
            avatarId = avatarId,
            avatarUrl = avatarUrl
        )
        factory.markProfileCreated(nextId)
        profileDataStore.upsertProfile(profile)
        profiles.first { entries -> entries.any { it.id == nextId } }
        profile
    }

    /**
     * Replaces only the primary profile's identity fields. Keeping id 1 preserves all profile-scoped
     * local stores (watch progress, history, library, and preferences) and lets cloud sync bind the
     * local profile to the account's shared primary profile instead of creating a duplicate.
     */
    suspend fun replacePrimaryProfile(
        name: String,
        avatarColorHex: String,
        avatarUrl: String?,
        isKids: Boolean? = null
    ): UserProfile? = profileMutationMutex.withLock {
        val current = profileDataStore.profilesList.first().firstOrNull { it.id == 1 } ?: return@withLock null
        val replacement = current.copy(
            name = name.trim().ifEmpty { context.getString(R.string.profile_default_name, 1) },
            avatarColorHex = avatarColorHex,
            isKids = isKids ?: current.isKids,
            avatarId = null,
            avatarUrl = avatarUrl
        )
        profileDataStore.upsertProfile(replacement)
        profileDataStore.setActiveProfile(replacement.id)
        profiles.first { entries -> entries.any { it == replacement } }
        replacement
    }

    suspend fun deleteProfile(id: Int): Boolean = profileMutationMutex.withLock {
        if (profileDataStore.profilesList.first().none { it.id == id }) return@withLock false
        withContext(NonCancellable) {
            removeLocalProfileData(id)
            profileDataStore.deleteProfile(id)
            profiles.first { entries -> entries.none { it.id == id } }
        }
        true
    }

    /**
     * Replaces the profile list with the account's list from the server. Profiles missing from it
     * were deleted on another device, so their local data goes too: profile ids are reused, and
     * the next profile created with the same id would otherwise inherit it.
     */
    suspend fun replaceAllProfiles(remoteProfiles: List<UserProfile>) = profileMutationMutex.withLock {
        val previousIds = profileDataStore.profilesList.first().map { it.id }.toSet()
        profileDataStore.replaceAllProfiles(remoteProfiles)
        val remoteIds = remoteProfiles.map { it.id }.toSet()
        (previousIds - remoteIds).forEach { id -> removeLocalProfileData(id) }
        (remoteIds - previousIds).forEach { id -> factory.markProfileCreated(id) }
    }

    private suspend fun removeLocalProfileData(id: Int) {
        credentialStores.forEach { store -> store.removeProfile(id) }
        deleteProfileDataAsync(id)
    }

    suspend fun updateProfile(profile: UserProfile): Boolean = profileMutationMutex.withLock {
        if (profileDataStore.profilesList.first().none { it.id == profile.id }) return@withLock false
        profileDataStore.upsertProfile(profile)
        true
    }

    private suspend fun deleteProfileDataAsync(profileId: Int) = withContext(Dispatchers.IO) {
        factory.clearProfile(profileId)

        val pluginCodeDir = File(context.filesDir, if (profileId == 1) "plugin_code" else "plugin_code_p$profileId")
        if (pluginCodeDir.exists()) {
            pluginCodeDir.deleteRecursively()
        }

        // Continue Watching cache that Home shows before its pipeline has run.
        File(context.filesDir, "cw_enrichment").listFiles()?.forEach { file ->
            if (file.name == "inprogress_$profileId.json" || file.name == "nextup_$profileId.json") {
                file.delete()
            }
        }
    }
}
