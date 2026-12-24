package com.erkan.hat.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.erkan.hat.*
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Widget'ların ve düzenleyicinin resimleri: içerik, ana ekrana giden RemoteViews'in kendisidir. */
@OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = "tr-w400dp-h1500dp-xhdpi")
class WidgetEkranlariTest {
    @get:Rule val kural = createComposeRule()

    private fun foto(renk: Int) = Bitmap.createBitmap(400, 500, Bitmap.Config.ARGB_8888).also { b ->
        Canvas(b).apply { drawColor(renk)
            drawCircle(200f, 210f, 90f, Paint(1).apply { color = 0xFFE8C0A0.toInt() })
            drawOval(60f, 330f, 340f, 700f, Paint(1).apply { color = 0xFF2B3C58.toInt() }) }
    }
    private val adlar = listOf("AŞKIM", "2 Asliye Hukuk Ali Kalem", "Recep Tersane", "Zafer Şenli", "Ahmet Güneş", "Annem", "Murat Altınel", "Ömür Günal")
    private val renkler = listOf(0xFFB0563F, 0xFF4B6C94, 0xFF2F8F7F, 0, 0xFFB98A2E, 0, 0xFF4F9A52, 0xFF5B72C4)
    private val kisiler = adlar.mapIndexed { i, ad -> WKisi(ad, "0532111223$i", renkler[i].toLong().takeIf { it != 0L }?.let { foto(it.toInt()) }) }
    private val simdi = System.currentTimeMillis()
    private fun fav(n: Int, acik: Boolean) = FavVeri(kisiler.take(n), setOf(numaraAnahtari(kisiler[1].numara)),
        kisiler.associate { numaraAnahtari(it.numara) to simdi - 60_000L }, acik)
    private fun son(acik: Boolean) = SonVeri(kisiler.mapIndexed { i, k ->
        Kayit(k.numara, k.ad, listOf(KayitTuru.GIDEN, KayitTuru.CEVAPSIZ, KayitTuru.GELEN, KayitTuru.REDDEDILEN)[i % 4], simdi - i * 60_000L, 30) to k }, 2, acik)

    private fun cek(ad: String, acik: Boolean, vararg l: Pair<WidgetAyari, Pair<Boolean, DpSize>>) {
        gorunumuHazirla(ArkaPlan.MICA)
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        val g = GlanceRemoteViews()
        val rv = runBlocking { l.map { (a, t) -> g.compose(c, t.second) {
            if (t.first) SonAramalarIcerik(c, a, son(acik)) else FavorilerIcerik(c, a, fav(8, acik)) }.remoteViews to t.second } }
        kural.setContent {
            Column(Modifier.fillMaxSize().background(Brush.linearGradient(if (acik) listOf(Color(0xFF9CC8EC), Color(0xFFEBDCC8))
                else listOf(Color(0xFF16305A), Color(0xFF33246A), Color(0xFF5A2347)))).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rv.forEach { (r, b) -> AndroidView({ FrameLayout(it).apply { addView(r.apply(it, this), FrameLayout.LayoutParams(-1, -1)) } }, Modifier.size(b)) }
            }
        }
        kural.onRoot().captureRoboImage("build/ekranlar/widget-$ad.png")
    }
    private val v = WidgetAyari(cevapsizNokta = true)
    private val b = DpSize(368.dp, 210.dp)

