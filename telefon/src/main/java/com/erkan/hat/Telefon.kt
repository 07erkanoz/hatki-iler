package com.erkan.hat

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.telephony.TelephonyManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/**
 * Bu telefonun kendi rehberi, arama geçmişi ve Telecom aramaları. Ekranlar yalnızca buradan okur.
 * Aramalar [HatServisi] (InCallService) üzerinden gelir; uygulama varsayılan telefon uygulaması olmalıdır.
 */
object Telefon {
    private var ctx: Context? = null
    private val ana = Handler(Looper.getMainLooper())
    private val isci = Executors.newSingleThreadExecutor()

    private val _arama = MutableStateFlow(Arama(AramaHali.BOSTA))
    val arama: StateFlow<Arama> = _arama
    private val _rehber = MutableStateFlow<List<Kisi>>(emptyList())
    val rehber: StateFlow<List<Kisi>> = _rehber
    private val _gecmis = MutableStateFlow<List<Kayit>>(emptyList())
    val gecmis: StateFlow<List<Kayit>> = _gecmis
    private val _sessiz = MutableStateFlow(false)
    val sessiz: StateFlow<Boolean> = _sessiz
    private val _sesCikisi = MutableStateFlow(SesCikisiDurumu())
    internal val sesCikisi: StateFlow<SesCikisiDurumu> = _sesCikisi
    private val _gorusme = MutableStateFlow<Arama?>(null)
    val gorusme: StateFlow<Arama?> = _gorusme

    /** En son aranan numara (giden arama numarası Telecom'dan gecikirse ekranda bu görünür). */
    var sonAranan = ""
        private set

    private var servis: HatServisi? = null
    private val oturumlar = CagriOturumlari<Call>(::aramaHali)

    internal fun bildirimTemasiniGuncelle() { servis?.bildirimTemasiniGuncelle() }

