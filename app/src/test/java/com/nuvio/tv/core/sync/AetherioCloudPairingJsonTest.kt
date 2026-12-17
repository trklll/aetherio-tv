package com.nuvio.tv.core.sync

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class AetherioCloudPairingJsonTest {
    private val gson = Gson()

    @Test
    fun pairingStartParsesWireFieldsRequiredToShowQr() {
        val response = """
            {
              "deviceCode": "device-code",
              "userCode": "ABCD-EFGH",
              "verificationUri": "https://trkll.aetherio.workers.dev/sync/approve#ABCDEFGH",
              "expiresIn": 600,
              "pollIntervalSeconds": 5
            }
        """.trimIndent()

        val pairing = gson.fromJson(response, AetherioCloudPairingStart::class.java)

        assertEquals("device-code", pairing.deviceCode)
        assertEquals("ABCD-EFGH", pairing.userCode)
        assertEquals(
            "https://trkll.aetherio.workers.dev/sync/approve#ABCDEFGH",
            pairing.verificationUri
        )
        assertEquals(600, pairing.expiresIn)
        assertEquals(5, pairing.pollIntervalSeconds)
    }
}