    @Test fun favoriHazirlar() = cek("favori-hazir", false, *WHazir.entries.map { it.uygula(v) to (false to b.copy(height = 250.dp)) }.toTypedArray())
    @Test fun sonHazirlar() = cek("son-hazir", false, *WHazir.entries.map { it.uygula(v) to (true to b.copy(height = 260.dp)) }.toTypedArray())
    @Test fun acikZemin() = cek("acik-zemin", true, v.copy(arka = WArka.SAYDAM) to (false to b), WHazir.PORTRE.uygula(v) to (true to b),
        WHazir.HAT.uygula(v) to (true to b), v.copy(arka = WArka.ACIK, hatYazisi = false) to (true to b))
    /** Uç boyutlar: en küçük widget, en büyük yazı, dar ve uzun. */
    @Test fun uclar() = cek("uclar", false, v.copy(yaziOlcegi = 160) to (false to DpSize(180.dp, 100.dp)), v.copy(yaziOlcegi = 160) to (true to DpSize(180.dp, 110.dp)),
        WHazir.PORTRE.uygula(v) to (false to DpSize(180.dp, 100.dp)), v.copy(yaziOlcegi = 160, sutun = 5) to (false to b), v.copy(gorunum = WGorunum.LISTE,
            dugme = WDugmeTuru.YOK, aralik = 200) to (false to DpSize(200.dp, 380.dp)), v.copy(yaziOlcegi = 160, sonGorunum = WSonGorunum.SADE) to (true to b))

    /** WhatsApp yüklü değilken mesaj düğmesi arama düğmesine dönüşmez. */
    @Test fun whatsappYoksaDugmeYok() {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.junit.Assert.assertNull(dugmeNiyeti(c, v.copy(dugme = WDugmeTuru.WHATSAPP), "05321112233"))
        org.junit.Assert.assertNotNull(dugmeNiyeti(c, v.copy(dugme = WDugmeTuru.ARA), "05321112233"))
    }

    @Test fun whatsappDugmesiYalnizGecerliNumarada() {
        val c = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(c.packageManager).installPackage(android.content.pm.PackageInfo().apply {
            packageName = "com.whatsapp"; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "com.whatsapp"; enabled = true } })
        fun adres(n: String) = dugmeNiyeti(c, v.copy(dugme = WDugmeTuru.WHATSAPP), n)?.dataString
        org.junit.Assert.assertEquals("https://wa.me/905321112233", adres("0532 111 22 33"))
        org.junit.Assert.assertEquals("https://wa.me/4915123456789", adres("+49 1512 3456789"))
        listOf("112", "1234", "*100#", "").forEach { org.junit.Assert.assertNull(it, adres(it)) }
    }

    private fun duzenleyici(ad: String, son: Boolean, sekme: String?) {
        gorunumuHazirla(ArkaPlan.MICA)
        // Önizleme gerçek rehberden okur: örnek kişiler oraya konur.
        fun koy(alan: String, l: List<Any>) {
            @Suppress("UNCHECKED_CAST")
            val akis = Telefon::class.java.getDeclaredField(alan).apply { isAccessible = true }.get(Telefon) as kotlinx.coroutines.flow.MutableStateFlow<List<Any>>
            akis.value = l
        }
        koy("_rehber", Ornek.rehber.map { it.copy(yildiz = true) }); koy("_gecmis", Ornek.gecmis)
        kural.setContent { WidgetDuzenleyici(WidgetAyari(gorunum = WGorunum.YUVARLAK), son, DpSize(360.dp, 200.dp)) {} }
        sekme?.let { kural.onNodeWithText(it).performClick() }
        // Önizleme arka planda çizilir.
        repeat(20) { Thread.sleep(50); org.robolectric.shadows.ShadowLooper.idleMainLooper(); kural.waitForIdle() }
        kural.onRoot().captureRoboImage("build/ekranlar/widget-duzen-$ad.png")
    }
    @Test @Config(qualifiers = "tr-w880dp-h980dp-xhdpi") fun duzenIc() = duzenleyici("ic", false, null)
    @Test @Config(qualifiers = "tr-w384dp-h820dp-xhdpi") fun duzenKapak() = duzenleyici("kapak", true, "Yazı")
    @Test @Config(qualifiers = "tr-w384dp-h820dp-xhdpi") fun duzenRenk() = duzenleyici("renk", false, "Renk")
    @Test @Config(qualifiers = "tr-w384dp-h820dp-xhdpi") fun duzenIcerik() = duzenleyici("icerik", false, "İçerik")
}
