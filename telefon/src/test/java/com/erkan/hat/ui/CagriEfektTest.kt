package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.Arama
import com.erkan.hat.AramaHali
import com.erkan.hat.GorusmeKarti
import com.erkan.hat.Telefon
import com.erkan.hat.YuzerGelenKarti
import com.erkan.hat.YuzerGorusmeHapi
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Küçük çağrı yüzeyleri (yüzer gelen kartı, yüzer görüşme hapı, dönüş şeridi) ve animasyonların ara kareleri. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w384dp-h820dp-night-xhdpi")
class CagriEfektTest {
    @get:Rule val kural = createComposeRule()

    @Suppress("UNCHECKED_CAST")
    private fun <T> akis(ad: String) = Telefon::class.java.getDeclaredField(ad).apply { isAccessible = true }.get(Telefon) as MutableStateFlow<T>

    private val bosArama = Arama(AramaHali.BOSTA)
    private val duvar = Brush.verticalGradient(listOf(Color(0xFF3A4A66), Color(0xFF8A6F7A), Color(0xFF2B3340)))

    @After fun temizle() { akis<Arama>("_arama").value = bosArama; akis<Arama?>("_gorusme").value = null; Gorunum.gelenArka = GelenArka.HALKA }

    private fun kart(tema: GelenArka, ms: Long = 900, arka: ArkaPlan = ArkaPlan.DUZ, ek: String = "") {
        gorunumuHazirla(arka)
        Gorunum.gelenArka = tema
        akis<Arama>("_arama").value = Arama(AramaHali.CALIYOR, "05447428205", "t1", hat = "Turkcell")
        kural.cek("efekt-kart-${tema.name.lowercase()}$ek", ms) {
            Box(Modifier.fillMaxSize().background(duvar)) { YuzerGelenKarti {} }
        }
    }

    @Test fun kartHalka() = kart(GelenArka.HALKA)
    @Test fun kartSade() = kart(GelenArka.SADE)
    @Test fun kartYorunge() = kart(GelenArka.YORUNGE)
    @Test fun kartIsik() = kart(GelenArka.ISIK)
    @Test fun kartHat() = kart(GelenArka.HAT)
    @Test fun kartIz() = kart(GelenArka.IZ)
    @Test fun kartYorungeMica() = kart(GelenArka.YORUNGE, arka = ArkaPlan.MICA, ek = "-mica")

    private fun kucukler(hal: AramaHali, arka: ArkaPlan, ad: String) {
        gorunumuHazirla(arka)
        val g = Arama(hal, "05447428205", "t1", baglanma = if (hal == AramaHali.GORUSMEDE) System.currentTimeMillis() - 252_000 else 0L)
        akis<Arama?>("_gorusme").value = g
        kural.cek("efekt-kucuk-$ad", 1400) {
            Column(Modifier.fillMaxSize().background(duvar).padding(top = 60.dp), verticalArrangement = Arrangement.spacedBy(40.dp)) {
                YuzerGorusmeHapi({ _, _ -> }, {}, {}, {})
                GorusmeKarti(g)
            }
        }
    }
    @Test fun kucukGorusmede() = kucukler(AramaHali.GORUSMEDE, ArkaPlan.DUZ, "gorusmede")
    @Test fun kucukGorusmedeMica() = kucukler(AramaHali.GORUSMEDE, ArkaPlan.MICA, "gorusmede-mica")
    @Test fun kucukAraniyor() = kucukler(AramaHali.ARANIYOR, ArkaPlan.DUZ, "araniyor")

    private fun yorunge(ms: Long) {
        gorunumuHazirla()
        kural.cek("efekt-yorunge-$ms", ms) {
            GelenEkrani("Murat Altınel", "05447428205", 1, false, {}, {}, {}, {}, {}, {}, {}, arka = GelenArka.YORUNGE)
        }
    }
    // Yörüngedeki ışık turun her yerinde görünür.
    @Test fun yorunge2() = yorunge(2_000)
    @Test fun yorunge6() = yorunge(6_000)
    @Test fun yorunge10() = yorunge(10_000)

    private fun araniyor(tema: GorusmeTemasi) {
        gorunumuHazirla()
        kural.cek("efekt-araniyor-${tema.name.lowercase()}", 2_700) {
            GorusmeEkrani("Murat Altınel", "05447428205", baglandi = false, baglanma = 0, sessiz = false, sessizDegistir = {},
                tusGonder = {}, bitir = {}, temaOrnek = tema)
        }
    }
    @Test fun araniyorHat() = araniyor(GorusmeTemasi.HAT)
    @Test fun araniyorHalkalar() = araniyor(GorusmeTemasi.HALKALAR)
}
