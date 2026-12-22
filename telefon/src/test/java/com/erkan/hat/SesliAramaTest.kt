package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SesliAramaTest {
    private val rehber = listOf(Kisi("AŞKIM", "05323979400", 1), Kisi("Ahmet Yılmaz", "05321112233", 2), Kisi("Ara Güler", "05441112233", 3))

    @Test fun komutVeEkAtilir() {
        assertEquals("Ahmet Yılmaz", SesliArama.temizle("Ahmet Yılmaz'ı ara"))
        assertEquals("Ahmet", SesliArama.temizle("Ahmet’i arar mısın?"))
        assertEquals("Ahmet", SesliArama.temizle("call Ahmet"))
        assertEquals("ara", SesliArama.temizle("ara"))
    }

    @Test fun rehberdeEslesenOneriSecilir() {
        assertEquals("aşkım", SesliArama.sec(listOf("Askeri", "aşkım"), rehber))
        assertEquals("Ahmet Yılmaz", SesliArama.sec(listOf("Ahmet Yılmaz'ı ara"), rehber))
        assertEquals("Ara Güler", SesliArama.sec(listOf("Ara Güler"), rehber))
        assertEquals("0532 111", SesliArama.sec(listOf("0532 111"), rehber))
        assertEquals("Zeynep", SesliArama.sec(listOf("Zeynep'i ara"), rehber))
        assertNull(SesliArama.sec(emptyList(), rehber))
    }
}
