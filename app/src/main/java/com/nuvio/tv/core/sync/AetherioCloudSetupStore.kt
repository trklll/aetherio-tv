package com.nuvio.tv.core.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.aetherioCloudSetupDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aetherio_cloud_setup_v1"
)

enum class AetherioCloudSetupChoice {
    LOADING,
    UNDECIDED,
    LOCAL,
    ACCOUNT
}

/** Persists the one-time decision without coupling it to Supabase Auth or the cloud session. */
@Singleton
class AetherioCloudSetupStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val dataStore = context.aetherioCloudSetupDataStore
    private val choiceKey = stringPreferencesKey("first_run_choice")
    private val localProfileSetupCompleteKey = booleanPreferencesKey("local_profile_setup_complete")

    val choice: Flow<AetherioCloudSetupChoice> = dataStore.data.map { preferences ->
        when (preferences[choiceKey]) {
            LOCAL_VALUE -> AetherioCloudSetupChoice.LOCAL
            ACCOUNT_VALUE -> AetherioCloudSetupChoice.ACCOUNT
            else -> AetherioCloudSetupChoice.UNDECIDED
        }
    }

    val localProfileSetupComplete: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences[localProfileSetupCompleteKey] ?: false
    }

    suspend fun chooseLocal() {
        dataStore.edit { it[choiceKey] = LOCAL_VALUE }
    }

    suspend fun completeLocalProfileSetup() {
        dataStore.edit { it[localProfileSetupCompleteKey] = true }
    }

    suspend fun markAccountLinked() {
        dataStore.edit { it[choiceKey] = ACCOUNT_VALUE }
    }

    private companion object {
        const val LOCAL_VALUE = "local"
        const val ACCOUNT_VALUE = "account"
    }
}
