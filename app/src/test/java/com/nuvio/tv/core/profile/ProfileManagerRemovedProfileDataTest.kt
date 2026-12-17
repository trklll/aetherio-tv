package com.nuvio.tv.core.profile

import android.content.Context
import com.nuvio.tv.R
import com.nuvio.tv.data.local.ProfileDataStore
import com.nuvio.tv.data.local.ProfileDataStoreFactory
import com.nuvio.tv.domain.model.UserProfile
import com.squareup.moshi.Moshi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ProfileManagerRemovedProfileDataTest {

    private lateinit var tempDir: File
    private lateinit var factory: ProfileDataStoreFactory
    private lateinit var credentialStore: ProfileScopedCredentialStore
    private lateinit var manager: ProfileManager
    private val storedProfiles = MutableStateFlow(listOf(profile(1), profile(2), profile(3)))

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("profile_manager_test").toFile()
        val context = mockk<Context>(relaxed = true) {
            every { filesDir } returns tempDir
        }
        val profileDataStore = mockk<ProfileDataStore>(relaxed = true) {
            every { profilesList } returns storedProfiles
            every { activeProfileId } returns flowOf(1)
            every { hasEverSelectedProfile } returns flowOf(true)
            every { rememberLastProfileEnabled } returns flowOf(false)
            every { confirmExitEnabled } returns flowOf(false)
            every { startupSplashEnabled } returns flowOf(true)
        }
        coEvery { profileDataStore.replaceAllProfiles(any()) } answers { storedProfiles.value = firstArg() }
        coEvery { profileDataStore.deleteProfile(any()) } answers {
            storedProfiles.value = storedProfiles.value.filterNot { it.id == firstArg<Int>() }
        }
        val realFactory = ProfileDataStoreFactory(context)
        factory = mockk(relaxed = true)
        coEvery { factory.clearProfile(any()) } coAnswers { realFactory.clearProfile(firstArg()) }
        credentialStore = mockk(relaxed = true)
        manager = ProfileManager(profileDataStore, factory, setOf(credentialStore), context)
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun `profiles removed on another device lose their local data`() = runTest {
        val removed = profileFiles(2)
        val kept = profileFiles(3) + file("datastore/library_preferences.preferences_pb")

        manager.replaceAllProfiles(listOf(profile(1), profile(3)))

        removed.forEach { assertFalse("${it.path} should be deleted", it.exists()) }
        kept.forEach { assertTrue("${it.path} should be kept", it.exists()) }
        verify(exactly = 1) { credentialStore.removeProfile(2) }
        verify(exactly = 0) { credentialStore.removeProfile(3) }
        coVerify(exactly = 1) { factory.clearProfile(2) }
    }

    @Test
    fun `profiles added on another device are not treated as deleted`() = runTest {
        manager.replaceAllProfiles(listOf(profile(1), profile(2), profile(3), profile(4)))

        verify(exactly = 1) { factory.markProfileCreated(4) }
        verify(exactly = 0) { credentialStore.removeProfile(any()) }
        coVerify(exactly = 0) { factory.clearProfile(any()) }
    }

    @Test
    fun `deleting a profile removes its shadow copies and Continue Watching cache`() = runTest {
        manager.profiles.first { profiles -> profiles.any { it.id == 2 } }
        val removed = profileFiles(2)
        val kept = profileFiles(3)

        manager.deleteProfile(2)

        removed.forEach { assertFalse("${it.path} should be deleted", it.exists()) }
        kept.forEach { assertTrue("${it.path} should be kept", it.exists()) }
        verify(exactly = 1) { credentialStore.removeProfile(2) }
    }

    @Test
    fun `deleting primary removes only its profile data`() = runTest {
        val removed = listOf(
            file("datastore/library_preferences.preferences_pb"),
            file("datastore/library_preferences.preferences_pb.bak"),
            file("cw_enrichment/inprogress_1.json"),
            file("plugin_code/scraper.js")
        )
        val kept = profileFiles(2) + listOf(
            file("datastore/profile_settings.preferences_pb"),
            file("datastore/member_access.preferences_pb"),
            file("datastore/aetherio_cloud_setup_v1.preferences_pb")
        )

        assertTrue(manager.deleteProfile(1))

        assertFalse(storedProfiles.value.any { it.id == 1 })
        removed.forEach { assertFalse("${it.path} should be deleted", it.exists()) }
        kept.forEach { assertTrue("${it.path} should be kept", it.exists()) }
        verify(exactly = 1) { credentialStore.removeProfile(1) }
    }

    @Test
    fun `profile storage keeps a deleted primary absent even when no profiles remain`() = runTest {
        val context = mockk<Context> {
            every { applicationContext } returns this
            every { filesDir } returns tempDir
            every { getString(R.string.profile_default_name, 1) } returns "Profile 1"
        }
        val store = ProfileDataStore(context, Moshi.Builder().build())
        val secondary = profile(2).copy(usesPrimaryAddons = true, usesPrimaryPlugins = true)
        assertEquals(listOf(profile(1)), store.profilesList.first())
        store.upsertProfile(secondary)
        store.setActiveProfile(1)

        store.deleteProfile(1)

        assertEquals(listOf(profile(2)), store.profilesList.first())
        assertEquals(2, store.activeProfileId.first())
        assertFalse(store.hasEverSelectedProfile.first())

        store.deleteProfile(2)
        assertTrue(store.profilesList.first().isEmpty())

        store.upsertProfile(profile(1).copy(name = "New profile"))
        assertEquals(listOf("New profile"), store.profilesList.first().map { it.name })
    }

    private fun profileFiles(id: Int) = listOf(
        "datastore/library_preferences_p$id.preferences_pb",
        "datastore/library_preferences_p$id.preferences_pb.bak",
        "datastore/trakt_auth_store_p$id.preferences_pb.bak",
        "cw_enrichment/inprogress_$id.json",
        "cw_enrichment/nextup_$id.json",
        "plugin_code_p$id/scraper.js"
    ).map(::file)

    private fun file(path: String) = File(tempDir, path).apply {
        parentFile?.mkdirs()
        writeText("x")
    }

    private fun profile(id: Int) = UserProfile(id = id, name = "Profile $id", avatarColorHex = "#1E88E5")
}
