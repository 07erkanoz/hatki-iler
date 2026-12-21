package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.EkranDurusu
import com.erkan.hat.FolioAyrinti
import com.erkan.hat.FolioDosya
import com.erkan.hat.FolioHesap
import com.erkan.hat.FolioIs
import com.erkan.hat.FolioKarti
import com.erkan.hat.FolioNotSatiri
import com.erkan.hat.FolioNotu
import com.erkan.hat.FolioOlay
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Folio örnek müvekkili (ad ve numara uydurma). Tarihler bugünden sayılır. */
internal object FolioOrnek {
    private val gun = 86_400_000L
    private fun saatte(gunSonra: Int, saat: Int, dk: Int): Long {
        val z = java.time.LocalDate.now().plusDays(gunSonra.toLong()).atTime(saat, dk)
        return z.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    private fun gunde(gunSonra: Int) = saatte(gunSonra, 0, 0)
    val simdi = System.currentTimeMillis()
    val kart = FolioKarti("m1", "Selin Karataş", false, 12, 9, 2, 1, simdi)
    val ayrinti = FolioAyrinti(
        dosyalar = listOf(
            FolioDosya("k1", "2025/412", "Ankara 4. Asliye Ticaret Mahkemesi", "Alacak", "Demir Lojistik A.Ş.", "open", "Açık",
                saatte(7, 10, 30), "Bilirkişi incelemesi", gunde(12), "Rapora itiraz", "Bilirkişi raporu", gunde(-12), "Rapora itiraz için fatura asılları gelecek", gunde(-3)),
            FolioDosya("k2", "2024/96", "Ankara BAM 21. HD", "Tazminat", "Yıldız Sigorta", "appeal", "İstinafta", saatte(70, 9, 40), "Duruşmalı inceleme",
                gunde(3), "Cevap süresi"),
            FolioDosya("k3", "2025/1873", "Ankara 12. İcra Dairesi", "İlamsız takip", "Kaya İnşaat Ltd.", "stopped", "Durduruldu"),
            FolioDosya("k4", "2025/655", "Ankara 2. İş Mahkemesi", "İşçilik alacağı", "Ozan Tekstil", "open", "Açık", saatte(43, 14, 0), "Tanık dinlenecek"),
            FolioDosya("k5", "2023/201", "Ankara 7. Sulh Hukuk", "Kira tespiti", "", "closed", "Karara çıktı"),
        ),
        takvim = listOf(
            FolioOlay("sure", gunde(3), "k2", "2024/96", "Ankara BAM 21. HD", "Cevap süresi", "Yıldız Sigorta"),
            FolioOlay("is", gunde(5), "k1", "2025/412", "Ankara 4. Asliye Ticaret Mahkemesi", "Rapora itiraz dilekçesi"),
            FolioOlay("durusma", saatte(7, 10, 30), "k1", "2025/412", "Ankara 4. Asliye Ticaret Mahkemesi", "Bilirkişi incelemesi", "Demir Lojistik A.Ş."),
            FolioOlay("sure", gunde(12), "k1", "2025/412", "Ankara 4. Asliye Ticaret Mahkemesi", "Rapora itiraz"),
            FolioOlay("durusma", saatte(43, 14, 0), "k4", "2025/655", "Ankara 2. İş Mahkemesi", "Tanık dinlenecek", "Ozan Tekstil"),
            FolioOlay("taksit", gunde(52), "k1", "2025/412", "Ankara 4. Asliye Ticaret Mahkemesi", "Taksit", "", "25.000 TL"),
            FolioOlay("durusma", saatte(57, 10, 0), "k6", "2025/902", "Ankara 9. Aile Mahkemesi", "Ara karar"),
            FolioOlay("durusma", saatte(70, 9, 40), "k2", "2024/96", "Ankara BAM 21. HD", "Duruşmalı inceleme", "Yıldız Sigorta"),
        ),
        isler = listOf(
            FolioIs("i1", "Bilirkişi raporuna itiraz dilekçesi", "k1", "2025/412", "", "running", "Sürüyor", "urgent", gunde(5)),
            FolioIs("i2", "Tanık listesini mahkemeye ver", "k4", "2025/655", "", "given", "Verildi", "high", 0),
            FolioIs("i3", "Masraf avansını yatır", "k6", "2025/902", "", "review", "İncelemede", "normal", 0),
            FolioIs("i4", "Müvekkile vekâletname hatırlat", "", "", "", "given", "Verildi", "normal", 0),
        ),
        hesap = listOf(
            FolioHesap("", "", "240.000 TL", "155.000 TL", "85.000 TL", 8_500_000, "25.000 TL", 2_500_000, 1, gunde(52), "−4.250 TL", -425_000),
            FolioHesap("k1", "2025/412", "60.000 TL", "30.000 TL", "30.000 TL", 3_000_000, "", 0, 0, gunde(52), "1.200 TL", 120_000),
            FolioHesap("k4", "2025/655", "45.000 TL", "20.000 TL", "25.000 TL", 2_500_000, "25.000 TL", 2_500_000, 1, 0, "0 TL", 0),
        ),
        notlar = listOf(
            FolioNotSatiri("k1", "2025/412", "Rapora itiraz için fatura asıllarını getirecek", gunde(-3), true),
            FolioNotSatiri("k4", "2025/655", "Tanık listesine eski ustabaşı eklenecek", gunde(-20), false),
            FolioNotSatiri("", "", "Yeni adres: Çankaya, Kızılay Mah.", gunde(-40), false),
        ),
    )
    val not = FolioNotu(simdi - 192_000, listOf("k1"), "Rapora itiraz için fatura asıllarını pazartesi getirecek", "durusma_once")
}

/** Folio müvekkili: gelen arama kartı, görüşme, müvekkil sayfası sekmeleri, not, özet, ayarlar (kapak boyutu). */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w384dp-h820dp-xhdpi")
open class FolioEkranlariTest {
    @get:Rule val kural = createComposeRule()
    open val on = "folio-kapak"
    private val o = FolioOrnek

