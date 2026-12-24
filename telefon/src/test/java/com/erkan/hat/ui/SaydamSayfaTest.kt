package com.erkan.hat.ui

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hat'ın ekranları arasında geçerken saydamlık kesilmez; hepsi kapanınca yüzer pencereler için opağa dönülür. */
class SaydamSayfaTest {
    private val ana = Any()
    private val gelen = Any()

    @After fun temizle() { listOf(ana, gelen).forEach { Gorunum.sayfaGorunur(it, false) } }

    @Test fun aramaEkraninaGecisteOpaklasmaz() {
        Gorunum.sayfaGorunur(ana, true)
        // Android'in sırası: yeni ekran başlar, eskisi sonra durur.
        Gorunum.sayfaGorunur(gelen, true)
        Gorunum.sayfaGorunur(ana, false)
        assertTrue(Gorunum.saydamSayfa.value)
        // Aramadan dönüş.
        Gorunum.sayfaGorunur(ana, true)
        Gorunum.sayfaGorunur(gelen, false)
        assertTrue(Gorunum.saydamSayfa.value)
    }

    @Test fun hepsiKapanincaOpak() {
        Gorunum.sayfaGorunur(ana, true)
        Gorunum.sayfaGorunur(ana, true)
        Gorunum.sayfaGorunur(ana, false)
        assertFalse(Gorunum.saydamSayfa.value)
    }
}
