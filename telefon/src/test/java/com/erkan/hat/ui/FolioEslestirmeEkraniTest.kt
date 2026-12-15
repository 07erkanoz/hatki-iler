package com.erkan.hat.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.Eslesmemis
import com.erkan.hat.FolioEslestirme
import com.erkan.hat.Kisi
import com.erkan.hat.RehberKisisi
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Folio müvekkilini rehberle eşleştirme (mockup 79). Adlar ve numaralar uydurmadır. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class FolioEslestirmeEkraniTest {
    @get:Rule val kural = createComposeRule()

    private fun k(id: Long, ad: String, vararg n: String) = RehberKisisi(id, ad, n.map { Kisi(ad, it, id, tur = 2) })
    private val kisiler = listOf(k(1, "Ayla Taş Tersane", "05324182261"), k(2, "Recep Tersane", "05412203718", "02324410990"),
        k(3, "Recep Usta", "05057710000"), k(4, "Ayla Kaya", "05001112233"))
    private val gun = 86_400_000L
    private val muvekkiller = listOf(
        Eslesmemis("ad:ayla tas", "AYLA TAŞ", false, 4, 2, System.currentTimeMillis() + 27 * gun),
        Eslesmemis("ad:recep altin", "RECEP ALTIN", false, 2, 1),
        Eslesmemis("ad:deniz lojistik a.s.", "DENİZ LOJİSTİK A.Ş.", true, 1, 1),
    )

    private fun veri(): EslestirmeVerisi {
        val e = FolioEslestirme.etiketler(kisiler) + "tersane"
        return EslestirmeVerisi(muvekkiller.map { m -> m to FolioEslestirme.oneriler(m, kisiler, e) { if (it.kisiId == 2L) 3 else 0 } }
            .sortedByDescending { it.second.firstOrNull()?.guc == com.erkan.hat.OneriGucu.GUCLU }, 44, kisiler)
    }

    @Test fun liste() {
        gorunumuHazirla()
        kural.cek("79-eslestirme-liste") { FolioEslestirmeEkrani({}, veri()) }
    }

    @Test fun listeSaydam() {
        gorunumuHazirla(ArkaPlan.MICA)
        kural.cek("79-eslestirme-liste-mica") { FolioEslestirmeEkrani({}, veri()) }
    }

    @Test fun ipucu() {
        gorunumuHazirla()
        kural.cek("79-eslestirme-ipucu") { Column { FolioIpucu(1, muvekkiller[0] to kisiler[0]) } }
    }
}