    @Test fun gelen() {
        gorunumuHazirla()
        kural.cek("$on-gelen") {
            GelenEkrani("Selin Karataş", "05550000001", 2, false, {}, {}, {}, {}, {}, {}, {}, folio = o.kart, folioAyrinti = o.ayrinti)
        }
    }

    @Test fun gelenMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-gelen-mica") {
            GelenEkrani("Selin Karataş", "05550000001", 2, false, {}, {}, {}, {}, {}, {}, {}, folio = o.kart, folioAyrinti = o.ayrinti)
        }
    }

    @Test fun gelenKiraIle() {
        gorunumuHazirla()
        val kira = com.erkan.hat.KiraKarti(12, 3, "Selin Karataş", "ILICA 279/1-7", "₺42.000", "₺14.000", "1 vade gecikmiş", "₺14.000 · 01.01.2027")
        kural.cek("$on-gelen-kira") {
            GelenEkrani("Selin Karataş", "05550000001", 2, false, {}, {}, {}, {}, {}, {}, {}, kira = kira, folio = o.kart, folioAyrinti = o.ayrinti)
        }
    }

    @Test fun gorusme() {
        gorunumuHazirla()
        kural.cek("$on-gorusme") {
            GorusmeEkrani("Selin Karataş", "05550000001", baglandi = true, baglanma = o.simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                folio = o.kart, folioAyrinti = o.ayrinti, folioNot = o.not, folioNotDegis = {})
        }
    }

    private val adaylar = listOf(
        com.erkan.hat.FolioKarti("m1", "Selin Karataş", dosya = 2, acik = 1),
        com.erkan.hat.FolioKarti("m2", "Karataş Lojistik Ltd.", kurum = true, dosya = 5, acik = 3),
    )

    @Test fun gelenCokluMuvekkil() {
        gorunumuHazirla()
        kural.cek("$on-gelen-coklu") {
            GelenEkrani("05550000001", "05550000001", 1, false, {}, {}, {}, {}, {}, {}, {}, folioAdaylar = adaylar, folioAdaySec = {})
        }
    }

    @Test fun gorusmeCokluMuvekkil() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-coklu") {
            GorusmeEkrani("05550000001", "05550000001", baglandi = true, baglanma = o.simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                folioAdaylar = adaylar, folioAdaySec = {})
        }
    }

    @Test fun gorusmeSayfa() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-sayfa") {
            GorusmeEkrani("Selin Karataş", "05550000001", baglandi = true, baglanma = o.simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                folio = o.kart, folioAyrinti = o.ayrinti, folioNot = o.not, folioNotDegis = {}, folioSayfaOrnek = 1)
        }
    }

    private fun sayfa(ad: String, sekme: FolioSekme, notIle: Boolean = false) {
        gorunumuHazirla()
        val g = FolioAyar.gorunum(null).copy(acilisSekme = sekme)
        kural.cek("$on-sayfa-$ad") {
            Box(Modifier.fillMaxSize().background(Renk.KartOpak).padding(16.dp)) {
                FolioMuvekkilSayfasi(o.kart, o.ayrinti, g, o.not, {}, "03:12", {}, notIle = notIle)
            }
        }
    }

    @Test fun sayfaDosyalar() = sayfa("dosyalar", FolioSekme.DOSYALAR)
    @Test fun sayfaTakvim() = sayfa("takvim", FolioSekme.TAKVIM)
    @Test fun sayfaHesap() = sayfa("hesap", FolioSekme.HESAP)
    @Test fun sayfaNotlar() = sayfa("notlar", FolioSekme.NOTLAR)
    @Test fun sayfaNot() = sayfa("not", FolioSekme.DOSYALAR, notIle = true)

    @Test fun ozet() {
        gorunumuHazirla()
        val sonu = com.erkan.hat.CagriSonu("05550000001", 252, folio = com.erkan.hat.FolioSonu(o.kart, o.not.copy(dokunuldu = true),
            com.erkan.hat.KiraMeta(252, o.simdi - 252_000, true, "gelen", "Turkcell", "normal", 0), com.erkan.hat.Taslak(), "x", o.ayrinti))
        kural.cek("$on-ozet") { Box(Modifier.background(Renk.Sayfa)) { OzetKarti(sonu, {}) } }
    }

    @Test fun ayarlar() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar") {
            AyarlarEkrani("0.3.2", onizlemeAcik = false, kapat = {}, ilkBolum = AyarBolumu.FOLIO) { _, _, _ -> }
        }
    }

    @Test fun kisiAyari() {
        gorunumuHazirla()
        FolioAyar.kisiYaz(o.kart.mid, FolioKisi(FolioKisiModu.OZEL, durusmaAdet = -1, sureGun = 30, ucret = true, dosyalar = setOf("k1", "k2")))
        try {
            kural.cek("$on-kisi-ayari") {
                Column(Modifier.fillMaxSize().background(Renk.KartOpak).verticalScroll(rememberScrollState()).padding(20.dp)) {
                    FolioKisiAyarlari(o.kart, o.ayrinti)
                }
            }
        } finally { FolioAyar.kisiYaz(o.kart.mid, FolioKisi()) }
    }
}

/** Fold iç ekran: görüşmede müvekkil sayfası sağ yarıda. */
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w880dp-h980dp-xhdpi")
class FolioIcEkranTest : FolioEkranlariTest() {
    override val on = "folio-ic"

    @Test fun gorusmeNot() {
        gorunumuHazirla()
        kural.cek("$on-gorusme-not") {
            GorusmeEkrani("Selin Karataş", "05550000001", baglandi = true, baglanma = FolioOrnek.simdi - 192_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL,
                folio = FolioOrnek.kart, folioAyrinti = FolioOrnek.ayrinti, folioNot = FolioOrnek.not, folioNotDegis = {}, folioSayfaOrnek = 2)
        }
    }
}
