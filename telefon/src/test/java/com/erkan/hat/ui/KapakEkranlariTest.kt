package com.erkan.hat.ui

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.EkranDurusu
import org.junit.Rule
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import org.junit.Test
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Kapak ekranı (dar) boyutunda ana ekranların resimleri. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w384dp-h820dp-xhdpi")
open class KapakEkranlariTest {
    @get:Rule val kural = createComposeRule()
    open val on = "kapak"

    @Test fun aramalarDuz() { gorunumuHazirla(); sesTanimaVar(); aramalar("aramalar-duz") }
    @Test fun aramalarMica() { gorunumuHazirla(ArkaPlan.MICA); aramalar("aramalar-mica") }

    private fun aramalar(ad: String) = kural.cek("$on-$ad") {
        AramalarEkrani(Ornek.gecmis, Ornek.rehber, hazir = true, eksikIzin = false, sadeceCevapsiz = false,
            filtreDegistir = {}, arama = "", aramaDegistir = {}, kisiAc = {}, ayarlarAc = {})
    }

    /** Liste kaydırılınca beliren küçük başlık çubuğu, Mica'da. */
    @Test fun aramalarMicaKaydirilmis() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.mainClock.autoAdvance = false
        kural.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().arkaPlanZemini()) {
            AramalarEkrani(Ornek.gecmis, Ornek.rehber, hazir = true, eksikIzin = false, sadeceCevapsiz = false,
                filtreDegistir = {}, arama = "", aramaDegistir = {}, kisiAc = {}, ayarlarAc = {})
        } }
        kural.mainClock.advanceTimeBy(900)
        kural.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.3f, durationMillis = 300) }
        kural.mainClock.advanceTimeBy(1500)
        kural.onRoot().captureRoboImage("build/ekranlar/$on-aramalar-mica-kaydirilmis.png")
    }

    @Test fun rehber() { gorunumuHazirla(); sesTanimaVar(); kural.cek("$on-rehber") { RehberEkrani(Ornek.rehber, {}, {}) } }

    /** Harf başlığının arkasında koyu şerit olmamalı: yerindeyken zeminsiz, üste yapışınca Mica'nın parçası. */
    @Test fun rehberMica() = rehberSaydam(ArkaPlan.MICA, "rehber-mica", kaydir = false)
    @Test fun rehberMicaKaydirilmis() = rehberSaydam(ArkaPlan.MICA, "rehber-mica-kaydirilmis", kaydir = true)

    private fun rehberSaydam(arka: ArkaPlan, ad: String, kaydir: Boolean) {
        gorunumuHazirla(arka)
        val rehber = Ornek.rehber + (1..9).map { com.erkan.hat.Kisi("Ayşe Komşu $it", "0541000000$it", 100L + it) }
        kural.mainClock.autoAdvance = false
        kural.setContent { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().arkaPlanZemini()) {
            RehberEkrani(rehber, {}, {})
        } }
        kural.mainClock.advanceTimeBy(900)
        if (kaydir) kural.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.3f, durationMillis = 300) }
        kural.mainClock.advanceTimeBy(1500)
        kural.onRoot().captureRoboImage("build/ekranlar/$on-$ad.png")
    }

    /** Arama kutusundaki mikrofon yalnız telefonda ses tanıma varsa görünür. */
    private fun sesTanimaVar() {
        val pm = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().packageManager
        val ad = android.content.ComponentName("ornek.ses", "ornek.ses.Tanima")
        org.robolectric.Shadows.shadowOf(pm).apply {
            addActivityIfNotPresent(ad)
            addIntentFilterForActivity(ad, android.content.IntentFilter(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .apply { addCategory(android.content.Intent.CATEGORY_DEFAULT) })
        }
    }

    /** Tuş takımında dörtten çok eşleşme: liste kayar, beşincinin ucu görünür. */
    @Test fun tuslarCokEslesme() {
        gorunumuHazirla()
        val rehber = Ornek.rehber + (1..6).map { com.erkan.hat.Kisi("Ayşe Komşu $it", "0541000000$it", 100L + it) }
        kural.cek("$on-tuslar-cok") {
            androidx.compose.animation.AnimatedVisibility(true) { TuslarEkrani(rehber, "29", {}, {}, {}, {}) }
        }
    }

    /** Rehberde yazarak arama: en iyi eşleşme üstte, harf başlığı yok; kısaltma da bulunur. */
    @Test fun rehberArarken() {
        gorunumuHazirla()
        val rehber = listOf(com.erkan.hat.Kisi("Hsyn Usta", "05410000001", 101)) + Ornek.rehber
        kural.setContent { RehberEkrani(rehber, {}, {}) }
        kural.waitForIdle()
        kural.onNode(androidx.compose.ui.test.hasText(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().getString(com.erkan.hat.R.string.ara_ipucu))).performClick()
        kural.waitForIdle()
        kural.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("HSYN")
        kural.waitForIdle()
        kural.onNodeWithText("Hsyn Usta").assertExists()
        kural.onNodeWithText("Hüseyin Ali Akça Batuhan Kiracı").assertExists()
        kural.onNodeWithText("Murat Altınel").assertDoesNotExist()
        kural.onRoot().captureRoboImage("build/ekranlar/$on-rehber-ararken.png")
    }

    /** Aramada: eşleşen kişiler, açık süzgeç uyarısı ve geçmiş sonucu. */
    @Test fun aramalarArarken() {
        gorunumuHazirla()
        kural.cek("$on-aramalar-ararken") {
            AramalarEkrani(Ornek.gecmis, Ornek.rehber, hazir = true, eksikIzin = false, sadeceCevapsiz = true,
                filtreDegistir = {}, arama = "A", aramaDegistir = {}, kisiAc = {}, ayarlarAc = {})
        }
    }

    /** Kaydet ekranı: kapakta tam sayfa; iç ekranda sağ bölme genişliğinde (52%). */
    @Test fun kisiKaydetMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-kisi-kaydet-mica") {
            if (on == "ic") androidx.compose.foundation.layout.Row {
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.fillMaxWidth(0.48f))
                KisiKaydetEkrani("05324182218", genis = true, kapat = {}, kaydedildi = {})
            } else KisiKaydetEkrani("05324182218", genis = false, kapat = {}, kaydedildi = {})
        }
    }

    @Test fun kisiDuzenleMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        val samsung = com.erkan.hat.KisiKaydi.Hesap("com.osp.app.signin", "kisisel@ornek", "Samsung hesabı", 0, false)
        val google = com.erkan.hat.KisiKaydi.Hesap("com.google", "kisisel@ornek", "Google", 0, false)
        val f = com.erkan.hat.KisiKaydi.Form("Mehmet", "Aydın", listOf(com.erkan.hat.KisiKaydi.Numara("0532 418 22 18", 2, 11),
            com.erkan.hat.KisiKaydi.Numara("0312 444 55 66", 3, 12)), "Aydın Yapı Ltd. Şti.", "Satış Müdürü", "mehmet@ornek-firma")
        val l = listOf(com.erkan.hat.KisiKaydi.HamKayit(1, samsung, f, 10, 13, 14, 0, 2, true, true, false),
            com.erkan.hat.KisiKaydi.HamKayit(2, google, f.copy(numaralar = f.numaralar.take(1), sirket = "", unvan = ""), 20, 0, 0, 0, 1, false, true, false))
        kural.cek("$on-kisi-duzenle-mica") {
            if (on == "ic") androidx.compose.foundation.layout.Row {
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.fillMaxWidth(0.48f))
                KisiKaydetEkrani("05324182218", genis = true, kapat = {}, kaydedildi = {}, kisiId = 5, ornekHamlar = l)
            } else KisiKaydetEkrani("05324182218", genis = false, kapat = {}, kaydedildi = {}, kisiId = 5, ornekHamlar = l)
        }
    }

    @Test fun kisi() {
        gorunumuHazirla()
        kural.cek("$on-kisi") {
            KisiEkrani("Murat Altınel", "05447428205", Ornek.gecmis.filter { it.ad == "Murat Altınel" }, false,
                geri = {}, ara = {}, mesaj = {}, favoriDegistir = {})
        }
    }

    /** İlişki şeridi için örnek geçmiş: 2023 Mart'tan bugüne, 2024 baharında 4 aylık sessizlik, notlar ve doğum günü. */
    private fun seritOrnegi(): Pair<List<com.erkan.hat.Kayit>, SeritVerisi> {
        val bolge = java.time.ZoneId.systemDefault()
        val r = java.util.Random(7)
        val bas = java.time.LocalDateTime.of(2023, 3, 12, 19, 5).atZone(bolge).toInstant().toEpochMilli()
        val simdi = System.currentTimeMillis()
        val sessiz = java.time.LocalDate.of(2024, 3, 10).atStartOfDay(bolge).toInstant().toEpochMilli() ..
            java.time.LocalDate.of(2024, 7, 18).atStartOfDay(bolge).toInstant().toEpochMilli()
        val l = mutableListOf<com.erkan.hat.Kayit>()
        var z = bas
        while (z < simdi) {
            if (z !in sessiz) {
                val t = r.nextFloat()
                val tur = if (t < 0.12f) com.erkan.hat.KayitTuru.CEVAPSIZ else if (t < 0.55f) com.erkan.hat.KayitTuru.GELEN else com.erkan.hat.KayitTuru.GIDEN
                val sure = if (tur == com.erkan.hat.KayitTuru.CEVAPSIZ) 0 else 20 + (r.nextFloat() * r.nextFloat() * 1500).toInt()
                l += com.erkan.hat.Kayit("05447428205", "Murat Altınel", tur, z, sure)
            }
            z += ((2 + r.nextInt(9)) * 86_400_000L) + r.nextInt(36_000_000)
        }
        l += com.erkan.hat.Kayit("05447428205", "Murat Altınel", com.erkan.hat.KayitTuru.GELEN,
            java.time.LocalDateTime.of(2024, 8, 14, 22, 41).atZone(bolge).toInstant().toEpochMilli(), 4328)
        val notlar = listOf(
            com.erkan.hat.Not(java.time.LocalDateTime.of(2024, 8, 14, 23, 55).atZone(bolge).toInstant().toEpochMilli(), "Taşınma işi konuşuldu, eylül sonu yardım edeceğim."),
            com.erkan.hat.Not(java.time.LocalDateTime.of(2023, 11, 2, 18, 0).atZone(bolge).toInstant().toEpochMilli(), "Kira sözleşmesini gönderecek."),
            com.erkan.hat.Not(java.time.LocalDateTime.of(2025, 4, 20, 12, 0).atZone(bolge).toInstant().toEpochMilli(), "Bayramda ziyaret."))
        val liste = l.sortedByDescending { it.zaman }
        return liste to seritHesapla(liste, notlar, "--06-20", simdi)!!
    }

    @Test fun kisiSeridi() {
        gorunumuHazirla(ArkaPlan.MICA)
        Gorunum.iliskiSeridi = true
        val (l, v) = seritOrnegi()
        kural.cek("$on-kisi-serit", ms = 1500) {
            KisiEkrani("Murat Altınel", "05447428205", l, false, geri = {}, ara = {}, mesaj = {}, favoriDegistir = {}, seritOrnek = v)
        }
    }

    @Test fun kisiSeritSayfasi() {
        gorunumuHazirla(ArkaPlan.MICA)
        val (_, v) = seritOrnegi()
        kural.cek("$on-kisi-serit-sayfa") { SeritSayfasi("Murat Altınel", v, {}) {} }
    }

    @Test fun kisiSeritGunu() {
        gorunumuHazirla(ArkaPlan.MICA)
        val (_, v) = seritOrnegi()
        kural.cek("$on-kisi-serit-gun") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().background(Renk.Yuzey2)) {
                GunKarti("Murat Altınel", v.enUzun!!, v) {}
            }
        }
    }

    @Test fun kisiMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-kisi-mica") {
            KisiEkrani("Murat Altınel", "05447428205", Ornek.gecmis.filter { it.ad == "Murat Altınel" }, false,
                geri = {}, ara = {}, mesaj = {}, favoriDegistir = {})
        }
    }

    @Test fun gelenArama() {
        gorunumuHazirla()
        kural.cek("$on-gelen") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {})
        }
    }

    @Test fun gelenTemaHalka() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-halka") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HALKA)
        }
    }

    @Test fun gelenTemaSade() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-sade") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.SADE)
        }
    }

    @Test fun gelenTemaFoto() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-foto") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.FOTO)
        }
    }

    @Test fun gelenTemaYorunge() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-yorunge") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE)
        }
    }

    @Test fun gelenTemaIsik() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-isik") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.ISIK)
        }
    }

    @Test fun gelenTemaHat() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-hat") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HAT)
        }
    }

    @Test fun gelenTemaIz() {
        gorunumuHazirla()
        kural.cek("$on-gelen-tema-iz") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.IZ)
        }
    }

    @Test fun gelenTemaIzMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-gelen-tema-iz-mica") {
            GelenEkrani("Murat Altınel", "05447428205", 1, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.IZ)
        }
    }

    /** Hat izi avatarları: fotoğrafsız kişilerde harf yerine iz. */
    @Test fun rehberIz() {
        gorunumuHazirla()
        izli { kural.cek("$on-rehber-iz") { RehberEkrani(Ornek.rehber, {}, {}) } }
    }

    @Test fun aramalarIz() { gorunumuHazirla(); izli { aramalar("aramalar-iz") } }

    /** Tercih testler arasında kalıcı: açılan ayar öteki ekranlara sızmasın. */
    private fun izli(cek: () -> Unit) {
        Gorunum.avatarIzi = true
        try { cek() } finally { Gorunum.avatarIzi = false }
    }

    @Test fun kisiIz() {
        gorunumuHazirla()
        izli { kural.cek("$on-kisi-iz") {
            KisiEkrani("Murat Altınel", "05447428205", Ornek.gecmis.filter { it.ad == "Murat Altınel" }, false,
                geri = {}, ara = {}, mesaj = {}, favoriDegistir = {})
        } }
    }

    @Test fun ayarlarTemaIz() {
        gorunumuHazirla()
        izli { kural.cek("$on-ayarlar-tema-iz") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.TEMA) { _, _, _ -> }
        } }
    }

    /** Kişiye özel resim afişi (uydurma portre) ve Ayarlar > Arama görselleri > Afiş ekranı seçimi. */
    private fun ozelAfis(ad: String, stil: com.erkan.hat.AfisEkrani, renk: Boolean = false, arka: GelenArka = GelenArka.HALKA) {
        gorunumuHazirla()
        com.erkan.hat.Afisler.baslat(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        com.erkan.hat.Afisler.ekranStili = stil
        com.erkan.hat.Afisler.afisRengi = renk
        com.erkan.hat.Afisler.yuzuOneAl = true
        val ornek = javaClass.getResourceAsStream("/portre-ornek.png")!!.use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
        kural.cek("$on-gelen-afis-$ad") {
            GelenEkrani("AŞKIM", "05550000000", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = arka, ozelOrnek = ornek)
        }
    }

    @Test fun gelenAfisKenar() = ozelAfis("kenar", com.erkan.hat.AfisEkrani.KENAR)
    @Test fun gelenAfisHalka() = ozelAfis("halka", com.erkan.hat.AfisEkrani.HALKA)
    @Test fun gelenAfisHalkaSade() = ozelAfis("halka-sade", com.erkan.hat.AfisEkrani.HALKA, arka = GelenArka.SADE)
    @Test fun gelenAfisKlasik() = ozelAfis("klasik", com.erkan.hat.AfisEkrani.KLASIK)
    @Test fun gelenAfisRenk() = ozelAfis("renk", com.erkan.hat.AfisEkrani.KENAR, renk = true)

    /** Genel videonun kapağı yerine: mor-mavi ışıklı örnek resim (video testte oynamaz). */
    private fun genelOrnek(): androidx.compose.ui.graphics.ImageBitmap {
        val b = android.graphics.Bitmap.createBitmap(270, 585, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(0xFF12163A.toInt())
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader = android.graphics.RadialGradient(70f, 150f, 220f, 0xFF7AA8FF.toInt(), 0x007AA8FF, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 270f, 585f, p)
        p.shader = android.graphics.RadialGradient(200f, 400f, 260f, 0xFFA073E0.toInt(), 0x00A073E0, android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, 270f, 585f, p)
        return b.asImageBitmap()
    }

    // Mockup 80: yeni cevaplama stilleri, cam her zeminde (genel video ve videosuz tema).
    @Test fun gelenCevapYukariGenel() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-cevap-yukari-genel") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE,
                cevaplama = GelenCevaplama.YUKARI, genelOrnek = ornek)
        }
    }

    /** Hareketle gezinmede düğmeler "ana ekrana dön" bölgesinden uzakta. */
    @Test fun gelenCevapYukariHareketle() {
        gorunumuHazirla()
        android.provider.Settings.Secure.putInt(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().contentResolver, "navigation_mode", 2)
        kural.cek("$on-gelen-cevap-yukari-hareketle") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE, cevaplama = GelenCevaplama.YUKARI)
        }
        val kok = kural.onRoot().fetchSemanticsNode().boundsInRoot.bottom
        val dugme = kural.onNode(androidx.compose.ui.test.hasContentDescription("Cevaplamak için yukarı kaydır") and androidx.compose.ui.test.hasClickAction())
            .fetchSemanticsNode().boundsInRoot.bottom
        org.junit.Assert.assertTrue("${kok - dugme}", kok - dugme >= 56 * 2) // xhdpi: 2 px/dp
    }

    @Test fun gelenCevapKapsulGenel() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-cevap-kapsul-genel") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.ISIK,
                cevaplama = GelenCevaplama.KAPSUL, genelOrnek = ornek)
        }
    }

    @Test fun gelenCevapCemberTema() {
        gorunumuHazirla()
        kural.cek("$on-gelen-cevap-cember-tema") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.ISIK,
                cevaplama = GelenCevaplama.CEMBER)
        }
    }

    /** Sürüklerken (parmak kalkmadan): Çember'de düğme cevapla hedefine çekilmiş, Yukarı kaydır'da eşik geçilmiş. */
    @Test fun gelenCevapCemberSurukle() = suruklerken(GelenCevaplama.CEMBER, "Ortadaki düğmeyi bir yöne sürükle",
        androidx.compose.ui.geometry.Offset(150f, 30f), "cember")
    @Test fun gelenCevapYukariSurukle() = suruklerken(GelenCevaplama.YUKARI, "Cevaplamak için yukarı kaydır",
        androidx.compose.ui.geometry.Offset(0f, -190f), "yukari")

    private fun suruklerken(stil: GelenCevaplama, etiket: String, yol: androidx.compose.ui.geometry.Offset, ad: String) {
        gorunumuHazirla()
        kural.mainClock.autoAdvance = false
        kural.setContent {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE, cevaplama = stil)
        }
        kural.mainClock.advanceTimeBy(1500)
        kural.onNode(androidx.compose.ui.test.hasContentDescription(etiket) and androidx.compose.ui.test.hasClickAction())
            .performTouchInput {
                down(center)
                repeat(10) { moveBy(yol / 10f); advanceEventTime(16) }
            }
        kural.mainClock.advanceTimeBy(600)
        kural.onRoot().captureRoboImage("build/ekranlar/$on-gelen-cevap-$ad-surukle.png")
    }

    @Test fun gelenCevapKaydiriciTema() {
        gorunumuHazirla()
        kural.cek("$on-gelen-cevap-kaydirici-tema") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE,
                cevaplama = GelenCevaplama.KAYDIRICI)
        }
    }

    @Test fun gelenGenelHalka() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-halka") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HALKA, genelOrnek = ornek)
        }
    }

    @Test fun gelenGenelSade() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-sade") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.SADE, genelOrnek = ornek)
        }
    }

    @Test fun gelenGenelFoto() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-foto") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.FOTO, genelOrnek = ornek)
        }
    }

    @Test fun gelenGenelYorunge() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-yorunge") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE, genelOrnek = ornek)
        }
    }

    @Test fun gelenGenelIsik() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-isik") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.ISIK, genelOrnek = ornek)
        }
    }

    @Test fun gelenGenelHat() {
        gorunumuHazirla()
        val ornek = genelOrnek()
        kural.cek("$on-gelen-genel-hat") {
            GelenEkrani("AŞKIM", "05323979400", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HAT, genelOrnek = ornek)
        }
    }

    @Test fun gelenBilinmeyen() {
        gorunumuHazirla()
        kural.cek("$on-gelen-bilinmeyen") {
            GelenEkrani("0850 222 33 44", "08502223344", 1, false, {}, {}, {}, {}, {}, {}, {}, dogrulama = 1)
        }
    }

    @Test fun istatistik() {
        gorunumuHazirla()
        val simdi = System.currentTimeMillis()
        val ornek = Ornek.gecmis.mapIndexed { i, k ->
            com.erkan.hat.Istatistik.Satir(k.numara, k.ad, k.tur, simdi - i * 3_600_000L, if (k.sure > 0) k.sure * 7 else 0, k.hat)
        }
        kural.cek("$on-istatistik") { IstatistikEkrani({}, ornek) }
    }

    @Test fun ayarlarHesaplar() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-ayarlar-hesaplar") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.HESAPLAR) { _, _, _ -> }
        }
    }

    @Test fun fotoKirpma() {
        gorunumuHazirla(ArkaPlan.MICA)
        val d = java.io.File.createTempFile("portre", ".png")
        javaClass.getResourceAsStream("/portre-ornek.png")!!.use { g -> d.outputStream().use { g.copyTo(it) } }
        // Resim arka planda açılır: gerçek zamanda biraz beklenir.
        kural.mainClock.autoAdvance = false
        kural.setContent {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().arkaPlanZemini()) {
                FotoKirpma(android.net.Uri.fromFile(d), 720, androidx.compose.ui.Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    {}, {}, {}, "Örnek Kişi") {}
            }
        }
        repeat(30) { Thread.sleep(100); kural.mainClock.advanceTimeBy(100) }
        kural.onRoot().captureRoboImage("build/ekranlar/$on-foto-kirpma.png")
    }

    @Test fun rehberGeriAl() {
        gorunumuHazirla()
        KisiSilme.ornek(KisiSilme.Bekleyen(9, "Zafer Şenli", "Telefon · kisisel@gmail.com", android.os.SystemClock.uptimeMillis()))
        try {
            kural.cek("$on-rehber-geri-al") {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                    RehberEkrani(Ornek.rehber, {}, {})
                    GeriAlCubugu(androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 20.dp))
                }
            }
        } finally { KisiSilme.ornek(null) }
    }

    /** Arama görselleri: afiş kutuları (renk afişi kendi görseliyle, dosyası olmayanlar harf avatarıyla). */
    @Test fun ayarlarAfisVitrini() {
        gorunumuHazirla()
        val a = com.erkan.hat.Afisler
        a.baslat(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        a.yaz("05550000001", com.erkan.hat.Afis(com.erkan.hat.AfisTuru.RENK, palet = 1, numara = "05550000001"))
        a.yaz("05550000002", com.erkan.hat.Afis(com.erkan.hat.AfisTuru.VIDEO, numara = "05550000002"))
        a.yaz("05550000003", com.erkan.hat.Afis(com.erkan.hat.AfisTuru.RENK, palet = 3, numara = "05550000003"))
        kural.cek("$on-ayarlar-afis-vitrini", ms = 1500) {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.GORSELLER) { _, _, _ -> }
        }
    }

    @Test fun ayarlarYedek() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-yedek") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.YEDEK) { _, _, _ -> }
        }
    }

    @Test fun ayarlarEngel() {
        gorunumuHazirla()
        com.erkan.hat.AramaKurallari.sessizSaat = true
        kural.cek("$on-ayarlar-engel") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.ENGEL) { _, _, _ -> }
        }
    }

    @Test fun gorusme() {
        gorunumuHazirla()
        kural.cek("$on-gorusme") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL)
        }
    }

    /** Giden arama, karşı taraf henüz açmadan (aranıyor). */
    @Test fun gorusmeAraniyor() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-araniyor") {
            GorusmeEkrani("AŞKIM", "05550000000", baglandi = false, baglanma = 0L,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL)
        }
    }

    /** Giden arama, kişiye özel afişle: gelen aramanın afiş düzeni, görüşme düğmeleriyle. */
    @Test fun gorusmeAraniyorAfis() {
        gorunumuHazirla()
        com.erkan.hat.Afisler.baslat(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        com.erkan.hat.Afisler.ekranStili = com.erkan.hat.AfisEkrani.KENAR
        com.erkan.hat.Afisler.afisRengi = false
        com.erkan.hat.Afisler.yuzuOneAl = true
        val ornek = javaClass.getResourceAsStream("/portre-ornek.png")!!.use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
        kural.cek("$on-gorusme-araniyor-afis") {
            GorusmeEkrani("AŞKIM", "05550000000", baglandi = false, baglanma = 0L,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL, afisOrnek = ornek)
        }
    }

    @Test fun gorusmeTemaHalkalar() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-halkalar") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.HALKALAR)
        }
    }

    @Test fun gorusmeTemaPano() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-pano") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.PANO)
        }
    }

    @Test fun gorusmeTemaYildiz() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-yildiz") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.YILDIZ)
        }
    }

    @Test fun gorusmeTemaKart() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-kart") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.KART)
        }
    }

    @Test fun gorusmeTemaTopo() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-topo") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.TOPO)
        }
    }

    @Test fun gorusmeTemaKum() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-tema-kum") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                temaOrnek = GorusmeTemasi.KUM)
        }
    }

    @Test fun gorusmeMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-gorusme-mica") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL)
        }
    }

    @Test fun gorusmeIkinciGelen() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-ikinci-gelen") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                bekleyenGelen = com.erkan.hat.Arama(com.erkan.hat.AramaHali.CALIYOR, "05323979400", "g2"),
                bekletVeCevapla = {}, kapatVeCevapla = {}, bekleyenReddet = {})
        }
    }

    @Test fun gorusmeIkiArama() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-iki-arama") {
            GorusmeEkrani("AŞKIM", "05323979400", baglandi = true, baglanma = System.currentTimeMillis() - 18_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                ek = com.erkan.hat.Ek(diger = "05447428205", digerKimlik = "m1", birlesebilir = true, bekletilebilir = true,
                    digerBaglanma = System.currentTimeMillis() - 271_000, digerBeklemede = true),
                degistir = {}, birlestir = {}, digerKapat = {}, aramaEkle = {})
        }
    }

    // Ayar açıkken: iç ekranda yan yana; kapakta bugünkü düzen aynen kalmalı.
    @Test fun gorusmeYanYanaGelen() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-yanyana-gelen") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                bekleyenGelen = com.erkan.hat.Arama(com.erkan.hat.AramaHali.CALIYOR, "05323979400", "g2"),
                bekletVeCevapla = {}, kapatVeCevapla = {}, bekleyenReddet = {}, bekleyenMesajla = {}, ikiAramaOrnek = true)
        }
    }

    @Test fun gorusmeYanYanaIki() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-yanyana-iki") {
            GorusmeEkrani("AŞKIM", "05323979400", baglandi = true, baglanma = System.currentTimeMillis() - 18_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                ek = com.erkan.hat.Ek(diger = "05447428205", digerKimlik = "m1", birlesebilir = true, bekletilebilir = true,
                    digerBaglanma = System.currentTimeMillis() - 271_000, digerBeklemede = true),
                degistir = {}, birlestir = {}, digerKapat = {}, aramaEkle = {}, ikiAramaOrnek = true)
        }
    }

    @Test fun gorusmeKonferans() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-konferans") {
            GorusmeEkrani("Konferans", "", baglandi = true, baglanma = System.currentTimeMillis() - 292_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL, konferans = true,
                ek = com.erkan.hat.Ek(katilimcilar = listOf(
                    com.erkan.hat.KonferansKatilimcisi("a", "05323979400", true),
                    com.erkan.hat.KonferansKatilimcisi("b", "05447428205", true))),
                konferansAyir = {}, konferansKapat = {})
        }
    }

    @Test fun ayarlar() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar") { AyarlarEkrani("0.3.2", onizlemeAcik = false) { _, _, _ -> } }
    }

    @Test fun ayarlarGorusme() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-gorusme") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.GORUSME) { _, _, _ -> }
        }
    }

    @Test fun ayarlarTema() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-tema") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.TEMA) { _, _, _ -> }
        }
    }

    @Test fun ayarlarIzin() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-izin") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.IZIN) { _, _, _ -> }
        }
    }

    @Test fun ayarlarGorseller() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-gorseller") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.GORSELLER) { _, _, _ -> }
        }
    }

    @Test fun ayarlarGuncelleme() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-guncelleme") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.GUNCELLEME) { _, _, _ -> }
        }
    }
    @Test fun hizliYanitlar() {
        gorunumuHazirla()
        kural.cek("$on-hizli-yanitlar") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.background(Renk.Zemin).padding(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                HizliYanitDuzenleyici()
            }
        }
    }

    @Test fun videoKaynagi() {
        gorunumuHazirla()
        kural.cek("$on-video-kaynagi") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Renk.KartOpak).padding(top = 24.dp)) {
                VideoKaynaklari(galeri = {}, dosyalar = {})
            }
        }
    }

    @Test fun videoSecimi() {
        gorunumuHazirla()
        val renkler = intArrayOf(0xFF264653.toInt(), 0xFF2A9D8F.toInt(), 0xFFE9C46A.toInt(), 0xFFF4A261.toInt(), 0xFFE76F51.toInt())
        val kareler = (0 until 15).map { i ->
            val b = android.graphics.Bitmap.createBitmap(60, 90, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(b)
            c.drawPaint(android.graphics.Paint().apply {
                shader = android.graphics.LinearGradient(0f, 0f, 60f, 90f, renkler[i % 5], renkler[(i + 2) % 5], android.graphics.Shader.TileMode.CLAMP)
            })
            b.asImageBitmap()
        }
        kural.cek("$on-video-secimi") {
            androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.background(Renk.KartOpak).padding(20.dp)) {
                VideoKarti("tatil.mp4", com.erkan.hat.VideoBilgisi(42_000, 18L * 1024 * 1024)) {}
                VideoSecimGorunumu(42_000, kareler, 12_000, 10_500, {}) {}
            }
        }
    }
    @Test fun ayarlarDil() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-dil") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.DIL) { _, _, _ -> }
        }
    }
    @Test fun ayarlarHakkinda() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar-hakkinda") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.HAKKINDA) { _, _, _ -> }
        }
    }

    /** Atmosfer: saat sabitlenir (İstanbul), ayar açılır; test bitince eski hâline döner. */
    private fun atmosferli(an: String, afis: Boolean = false, cek: () -> Unit) {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm").apply { timeZone = java.util.TimeZone.getTimeZone("Europe/Istanbul") }
        Atmosfer.sabitZaman = f.parse(an)!!.time
        Atmosfer.sabitDilim = java.util.TimeZone.getTimeZone("Europe/Istanbul")
        Gorunum.atmosfer = true
        Gorunum.atmosferAfis = afis
        try { cek() } finally {
            Gorunum.atmosfer = false; Gorunum.atmosferAfis = false
            Atmosfer.sabitZaman = null; Atmosfer.sabitDilim = null
        }
    }

    private fun atmosferGelen(ad: String, an: String, arka: GelenArka = GelenArka.HALKA, mica: Boolean = false) {
        gorunumuHazirla(if (mica) ArkaPlan.MICA else ArkaPlan.DUZ)
        atmosferli(an) { kural.cek("$on-atmosfer-$ad") {
            GelenEkrani("AŞKIM", "05550000000", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = arka)
        } }
    }

    @Test fun atmosferSabah() = atmosferGelen("sabah", "2026-11-20 08:00")
    @Test fun atmosferOgle() = atmosferGelen("ogle", "2026-11-20 13:10")
    @Test fun atmosferAksam() = atmosferGelen("aksam", "2026-11-20 17:25")
    @Test fun atmosferGece() = atmosferGelen("gece", "2026-11-14 19:40")
    @Test fun atmosferGeceDolunay() = atmosferGelen("gece-ay", "2026-11-22 02:15")
    @Test fun atmosferAksamMica() = atmosferGelen("aksam-mica", "2026-11-20 17:25", mica = true)
    @Test fun atmosferIzGece() = atmosferGelen("iz-gece", "2026-11-14 19:40", arka = GelenArka.IZ)

    private fun atmosferAfis(ad: String, an: String, genel: Boolean) {
        gorunumuHazirla()
        com.erkan.hat.Afisler.baslat(androidx.test.core.app.ApplicationProvider.getApplicationContext())
        com.erkan.hat.Afisler.ekranStili = com.erkan.hat.AfisEkrani.KENAR
        com.erkan.hat.Afisler.afisRengi = false
        val ornek = if (genel) genelOrnek()
            else javaClass.getResourceAsStream("/portre-ornek.png")!!.use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap()
        atmosferli(an, afis = true) { kural.cek("$on-atmosfer-afis-$ad") {
            if (genel) GelenEkrani("AŞKIM", "05550000000", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HALKA, genelOrnek = ornek)
            else GelenEkrani("AŞKIM", "05550000000", 3, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.HALKA, ozelOrnek = ornek)
        } }
    }

    @Test fun ayarlarGelenAtmosfer() {
        gorunumuHazirla()
        atmosferli("2026-11-20 17:25") { kural.cek("$on-ayarlar-gelen-atmosfer") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.GELEN) { _, _, _ -> }
        } }
    }

    @Test fun atmosferAfisSabah() = atmosferAfis("sabah", "2026-11-20 08:00", genel = false)
    @Test fun atmosferAfisAksam() = atmosferAfis("aksam", "2026-11-20 17:25", genel = false)
    @Test fun atmosferAfisGece() = atmosferAfis("gece", "2026-11-14 19:40", genel = false)
    @Test fun atmosferGenelGece() = atmosferAfis("genel-gece", "2026-11-14 19:40", genel = true)
    @Test fun atmosferGenelOgle() = atmosferAfis("genel-ogle", "2026-11-20 13:10", genel = true)
}

