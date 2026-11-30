package com.erkan.hat

import android.media.ToneGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TusSesiTest {
    @Test
    fun rakamlarVeDtmfSimgeleriYerelTonaEslenir() {
        assertEquals(ToneGenerator.TONE_DTMF_0, dtmfTonu('0'))
        assertEquals(ToneGenerator.TONE_DTMF_9, dtmfTonu('9'))
        assertEquals(ToneGenerator.TONE_DTMF_S, dtmfTonu('*'))
        assertEquals(ToneGenerator.TONE_DTMF_P, dtmfTonu('#'))
        assertNull(dtmfTonu('+'))
    }

    @Test
    fun telecomNumarasiServisVeAcilAramaKarakterleriniKorur() {
        assertEquals("*123#", arananNumarayiHazirla("*123#"))
        assertEquals("*#06#", arananNumarayiHazirla("*#06#"))
        assertEquals("112", arananNumarayiHazirla("1 1 2"))
        assertEquals("+905551234567", arananNumarayiHazirla("+90 (555) 123-45-67"))
    }
}
