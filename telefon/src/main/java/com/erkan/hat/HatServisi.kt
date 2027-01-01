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
    private var acilisDenetimi: Runnable? = null

    /** Kilit açılınca: kilitliyken başlayan çalan arama için karar yeniden verilir (yüzer kart gelebilsin). */
    private val kilitAlici = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: android.content.Context, i: android.content.Intent) {
            val calan = Telefon.arama.value.takeIf { it.hal == AramaHali.CALIYOR } ?: return
            val karar = Telefon.gelenKarari?.takeIf { it.first == calan.kimlik } ?: return
            if (karar.second != GelenYolu.SISTEM_TAM_EKRAN && karar.second != GelenYolu.SISTEM_BILDIRIMI) return
            if (Telefon.ekranGorunur.value) return
            HataKaydi.olay("kilit açıldı, gelen arama kararı yenileniyor")
            Telefon.gelenKarari = null
            bildir()
        }
    }

    private val geri = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            Telefon.degisti(call)
            bildir()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            Telefon.degisti(call)
            bildir()
        }

        // Konferans: katılımcı ayrılınca / eklenince, üst arama değişince ve birleştirilebilirlik değişince ekran
        // hemen güncellensin (yalnız durum ve ayrıntı olaylarına bakınca eski kalabiliyordu).
        override fun onChildrenChanged(call: Call, children: MutableList<Call>) {
            Telefon.degisti(call)
            bildir()
        }

        override fun onParentChanged(call: Call, parent: Call?) {
            Telefon.degisti(call)
            bildir()
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
            Telefon.degisti(call)
            bildir()
        }
    }

    override fun onCanAddCallChanged(canAddCall: Boolean) {
        Telefon.aramaEklenebilir = canAddCall
    }

    override fun onCreate() {
        super.onCreate()
        yuzerCagri = YuzerCagri(this) { kimlik ->
            // Yüzer kart açılamadı ya da ekranda görünmedi: bu arama için karar bir kez yeniden verilir (Android
            // bildirimi, sesli). Kimlik doğrudan karttan gelir; bildirim henüz yazılmamış olsa da doğru aramaya bağlanır.
            val hedef = kimlik ?: bildirilenCalanKimlik ?: return@YuzerCagri
            if (yuzerBasarisizKimlik == hedef) return@YuzerCagri
            yuzerBasarisizKimlik = hedef
            bildirilenCalanKimlik = null
            Telefon.gelenKarari = null
            // Kartın içinden eşzamanlı çağrılabilir: yeniden deneme döngüye girmesin diye sıradaki karede.
            ana.post { runCatching { bildir() } }
        }
        Telefon.aramaEklenebilir = canAddCall()
        Telefon.servisBasladi(this)
        runCatching {
            val f = android.content.IntentFilter(android.content.Intent.ACTION_USER_PRESENT)
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(kilitAlici, f, RECEIVER_NOT_EXPORTED)
            else registerReceiver(kilitAlici, f)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(kilitAlici) }
        acilisDenetimi?.let { ana.removeCallbacks(it) }
        bildirimKapsami.cancel()
        yuzerCagri?.kapat()
        yuzerCagri = null
        sesAkisi.sifirla()
        runCatching { zil.guncelle(null) }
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
    private val zil by lazy { ZilYardimcisi(this) }
    private var sensor: android.hardware.SensorEventListener? = null
    private var sonUzak: Boolean? = null
    private val uygula = Runnable {
        val uzak = sonUzak ?: return@Runnable
        if (!com.erkan.hat.ui.Gorunum.otoHoparlor) return@Runnable
        val engel = if (!sesAkisi.cikisBiliniyor) "ses çıkışı bilinmiyor" else sesAkisi.otomatikEngeli
        yakinlikYaz("yakınlık: " + (if (uzak) "uzak" else "yakın") + " · çıkış " + (sesAkisi.etkinTur?.name ?: "?") +
            (engel?.let { " · uygulanmadı: $it" } ?: ""))
        if (engel != null) return@Runnable
        sesAkisi.otomatikSec(uzak)
    }

    /** Ardışık aynı satır bir kez yazılır. */
    private var sonYakinlikSatiri = ""
    private fun yakinlikYaz(satir: String) {
        if (satir == sonYakinlikSatiri) return
        sonYakinlikSatiri = satir
        HataKaydi.olay(satir)
    }

    private fun yakinlikGuncelle() {
        val hal = Telefon.gorusme.value?.hal
        val gerek = com.erkan.hat.ui.Gorunum.otoHoparlor && (hal == AramaHali.GORUSMEDE || hal == AramaHali.ARANIYOR)
        val sm = getSystemService(android.hardware.SensorManager::class.java)
        if (gerek && sensor == null) {
            val yak = sm.getDefaultSensor(android.hardware.Sensor.TYPE_PROXIMITY)
            if (yak == null) { yakinlikYaz("yakınlık: sensör yok"); return }
            sonYakinlikSatiri = ""
            HataKaydi.olay("yakınlık: ${yak.name} · en çok ${yak.maximumRange} · " +
                "${sm.getSensorList(android.hardware.Sensor.TYPE_PROXIMITY).size} sensör")
            val d = object : android.hardware.SensorEventListener {
                override fun onSensorChanged(e: android.hardware.SensorEvent) {
                    // Sensör yakında 0, uzakta en büyük değeri verir: yakın = kulakta.
                    val uzak = e.values[0] >= yak.maximumRange * 0.5f
                    if (sonUzak == null) HataKaydi.olay("yakınlık: ilk ölçüm ${e.values[0]}")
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
        // Gelen arama: nasıl gösterileceği TEK yerde (GelenGosterim.kt) ve bildirim hazırlanmadan önce karara
        // bağlanır; ekran açılır ya da yüzer kart hemen çıkar (bildirim fotoğrafı beklenmez).
        val calan = Telefon.arama.value.takeIf { it.hal == AramaHali.CALIYOR }
        val calanKimlik = calan?.kimlik
        if (calanKimlik == null) Telefon.gelenKarari = null
        else if (Telefon.gelenKarari?.first != calanKimlik) runCatching { gelenKarariVer(calanKimlik) }
        runCatching { yuzerCagri?.guncelle() }
        val gorusme = Telefon.gorusme.value
        val calanAnahtari = kisiAnahtari(calan)
        val gorusmeAnahtari = kisiAnahtari(gorusme)
        val anahtarlar = setOfNotNull(calanAnahtari, gorusmeAnahtari)
        (kisiler.keys - anahtarlar).forEach { kisiler.remove(it)?.islem?.cancel() }

        runCatching { yakinlikGuncelle() }
        runCatching { zil.guncelle(calan?.takeUnless { kuralSessizMi() }) }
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
                val yol = Telefon.gelenKarari?.takeIf { it.first == kimlik }?.second ?: GelenYolu.SISTEM_BILDIRIMI
                Bildirim.gelen(this, kimlik, calanAnahtari.numara, bildirimSessiz(yol) || kuralSessizMi(), kisi(calanAnahtari), guncelleme)
                bildirilenCalanKimlik = kimlik
            }
        }.onFailure { android.util.Log.w("Hat", "gelen arama bildirimi gösterilemedi", it) }

        runCatching { yuzerCagri?.guncelle() }
    }

    /** Gelen aramanın gösterim yolunu belirler ve gerekiyorsa ekranı açar (karar mantığı GelenGosterim.kt'de). */
    private fun gelenKarariVer(kimlik: String) {
        Telefon.arama.value.numara.takeIf { it.isNotBlank() }?.let { n ->
            runCatching { AramaKurallari.sessizSaatYedegi(n, Telefon.kisiBul(n) != null) }
        }
        val ortam = gelenOrtami()
        var yol = gelenYolu(ortam)
        if (yol == GelenYolu.YUZER_KART && kimlik == yuzerBasarisizKimlik) yol = ekranAcilamadiysa(ortam.copy(ustteIzni = false))
        if (yol == GelenYolu.EKRANI_AC && !ac(kimlik)) yol = ekranAcilamadiysa(ortam)
        acilanGelenKimlik = kimlik.takeIf { yol == GelenYolu.EKRANI_AC }
        Telefon.gelenKarari = kimlik to yol
        HataKaydi.olay("gelen arama: yol=$yol $ortam")
        if (yol == GelenYolu.EKRANI_AC) acilisiDenetle(kimlik)
    }

    private fun gelenOrtami() = GelenOrtami(
        etkilesimli = getSystemService(PowerManager::class.java).isInteractive &&
            !getSystemService(KeyguardManager::class.java).isKeyguardLocked,
        tamEkranTercihi = com.erkan.hat.ui.Gorunum.tamEkran,
        ustteIzni = android.provider.Settings.canDrawOverlays(this),
        tamEkranBildirimIzni = Build.VERSION.SDK_INT < 34 ||
            getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
        anaEkranda = anaEkranOnde(this),
        cagriEkraniAcik = Telefon.ekranGorunur.value,
        hatOnde = Telefon.anaEkranGorunur.value,
        kuralSessiz = kuralSessizMi(),
    )

    /** Çalan arama Hat'ın kuralıyla sessize alındı mı (HatAramaSuzgeci bir an önce kaydetti). */
    private fun kuralSessizMi(): Boolean = Telefon.arama.value.let { a ->
        a.hal == AramaHali.CALIYOR &&
            AramaKurallari.gecenBul(a.numara, System.currentTimeMillis())?.eylem == AramaKurallari.Eylem.SESSIZ
    }

    /**
     * Android (özellikle Samsung) arka plandan ekran açmayı hata vermeden engelleyebiliyor: startActivity başarılı
     * döner ama ekran gelmez. Kısa süre sonra ekran gerçekten görünmüyorsa ve hâlâ çalıyorsa ikinci yola geçilir
     * (yüzer kart ya da sesli bildirim). Ekran açıldıysa hiçbir şey yapılmaz; iki pencere çıkmaz.
     */
    private fun acilisiDenetle(kimlik: String) {
        acilisDenetimi?.let { ana.removeCallbacks(it) }
        val denetim = Runnable {
            acilisDenetimi = null
            if (Telefon.ekranGorunur.value) return@Runnable
            if (Telefon.gelenKarari != (kimlik to GelenYolu.EKRANI_AC)) return@Runnable
            val calan = Telefon.arama.value
            if (calan.hal != AramaHali.CALIYOR || calan.kimlik != kimlik) return@Runnable
            val yeni = ekranAcilamadiysa(gelenOrtami())
            HataKaydi.olay("gelen ekranı açılmadı (Android engelledi), yeni yol=$yeni")
            acilanGelenKimlik = null
            Telefon.gelenKarari = kimlik to yeni
            // Bildirim yeniden, sesli kanala geçebilecek biçimde gönderilir.
            bildirilenCalanKimlik = null
            bildir()
        }
        acilisDenetimi = denetim
        ana.postDelayed(denetim, ACILIS_BEKLEME_MS)
    }

    internal fun yuzerCagriGuncelle() {
        ana.post { runCatching { yuzerCagri?.guncelle() } }
    }

    internal fun bildirimTemasiniGuncelle() = bildir()

    /**
     * Çalarken arama ekranından çıkıldı. Kısa bekleme: Fold'da ekran değişirken ya da cevap/ret işlenirken ekran bir an
     * görünmez olabilir; o zaman karar değişmez.
     */
    internal fun ekrandanCikildi() {
        ana.removeCallbacks(cikisDenetimi)
        ana.postDelayed(cikisDenetimi, CIKIS_BEKLEME_MS)
    }

    private val cikisDenetimi = Runnable {
        val calan = Telefon.arama.value
        val kimlik = calan.kimlik ?: return@Runnable
        if (calan.hal != AramaHali.CALIYOR) return@Runnable
        var ortam = gelenOrtami()
        if (kimlik == yuzerBasarisizKimlik) ortam = ortam.copy(ustteIzni = false)
        val yol = ekrandanCikinca(ortam, getSystemService(PowerManager::class.java).isInteractive) ?: return@Runnable
        HataKaydi.olay("çalarken arama ekranından çıkıldı, yeni yol=$yol")
        acilanGelenKimlik = null
        Telefon.gelenKarari = kimlik to yol
        // Bildirim yeniden, gerekirse sesli kanaldan gönderilir.
        bildirilenCalanKimlik = null
        runCatching { bildir() }
    }

    /**
     * Android 15'ten beri "üstte göster" izni tek başına arka plandan ekran açmaya yetmiyor: uygulamanın o an görünen
     * bir üst penceresi olmalı. Hat'ın kendi ekranı önde değilse önce görünmez 1 piksellik pencere eklenir, ekran
     * onun ardından açılır ([ArkaPlanAcici]). Açılmazsa [acilisiDenetle] ikinci yola geçer.
     */
    private fun ac(kimlik: String, tuslar: Boolean = false, gorusme: Boolean = false): Boolean {
        val niyet = GelenActivity.niyet(this, kimlik, tuslar = tuslar, gorusme = gorusme)
        if (!Telefon.anaEkranGorunur.value && ArkaPlanAcici.ac(this, niyet)) return true
        return runCatching { startActivity(niyet) }.isSuccess
    }
}

/** Ekran açma isteğinden sonra ekranın görünmesi için beklenen süre. */
private const val ACILIS_BEKLEME_MS = 1500L

/** Arama ekranı görünmez olunca yüzer karta geçmeden önce beklenen süre. */
private const val CIKIS_BEKLEME_MS = 350L
