package com.erkan.hat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.Kisi
import com.erkan.hat.Tercih
import com.github.takahirom.roborazzi.captureRoboImage

/*
 * Ekran görüntüsü testlerinin ortak parçaları: örnek veri, görünüm ayarı ve resim çekme.
 * Resimler build/ekranlar/ altına yazılır; ./gradlew :telefon:recordRoborazziDebug ile üretilir.
 */

internal object Ornek {
    private val simdi = System.currentTimeMillis()
    private const val DK = 60_000L
    val rehber = listOf(
        Kisi("Murat Altınel", "05447428205", 1), Kisi("AŞKIM", "05323979400", 2, yildiz = true),
        Kisi("Aylin Abla", "05321112233", 3, yildiz = true), Kisi("Ahmet Güneş", "+905368608991", 4),
        Kisi("Hüseyin Ali Akça Batuhan Kiracı", "05551231212", 5), Kisi("Recep Tersane", "05301112233", 6),
        Kisi("Zafer Şenli", "05421112233", 7), Kisi("Tahir Ünal", "05061112233", 8),
    )
    val gecmis = listOf(
        Kayit("05447428205", "Murat Altınel", KayitTuru.CEVAPSIZ, simdi - 5 * DK, 0),
        Kayit("05323979400", "AŞKIM", KayitTuru.GIDEN, simdi - 40 * DK, 380),
        Kayit("05447428205", "Murat Altınel", KayitTuru.GIDEN, simdi - 70 * DK, 120),
        Kayit("05321112233", "Aylin Abla", KayitTuru.GELEN, simdi - 3 * 60 * DK, 3660),
        Kayit("05551231212", "Hüseyin Ali Akça Batuhan Kiracı", KayitTuru.GELEN, simdi - 4 * 60 * DK, 70),
        Kayit("02125551010", "", KayitTuru.CEVAPSIZ, simdi - 5 * 60 * DK, 0),
        Kayit("05301112233", "Recep Tersane", KayitTuru.GIDEN, simdi - 26 * 60 * DK, 46),
        Kayit("05421112233", "Zafer Şenli", KayitTuru.ENGELLI, simdi - 27 * 60 * DK, 0),
    )
}

/** Görünüm ayarlarını sıfırlar; [arka] seçilen arka plan, saydam sayfa ana ekran gibi açık. */
internal fun gorunumuHazirla(arka: ArkaPlan = ArkaPlan.DUZ) {
    val uyg = ApplicationProvider.getApplicationContext<android.app.Application>()
    org.robolectric.Shadows.shadowOf(uyg).grantPermissions(android.Manifest.permission.READ_CALL_LOG,
        android.Manifest.permission.READ_CONTACTS)
    Tercih.baslat(uyg)
    com.erkan.hat.Telefon.baslat(uyg)
    Gorunum.baslat()
    Gorunum.arkaPlan = arka
    Gorunum.saydamSayfa.value = arka != ArkaPlan.DUZ
}

/** İçeriği uygulamanın kök zemini üstünde çizer, animasyonları [ms] ilerletip resmini [ad].png olarak kaydeder. */
internal fun ComposeContentTestRule.cek(ad: String, ms: Long = 900, icerik: @Composable () -> Unit) {
    mainClock.autoAdvance = false
    setContent { Box(Modifier.fillMaxSize().arkaPlanZemini()) { icerik() } }
    mainClock.advanceTimeBy(ms)
    onRoot().captureRoboImage("build/ekranlar/$ad.png")
}
