package com.erkan.hat.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.EkranDurusu
import org.junit.Rule
import org.junit.Test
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

    @Test fun aramalarDuz() { gorunumuHazirla(); aramalar("aramalar-duz") }
    @Test fun aramalarMica() { gorunumuHazirla(ArkaPlan.MICA); aramalar("aramalar-mica") }

    private fun aramalar(ad: String) = kural.cek("$on-$ad") {
        AramalarEkrani(Ornek.gecmis, Ornek.rehber, hazir = true, eksikIzin = false, sadeceCevapsiz = false,
            filtreDegistir = {}, arama = "", aramaDegistir = {}, kisiAc = {}, ayarlarAc = {})
    }

    @Test fun rehber() { gorunumuHazirla(); kural.cek("$on-rehber") { RehberEkrani(Ornek.rehber, {}, {}) } }

    @Test fun kisi() {
        gorunumuHazirla()
        kural.cek("$on-kisi") {
            KisiEkrani("Murat Altınel", "05447428205", Ornek.gecmis.filter { it.ad == "Murat Altınel" }, false,
                geri = {}, ara = {}, mesaj = {}, favoriDegistir = {})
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

    @Test fun gorusme() {
        gorunumuHazirla()
        kural.cek("$on-gorusme") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL)
        }
    }

    @Test fun gorusmeMica() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("$on-gorusme-mica") {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = true, baglanma = System.currentTimeMillis() - 252_000,
                sessiz = false, sessizDegistir = {}, tusGonder = {}, bitir = {}, ekranDurusu = EkranDurusu.NORMAL)
        }
    }

    @Test fun ayarlar() {
        gorunumuHazirla()
        kural.cek("$on-ayarlar") { AyarlarEkrani("0.3.2", onizlemeAcik = false) { _, _, _ -> } }
    }
}

/** Fold iç ekran (geniş) boyutu: aynı ekranlar. */
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w880dp-h980dp-xhdpi")
class IcEkranlarTest : KapakEkranlariTest() {
    override val on = "ic"
}
