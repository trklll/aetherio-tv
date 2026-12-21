package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

internal data class DetailCustomization(
    val rating: Int? = null,
    val backdrop: String? = null,
    val logo: String? = null
)

@Singleton
class DetailCustomizationStore @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profiles: ProfileManager
) {
    internal fun mediaKey(type: String, id: String) = "${type.lowercase()}:${id.lowercase()}"

    private fun store(profile: Int) = factory.get(profile, "detail_customization")

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observe(key: String) = profiles.activeProfileId.flatMapLatest { profile ->
        store(profile).data.map { settings ->
            DetailCustomization(
                rating = settings[intPreferencesKey("$key:rating")],
                backdrop = settings[stringPreferencesKey("$key:backdrop")],
                logo = settings[stringPreferencesKey("$key:logo")]
            )
        }
    }.distinctUntilChanged()

    internal fun observeBackdrop(profileId: Int, keys: List<String>) =
        store(profileId).data.map { settings ->
            keys.firstNotNullOfOrNull { key ->
                settings[stringPreferencesKey("$key:backdrop")]?.takeIf { it.isNotBlank() }
            }
        }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    internal fun observeRatings() = profiles.activeProfileId.flatMapLatest { profile ->
        store(profile).data.map { settings ->
            settings.asMap().mapNotNull { (key, value) ->
                val rating = value as? Int ?: return@mapNotNull null
                if (key.name.endsWith(":rating")) key.name.removeSuffix(":rating") to rating else null
            }.toMap()
        }
    }.distinctUntilChanged()

    internal suspend fun setRating(key: String, profile: Int, steps: Int) {
        require(steps in 1..10)
        store(profile).edit { settings -> settings[intPreferencesKey("$key:rating")] = steps }
    }

    internal suspend fun setArtwork(key: String, profile: Int, logo: Boolean, value: String?) {
        val field = stringPreferencesKey("$key:${if (logo) "logo" else "backdrop"}")
        store(profile).edit { settings ->
            if (value == null) settings.remove(field) else settings[field] = value
        }
    }
}
