package com.nuvio.tv

internal class BigPictureNavigationKeyTracker {
    private val keysDown = mutableSetOf<Pair<Int, Int>>()
    private val releaseTimes = mutableMapOf<Pair<Int, Int>, Long>()

    var isRepeat: Boolean = false
        private set

    fun onKeyDown(deviceId: Int, keyCode: Int, eventTime: Long, repeatCount: Int) {
        val key = deviceId to keyCode
        val alreadyDown = !keysDown.add(key)
        val releasedAt = releaseTimes.remove(key)
        // The emulator emits an up immediately before each repeated down.
        val syntheticRepeat = releasedAt != null && eventTime - releasedAt in 0L..8L
        isRepeat = alreadyDown || repeatCount > 0 || syntheticRepeat
    }

    fun onKeyUp(deviceId: Int, keyCode: Int, eventTime: Long) {
        val key = deviceId to keyCode
        keysDown.remove(key)
        releaseTimes[key] = eventTime
        isRepeat = false
    }
}
