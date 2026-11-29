package com.erkan.hat

import android.content.Intent
import android.telecom.TelecomManager
import android.telecom.Call
import android.telecom.CallAudioState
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
    private var kisiIsi: Job? = null
    private var bildirimKisiAnahtari: Triple<Call, String, PhoneAccountHandle?>? = null
    private var bildirimKisisi = BildirimKisisi()
    private var bildirilenCalanCagri: Call? = null

    private val geri = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) { Telefon.degisti(); bildir() }
        override fun onDetailsChanged(call: Call, details: Call.Details) {
            Telefon.degisti()
            if (bildirimKisiAnahtari != bildirimKisiAnahtari()) bildir()
        }
    }

    override fun onCreate() {
        super.onCreate()
        Telefon.servis = this
    }

    override fun onDestroy() {
        bildirimKapsami.cancel()
        if (Telefon.servis === this) Telefon.servis = null
        sensor?.let { getSystemService(android.hardware.SensorManager::class.java).unregisterListener(it) }
        ana.removeCallbacks(uygula)
        Bildirim.aramaKaldir(this)
        super.onDestroy()
    }

    private fun bildirimKisiAnahtari(): Triple<Call, String, PhoneAccountHandle?>? {
        val cagri = Telefon.asil() ?: return null
        val ayrinti = cagri.details
        val numara = if (ayrinti.handlePresentation == TelecomManager.PRESENTATION_ALLOWED) {
            ayrinti.handle?.schemeSpecificPart.orEmpty()
        } else ""
        val gosterilecekNumara = numara.ifBlank {
            if (ayrinti.callDirection == Call.Details.DIRECTION_OUTGOING) Telefon.sonAranan else ""
        }
        return Triple(cagri, gosterilecekNumara, ayrinti.accountHandle)
    }

    override fun onCallAdded(call: Call) {
        call.registerCallback(geri)
        Telefon.eklendi(call)
        // Ekran kapalı/kilitliyse ya da Hat öndeyse kendi arama ekranımız açılır (üstte ikinci bir bildirim çıkmaz).
        // Başka bir uygulama kullanılırken, Ayarlar'da "Yüzen bildirim" seçiliyse yalnız üstte yüzen arama kartı çıkar.
        val kullanimda = getSystemService(android.os.PowerManager::class.java).isInteractive &&
            !getSystemService(android.app.KeyguardManager::class.java).isKeyguardLocked
        val yuzen = call.details.state == Call.STATE_RINGING && !com.erkan.hat.ui.Gorunum.tamEkran &&
            kullanimda && HatUygulamasi.onde == 0
        gelenSessiz = !yuzen
        bildir()
        if (!yuzen) ac()
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(geri)
        Telefon.cikti(call)
        bildir() // cevapsız arama bildirimini sistem (Telecom) gösterir
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        Telefon.ses(audioState)
        // Sensör, arama sesi hazır olmadan okunduysa ilk ses durumu gelince uygulanır.
        if (!ilkUygulandi && sensor != null && sonUzak != null) { ana.removeCallbacks(uygula); ana.post(uygula) }
    }

    private var onPlanda = false
    /** Gelen arama kendi ekranımızda gösteriliyorsa bildirimi üstte belirmez (yalnız bildirim çekmecesinde durur). */
    private var gelenSessiz = false

    // --- Yakınlığa göre hoparlör (Ayarlar > Görüşme > Otomatik hoparlör) ---
    private val ana = android.os.Handler(android.os.Looper.getMainLooper())
    private var sensor: android.hardware.SensorEventListener? = null
    private var sonUzak: Boolean? = null
    private var ilkUygulandi = false
    private val uygula = Runnable {
        val uzak = sonUzak ?: return@Runnable
        val s = callAudioState ?: return@Runnable
        ilkUygulandi = true
        // Kulaklık ya da Bluetooth takılıysa karışmaz.
        if (s.route == CallAudioState.ROUTE_BLUETOOTH || s.route == CallAudioState.ROUTE_WIRED_HEADSET) return@Runnable
        val hoparlorde = s.route == CallAudioState.ROUTE_SPEAKER
        if (uzak && !hoparlorde) setAudioRoute(CallAudioState.ROUTE_SPEAKER)
        if (!uzak && hoparlorde) setAudioRoute(CallAudioState.ROUTE_WIRED_OR_EARPIECE)
    }

    private fun yakinlikGuncelle() {
        val hal = Telefon.arama.value.hal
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
            sm.unregisterListener(sensor); sensor = null; sonUzak = null; ilkUygulandi = false; ana.removeCallbacks(uygula)
        }
    }

    /**
     * Arama bildirimi. Süren görüşmenin CallStyle bildirimi ancak ön plan hizmetinden gönderilebilir; bu yüzden
     * görüşmede hizmet ön plana alınır (phoneCall), arama bitince bırakılır. Bildirim hatası aramayı asla düşürmez.
     */
    private fun bildir() {
        val a = Telefon.arama.value
        val anahtar = if (a.hal == AramaHali.BOSTA) null else bildirimKisiAnahtari()
        if (anahtar != bildirimKisiAnahtari) {
            bildirimKisiAnahtari = anahtar
            bildirimKisisi = BildirimKisisi()
            kisiIsi?.cancel()
            kisiIsi = anahtar?.let { (_, numara, hesap) ->
                bildirimKapsami.launch {
                    val kisi = Bildirim.kisiYukle(this@HatServisi, numara, hesap)
                    if (kisi != bildirimKisisi) {
                        bildirimKisisi = kisi
                        bildir()
                    }
                }
            }
        }
        val numara = anahtar?.second.orEmpty()
        val calanCagri = anahtar?.first?.takeIf { a.hal == AramaHali.CALIYOR }
        val gelenGuncellemesi = calanCagri != null && calanCagri === bildirilenCalanCagri
        runCatching { yakinlikGuncelle() }
        runCatching {
            when (a.hal) {
                AramaHali.BOSTA -> {
                    if (onPlanda) { stopForeground(STOP_FOREGROUND_REMOVE); onPlanda = false }
                    Bildirim.aramaKaldir(this)
                }
                AramaHali.CALIYOR -> Bildirim.gelen(this, numara, gelenSessiz, bildirimKisisi, gelenGuncellemesi)
                else -> {
                    runCatching {
                        startForeground(Bildirim.NO_ARAMA, Bildirim.gorusme(this, numara, Telefon.baglanma.value, bildirimKisisi),
                            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL)
                        onPlanda = true
                    }.onFailure {
                        android.util.Log.w("Hat", "ön plan kurulamadı", it)
                        Bildirim.goster(this, Bildirim.gorusme(this, numara, Telefon.baglanma.value, bildirimKisisi, tamEkran = true))
                    }
                }
            }
            bildirilenCalanCagri = calanCagri
        }.onFailure { android.util.Log.w("Hat", "bildirim gösterilemedi", it) }
    }

    private fun ac() {
        runCatching {
            startActivity(Intent(this, GelenActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        }
    }
}
