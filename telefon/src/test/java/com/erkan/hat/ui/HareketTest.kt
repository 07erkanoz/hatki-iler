package com.erkan.hat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Fotoğraf görüntüleyicinin parmak hareketleri ve cevaplama eyleminin animasyonu beklememesi. */
@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w411dp-h891dp-420dpi")
class HareketTest {
    @get:Rule val kural = createComposeRule()

    private val olcek = Animatable(1f)
    private val kayma = Animatable(Offset.Zero, Offset.VectorConverter)
    private val asagi = Animatable(0f)
    private var kapandi = 0

    private fun kur() = kural.setContent {
        val k = rememberCoroutineScope()
        Box(Modifier.fillMaxSize().testTag("foto").fotoHareketleri(k, olcek, kayma, asagi, { IntSize(1000, 1000) }) { kapandi++ })
    }

    private fun yakinlastir() = kural.onNodeWithTag("foto").performTouchInput {
        down(0, center - Offset(60f, 0f)); down(1, center + Offset(60f, 0f))
        repeat(15) { updatePointerBy(0, Offset(-16f, 0f)); updatePointerBy(1, Offset(16f, 0f)); move() }
        up(0); up(1)
    }

    @Test fun ikiParmakBuyuturVeTekParmakDikeyGezdirir() {
        kur()
        yakinlastir()
        kural.waitForIdle()
        assertTrue("ölçek ${olcek.value}", olcek.value > 3f)
        assertEquals(0f, asagi.value)
        kural.onNodeWithTag("foto").performTouchInput { down(center); repeat(10) { moveBy(Offset(0f, 20f)) }; up() }
        kural.waitForIdle()
        assertTrue("kayma ${kayma.value}", kayma.value.y > 100f)
        assertEquals(0f, asagi.value)
        assertEquals(0, kapandi)
    }

    @Test fun buyukFotografEkrandanCikmaz() {
        kur()
        yakinlastir()
        repeat(6) { kural.onNodeWithTag("foto").performTouchInput { down(center); repeat(10) { moveBy(Offset(40f, 0f)) }; up() } }
        kural.waitForIdle()
        val en = kural.onNodeWithTag("foto").fetchSemanticsNode().size.width
        assertEquals(en * (olcek.value - 1f) / 2f, kayma.value.x, 1f)
    }

    @Test fun asagiCekinceKapanirAzCekinceGeriDoner() {
        kur()
        kural.onNodeWithTag("foto").performTouchInput { down(center); repeat(5) { moveBy(Offset(0f, 20f)) }; up() }
        kural.waitForIdle()
        assertEquals(0, kapandi)
        assertEquals(0f, asagi.value, 0.5f)
        kural.onNodeWithTag("foto").performTouchInput { down(center); repeat(15) { moveBy(Offset(0f, 30f)) }; up() }
        kural.waitForIdle()
        assertEquals(1, kapandi)
    }

    @Test fun ciftDokunusBuyuturVeKucultur() {
        kur()
        fun ciftDokun() { kural.onNodeWithTag("foto").performTouchInput { down(center); up(); advanceEventTime(80); down(center); up() }; kural.waitForIdle() }
        ciftDokun()
        assertEquals(2.5f, olcek.value, 0.01f)
        ciftDokun()
        assertEquals(1f, olcek.value, 0.01f)
    }

    private fun hemenCevaplanir(stil: GelenCevaplama, etiket: String, yol: Offset?) {
        var cevap = 0
        kural.mainClock.autoAdvance = false
        kural.setContent {
            GelenEkrani("Örnek", "05550000000", 1, false, {}, {}, {}, { cevap++ }, {}, {}, {}, arka = GelenArka.YORUNGE, cevaplama = stil)
        }
        kural.mainClock.advanceTimeBy(1000)
        kural.onNode(hasContentDescription(etiket) and hasClickAction()).performTouchInput {
            if (yol == null) { down(center); advanceEventTime(30); up() }
            else { down(center); repeat(12) { moveBy(yol / 12f); advanceEventTime(16) }; up() }
        }
        // Parmak kalktığı anda, hareketin bitmesi beklenmeden.
        kural.mainClock.advanceTimeByFrame()
        assertEquals(1, cevap)
        kural.mainClock.advanceTimeBy(1000)
        assertEquals(1, cevap)
    }

    @Test fun yukariHemenCevaplar() = hemenCevaplanir(GelenCevaplama.YUKARI, "Cevaplamak için yukarı kaydır", Offset(0f, -400f))
    @Test fun cemberHemenCevaplar() = hemenCevaplanir(GelenCevaplama.CEMBER, "Ortadaki düğmeyi bir yöne sürükle", Offset(300f, 0f))
    @Test fun kapsulHemenCevaplar() = hemenCevaplanir(GelenCevaplama.KAPSUL, "Cevapla", null)
}
