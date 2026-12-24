package com.erkan.hat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetAyariTest {
    @Test fun kaydedilenAynenOkunur() {
        val a = WidgetAyari(WKaynak.SECILEN, WGorunum.PORTRE, WArka.ACIK, 45, false, false, true, listOf("05321112233", "+905441112233"), true, 5,
            130, 2, false, false, 12, 150, 3, 0xFFFFB86B.toInt(), false, false, WAltBilgi.NUMARA, WDugmeTuru.WHATSAPP, WSonGorunum.KARTLAR)
        assertEquals(a, WidgetAyari.coz(a.metin(), son = false))
    }

    /** Önceki sürümde eklenmiş widget güncellemeden sonra seçimlerini ve görünümünü korur. */
    @Test fun eskiKayitKorunur() {
        val a = WidgetAyari.coz("2|1|1|70|1|0|1|05321112233|0|4", son = false)
        assertEquals(listOf(WKaynak.SECILEN, WGorunum.YUVARLAK, WArka.ACIK, 70, 4), listOf(a.kaynak, a.gorunum, a.arka, a.opaklik, a.satirSayisi))
        assertEquals(listOf("05321112233"), a.secilenler)
        assertEquals(listOf(false, false, 100), listOf(a.baslik, a.cerceve, a.yaziOlcegi))
        assertTrue(WidgetAyari.coz("0|0|0|88|1|1|0||0|0", son = true).baslik)
    }

    @Test fun kisaAdSayiylaBaslamaz() {
        assertEquals("2 Asliye", kisaAd("2 Asliye Hukuk Ali Kalem"))
        assertEquals("Zafer", kisaAd("Zafer Şenli"))
        assertEquals("AŞKIM", kisaAd("AŞKIM"))
        assertEquals("0555 123 45 67", kisaAd("0555 123 45 67"))
    }

    /** Düğmeli listede satır, düğme dar widget'ta gizlense bile arama başlatmaz. */
    @Test fun dugmeliListedeSatirAramaz() {
        val a = WidgetAyari(gorunum = WGorunum.LISTE, hemenAra = true)
        assertEquals(listOf(false, false, true), WDugmeTuru.entries.sortedBy { it == WDugmeTuru.YOK }.map { dokununcaArar(a.copy(dugme = it)) })
        assertTrue(dokununcaArar(a.copy(gorunum = WGorunum.KARO)))
    }

    @Test fun izgaraWidgetaSigar() {
        for (n in 1..12) for (en in listOf(150f, 300f, 600f)) for (boy in listOf(80f, 180f, 500f)) for (s in 0..5) {
            val d = izgaraDuzeni(n, en, boy, 10f, s) { 24f }
            assertTrue("$n $en $boy $s $d", d.satir in 1..8 && d.sutun in 1..6 && (boy < 100 || d.satir * (d.avatar + 34f) <= boy + 1f))
            val (ps, pr) = portreDuzeni(n, en, boy, 8f, s)
            assertTrue(ps in 1..5 && pr in 1..8)
        }
    }

    @Test fun ayniAndaYenilemeCakismaz() {
        val once = WidgetSurum.deger.intValue
        val hatalar = java.util.concurrent.ConcurrentLinkedQueue<Throwable>()
        List(8) { kotlin.concurrent.thread { runCatching { repeat(2000) { WidgetSurum.art() } }.onFailure(hatalar::add) } }.forEach { it.join() }
        assertEquals(emptyList<Throwable>(), hatalar.toList())
        assertEquals(once + 16000, WidgetSurum.deger.intValue)
    }
}
