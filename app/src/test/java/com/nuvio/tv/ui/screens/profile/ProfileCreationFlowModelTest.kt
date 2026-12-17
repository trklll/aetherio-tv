package com.nuvio.tv.ui.screens.profile

import com.nuvio.tv.ui.components.BigPictureKeyboardMode
import com.nuvio.tv.ui.components.bigPictureKeyboardRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileCreationFlowModelTest {
    @Test
    fun bigPictureCreationUsesPcStageOrderWithoutPinConfirmation() {
        assertEquals(ProfileCreationStage.Pin, nextProfileCreationStage(ProfileCreationStage.Name))
        assertEquals(ProfileCreationStage.Avatar, profilePinCompletionStage(pinReturnsToSummary = false))
        assertEquals(ProfileCreationStage.Summary, nextProfileCreationStage(ProfileCreationStage.Avatar))
        assertEquals(ProfileCreationStage.Welcome, nextProfileCreationStage(ProfileCreationStage.Summary))
        assertNull(nextProfileCreationStage(ProfileCreationStage.Welcome))
    }

    @Test
    fun backNavigationMatchesPcCreationStagesAndPinEditingReturnsToSummary() {
        assertNull(previousProfileCreationStage(ProfileCreationStage.Name))
        assertEquals(ProfileCreationStage.Name, previousProfileCreationStage(ProfileCreationStage.Pin))
        assertEquals(ProfileCreationStage.Pin, previousProfileCreationStage(ProfileCreationStage.Avatar))
        assertEquals(ProfileCreationStage.Avatar, previousProfileCreationStage(ProfileCreationStage.Summary))
        assertNull(previousProfileCreationStage(ProfileCreationStage.Welcome))
        assertEquals(
            ProfileCreationStage.Summary,
            profilePinCompletionStage(pinReturnsToSummary = true)
        )
    }

    @Test
    fun pinIsOptionalButWhenSetMustBeFourDigits() {
        assertTrue(isValidOptionalProfilePin(""))
        assertTrue(isValidOptionalProfilePin("0248"))
        assertFalse(isValidOptionalProfilePin("024"))
        assertFalse(isValidOptionalProfilePin("02a8"))
        assertTrue(isProfilePinComplete("0248"))
        assertFalse(isProfilePinComplete("024"))
    }

    @Test
    fun sharedKeyboardMatchesSpanishSearchLayout() {
        assertEquals(
            listOf("abcdef", "ghijkl", "mnñopq", "rstuvw", "xyz"),
            bigPictureKeyboardRows(BigPictureKeyboardMode.Lowercase)
        )
        assertEquals(
            listOf("ABCDEF", "GHIJKL", "MNÑOPQ", "RSTUVW", "XYZ"),
            bigPictureKeyboardRows(BigPictureKeyboardMode.Uppercase)
        )
        assertEquals(
            listOf("123456", "7890`'", "\";:~=*", "+-_,.?", "!@#€%^", "&|/\\()", "[]{}<>"),
            bigPictureKeyboardRows(BigPictureKeyboardMode.Numeric)
        )
    }
}
