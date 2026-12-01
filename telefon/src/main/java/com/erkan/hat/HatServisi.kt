package com.erkan.hat

import android.app.KeyguardManager
import android.app.NotificationManager
import android.os.Build
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.telecom.PhoneAccountHandle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Telecom'un arama arayüzü hizmeti: Hat varsayılan telefon uygulaması olunca her arama buraya gelir.
 * Aramayı [Telefon]'a bildirir, arama bildirimini (tam ekran) gösterir ve arama ekranını açar.
 */
class HatServisi : InCallService() {
    private val bildirimKapsami = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private data class KisiAnahtari(val kimlik: String, val numara: String, val hesap: PhoneAccountHandle?)
    private class KisiYuklemesi(var bilgi: BildirimKisisi = BildirimKisisi(), var islem: Job? = null)

    private val kisiler = mutableMapOf<KisiAnahtari, KisiYuklemesi>()
    private val izlenenCagrilar = mutableSetOf<Call>()
    private var bildirilenCalanKimlik: String? = null
    private var acilanGelenKimlik: String? = null
    private var yuzerCagri: YuzerCagri? = null
    private var yuzerBasarisizKimlik: String? = null

    private val geri = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            Telefon.degisti(call)
            bildir()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            Telefon.degisti(call)
            bildir()
        }
    }

    override fun onCreate() {
        super.onCreate()
        yuzerCagri = YuzerCagri(this) {
            // Yüzer kart görünmedi: bu arama için üstten düşen bildirim yeniden ve sesli gönderilir.
            yuzerBasarisizKimlik = bildirilenCalanKimlik
            bildirilenCalanKimlik = null
            bildir()
        }
        Telefon.servisBasladi(this)
    }

    override fun onDestroy() {
        bildirimKapsami.cancel()
        yuzerCagri?.kapat()
        yuzerCagri = null
        sesAkisi.sifirla()
        izlenenCagrilar.forEach { it.unregisterCallback(geri) }
        izlenenCagrilar.clear()
        Telefon.servisBitti(this)
        sensor?.let { getSystemService(android.hardware.SensorManager::class.java).unregisterListener(it) }
        ana.removeCallbacks(uygula)
        Bildirim.gelenKaldir(this)
        Bildirim.aramaKaldir(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        val ilkCagri = izlenenCagrilar.isEmpty()
        if (izlenenCagrilar.add(call)) call.registerCallback(geri, ana)
        Telefon.eklendi(call)
        if (ilkCagri) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 34) sesAkisi.mevcutUclariYayinla()
                else callAudioState?.let(sesAkisi::eskiDurumGeldi)
            }
        }
        bildir()
        if (call.details.callDirection == Call.Details.DIRECTION_OUTGOING &&
            call.telecomDurumu != Call.STATE_RINGING) Telefon.arama.value.kimlik?.let { ac(it) }
    }

    override fun onCallRemoved(call: Call) {
        izlenenCagrilar.remove(call)
        call.unregisterCallback(geri)
        Telefon.cikti(call)
        if (izlenenCagrilar.isEmpty()) {
            sesAkisi.sifirla()
            Telefon.sessizGeldi(false)
        }
        bildir()
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        val gorusme = Telefon.gorusme.value
        val arama = gorusme ?: Telefon.arama.value
        arama.kimlik?.let { ac(it, showDialpad, gorusme = gorusme != null) }
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        if (Build.VERSION.SDK_INT >= 34) return
        sesAkisi.eskiDurumGeldi(audioState)
        sensorDurumunuUygula()
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        if (Build.VERSION.SDK_INT < 34) return
        sesAkisi.etkinGeldi(callEndpoint)
        sensorDurumunuUygula()
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        if (Build.VERSION.SDK_INT < 34) return
        sesAkisi.seceneklerGeldi(availableEndpoints)
        sensorDurumunuUygula()
    }

    override fun onMuteStateChanged(isMuted: Boolean) { Telefon.sessizGeldi(isMuted) }

    internal fun sesCikisiSec(kimlik: String) { sesAkisi.elleSec(kimlik) }

    internal fun otomatikHoparloruGuncelle() { yakinlikGuncelle() }

    private fun sensorDurumunuUygula() {
        // Bir ses isteği tamamlanırken sensör değişmiş olabilir. En son ölçümü yeniden değerlendir.
        if (sensor != null && sonUzak != null && !ana.hasCallbacks(uygula)) ana.post(uygula)
    }

    private var onPlanda = false

    // --- Yakınlığa göre hoparlör (Ayarlar > Görüşme > Otomatik hoparlör) ---
    private val ana = android.os.Handler(android.os.Looper.getMainLooper())
    private val sesAkisi = AndroidGorusmeSesi(this, ana)
    private var sensor: android.hardware.SensorEventListener? = null
    private var sonUzak: Boolean? = null
    private val uygula = Runnable {
        val uzak = sonUzak ?: return@Runnable
        if (!com.erkan.hat.ui.Gorunum.otoHoparlor || !sesAkisi.cikisBiliniyor) return@Runnable
        sesAkisi.otomatikSec(uzak)
    }

    private fun yakinlikGuncelle() {
        val hal = Telefon.gorusme.value?.hal
        val gerek = com.erkan.hat.ui.Gorunum.otoHoparlor && (hal == AramaHali.GORUSMEDE || hal == AramaHali.ARANIYOR)
        val sm = getSystemService(android.hardware.SensorManager::class.java)
        if (gerek && sensor == null) {
            val yak = sm.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY) ?: return
            val d = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(e: android.hardware.SensorEvent) {
                    // Sensör yakında 0, uzakta en büyük değeri verir: yakın = kulakta.
                    val uzak = e.values[0] >= yak.maximumRange * 0.5f
                    if (uzak == sonUzak) return
                    val ilk = sonUzak == null
                    sonUzak = uzak
                    ana.removeCallbacks(uygula)
                    // İlk okuma hemen uygulanır (kulakta değilse hoparlör açılır); sonra el titremesine karşı kısa bekleme.
                    ana.postDelayed(uygula, if (ilk) 0 else 350)
                }
                override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
            }
            sm.registerListener(d, yak, android.hardware.SensorManager.SENSOR_DELAY_NORMAL)
            sensor = d
        } else if (!gerek && sensor != null) {
            sm.unregisterListener(sensor)
            sensor = null
            sonUzak = null
            ana.removeCallbacks(uygula)
        }
    }

    private fun kisiAnahtari(arama: Arama?): KisiAnahtari? {
        val kimlik = arama?.kimlik ?: return null
        return KisiAnahtari(kimlik, arama.numara, Telefon.cagri(kimlik)?.details?.accountHandle)
    }

    private fun kisi(anahtar: KisiAnahtari): BildirimKisisi =
        kisiler.getOrPut(anahtar) {
            val yukleme = KisiYuklemesi()
            yukleme.islem = bildirimKapsami.launch {
                val bilgi = Bildirim.kisiYukle(this@HatServisi, anahtar.numara, anahtar.hesap)
                if (yukleme.bilgi != bilgi && kisiler[anahtar] === yukleme) {
                    yukleme.bilgi = bilgi
                    bildir()
                }
            }
            yukleme
        }.bilgi

    private fun bildir() {
        // Yüzer kart bildirim (kişi fotoğrafı, CallStyle) hazırlanmadan önce açılır; yoksa kart geç geliyordu.
        // Tam ekran seçiliyse önce tam ekranın açılıp açılmadığına bakılır (aşağıda), kart ancak açılamazsa çıkar.
        if (!com.erkan.hat.ui.Gorunum.tamEkran) runCatching { yuzerCagri?.guncelle() }
        val calan = Telefon.arama.value.takeIf { it.hal == AramaHali.CALIYOR }
        val gorusme = Telefon.gorusme.value
        val calanAnahtari = kisiAnahtari(calan)
        val gorusmeAnahtari = kisiAnahtari(gorusme)
        val anahtarlar = setOfNotNull(calanAnahtari, gorusmeAnahtari)
        (kisiler.keys - anahtarlar).forEach { kisiler.remove(it)?.islem?.cancel() }

        runCatching { yakinlikGuncelle() }
        runCatching {
            if (gorusme == null || gorusmeAnahtari == null) {
                if (onPlanda) stopForeground(STOP_FOREGROUND_REMOVE)
                onPlanda = false
                Bildirim.aramaKaldir(this)
            } else {
                val bilgi = kisi(gorusmeAnahtari)
                val beklemede = Telefon.ek.value.beklemede
                runCatching {
                    startForeground(Bildirim.NO_ARAMA,
                        Bildirim.gorusme(this, gorusmeAnahtari.kimlik, gorusme.numara, gorusme.baglanma, bilgi, beklemede = beklemede),
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
                    onPlanda = true
                }.onFailure {
                    android.util.Log.w("Hat", "ön plan kurulamadı", it)
                    Bildirim.goster(this,
                        Bildirim.gorusme(this, gorusmeAnahtari.kimlik, gorusme.numara, gorusme.baglanma, bilgi, tamEkran = true, beklemede = beklemede))
                }
            }
        }.onFailure { android.util.Log.w("Hat", "görüşme bildirimi gösterilemedi", it) }

        runCatching {
            if (calanAnahtari == null) {
                Bildirim.gelenKaldir(this)
                bildirilenCalanKimlik = null
                acilanGelenKimlik = null
            } else {
                val kimlik = calanAnahtari.kimlik
                val guncelleme = bildirilenCalanKimlik == kimlik
                if (!guncelleme) {
                    val etkilesimli = getSystemService(PowerManager::class.java).isInteractive &&
                        !getSystemService(KeyguardManager::class.java).isKeyguardLocked
                    // Telefon kullanılırken ekranı doğrudan açmak için tam ekran bildirim izni gerekmez; "üstte göster"
                    // izni olan uygulama arka plandan ekran açabilir. Yalnız tam ekran bildirim iznine bakılıyordu,
                    // Samsung bu izni vermeyince tam ekran seçiliyken Android'in küçük bildirimi çıkıyordu.
                    val ustte = android.provider.Settings.canDrawOverlays(this)
                    val fsi = Build.VERSION.SDK_INT < 34 ||
                        getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
                    // Kilitliyken normalde tam ekranı Android açar (tam ekran bildirim izniyle). O izin yoksa ve "üstte
                    // göster" izni varsa ekran doğrudan açılır (kilit ekranının üstünde, ekranı yakar); yoksa yalnız
                    // küçük bildirim kalırdı.
                    val kilitliAc = !etkilesimli && !fsi && ustte
                    acilanGelenKimlik = kimlik.takeIf {
                        (gelenEkraniDogrudanAc(etkilesimli, com.erkan.hat.ui.Gorunum.tamEkran, fsi || ustte) || kilitliAc) && ac(it)
                    }
                    Telefon.tamEkranAcilanKimlik = acilanGelenKimlik
                    runCatching { yuzerCagri?.guncelle() }
                }
                // Yüzen pencere açılacaksa sistemin üstten düşen bildirimi onun üstüne ikinci kart olarak binmesin.
                // Tam ekran seçili ama ekran açılamadıysa da Android'in bildirimi yerine Hat'ın yüzer kartı çıkar.
                val yuzerGosterir = kimlik != yuzerBasarisizKimlik && android.provider.Settings.canDrawOverlays(this) &&
                    (!com.erkan.hat.ui.Gorunum.tamEkran || acilanGelenKimlik != kimlik) &&
                    getSystemService(PowerManager::class.java).isInteractive &&
                    !getSystemService(KeyguardManager::class.java).isKeyguardLocked
                if (!guncelleme) HataKaydi.olay("gelen arama: yüzer=$yuzerGosterir tamEkranAçıldı=${acilanGelenKimlik == kimlik} " +
                    "izin=${android.provider.Settings.canDrawOverlays(this)} tamEkranAyarı=${com.erkan.hat.ui.Gorunum.tamEkran}")
                Bildirim.gelen(this, kimlik, calanAnahtari.numara, acilanGelenKimlik == kimlik || yuzerGosterir,
                    kisi(calanAnahtari), guncelleme)
                bildirilenCalanKimlik = kimlik
            }
        }.onFailure { android.util.Log.w("Hat", "gelen arama bildirimi gösterilemedi", it) }

        runCatching { yuzerCagri?.guncelle() }
    }

    internal fun yuzerCagriGuncelle() {
        ana.post { runCatching { yuzerCagri?.guncelle() } }
    }

    internal fun bildirimTemasiniGuncelle() = bildir()

    private fun ac(kimlik: String, tuslar: Boolean = false, gorusme: Boolean = false): Boolean =
        runCatching { startActivity(GelenActivity.niyet(this, kimlik, tuslar = tuslar, gorusme = gorusme)) }.isSuccess
}
