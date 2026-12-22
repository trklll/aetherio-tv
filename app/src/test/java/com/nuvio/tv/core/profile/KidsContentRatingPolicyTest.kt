package com.nuvio.tv.core.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KidsContentRatingPolicyTest {
    @Test
    fun `region comes only from an explicit country in the language tag`() {
        assertEquals("ES", KidsContentRatingPolicy.regionForLanguage("es-ES"))
        assertEquals("US", KidsContentRatingPolicy.regionForLanguage("en_US"))
        assertNull(KidsContentRatingPolicy.regionForLanguage("es"))
        assertNull(KidsContentRatingPolicy.regionForLanguage(""))
    }

    @Test
    fun `only known local certifications at or below fifteen are permitted`() {
        assertTrue(KidsContentRatingPolicy.allows("ES", "12"))
        assertTrue(KidsContentRatingPolicy.allows("US", "PG-13"))
        assertTrue(KidsContentRatingPolicy.allows("GB", "15"))
        assertFalse(KidsContentRatingPolicy.allows("AR", "16"))
        assertFalse(KidsContentRatingPolicy.allows("US", "R"))
        assertFalse(KidsContentRatingPolicy.allows("ES", null))
        assertFalse(KidsContentRatingPolicy.allows("XX", "12"))
    }

    @Test
    fun `unsupported local rating systems fail closed`() {
        assertNull(KidsContentRatingPolicy.highestPermittedCertification("XX"))
        assertNull(KidsContentRatingPolicy.highestPermittedCertification(""))
    }
}
