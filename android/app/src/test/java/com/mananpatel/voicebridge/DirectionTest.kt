package com.mananpatel.voicebridge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DirectionTest {
    @Test
    fun `any Gujarati letter means Gujarati, even with English words in it`() {
        assertEquals(Direction.GUJARATI_TO_ENGLISH, Direction.ofTypedText("કેમ છો"))
        assertEquals(Direction.GUJARATI_TO_ENGLISH, Direction.ofTypedText("WhatsApp પર આવ"))
    }

    @Test
    fun `Latin text means English`() =
        assertEquals(Direction.ENGLISH_TO_GUJARATI, Direction.ofTypedText("I love you, Dada"))

    @Test
    fun `text without letters decides nothing`() {
        assertNull(Direction.ofTypedText(""))
        assertNull(Direction.ofTypedText(" 12! "))
    }
}
