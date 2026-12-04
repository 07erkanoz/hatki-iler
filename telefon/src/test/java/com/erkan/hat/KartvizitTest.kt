package com.erkan.hat

import com.erkan.hat.Kartvizit.Alan
import com.erkan.hat.Kartvizit.Satir
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KartvizitTest {
    private fun alanlar(vararg s: Satir) = Kartvizit.ayir(s.toList()).associate { it.alan to it }

    @Test
    fun tipikKartvizit() {
        val l = Kartvizit.ayir(listOf(
            Satir("Mehmet Aydın", 60), Satir("Satış Müdürü", 22), Satir("AYDIN YAPI LTD. ŞTİ.", 30),
            Satir("GSM: 0532 418 22 18", 20), Satir("Tel: (0312) 444 55 66", 20), Satir("Faks: 0312 444 55 67", 20),
            Satir("mehmet@aydinyapi.com.tr", 20), Satir("www.aydinyapi.com.tr", 20), Satir("Kızılay Mah. 12/4 Çankaya", 18),
        ))
        val m = l.groupBy { it.alan }
        assertEquals("Mehmet Aydın", m[Alan.AD]!!.single().metin)
        assertEquals("Aydın Yapı Ltd. Şti.", m[Alan.SIRKET]!!.single().metin)
        assertEquals("Satış Müdürü", m[Alan.SIRKET]!!.single().unvan)
        assertEquals("0532 418 22 18", m[Alan.CEP]!!.single().metin)
        assertEquals("0312 444 55 66", m[Alan.IS]!!.single().metin)
        assertEquals("0312 444 55 67", m[Alan.FAKS]!!.single().metin)
        assertEquals("mehmet@aydinyapi.com.tr", m[Alan.EPOSTA]!!.single().metin)
        assertEquals(Alan.AD, l.first().alan)
    }

    @Test
    fun ayniSatirdaIkiNumaraEtiketleriyle() {
        val l = Kartvizit.ayir(listOf(Satir("GSM: 0532 418 22 18  Tel: 0312 444 55 66")))
        assertEquals(listOf(Alan.CEP, Alan.IS), l.map { it.alan })
    }

    @Test
    fun etiketsizNumaraBaşHanesineGore() {
        assertEquals(Alan.CEP, Kartvizit.numaraTuru("", "+90 544 111 22 33"))
        assertEquals(Alan.IS, Kartvizit.numaraTuru("", "0216 555 44 33"))
        assertEquals("0544 111 22 33", Kartvizit.bicim("+90 (544) 111-22-33"))
        assertEquals("0216 555 44 33", Kartvizit.bicim("0216.555.44.33"))
    }

    @Test
    fun adEnBuyukYazilanVeUnvanOnEkiAtilir() {
        val a = alanlar(Satir("Ankara Şubesi", 18), Satir("Av. Zeynep Kaya Demir", 40), Satir("Hukuk Bürosu Kaya", 24))
        assertEquals("Zeynep Kaya Demir", a[Alan.AD]!!.metin)
        assertEquals(Alan.SIRKET, a[Alan.SIRKET]!!.alan)
        assertTrue(Kartvizit.adOlabilir("AHMET YILMAZ"))
        assertFalse(Kartvizit.adOlabilir("Kat 3 No 12"))
        assertEquals("Ahmet Yılmaz", Kartvizit.duzelt("AHMET YILMAZ"))
        assertEquals("İnşaat Işık", Kartvizit.duzelt("İNŞAAT IŞIK"))
    }

    @Test
    fun formaAktarFormdakiNumarayiKorurVeTuruGunceller() {
        val f = KisiKaydi.Form(numaralar = listOf(KisiKaydi.Numara("05324182218")))
        val l = Kartvizit.ayir(listOf(Satir("Mehmet Ali Aydın", 50), Satir("Tel: 0532 418 22 18"), Satir("0312 444 55 66")))
        val y = Kartvizit.formaAktar(f, l)
        assertEquals("Mehmet Ali", y.ad); assertEquals("Aydın", y.soyad)
        assertEquals(2, y.numaralar.size)
        assertEquals("05324182218", y.numaralar[0].numara)
    }

    @Test
    fun hesapSecimi() {
        val tel = KisiKaydi.Hesap("vnd.sec.contact.phone", "vnd.sec.contact.phone", "Telefon", 3, false)
        val sam = KisiKaydi.Hesap("com.osp.app.signin", "a@b", "Samsung hesabı", 9, false)
        val goo = KisiKaydi.Hesap("com.google", "x@gmail.com", "Google", 5, false)
        val l = KisiKaydi.sirala(listOf(goo, tel, sam))
        assertEquals(listOf(tel, sam, goo), l)
        assertEquals(sam, KisiKaydi.secili(l, ""))
        assertEquals(goo, KisiKaydi.secili(l, goo.anahtar))
        assertEquals(null, KisiKaydi.secili(l, KisiKaydi.SOR))
        assertEquals(KisiKaydi.HesapTuru.SIM, KisiKaydi.hesapTuru("vnd.sec.contact.sim2"))
    }

    /**
     * Android'in düzenli ifade motoru (ICU) yalnız i, m, s, x (ve w) satır içi bayraklarını kesin tanır; (?U) gibi JVM'e özgü bir
     * bayrak telefonda sınıfın açılışında çöker (0.3.2-7f7a3c6'da kaydet/düzenle ekranı). JVM testleri bunu yakalamadığı için
     * kaynaklardaki bayraklar burada denetlenir.
     */
    @Test fun regexBayraklariAndroiddeGecerli() {
        val kok = java.io.File("src/main/java")
        val bayrak = Regex("""\(\?([a-zA-Z-]+)[:)]""")
        val gecersiz = kok.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            f.readLines().withIndex().flatMap { (i, satir) ->
                bayrak.findAll(satir).map { it.groupValues[1] }.filter { b -> b.any { it !in "imsx-" } }
                    .map { "${f.name}:${i + 1} (?$it)" }.toList()
            }
        }.toList()
        assertTrue("Android'de geçersiz regex bayrağı: $gecersiz", gecersiz.isEmpty())
    }
}