    fun baslat(c: Context) {
        val a = c.applicationContext
        ctx = a
        // Önbelleği ve sağlayıcı sorgularını aynı işçi sırayla çalıştırır.
        isci.execute {
            if (izin(Manifest.permission.READ_CONTACTS)) _rehber.value = Tercih.rehberOku()
            if (izin(Manifest.permission.READ_CALL_LOG)) _gecmis.value = Tercih.gecmisOku()
        }
        val gozcu = object : ContentObserver(ana) {
            override fun onChange(selfChange: Boolean) { yenile() }
        }
        runCatching { a.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, gozcu) }
        runCatching { a.contentResolver.registerContentObserver(CallLog.Calls.CONTENT_URI, true, gozcu) }
        yenile()
        engelliOku()
    }

    private fun izin(p: String) = ctx?.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Hattın adı (operatör); yoksa boş. */
    fun hatAdi(): String = runCatching {
        ctx?.getSystemService(TelephonyManager::class.java)?.networkOperatorName.orEmpty()
    }.getOrDefault("")

    // Arka arkaya gelen değişiklikleri tek okumaya indirir.
    private val yenileIsi = Runnable { isci.execute { rehberOkuYerel(); gecmisOkuYerel() } }
    fun yenile() { ana.removeCallbacks(yenileIsi); ana.postDelayed(yenileIsi, 250) }

    private fun rehberOkuYerel() {
        val c = ctx ?: return
        if (!izin(Manifest.permission.READ_CONTACTS)) return
        val l = ArrayList<Kisi>()
        runCatching {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.STARRED),
                null, null, null)?.use { k ->
                while (k.moveToNext()) {
                    val ad = k.getString(0)?.trim().orEmpty()
                    val no = k.getString(1)?.trim().orEmpty()
                    if (no.isEmpty()) continue
                    l += Kisi(ad.ifEmpty { no }, no, k.getLong(2), !k.isNull(3), k.getInt(4) == 1)
                }
            }
        }
        val s = l.distinctBy { it.ad + "|" + numaraAnahtari(it.numara) }
        if (s != _rehber.value) { _rehber.value = s; Foto.unut(); runCatching { Tercih.rehberYaz(s) } }
    }

    private fun gecmisOkuYerel() {
        val c = ctx ?: return
        if (!izin(Manifest.permission.READ_CALL_LOG)) return
        val l = ArrayList<Kayit>()
        runCatching {
            c.contentResolver.query(CallLog.Calls.CONTENT_URI.buildUpon().appendQueryParameter(CallLog.Calls.LIMIT_PARAM_KEY, "600").build(),
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
                null, null, CallLog.Calls.DATE + " DESC")?.use { k ->
                while (k.moveToNext()) {
                    val tur = when (k.getInt(2)) {
                        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> KayitTuru.GELEN
                        CallLog.Calls.OUTGOING_TYPE -> KayitTuru.GIDEN
                        CallLog.Calls.MISSED_TYPE, CallLog.Calls.VOICEMAIL_TYPE -> KayitTuru.CEVAPSIZ
                        else -> KayitTuru.REDDEDILEN
                    }
                    l += Kayit(k.getString(0).orEmpty(), k.getString(1).orEmpty(), tur, k.getLong(3), k.getInt(4))
                }
            }
        }
        if (l != _gecmis.value) { _gecmis.value = l; runCatching { Tercih.gecmisYaz(l) } }
    }

    // --- Favoriler: rehberde yıldızlı kişiler ve rehberde olmayan numaralar için uygulamanın kendi listesi ---

    /** Favori numaralar; yıldızlı kişiler önce (kişi başına bir numara), sonra uygulamada eklenenler. */
    fun favoriler(): List<String> {
        val yildizli = _rehber.value.filter { it.yildiz }.distinctBy { it.kisiId }
            .sortedBy { it.ad.lowercase(java.util.Locale.forLanguageTag("tr")) }.map { it.numara }
        val anahtarlar = yildizli.map { numaraAnahtari(it) }.toMutableSet()
        val hepsi = yildizli + Tercih.favoriler.filter { anahtarlar.add(numaraAnahtari(it)) }
        // Kullanıcının dizdiği sıra; sırada olmayanlar (yeni eklenenler) sona.
        val sira = Tercih.favoriSira
        return hepsi.sortedBy { n -> sira.indexOfFirst { ayniNumara(it, n) }.let { if (it < 0) Int.MAX_VALUE else it } }
    }

    /** Favoriyi bir öne ([yon] = -1) ya da bir arkaya (+1) taşır. */
    fun favoriTasi(numara: String, yon: Int) {
        val l = favoriler().toMutableList()
        val i = l.indexOfFirst { ayniNumara(it, numara) }
        val j = i + yon
        if (i < 0 || j !in l.indices) return
        l[i] = l[j].also { l[j] = l[i] }
        Tercih.favoriSira = l
    }

    /** Sürükle-bırak: favoriyi [hedef] numaranın yerine taşır; aradakiler bir kayar. */
    fun favoriTasiya(numara: String, hedef: String) {
        val l = favoriler().toMutableList()
        val i = l.indexOfFirst { ayniNumara(it, numara) }
        val j = l.indexOfFirst { ayniNumara(it, hedef) }
        if (i < 0 || j < 0 || i == j) return
        l.add(j, l.removeAt(i))
        Tercih.favoriSira = l
    }

    fun favoriMi(numara: String) = kisiBul(numara)?.yildiz == true || Tercih.favoriMi(numara)

    /** Rehberdeki kişiyse rehberde yıldızını değiştirir (öteki rehber uygulamaları da görür), değilse uygulamada tutar. */
    fun favoriDegistir(numara: String) {
        val c = ctx ?: return
        val k = kisiBul(numara)
        val yeni = !favoriMi(numara)
        if (Tercih.favoriMi(numara)) Tercih.favoriDegistir(numara)
        if (k != null && k.kisiId > 0 && izin(Manifest.permission.WRITE_CONTACTS)) {
            // Ekran beklemesin diye önce bellekte değiştir, sonra rehbere yaz.
            _rehber.value = _rehber.value.map { if (it.kisiId == k.kisiId) it.copy(yildiz = yeni) else it }
            isci.execute {
                runCatching {
                    c.contentResolver.update(ContactsContract.Contacts.CONTENT_URI,
                        android.content.ContentValues().apply { put(ContactsContract.Contacts.STARRED, if (yeni) 1 else 0) },
                        ContactsContract.Contacts._ID + "=?", arrayOf(k.kisiId.toString()))
                }
            }
        } else if (yeni) Tercih.favoriDegistir(numara)
    }

    // --- Kişi arama (numaranın son 10 hanesine göre) ---

    @Volatile private var dizin: Pair<List<Kisi>, Map<String, Kisi>> = emptyList<Kisi>() to emptyMap()

    fun kisiBul(numara: String): Kisi? {
        val k = numaraAnahtari(numara)
        if (k.isEmpty()) return null
        val r = _rehber.value
        var d = dizin
        if (d.first !== r) {
            val m = HashMap<String, Kisi>(r.size * 2)
            for (x in r) {
                val a = numaraAnahtari(x.numara)
                val o = m[a]
                if (a.isNotEmpty() && (o == null || (!o.foto && x.foto))) m[a] = x
            }
            d = r to m
            dizin = d
        }
        return d.second[k]
    }

    fun kisiAdi(numara: String): String? = kisiBul(numara)?.ad

    @Volatile private var adDizini: Pair<List<Kisi>, Map<String, Kisi>> = emptyList<Kisi>() to emptyMap()

    /** Ada göre kişi (numarası bilinmeyen avatarlar için); fotoğraflı olan yeğlenir. */
    fun kisiAdla(ad: String): Kisi? {
        val r = _rehber.value
        var d = adDizini
        if (d.first !== r) {
            val m = HashMap<String, Kisi>(r.size * 2)
            for (x in r) { val o = m[x.ad]; if (o == null || (!o.foto && x.foto)) m[x.ad] = x }
            d = r to m
            adDizini = d
        }
        return d.second[ad]
    }

    // --- Aramalar ---

    fun ara(numara: String) {
        val c = ctx ?: return
        val n = numara.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (n.isEmpty()) return
        sonAranan = n
        runCatching {
            c.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", n, null), Bundle())
        }
    }

    internal fun cagri(kimlik: String?): Call? = oturumlar.bul(kimlik)

    internal fun cagriEylemi(kimlik: String?, eylem: CagriEylemi): Boolean = runCatching {
        oturumlar.uygula(kimlik, eylem) { cagri ->
            when (eylem) {
                CagriEylemi.CEVAPLA -> cagri.answer(VideoProfile.STATE_AUDIO_ONLY)
                CagriEylemi.REDDET -> cagri.reject(false, null)
                CagriEylemi.KAPAT -> cagri.disconnect()
            }
        }
    }.onFailure { android.util.Log.w("Hat", "Çağrı eylemi gönderilemedi", it) }.getOrDefault(false)

    fun tus(kimlik: String?, c: Char) {
        if (!(c.isDigit() || c == '*' || c == '#')) return
        val call = cagri(kimlik)?.takeIf { it.details.state == Call.STATE_ACTIVE } ?: return
        call.playDtmfTone(c)
        ana.postDelayed({ call.stopDtmfTone() }, 160)
    }

    private val _ek = MutableStateFlow(Ek())
    val ek: StateFlow<Ek> = _ek

    private fun acik(): List<Call> = oturumlar.cagrilar.filter {
        val hal = aramaHali(it)
        (hal == AramaHali.GORUSMEDE || hal == AramaHali.ARANIYOR) && it.parent == null
    }

    /** Asıl aramayı bekletir ya da bekletmeden alır. */
    fun beklet(kimlik: String?) {
        val c = cagri(kimlik)?.takeIf { aramaHali(it) == AramaHali.GORUSMEDE } ?: return
        if (c.details.state == Call.STATE_HOLDING) c.unhold() else c.hold()
    }

    /** İki arama varken bekleyene geçer (süren bekletilir). */
    fun degistir() { acik().firstOrNull { it.details.state == Call.STATE_HOLDING }?.unhold() }

    /** İki aramayı konferansta birleştirir. */
    fun birlestir() {
        val l = acik()
        val a = l.firstOrNull { it.details.state == Call.STATE_ACTIVE } ?: return
        val b = l.firstOrNull { it !== a && (a.conferenceableCalls.contains(it)) }
        if (b != null) a.conference(b) else if (a.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)) a.mergeConference()
    }

    /** Görüşmedeyken yeni numara çevirmek için tuş takımını açar; Telecom süreni kendisi bekletir. */
    fun aramaEkle() {
        val c = ctx ?: return
        runCatching {
            c.startActivity(android.content.Intent(c, MainActivity::class.java).setAction(MainActivity.EYLEM_ARAMA_EKLE)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }

    /** Sesli mesaj (tuş takımında 1'e uzun basınca). */
    fun sesliMesaj() {
        val c = ctx ?: return
        runCatching { c.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("voicemail", "", null), Bundle()) }
    }

    // --- Engellenen numaralar (varsayılan telefon uygulaması yazabilir) ---
    private val _engelli = MutableStateFlow<List<String>>(emptyList())
    val engelli: StateFlow<List<String>> = _engelli

    fun engelliOku() {
        val c = ctx ?: return
        isci.execute {
            val l = ArrayList<String>()
            runCatching {
                c.contentResolver.query(android.provider.BlockedNumberContract.BlockedNumbers.CONTENT_URI,
                    arrayOf(android.provider.BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER), null, null, null)?.use { k ->
                    while (k.moveToNext()) l += k.getString(0).orEmpty()
                }
            }
            _engelli.value = l
        }
    }

    fun engelliMi(numara: String) = _engelli.value.any { ayniNumara(it, numara) }

    fun engelDegistir(numara: String) {
        val c = ctx ?: return
        isci.execute {
            runCatching {
                val u = android.provider.BlockedNumberContract.BlockedNumbers.CONTENT_URI
                val col = android.provider.BlockedNumberContract.BlockedNumbers.COLUMN_ORIGINAL_NUMBER
                if (_engelli.value.any { ayniNumara(it, numara) }) {
                    _engelli.value.filter { ayniNumara(it, numara) }.forEach { n -> c.contentResolver.delete(u, "$col=?", arrayOf(n)) }
                } else c.contentResolver.insert(u, android.content.ContentValues().apply { put(col, numara) })
            }.onFailure { android.util.Log.w("Hat", "engel", it) }
            engelliOku()
        }
    }

    /** Arama kaydından bu numaranın [zaman]daki kayıtlarını (birleştirilmiş satırın hepsini) siler. */
    fun kayitSil(numara: String, zamanlar: List<Long>) {
        val c = ctx ?: return
        if (!izin(Manifest.permission.WRITE_CALL_LOG)) return
        _gecmis.value = _gecmis.value.filterNot { it.zaman in zamanlar && ayniNumara(it.numara, numara) }
        isci.execute {
            runCatching {
                zamanlar.forEach { z ->
                    c.contentResolver.delete(android.provider.CallLog.Calls.CONTENT_URI,
                        android.provider.CallLog.Calls.DATE + "=?", arrayOf(z.toString()))
                }
            }
            yenile()
        }
    }

    private fun titret() {
        val c = ctx ?: return
        runCatching {
            c.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
                .vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 60, 80, 60), -1))
        }
    }

    fun sessizDegistir() { servis?.setMuted(!_sessiz.value) }

    internal fun sesCikisiSec(kimlik: String, cagriKimligi: String?) {
        if (_gorusme.value?.kimlik == cagriKimligi && cagri(cagriKimligi) != null) servis?.sesCikisiSec(kimlik)
    }

    /** Gelen aramanın zilini susturur (arama sürer). */
    fun zilSustur() {
        runCatching { ctx?.getSystemService(TelecomManager::class.java)?.silenceRinger() }
    }

    // --- Servisten gelenler ---

    internal fun servisBasladi(s: HatServisi) {
        oturumlar.temizle()
        servis = s
        durumYaz()
    }

    internal fun servisBitti(s: HatServisi) {
        if (servis !== s) return
        oturumlar.temizle()
        servis = null
        _sesCikisi.value = SesCikisiDurumu()
        _sessiz.value = false
        durumYaz()
    }

    internal fun eklendi(c: Call) { oturumlar.ekle(c); durumYaz() }
    internal fun cikti(c: Call) { oturumlar.kaldir(c); durumYaz(); yenile() }
    internal fun degisti(c: Call) { if (oturumlar.kimlik(c) != null) durumYaz() }

    internal fun sesCikisiGeldi(durum: SesCikisiDurumu) { _sesCikisi.value = durum }
    internal fun sessizGeldi(sessiz: Boolean) { _sessiz.value = sessiz }

    private fun aramaHali(c: Call) =
        when (c.details.state) {
            Call.STATE_RINGING -> AramaHali.CALIYOR
            Call.STATE_ACTIVE, Call.STATE_HOLDING -> AramaHali.GORUSMEDE
            Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> AramaHali.BOSTA
            else -> AramaHali.ARANIYOR
        }
    private fun aramaBilgisi(c: Call): Arama {
        val ayrinti = c.details
        val numara = if (ayrinti.handlePresentation == TelecomManager.PRESENTATION_ALLOWED) {
            ayrinti.handle?.schemeSpecificPart.orEmpty()
        } else ""
        val gosterilen = numara.ifBlank {
            if (ayrinti.callDirection == Call.Details.DIRECTION_OUTGOING) sonAranan else ""
        }
        return Arama(aramaHali(c), gosterilen, oturumlar.kimlik(c), ayrinti.connectTimeMillis, ayrinti.state == Call.STATE_ACTIVE)
    }

    private fun durumYaz() {
        val l = acik()
        val c = l.firstOrNull { it.details.state == Call.STATE_ACTIVE }
            ?: l.firstOrNull { aramaHali(it) == AramaHali.ARANIYOR }
            ?: l.firstOrNull()
        _ek.value = if (c == null) Ek() else {
            val diger = l.firstOrNull { it !== c }
            Ek(
                beklemede = c.details.state == Call.STATE_HOLDING,
                diger = diger?.let { aramaBilgisi(it).numara },
                birlesebilir = diger != null && (c.conferenceableCalls.isNotEmpty() || c.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)),
                bekletilebilir = c.details.can(Call.Details.CAPABILITY_HOLD) || c.details.can(Call.Details.CAPABILITY_SUPPORT_HOLD),
            )
        }
        val gorusme = c?.let(::aramaBilgisi)
        val onceki = _gorusme.value
        if (gorusme?.hal == AramaHali.GORUSMEDE && onceki?.hal == AramaHali.ARANIYOR &&
            gorusme.kimlik == onceki.kimlik && com.erkan.hat.ui.Gorunum.baglanincaTitres) titret()
        _gorusme.value = gorusme
        val calan = oturumlar.cagrilar.firstOrNull { aramaHali(it) == AramaHali.CALIYOR }
        _arama.value = calan?.let(::aramaBilgisi) ?: gorusme ?: Arama(AramaHali.BOSTA)
    }
}
