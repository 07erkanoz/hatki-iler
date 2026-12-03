package com.erkan.hat.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirakilanNumaraTest {
    @Test fun metindenNumara() {
        assertEquals("02124441820", birakilanNumara("Muhasebe: 0212 444 18 20"))
        assertEquals("+905321112233", birakilanNumara("ara +90 (532) 111-22-33 lütfen"))
        assertEquals("05321112233", birakilanNumara("0532 111 22 33"))
    }

    @Test fun numaraYoksaNull() {
        assertNull(birakilanNumara("teslim 12 Aralık"))
        assertNull(birakilanNumara(""))
        assertNull(birakilanNumara(null))
        assertNull(birakilanNumara("12345"))
    }
}
