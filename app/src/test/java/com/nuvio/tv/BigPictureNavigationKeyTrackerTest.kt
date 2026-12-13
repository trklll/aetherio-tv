package com.nuvio.tv

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BigPictureNavigationKeyTrackerTest {
    private val tracker = BigPictureNavigationKeyTracker()
    private val left = 21
    private val right = 22

    @Test
    fun emulatorReleaseImmediatelyFollowedByDownContinuesTheHold() {
        tracker.onKeyDown(1, left, 0, 0)
        assertFalse(tracker.isRepeat)

        tracker.onKeyUp(1, left, 500)
        tracker.onKeyDown(1, left, 500, 0)
        assertTrue(tracker.isRepeat)

        tracker.onKeyUp(1, left, 533)
        tracker.onKeyDown(1, left, 534, 0)
        assertTrue(tracker.isRepeat)

        tracker.onKeyUp(1, left, 567)
        tracker.onKeyDown(1, left, 700, 0)
        assertFalse(tracker.isRepeat)
    }

    @Test
    fun nativeRepeatsAndDuplicateDownsAreRecognizedIndependentlyForEachKey() {
        tracker.onKeyDown(1, left, 500, 1)
        assertTrue(tracker.isRepeat)

        tracker.onKeyDown(1, right, 501, 0)
        assertFalse(tracker.isRepeat)

        tracker.onKeyDown(1, left, 534, 0)
        assertTrue(tracker.isRepeat)
    }

    @Test
    fun releaseFromAnotherInputDeviceDoesNotSuppressAPress() {
        tracker.onKeyDown(1, left, 0, 0)
        tracker.onKeyUp(1, left, 500)
        tracker.onKeyDown(2, left, 501, 0)
        assertFalse(tracker.isRepeat)
    }
}
