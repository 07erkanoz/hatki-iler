package com.erkan.hat.ui

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.FolioBaglantisi
import com.erkan.hat.FolioKarti
import com.erkan.hat.KiraMeta
import com.erkan.hat.Tercih
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class FolioAyarTest {
    @Before fun hazirla() {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        c.getSharedPreferences("hat", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        Tercih.baslat(c)
        FolioAyar.baslat()
        // Tercih'in tercih dosyası testler arasında aynı kalır: değiştirilenler varsayılana döner.
        FolioAyar.durusmaAdet = 3; FolioAyar.isAdet = 3; FolioAyar.acilisSekme = 0
        FolioAyar.sekmeSirasi = FolioSekme.entries; FolioAyar.gizliSekmeler = emptySet()
        FolioAyar.kisiYaz("m1", FolioKisi())
    }

    @Test fun genelAyarVarsayilanlari() {
        val g = FolioAyar.gorunum("m1")
        assertTrue(FolioAyar.kartGoster)
        assertEquals(3, g.durusmaAdet)
        assertEquals(3, g.isAdet)
        assertEquals(15, g.sureGun)
        assertFalse("para başta kapalı", g.ucret)
        assertEquals(1, g.kilit)
        assertNull(g.dosyalar)
    }

    @Test fun kisiyeOzelGenelinUstuneYazar() {
        FolioAyar.durusmaAdet = 5
        FolioAyar.kisiYaz("m1", FolioKisi(FolioKisiModu.OZEL, isAdet = -1, ucret = true, dosyalar = setOf("k1")))
        val g = FolioAyar.gorunum("m1")
        assertEquals("kişide yoksa genel", 5, g.durusmaAdet)
        assertEquals(-1, g.isAdet)
        assertTrue(g.ucret)
        assertEquals(setOf("k1"), g.dosyalar)
        // Başka müvekkil ve "Genel ayar" modu genel ayarı kullanır.
        assertEquals(3, FolioAyar.gorunum("m2").isAdet)
        FolioAyar.kisiYaz("m1", FolioKisi(FolioKisiModu.GENEL, isAdet = -1))
        assertEquals(3, FolioAyar.gorunum("m1").isAdet)
    }

    @Test fun kisiAyariSaklanirVeOkunur() {
        val k = FolioKisi(FolioKisiModu.OZEL, 1, 0, 30, false, true, 2, setOf("a", "b"))
        assertEquals(k, FolioKisi.coz(k.json()))
        FolioAyar.kisiYaz("m9", k)
        FolioAyar.baslat()
        assertEquals(k, FolioAyar.kisi("m9"))
        assertEquals(FolioKisi(), FolioKisi.coz("bozuk"))
    }

    @Test fun sekmelerSiraliVeGizlenebilir() {
        FolioAyar.sekmeSirasi = listOf(FolioSekme.TAKVIM, FolioSekme.NOTLAR, FolioSekme.DOSYALAR, FolioSekme.HESAP)
        FolioAyar.gizliSekmeler = setOf(FolioSekme.HESAP)
        FolioAyar.acilisSekme = FolioSekme.HESAP.ordinal
        val g = FolioAyar.gorunum(null)
        assertEquals(listOf(FolioSekme.TAKVIM, FolioSekme.NOTLAR, FolioSekme.DOSYALAR), g.sekmeler)
        assertEquals("gizli sekme açılış olamaz", FolioSekme.TAKVIM, g.acilisSekme)
        assertEquals(listOf(FolioSekme.NOTLAR, FolioSekme.DOSYALAR, FolioSekme.TAKVIM, FolioSekme.HESAP), FolioAyar.sirala("3,x,3"))
    }

    @Test fun secilenDosyalaraSuzulur() {
        val a = FolioOrnek.ayrinti.suz(setOf("k1"))
        assertEquals(listOf("k1"), a.dosyalar.map { it.key })
        assertTrue(a.takvim.all { it.key == "k1" })
        assertTrue("dosyasız iş kalır", a.isler.any { it.key.isEmpty() })
        assertTrue("özet hesap satırı kalır", a.ozet != null)
        assertEquals(FolioOrnek.ayrinti, FolioOrnek.ayrinti.suz(null))
    }

    @Test fun dosyaAramasi() {
        val d = FolioOrnek.ayrinti.dosyalar
        assertEquals(listOf("k4"), d.filter { dosyaUyar(it, "iş mah") }.map { it.key })
        assertEquals(listOf("k2"), d.filter { dosyaUyar(it, "YILDIZ") }.map { it.key })
        assertEquals(listOf("k1"), d.filter { dosyaUyar(it, "412") }.map { it.key })
        assertEquals(d.size, d.count { dosyaUyar(it, " ") })
    }

    @Test fun notDegerleriSozlesmeyeUyar() {
        val n = FolioOrnek.not
        val v = FolioBaglantisi.degerler(FolioKarti("m1", "Selin"), "h1", n, KiraMeta(360, 1000, true, "gelen", "", "normal", 0))
        assertEquals("m1", v.getAsString("MID"))
        assertEquals("h1", v.getAsString("HAT_ID"))
        assertEquals("k1", v.getAsString("DOSYA_KEYLER"))
        assertEquals("durusma_once", v.getAsString("HATIRLAT"))
        assertEquals(360L, v.getAsLong("SURE_SN"))
        assertEquals(1000L, v.getAsLong("BASLANGIC_MS"))
        assertEquals("gelen", v.getAsString("YON"))
    }

    @Test fun cokluMuvekkilOncelikSirasi() {
        val kisi = FolioKarti("m1", "Selin", dosya = 2, acik = 1)
        val sirket = FolioKarti("m2", "Selin Ltd.", kurum = true, dosya = 5, acik = 3)
        val kapali = FolioKarti("m3", "Eski", dosya = 9, acik = 0)
        assertEquals(listOf(sirket, kisi, kapali), FolioBaglantisi.oncelikSirasi(listOf(kisi, kapali, sirket, kisi)))
    }

    @Test fun gizlenenMuvekkilVarsaKalanKendiligindenSecilmez() {
        val kisi = FolioKarti("m1", "Selin")
        val sirket = FolioKarti("m2", "Selin Ltd.", kurum = true)
        assertEquals(kisi, FolioBaglantisi.kendiligindenSecilen(listOf(kisi), listOf(kisi)))
        assertNull(FolioBaglantisi.kendiligindenSecilen(listOf(kisi), emptyList()))
        // Şirket "gösterme" olsa da numara iki müvekkilin: kişi kendiliğinden seçilmez, sorulur.
        assertNull(FolioBaglantisi.kendiligindenSecilen(listOf(sirket, kisi), listOf(kisi)))
        assertNull(FolioBaglantisi.kendiligindenSecilen(listOf(sirket, kisi), listOf(sirket, kisi)))
    }

    @Test fun cokluMuvekkildeSecilmedenTaslakBaglanmaz() {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        val kisi = FolioKarti("m1", "Selin", dosya = 2, acik = 1)
        val sirket = FolioKarti("m2", "Selin Ltd.", kurum = true, dosya = 5, acik = 3)
        FolioBaglantisi.ornekAdaylar("a1", listOf(sirket, kisi))
        // Seçim yokken not yazılsa da kart yok: taslak hiçbir müvekkile gitmez.
        FolioBaglantisi.notDegisti(c, "a1", com.erkan.hat.FolioNotu(1000, not = "deneme"))
        assertNull(FolioBaglantisi.kartlar.value["a1"])
        // Listede olmayan müvekkil seçilemez.
        FolioBaglantisi.adaySec(c, "a1", FolioKarti("m9", "Başka"))
        assertNull(FolioBaglantisi.kartlar.value["a1"])
        FolioBaglantisi.adaySec(c, "a1", kisi)
        assertEquals("m1", FolioBaglantisi.kartlar.value["a1"]?.mid)
        assertNull(FolioBaglantisi.adaylar.value["a1"])
        FolioBaglantisi.ornekKoy("a1", null, null)
    }

    @Test fun folioYukluDegilseHicbirSeyYapilmaz() {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertFalse(FolioBaglantisi.yuklu(c))
        assertNull(FolioBaglantisi.kisidenBul(c, listOf("05550000001")))
    }
}
