package com.nuvio.tv.core.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileSyncAvatarPolicyTest {
    @Test
    fun onlyHttpAvatarUrlsAreEligibleForRemoteSync() {
        assertEquals("https://images.example/avatar.jpg", shareableAvatarUrl("https://images.example/avatar.jpg"))
        assertEquals("http://images.example/avatar.jpg", shareableAvatarUrl("http://images.example/avatar.jpg"))
        assertNull(shareableAvatarUrl("content://media/external/images/123"))
        assertNull(shareableAvatarUrl("android.resource://com.aetherio.tv/drawable/profile_mascot_3"))
        assertNull(shareableAvatarUrl("file:///data/user/0/com.aetherio.tv/avatar.jpg"))
        assertNull(shareableAvatarUrl(null))
    }
}
