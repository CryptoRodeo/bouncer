package io.github.cryptorodeo.bouncer.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class FormatCountdownTest {
    @Test
    fun formatsSeconds() {
        assertEquals("0:09", formatCountdown(9))
        assertEquals("0:30", formatCountdown(30))
        assertEquals("1:05", formatCountdown(65))
    }
}
