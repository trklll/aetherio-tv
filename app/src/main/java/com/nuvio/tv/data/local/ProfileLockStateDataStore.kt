package com.nuvio.tv.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

private val Context.profileLockStateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "profile_lock_state",
    corruptionHandler = androidx.datastore.core.handlers.ReplaceFileCorruptionHandler { androidx.datastore.preferences.core.emptyPreferences() }
)

@Singleton
class ProfileLockStateDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.profileLockStateDataStore
    private val pinEnabledMapKey = stringPreferencesKey("pin_enabled_map")

    val pinEnabled: Flow<Map<Int, Boolean>> = dataStore.data.map { prefs ->
        val local = prefs.asMap().keys.mapNotNull { key ->
            key.name.takeIf { it.startsWith(LOCAL_PREFIX) }?.removePrefix(LOCAL_PREFIX)?.toIntOrNull()
        }
        decode(prefs[pinEnabledMapKey]) + local.associateWith { true }
    }

    suspend fun usesLocalPin(profileId: Int, remoteAvailable: Boolean): Boolean {
        val prefs = dataStore.data.first()
        return decode(prefs[pinEnabledMapKey])[profileId] != true &&
            (prefs[localPinKey(profileId)] != null || !remoteAvailable)
    }

    suspend fun setLocalPin(profileId: Int, pin: String, currentPin: String?): Boolean = withContext(Dispatchers.IO) {
        require(pin.length == 4 && pin.all { it in '0'..'9' })
        val key = localPinKey(profileId)
        var changed = false
        dataStore.edit { prefs ->
            val current = prefs[key]?.let(LocalPinRecord::decode)
            if (current != null) {
                if (currentPin == null) return@edit
                val attempt = current.attempt(profileId, currentPin)
                if (!attempt.unlocked) {
                    prefs[key] = attempt.record.encode()
                    return@edit
                }
            }
            prefs[key] = LocalPinRecord(LocalProfilePinVerifier.create(profileId, pin)).encode()
            changed = true
        }
        changed
    }

    suspend fun clearLocalPin(profileId: Int, currentPin: String?): Boolean = withContext(Dispatchers.IO) {
        val key = localPinKey(profileId)
        var cleared = false
        dataStore.edit { prefs ->
            val current = prefs[key]?.let(LocalPinRecord::decode) ?: return@edit
            if (currentPin == null) return@edit
            val attempt = current.attempt(profileId, currentPin)
            if (attempt.unlocked) {
                prefs.remove(key)
                cleared = true
            } else {
                prefs[key] = attempt.record.encode()
            }
        }
        cleared
    }

    internal suspend fun verifyLocalPin(profileId: Int, pin: String): LocalPinAttempt = withContext(Dispatchers.IO) {
        var attempt = LocalPinAttempt(unlocked = false, retryAfterSeconds = 0)
        val key = localPinKey(profileId)
        dataStore.edit { prefs ->
            val current = prefs[key]?.let(LocalPinRecord::decode) ?: return@edit
            val result = current.attempt(profileId, pin)
            prefs[key] = result.record.encode()
            attempt = LocalPinAttempt(result.unlocked, result.retryAfterSeconds)
        }
        attempt
    }

    suspend fun clearDeletedProfile(profileId: Int) {
        dataStore.edit { prefs ->
            prefs.remove(localPinKey(profileId))
            prefs[pinEnabledMapKey] = encode(decode(prefs[pinEnabledMapKey]) - profileId)
        }
    }

    suspend fun replaceAll(states: Map<Int, Boolean>) {
        dataStore.edit { prefs ->
            prefs[pinEnabledMapKey] = encode(states)
        }
    }

    suspend fun setPinEnabled(profileId: Int, enabled: Boolean) {
        dataStore.edit { prefs ->
            val current = decode(prefs[pinEnabledMapKey]).toMutableMap()
            current[profileId] = enabled
            prefs[pinEnabledMapKey] = encode(current)
        }
    }

    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun encode(map: Map<Int, Boolean>): String =
        map.entries.joinToString(separator = ",") { "${it.key}:${it.value}" }

    private fun decode(raw: String?): Map<Int, Boolean> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size != 2) return@mapNotNull null
            val id = parts[0].toIntOrNull() ?: return@mapNotNull null
            val enabled = parts[1].toBooleanStrictOrNull() ?: return@mapNotNull null
            id to enabled
        }.toMap()
    }

    private fun localPinKey(id: Int) = stringPreferencesKey("$LOCAL_PREFIX$id")

    private companion object {
        const val LOCAL_PREFIX = "local_pin_"
    }
}

internal data class LocalPinAttempt(val unlocked: Boolean, val retryAfterSeconds: Int)

private data class LocalPinRecord(val verifier: String, val failures: Int = 0, val retryAt: Long = 0) {
    data class Result(val unlocked: Boolean, val retryAfterSeconds: Int, val record: LocalPinRecord)

    fun attempt(profileId: Int, pin: String): Result {
        val now = System.currentTimeMillis()
        if (retryAt > now) return Result(false, ((retryAt - now + 999) / 1000).coerceAtMost(30).toInt(), this)
        if (LocalProfilePinVerifier.matches(profileId, pin, verifier)) {
            return Result(true, 0, LocalPinRecord(verifier))
        }
        return if (failures >= 4) Result(false, 30, LocalPinRecord(verifier, retryAt = now + 30_000))
        else Result(false, 0, copy(failures = failures + 1, retryAt = 0))
    }

    fun encode(): String = "$verifier:$failures:$retryAt"

    companion object {
        fun decode(encoded: String): LocalPinRecord {
            val (verifier, failures, retryAt) = encoded.split(':', limit = 3)
            return LocalPinRecord(verifier, failures.toInt(), retryAt.toLong())
        }
    }
}
