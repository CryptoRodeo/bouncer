package io.github.cryptorodeo.bouncer.otp

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Base32Test {
    @Test
    fun normalizesPastedSecrets() {
        assertEquals("JBSWY3DPEHPK3PXP", Base32.normalize("jbsw y3dp ehpk 3pxp===="))
    }

    @Test
    fun acceptsNormalizableSecrets() {
        assertTrue(Base32.isValid("jbsw y3dp ehpk 3pxp"))
    }

    @Test
    fun rejectsEmptyTooShortAndNonAlphabetSecrets() {
        assertFalse(Base32.isValid(""))
        assertFalse(Base32.isValid("A"))
        assertFalse(Base32.isValid("JBSW1"))
        assertFalse(Base32.isValid("JBSW-Y3DP"))
    }

    @Test
    fun decodesRfcSeed() {
        assertContentEquals(
            "12345678901234567890".toByteArray(),
            Base32.decode("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"),
        )
    }
}