/** Fold iç ekran (geniş) boyutu: aynı ekranlar. */
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w880dp-h980dp-xhdpi")
class IcEkranlarTest : KapakEkranlariTest() {
    override val on = "ic"

}

/** Bölünmüş ekranda (çoklu pencere) Hat'ın dar bölmesi. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w290dp-h780dp-xhdpi")
class DarPencereTest {
    @get:Rule val kural = createComposeRule()

    @Test fun darGorusme() {
        gorunumuHazirla()
        kural.cek("dar-gorusme") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 441_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, beklet = {},
                ek = com.erkan.hat.Ek(bekletilebilir = true), darOrnek = true)
        }
    }

    @Test fun darIkiArama() {
        gorunumuHazirla()
        kural.cek("dar-gorusme-iki") {
            GorusmeEkrani("AŞKIM", "05323979400", baglandi = true, baglanma = System.currentTimeMillis() - 18_000,
                sessiz = true, sessizDegistir = {}, tusGonder = {}, bitir = {}, beklet = {},
                ek = com.erkan.hat.Ek(diger = "05447428205", digerKimlik = "m1", bekletilebilir = true, digerBeklemede = true),
                degistir = {}, darOrnek = true)
        }
    }
}

/** İç ekranda görüşmenin sağ panel sekmeleri (Kişi, Mesajlar); rehber ve izin yerine sabit örnek veri. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w880dp-h980dp-xhdpi")
class SagPanelTest {
    @get:Rule val kural = createComposeRule()
    private val simdi = System.currentTimeMillis()
    private val kisi = com.erkan.hat.KisiAyrintisi(1, listOf(
        "Cep" to "0544 742 82 05", "İş" to "0212 555 14 07", "E-posta" to "murat@ornek.com",
        "Şirket" to "Altınel Yapı · Ortak", "Adres" to "Moda Cd. 112, Kadıköy", "Doğum günü" to "1988-03-14",
        "Kişi notu" to "Kira işleri"))
    private val mesajlar = listOf(
        com.erkan.hat.PanelMesaji(true, "Akşam uğrayabilir misin, planları getireceğim", simdi - 40 * 60_000),
        com.erkan.hat.PanelMesaji(true, "📍 Canlı konum", simdi - 38 * 60_000),
        com.erkan.hat.PanelMesaji(false, "Tamam 19:00 gibi oradayım", simdi - 20 * 60_000, ben = true),
        com.erkan.hat.PanelMesaji(true, "Hafta sonu buluşalım", simdi - 26 * 3_600_000, grup = "Aile"),
        com.erkan.hat.PanelMesaji(false, "Kira dekontunu attım, bakar mısın", simdi - 30 * 3_600_000),
    ).sortedByDescending { it.zaman }

    private fun cek(ad: String, ornek: SagPanelOrnegi, arka: ArkaPlan? = null) {
        if (arka != null) gorunumuHazirla(arka) else gorunumuHazirla()
        kural.cek("panel-$ad") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = simdi - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                sagPanelOrnek = ornek)
        }
    }

    @Test fun kisiSekmesi() = cek("kisi", SagPanelOrnegi(1, kisi = kisi))
    @Test fun kisiYok() = cek("kisi-yok", SagPanelOrnegi(1))
    @Test fun mesajlar() = cek("mesajlar", SagPanelOrnegi(2, mesajlar = mesajlar))
    @Test fun mesajlarMica() = cek("mesajlar-mica", SagPanelOrnegi(2, mesajlar = mesajlar), ArkaPlan.MICA)
    @Test fun izinYok() = cek("izin-yok", SagPanelOrnegi(2, smsIzni = false, waIzni = false))
    @Test fun mesajYok() = cek("mesaj-yok", SagPanelOrnegi(2))
}

/** Kira Takip kiracısıyla görüşme: kart, gelen arama, özetteki satır ve not formu (kapak boyutu). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w384dp-h820dp-xhdpi")
open class KiraEkranlariTest {
    @get:Rule val kural = createComposeRule()
    open val on = "kira-kapak"
    private val simdi = System.currentTimeMillis()
    private val kart = com.erkan.hat.KiraKarti(12, 3, "Tunay Pala", "ILICA 279/1-7 · Fatma Özen", "₺42.000", "₺14.000",
        "1 vade gecikmiş", "₺14.000 · 01.01.2027", "Ay sonu ödeyeceğini söyledi, ödemedi.", simdi)
    private val not = com.erkan.hat.KiraNotu(simdi - 200_000, not = "15 Aralık'ta ₺20.000 yatıracak.")

    @Test fun gorusme() {
        gorunumuHazirla()
        kural.cek("$on-gorusme") {
            GorusmeEkrani("Tunay Pala", "05324182218", baglandi = true, baglanma = simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                kira = kart, kiraNot = not, kiraNotDegis = {})
        }
    }

    @Test fun gorusmeMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-gorusme-mica") {
            GorusmeEkrani("Tunay Pala", "05324182218", baglandi = true, baglanma = simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                kira = kart, kiraNot = not, kiraNotDegis = {})
        }
    }

    @Test fun masaustu() {
        gorunumuHazirla()
        kural.cek("$on-masa") {
            GorusmeEkrani("Tunay Pala", "05324182218", baglandi = true, baglanma = simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.MASAUSTU,
                kira = kart, kiraNot = not, kiraNotDegis = {})
        }
    }

    @Test fun gelen() {
        gorunumuHazirla()
        kural.cek("$on-gelen") { GelenEkrani("Tunay Pala", "05324182218", 1, false, {}, {}, {}, {}, {}, {}, {}, kira = kart) }
    }

    @Test fun ozet() {
        gorunumuHazirla()
        val sonu = com.erkan.hat.CagriSonu("05324182218", 252, kira = com.erkan.hat.KiraSonu(kart, not,
            com.erkan.hat.KiraMeta(252, simdi - 252_000, true, "giden", "Turkcell", "normal", 0), com.erkan.hat.Taslak(), "x"))
        kural.cek("$on-ozet") { androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Renk.Sayfa)) { OzetKarti(sonu, {}) } }
    }

    @Test fun notTakvim() {
        gorunumuHazirla()
        kural.cek("$on-not-takvim") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Renk.Yuzey2).padding(16.dp)) {
                KiraNotFormu(not, {}, takvimOrnek = 2)
            }
        }
    }

    @Test fun notFormu() {
        gorunumuHazirla()
        kural.cek("$on-not") {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(Renk.Yuzey2).padding(16.dp)) {
                KiraNotSayfasi(not, {}, "03:12", {})
            }
        }
    }
}

/** Aynı ekranlar Fold iç ekranda. */
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w880dp-h980dp-xhdpi")
class KiraIcEkranTest : KiraEkranlariTest() { override val on = "kira-ic" }
