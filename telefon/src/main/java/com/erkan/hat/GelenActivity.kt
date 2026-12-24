package com.erkan.hat

import com.erkan.hat.ui.arkaPlanZemini
import com.erkan.hat.ui.pencereArkaPlaniniUygula
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.erkan.hat.ui.AramaKatmani
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Arama penceresi: kilit ekranının üstünde de açılır. Gelen ve görüşme ekranını gösterir; arama bitince kendini kapatır.
 * Bağlı görüşmede ahize ve pencere duruşu uygunsa yakınlık sensörü ekranı karartır.
 */
class GelenActivity : ComponentActivity() {
    // Android 12 ve öncesinde uygulama içinden seçilen dil (13+ sistem kendisi uygular).
    override fun attachBaseContext(taban: android.content.Context) = super.attachBaseContext(Dil.sar(taban))

    private var yakinlik: PowerManager.WakeLock? = null
    private var sensorler: SensorManager? = null
    private var mentese: Sensor? = null
    private var menteseVar = false
    private var menteseAcisi: Float? = null
    private val durus = MutableStateFlow(TelefonDurusu.BILINMIYOR)
    private val gorunur = MutableStateFlow(false)
    private val menteseDinleyicisi = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            menteseAcisi = event.values.firstOrNull()
            durusuGuncelle()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }
    private val tusIstegi = mutableIntStateOf(0)
    private val seciliGorusme = mutableStateOf<String?>(null)
    private val katlanir = MutableStateFlow(KatlanirBilgi())

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        if (!isle(intent, savedInstanceState == null)) { finish(); return }
        val guc = getSystemService(PowerManager::class.java)
        if (guc.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            sensorler = getSystemService(SensorManager::class.java)
            if (sensorler?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null) {
                yakinlik = guc.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "hat:yakinlik")
                    .apply { setReferenceCounted(false) }
                mentese = sensorler?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
                menteseVar = mentese != null || packageManager.hasSystemFeature(PackageManager.FEATURE_SENSOR_HINGE_ANGLE)
                lifecycleScope.launch {
                    combine(Telefon.gorusme, Telefon.sesCikisi, durus, gorunur) { arama, ses, durus, gorunur ->
                        // Karşı taraf çalarken de (giden arama) kulakta olunur; yalnız gelen çalma hariç.
                        val suruyor = arama?.hal == AramaHali.GORUSMEDE || arama?.hal == AramaHali.ARANIYOR
                        yakinlikGerekli(suruyor, ses.etkin?.tur, durus, gorunur)
                    }.collect { tut ->
                        yakinlik?.let {
                            if (tut && !it.isHeld) it.acquire()
                            if (!tut && it.isHeld) it.release()
                        }
                    }
                }
            }
        }
        // Geri tuşu çağrı ekranını kapatmaz: görüşme sürerken ekran arka plana alınır ve Hat'ın ana ekranı açılır.
        // Oradaki "Görüşmeye dön" şeridi, bildirim ya da durum çubuğundaki görüşme göstergesi ekranı geri getirir.
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (Telefon.arama.value.hal == AramaHali.BOSTA) { finish(); return }
                runCatching {
                    startActivity(Intent(this@GelenActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                }
                moveTaskToBack(true)
            }
        })
        // Arka plan seçimi (duvar kâğıdı / bulanık / Mica) arama ekranlarında da geçerli.
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            com.erkan.hat.ui.Gorunum.bulaniklikDestekli.value = windowManager.isCrossWindowBlurEnabled
            windowManager.addCrossWindowBlurEnabledListener(mainExecutor, bulaniklikDinleyici)
        }
        lifecycleScope.launch {
            androidx.compose.runtime.snapshotFlow {
                listOf(com.erkan.hat.ui.Gorunum.arkaPlan, com.erkan.hat.ui.Gorunum.bulaniklik,
                    com.erkan.hat.ui.Gorunum.bulaniklikDestekli.value, com.erkan.hat.ui.Gorunum.tema)
            }.collect { pencereArkaPlaniniUygula() }
        }
        ekranYonunuIzle()
        katlanirDurumuIzle(lifecycleScope) { yeni ->
            katlanir.value = katlanir.value.copy(durus = yeni)
        }
        setContent {
            val kat by katlanir.collectAsStateWithLifecycle()
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().arkaPlanZemini()) {
                AramaKatmani(seciliGorusme.value, tusIstegi.intValue,
                    tusIstegiTamamlandi = { tusIstegi.intValue = 0 },
                    katlanir = kat,
                    bos = { if (it) finish() })
                // Android giden aramada hat seçimi bekliyorsa ("her seferinde sor"): seçmeden arama başlamaz.
                val secim by Telefon.hatSecimi.collectAsStateWithLifecycle()
                secim?.let { s ->
                    com.erkan.hat.ui.HatSecimSayfasi(s.numara, s.secenekler,
                        sec = { h, hatirla -> Telefon.hatSec(s.kimlik, h, hatirla) },
                        vazgec = { Telefon.cagriEylemi(s.kimlik, CagriEylemi.KAPAT) })
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val aktif = Telefon.gorusme.value?.let { it.hal == AramaHali.GORUSMEDE || it.hal == AramaHali.ARANIYOR } == true
        // Ekran üstünde göster izni yoksa, başka uygulamaya geçerken kompakt PiP penceresine küçül.
        if (aktif && !Settings.canDrawOverlays(this) &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 10)).build())
            }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        // Küçük pencere başka uygulamaların üstünde durur: opak. Pencere kapatılırken de gelir; o zaman ekran görünür değildir.
        com.erkan.hat.ui.Gorunum.sayfaGorunur(this, !isInPictureInPictureMode &&
            lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED))
        katlanir.value = katlanir.value.copy(pipModu = isInPictureInPictureMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isle(intent, true)) setIntent(intent)
    }

    private val bulaniklikDinleyici = java.util.function.Consumer<Boolean> { com.erkan.hat.ui.Gorunum.bulaniklikDestekli.value = it }

    override fun onStart() {
        super.onStart()
        com.erkan.hat.ui.Gorunum.sayfaGorunur(this, !isInPictureInPictureMode)
        Telefon.ekranGorunurlugu(true)
        if (yakinlik == null) return
        mentese?.let { sensorler?.registerListener(menteseDinleyicisi, it, SensorManager.SENSOR_DELAY_NORMAL) }
        durusuGuncelle()
        gorunur.value = true
    }

    override fun onStop() {
        // Yüzer pencereler aşağıdaki bildirimle açılabilir: önce saydamlık kalkar.
        com.erkan.hat.ui.Gorunum.sayfaGorunur(this, false)
        Telefon.ekranGorunurlugu(false)
        gorunur.value = false
        sensorler?.unregisterListener(menteseDinleyicisi)
        menteseAcisi = null
        durusuGuncelle()
        yakinlik?.let { if (it.isHeld) it.release() }
        super.onStop()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        durusuGuncelle()
    }

    private fun durusuGuncelle() {
        durus.value = telefonDurusu(ekranKisaKenarDp(), menteseVar, menteseAcisi)
    }

    /**
     * Ekranın kısa kenarı. Tam ekranda pencerenin kendisi esas alınır (Fold kapağında kesin doğru);
     * yalnız bölünmüş ekranda pencere küçüldüğü için ekranın en büyük pencere boyutuna bakılır.
     */
    private fun ekranKisaKenarDp(): Int {
        if (android.os.Build.VERSION.SDK_INT < 30 || !isInMultiWindowMode) return resources.configuration.smallestScreenWidthDp
        val b = runCatching { windowManager.maximumWindowMetrics.bounds }.getOrNull()
            ?: return resources.configuration.smallestScreenWidthDp
        return (minOf(b.width(), b.height()) / resources.displayMetrics.density).toInt()
    }

    private fun isle(i: Intent, yeni: Boolean): Boolean {
        val kimlik = i.cagriKimligi()
        if (yeni && Telefon.cagri(kimlik) == null) return false
        if (Telefon.arama.value.kimlik == null) return false
        seciliGorusme.value = kimlik.takeIf { i.getBooleanExtra(EK_GORUSME, false) }
        if (yeni && i.action == Bildirim.EYLEM_CEVAPLA) Telefon.cagriEylemi(kimlik, CagriEylemi.CEVAPLA)
        if (yeni && i.getBooleanExtra(EK_TUSLAR, false)) tusIstegi.intValue++
        return true
    }

    override fun onDestroy() {
        if (android.os.Build.VERSION.SDK_INT >= 31) runCatching { windowManager.removeCrossWindowBlurEnabledListener(bulaniklikDinleyici) }
        yakinlik?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }

    companion object {
        private const val EK_TUSLAR = "gorusme_tuslari"
        private const val EK_GORUSME = "gorusmeye_don"

        internal fun niyet(
            c: Context, kimlik: String, eylem: String? = null, tuslar: Boolean = false, gorusme: Boolean = false,
        ) =
            Intent(c, GelenActivity::class.java).setAction(eylem).setData(cagriUri(kimlik))
                .putExtra(EK_TUSLAR, tuslar)
                .putExtra(EK_GORUSME, gorusme)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}

internal fun cagriUri(kimlik: String): Uri = Uri.fromParts("hat-cagri", kimlik, null)
internal fun Intent.cagriKimligi(): String? = data?.takeIf { it.scheme == "hat-cagri" }?.schemeSpecificPart
