package com.erkan.hat

import android.Manifest
import android.content.Context
import android.database.Cursor
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.telephony.TelephonyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Suppress("DEPRECATION")
internal val Call.telecomDurumu: Int
    get() = if (Build.VERSION.SDK_INT >= 31) details.state else state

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
    private val _gecmisHazir = MutableStateFlow(false)
    val gecmisHazir: StateFlow<Boolean> = _gecmisHazir
    private val _sessiz = MutableStateFlow(false)
    val sessiz: StateFlow<Boolean> = _sessiz
    private val _sesCikisi = MutableStateFlow(SesCikisiDurumu())
    internal val sesCikisi: StateFlow<SesCikisiDurumu> = _sesCikisi
    private val _gorusme = MutableStateFlow<Arama?>(null)
    val gorusme: StateFlow<Arama?> = _gorusme
    private val _bekleyenGelen = MutableStateFlow<Arama?>(null)
    val bekleyenGelen: StateFlow<Arama?> = _bekleyenGelen
    private val _hatSorusu = MutableStateFlow<String?>(null)
    /** Hat, giden aramadan önce hangi hattın kullanılacağını soruyor (ayar "her seferinde sor"): aranacak numara. */
    val hatSorusu: StateFlow<String?> = _hatSorusu
    private val _hatSecimi = MutableStateFlow<HatSecimi?>(null)
    /** Android aramayı başlatmak için hat seçimi bekliyor; arama ekranında seçim sayfası açılır. */
    val hatSecimi: StateFlow<HatSecimi?> = _hatSecimi
    private val _sonBiten = MutableStateFlow<CagriSonu?>(null)
    val sonBiten: StateFlow<CagriSonu?> = _sonBiten
    private val _ekranGorunur = MutableStateFlow(false)
    val ekranGorunur: StateFlow<Boolean> = _ekranGorunur
    private val _anaEkranGorunur = MutableStateFlow(false)
    val anaEkranGorunur: StateFlow<Boolean> = _anaEkranGorunur
    @Volatile private var hoparlorBekleyenKimlik: String? = null

    internal fun ekranGorunurlugu(gorunur: Boolean) {
        if (_ekranGorunur.value == gorunur) return
        _ekranGorunur.value = gorunur
        // Arama ekranından çıkıldı ama arama hâlâ çalıyor: ekran nasıl açılmış olursa olsun yeniden karar (yüzer kart vb.).
        if (!gorunur && arama.value.hal == AramaHali.CALIYOR) servis?.ekrandanCikildi()
        servis?.yuzerCagriGuncelle()
    }

    internal fun anaEkranGorunurlugu(gorunur: Boolean) {
        if (_anaEkranGorunur.value == gorunur) return
        _anaEkranGorunur.value = gorunur
        servis?.yuzerCagriGuncelle()
    }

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
            if (izin(Manifest.permission.READ_CALL_LOG)) {
                _gecmis.value = Tercih.gecmisOku()
                if (_gecmis.value.isNotEmpty()) _gecmisHazir.value = true
            } else _gecmisHazir.value = true
        }
        izinleriGuncelle()
        engelliOku()
    }

    private fun izin(p: String) = ctx?.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Hattın adı (operatör); yoksa boş. */
    fun hatAdi(): String = runCatching {
        ctx?.getSystemService(TelephonyManager::class.java)?.networkOperatorName.orEmpty()
    }.getOrDefault("")

    // Arka arkaya gelen değişiklikleri tek okumaya indirir.
    private val rehberYenileme = Runnable { isci.execute(::rehberOkuYerel) }
    private val gecmisYenileme = Runnable { isci.execute(::gecmisOkuYerel) }

    private fun yenileyiPlanla(islem: Runnable) {
        ana.removeCallbacks(islem)
        ana.postDelayed(islem, 250)
    }

    private val rehberGozcusu = object : ContentObserver(ana) {
        override fun onChange(selfChange: Boolean) { yenileyiPlanla(rehberYenileme) }
    }
    private val gecmisGozcusu = object : ContentObserver(ana) {
        override fun onChange(selfChange: Boolean) { yenileyiPlanla(gecmisYenileme) }
    }
    private var rehberIzni: Boolean? = null
    private var gecmisIzni: Boolean? = null

    fun izinleriGuncelle() {
        val saglayici = ctx?.contentResolver ?: return
        val rehberVerildi = izin(Manifest.permission.READ_CONTACTS)
        if (rehberVerildi != rehberIzni) {
            rehberIzni = rehberVerildi
            runCatching {
                if (rehberVerildi) saglayici.registerContentObserver(
                    ContactsContract.AUTHORITY_URI, true, rehberGozcusu,
                ) else saglayici.unregisterContentObserver(rehberGozcusu)
            }
            yenileyiPlanla(rehberYenileme)
        }
        val gecmisVerildi = gecmisIzniVar()
        if (gecmisVerildi != gecmisIzni) {
            gecmisIzni = gecmisVerildi
            runCatching {
                if (gecmisVerildi) saglayici.registerContentObserver(CallLog.Calls.CONTENT_URI, true, gecmisGozcusu)
                else saglayici.unregisterContentObserver(gecmisGozcusu)
            }
            yenileyiPlanla(gecmisYenileme)
        }
    }

    /** Silinen kişiyi beklemeden listelerden kaldırır; telefonun rehberinden silme [com.erkan.hat.ui.KisiSilme]'dedir. */
    fun kisiyiGizle(kisiId: Long) {
        _rehber.value = _rehber.value.filter { it.kisiId != kisiId }
        yenileyiPlanla(gecmisYenileme)
    }

    fun yenile() {
        izinleriGuncelle()
        yenileyiPlanla(rehberYenileme)
        yenileyiPlanla(gecmisYenileme)
    }

    private val _kisiEkleri = MutableStateFlow<Map<Long, String>>(emptyMap())
    /** Kişi kimliği → şirket, unvan, takma ad: aramada ada ek olarak bakılır. */
    val kisiEkleri: StateFlow<Map<Long, String>> = _kisiEkleri

    private fun kisiEkleriniOku(c: Context) {
        val m = HashMap<Long, LinkedHashSet<String>>()
        val tamam = runCatching {
            c.contentResolver.query(ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data.CONTACT_ID, ContactsContract.Data.DATA1, ContactsContract.Data.MIMETYPE, ContactsContract.Data.DATA4),
                ContactsContract.Data.MIMETYPE + " IN (?, ?)",
                arrayOf(ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE, ContactsContract.CommonDataKinds.Nickname.CONTENT_ITEM_TYPE),
                null)?.use { k ->
                while (k.moveToNext()) {
                    val l = m.getOrPut(k.getLong(0)) { LinkedHashSet() }
                    k.getString(1)?.trim()?.takeIf { it.isNotEmpty() }?.let { l += it }
                    // DATA4 yalnız kuruluş satırında unvandır.
                    if (k.getString(2) == ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                        k.getString(3)?.trim()?.takeIf { it.isNotEmpty() }?.let { l += it }
                }
            } != null
        }.getOrDefault(false)
        if (tamam) _kisiEkleri.value = m.filterValues { it.isNotEmpty() }.mapValues { it.value.joinToString(" · ") }
    }

    private fun rehberOkuYerel() {
        val c = ctx ?: return
        if (!izin(Manifest.permission.READ_CONTACTS)) {
            if (_rehber.value.isNotEmpty()) {
                _rehber.value = emptyList()
                Foto.unut()
            }
            _kisiEkleri.value = emptyMap()
            return
        }
        kisiEkleriniOku(c)
        val l = ArrayList<Kisi>()
        runCatching {
            c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
                    ContactsContract.CommonDataKinds.Phone.STARRED, ContactsContract.CommonDataKinds.Phone.TYPE,
                    ContactsContract.RawContacts.ACCOUNT_TYPE, ContactsContract.RawContacts.ACCOUNT_NAME),
                null, null, null)?.use { k ->
                val satirlar = ArrayList<Triple<Kisi, String?, String?>>()
                while (k.moveToNext()) {
                    val ad = k.getString(0)?.trim().orEmpty()
                    val no = k.getString(1)?.trim().orEmpty()
                    if (no.isEmpty()) continue
                    satirlar += Triple(Kisi(ad.ifEmpty { no }, no, k.getLong(2), !k.isNull(3), k.getInt(4) == 1, k.getInt(5)),
                        k.getString(6), k.getString(7))
                }
                // Hat'ta kapatılan hesapların kişileri atılır (Ayarlar › Rehber hesapları).
                RehberHesaplari.suz(satirlar, RehberHesaplari.gizli, { it.first.kisiId }, { it.second }, { it.third }).forEach { l += it.first }
            }
        }
        // Silinmeyi bekleyen kişi ("Geri al" süresi) listede görünmez.
        val bekleyen = com.erkan.hat.ui.KisiSilme.gizli
        val s = l.filter { it.kisiId !in bekleyen }.distinctBy { it.ad + "|" + numaraAnahtari(it.numara) }
        if (s != _rehber.value) {
            _rehber.value = s; Foto.unut(); runCatching { Tercih.rehberYaz(s) }
            // Geçmişteki adlar rehbere göre süzülür (silinen kişinin adı kalmasın).
            yenileyiPlanla(gecmisYenileme)
        }
    }

    private val gecmisAlanlari = arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE,
        CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls._ID, CallLog.Calls.NUMBER_PRESENTATION,
        CallLog.Calls.PHONE_ACCOUNT_ID, CallLog.Calls.CALL_SCREENING_APP_NAME, CallLog.Calls.CACHED_LOOKUP_URI)

    private fun Cursor.cagriKaydi(): Kayit {
        val tur = when (getInt(2)) {
            CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> KayitTuru.GELEN
            CallLog.Calls.OUTGOING_TYPE -> KayitTuru.GIDEN
            CallLog.Calls.MISSED_TYPE, CallLog.Calls.VOICEMAIL_TYPE -> KayitTuru.CEVAPSIZ
            CallLog.Calls.BLOCKED_TYPE -> KayitTuru.ENGELLI
            else -> KayitTuru.REDDEDILEN
        }
        val gorunur = getInt(6) == CallLog.Calls.PRESENTATION_ALLOWED
        val numara = if (gorunur) getString(0).orEmpty() else ""
        // Sistemin arama anında kaydettiği ad: kişi artık rehberde yoksa (silinmiş) ya da Hat'ta kapatılmış bir hesaptaysa
        // kullanılmaz, yalnız numara görünür. Bir kişiye bağlı olmayan adlar (arayan kimliği hizmeti) korunur.
        val ad = if (!gorunur) "" else getString(1).orEmpty().let { a ->
            when {
                a.isEmpty() || kisiBul(numara) != null -> a
                RehberHesaplari.gizli.isNotEmpty() -> ""
                _rehber.value.isEmpty() -> a
                !runCatching { getString(9) }.getOrNull().isNullOrEmpty() -> ""
                else -> a
            }
        }
        return Kayit(numara, ad,
            tur, getLong(3), getInt(4), getLong(5), runCatching { getString(7) }.getOrNull()?.ifBlank { null },
            if (tur == KayitTuru.ENGELLI) runCatching { getString(8) }.getOrNull()?.ifBlank { null } else null)
    }

    private fun gecmisDilimOku(
        c: Context, sinir: Int, konum: GecmisKonumu? = null, sadeceCevapsiz: Boolean = false,
        iptal: CancellationSignal? = null,
    ): List<Kayit> {
        val uri = CallLog.Calls.CONTENT_URI.buildUpon().appendQueryParameter(CallLog.Calls.LIMIT_PARAM_KEY, sinir.toString()).build()
        val kosullar = ArrayList<String>()
        val degerler = ArrayList<String>()
        val tarih = CallLog.Calls.DATE
        val kimlik = CallLog.Calls._ID
        if (sadeceCevapsiz) kosullar.add("${CallLog.Calls.TYPE} IN (${CallLog.Calls.MISSED_TYPE}, ${CallLog.Calls.VOICEMAIL_TYPE})")
        if (konum != null) {
            kosullar.add("($tarih < ? OR ($tarih = ? AND $kimlik < ?))")
            degerler.addAll(listOf(konum.zaman.toString(), konum.zaman.toString(), konum.kimlik.toString()))
        }
        val kayitlar = ArrayList<Kayit>(sinir)
        val imlec = c.contentResolver.query(uri, gecmisAlanlari, kosullar.joinToString(" AND ").ifBlank { null },
            degerler.toTypedArray().takeIf { it.isNotEmpty() }, "$tarih DESC, $kimlik DESC", iptal)
            ?: throw IllegalStateException("Çağrı geçmişi sağlayıcısı yanıt vermedi")
        imlec.use {
            while (kayitlar.size < sinir && it.moveToNext()) {
                iptal?.throwIfCanceled()
                kayitlar.add(it.cagriKaydi())
            }
        }
        return kayitlar
    }

    private fun gecmisOkuYerel() {
        val c = ctx ?: return
        try {
            if (!gecmisIzniVar()) {
                _gecmis.value = emptyList()
                return
            }
            val kayitlar = runCatching { gecmisDilimOku(c, 600) }.getOrNull() ?: return
            if (kayitlar != _gecmis.value) {
                _gecmis.value = kayitlar
                runCatching { Kisayollar.guncelle(c, kayitlar) }
                runCatching { Tercih.gecmisYaz(kayitlar) }
            }
        } finally {
            _gecmisHazir.value = true
        }
    }

    internal fun gecmisIzniVar() = izin(Manifest.permission.READ_CALL_LOG)

    /** Listede rehber adı yerine görünen adlar: Folio müvekkili ve Kira kiracısı. */
    private fun baskaAdlar(): Map<String, String> =
        FolioBaglantisi.adlar.value.mapValues { it.value.ad } + KiraTakip.adlar.value.mapValues { it.value.ad }

    internal suspend fun gecmisAra(
        metin: String, rehber: List<Kisi>, sadeceCevapsiz: Boolean, konum: GecmisKonumu?,
    ): GecmisSayfasi = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { yanit ->
            val iptal = CancellationSignal()
            yanit.invokeOnCancellation { iptal.cancel() }
            try {
                val c = ctx ?: error("Telefon başlatılmadı")
                if (!gecmisIzniVar()) throw SecurityException("Çağrı geçmişi izni yok")
                val sonuc = gecmisSayfasiAra(GecmisEslesmesi(metin, rehber, baskaAdlar(), _kisiEkleri.value), konum, dilimBoyutu = 240, sayfaBoyutu = 40) {
                    iptal.throwIfCanceled()
                    gecmisDilimOku(c, 240, it, sadeceCevapsiz, iptal)
                }
                if (yanit.isActive) yanit.resume(sonuc)
            } catch (hata: Exception) {
                if (yanit.isActive) yanit.resumeWithException(hata)
            }
        }
    }

    // --- Favoriler: rehberde yıldızlı kişiler ve rehberde olmayan numaralar için uygulamanın kendi listesi ---

    /** Favori numaralar; yıldızlı kişiler önce (kişi başına bir numara), sonra uygulamada eklenenler. */
    fun favoriler(): List<String> {
        val yildizli = _rehber.value.filter { it.yildiz }.distinctBy { it.kisiId }
            .sortedBy { it.ad.lowercase(java.util.Locale.forLanguageTag("tr")) }.map { it.numara }
        val anahtarlar = yildizli.map { numaraAnahtari(it) }.toMutableSet()
        val hepsi = yildizli + Tercih.favoriler.filter { anahtarlar.add(numaraAnahtari(it)) }
        // Kullanıcının dizdiği sıra; sırada olmayanlar (yeni eklenenler) sona. Sıra kişi kimliğiyle tutulur: birden çok
        // numaralı kişide rehber yeniden okununca (güncellemeden sonra) başka numarası seçilse de yeri kaybolmaz.
        val sira = Tercih.favoriSira.map(::favoriAnahtari)
        return hepsi.sortedBy { n -> sira.indexOf(favoriAnahtari(n)).let { if (it < 0) Int.MAX_VALUE else it } }
    }

    /** Favori sırası anahtarı: rehberdeki kişi için "k:kişiKimliği", değilse "n:son10hane". Eski kayıtlar numaradır. */
    private fun favoriAnahtari(x: String): String = when {
        x.startsWith("k:") || x.startsWith("n:") -> x
        else -> kisiBul(x)?.kisiId?.takeIf { it > 0 }?.let { "k:$it" } ?: "n:" + numaraAnahtari(x)
    }

    private fun favoriSirasiniYaz(l: List<String>) {
        // Rehber henüz yüklenmediyse kişi kimliği bilinmez; o an sıra yazılmaz (eski sıra korunur).
        if (_rehber.value.isEmpty() && izin(Manifest.permission.READ_CONTACTS)) return
        Tercih.favoriSira = l.map(::favoriAnahtari)
    }

    /** Favoriyi bir öne ([yon] = -1) ya da bir arkaya (+1) taşır. */
    fun favoriTasi(numara: String, yon: Int) {
        val l = favoriler().toMutableList()
        val i = l.indexOfFirst { ayniNumara(it, numara) }
        val j = i + yon
        if (i < 0 || j !in l.indices) return
        l[i] = l[j].also { l[j] = l[i] }
        favoriSirasiniYaz(l)
    }

    /** Sürükle-bırak: favoriyi [hedef] numaranın yerine taşır; aradakiler bir kayar. */
    fun favoriTasiya(numara: String, hedef: String) {
        val l = favoriler().toMutableList()
        val i = l.indexOfFirst { ayniNumara(it, numara) }
        val j = l.indexOfFirst { ayniNumara(it, hedef) }
        if (i < 0 || j < 0 || i == j) return
        l.add(j, l.removeAt(i))
        favoriSirasiniYaz(l)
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

    /**
     * Arar. [hat] verilirse o hattan; verilmezse kişiye özel ya da genel hat tercihi uygulanır. Tercih "her seferinde
     * sor" ise [hatSorusu] dolar ve arama, kullanıcı hattı seçince ([hatlaAra]) başlar.
     */
    /** Hatlardan biri operatör görüntülü aramasını (VoLTE/ViLTE) destekliyor mu. */
    fun goruntuluDestekli(): Boolean = runCatching {
        val t = ctx?.getSystemService(TelecomManager::class.java) ?: return false
        @Suppress("MissingPermission")
        t.callCapablePhoneAccounts.any { t.getPhoneAccount(it)?.hasCapabilities(android.telecom.PhoneAccount.CAPABILITY_VIDEO_CALLING) == true }
    }.getOrDefault(false)

    fun ara(numara: String, hat: SimHat? = null, goruntulu: Boolean = false) {
        val c = ctx ?: return
        val n = arananNumarayiHazirla(numara)
        if (n.isEmpty()) return
        val karar = if (hat != null) Hatlar.Karar(hat, false) else Hatlar.karar(n)
        if (karar.sor) { hatSorusuGoruntulu = goruntulu; _hatSorusu.value = n; return }
        sonAranan = n
        val ekler = Bundle().apply {
            // Kira Takip numarayı tuş takımına verdiyse kiracı bilgisi aramaya eklenir (kart çıksın).
            KiraTakip.aramaEkstrasi(n)?.let { putBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS, it) }
            karar.hat?.let { putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, it.tutamac) }
            if (goruntulu) putInt(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, android.telecom.VideoProfile.STATE_BIDIRECTIONAL)
        }
        runCatching {
            // CALL_PHONE izni olmadan (varsayılan telefon uygulaması olmasa) SecurityException yakalanır.
            @Suppress("MissingPermission")
            c.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", n, null), ekler)
        }
        karar.hat?.let(Hatlar::sonKullanilanYaz)
    }

    /** Hat seçim sayfasından: seçilen hattan arar; [hatirla] ise bu kişi bir daha sorulmadan bu hattan aranır. */
    fun hatlaAra(numara: String, hat: SimHat, hatirla: Boolean) {
        _hatSorusu.value = null
        val goruntulu = hatSorusuGoruntulu
        hatSorusuGoruntulu = false
        if (hatirla) Hatlar.kisiHattiYaz(numara, hat)
        ara(numara, hat, goruntulu = goruntulu)
    }

    /** Hat sorusu açıkken bekleyen aramanın görüntülü olup olmadığı (seçimden sonra sesliye dönmesin). */
    private var hatSorusuGoruntulu = false

    fun hatSorusunuKapat() { _hatSorusu.value = null; hatSorusuGoruntulu = false }

    /** Tekrar arama: aynı hattan (hat artık yoksa normal hat tercihiyle). */
    fun tekrarAra(sonu: CagriSonu) {
        val hat = Hatlar.liste.value.firstOrNull { it.kimlik == sonu.hatKimligi && sonu.hatKimligi.isNotBlank() }
        ara(sonu.numara, hat)
    }

    /** Android'in beklediği hat seçimi: seçilen hesap Telecom'a bildirilir, arama o hattan başlar. */
    fun hatSec(kimlik: String, hat: SimHat, hatirla: Boolean) {
        val call = cagri(kimlik) ?: return
        val numara = _hatSecimi.value?.numara.orEmpty()
        runCatching { call.phoneAccountSelected(hat.tutamac, false) }
        if (hatirla && numara.isNotBlank()) Hatlar.kisiHattiYaz(numara, hat)
        Hatlar.sonKullanilanYaz(hat)
        _hatSecimi.value = null
    }

    private fun hatSecimiDenetle() {
        val bekleyen = acik().firstOrNull { it.telecomDurumu == Call.STATE_SELECT_PHONE_ACCOUNT }
        if (bekleyen == null) { _hatSecimi.value = null; return }
        val kimlik = oturumlar.kimlik(bekleyen) ?: return
        if (_hatSecimi.value?.kimlik == kimlik) return
        Hatlar.yenile()
        @Suppress("DEPRECATION")
        val uygun = bekleyen.details.intentExtras?.getParcelableArrayList<android.telecom.PhoneAccountHandle>(
            Call.AVAILABLE_PHONE_ACCOUNTS)?.map { it.id }?.toSet()
        val secenekler = Hatlar.liste.value.filter { uygun == null || it.kimlik in uygun }
        val numara = bekleyen.details.handle?.schemeSpecificPart.orEmpty().ifBlank { sonAranan }
        // Kişiye özel hat biliniyorsa sormadan seç.
        Hatlar.kisiHatti(numara)?.takeIf { h -> secenekler.any { it.kimlik == h.kimlik } }?.let { h ->
            runCatching { bekleyen.phoneAccountSelected(h.tutamac, false) }
            return
        }
        _hatSecimi.value = HatSecimi(kimlik, numara, secenekler)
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

    internal fun reddetMesajla(kimlik: String?, mesaj: String): Boolean = runCatching {
        val metin = mesaj.trim().takeIf { it.isNotEmpty() } ?: return false
        oturumlar.uygula(kimlik, CagriEylemi.REDDET) { it.reject(true, metin) }
    }.onFailure { android.util.Log.w("Hat", "Mesajla reddetme başarısız", it) }.getOrDefault(false)

    internal fun hoparlorleCevapla(kimlik: String?): Boolean {
        if (kimlik == null) return false
        hoparlorBekleyenKimlik = kimlik
        val ok = cagriEylemi(kimlik, CagriEylemi.CEVAPLA)
        if (!ok) hoparlorBekleyenKimlik = null
        return ok
    }

    /**
     * Süren görüşmeyi kapatıp gelen aramayı cevaplar. Önce iki hedef de doğrulanır: gelen arama artık çalmıyorsa
     * (arayan bu arada kapattıysa) hiçbir şey kapatılmaz. [surenKimlik] verilirse yalnız o görüşme kapatılır.
     */
    internal fun kapatVeCevapla(gelenKimlik: String?, surenKimlik: String? = null): Boolean = runCatching {
        val gelen = cagri(gelenKimlik)?.takeIf { it.telecomDurumu == Call.STATE_RINGING } ?: return false
        val surenler = acik().filter { it !== gelen }
        val suren = surenKimlik?.let { k -> cagri(k)?.takeIf { c -> surenler.any { it === c } } }
            ?: surenler.firstOrNull { it.telecomDurumu == Call.STATE_ACTIVE } ?: surenler.firstOrNull()
        // Kapatmadan hemen önce son kez: gelen hâlâ çalıyor mu.
        if (gelen.telecomDurumu != Call.STATE_RINGING) return false
        suren?.disconnect()
        cagriEylemi(gelenKimlik, CagriEylemi.CEVAPLA)
    }.onFailure { android.util.Log.w("Hat", "Kapat ve cevapla başarısız", it) }.getOrDefault(false)

    internal fun konferanstanAyir(kimlik: String) {
        cagri(kimlik)?.let { runCatching { it.splitFromConference() } }
    }

    internal fun konferanstanCikar(kimlik: String) {
        // İşlem anında da denetlenir: operatör tek kişiyi çıkarmaya izin vermiyorsa bütün konferans kapanmasın.
        cagri(kimlik)?.takeIf { it.parent != null && it.details.can(Call.Details.CAPABILITY_DISCONNECT_FROM_CONFERENCE) }
            ?.let { runCatching { it.disconnect() } }
    }

    internal fun sonBiteniTemizle() {
        // Kira taslağı varsa ve Kaydet / Atla ile işlenmediyse tamamlandı bildirilir (Kira kaydeder).
        _sonBiten.value?.kira?.let { k -> ctx?.let { KiraTakip.ozetKapandi(it, k) } }
        _sonBiten.value?.folio?.let { f -> ctx?.let { FolioBaglantisi.ozetKapandi(it, f) } }
        _sonBiten.value = null
    }

    /** Çalan aramanın gösterim kararı (arama kimliği → yol); HatServisi verir, yüzer kart ve bildirim okur. */
    @Volatile internal var gelenKarari: Pair<String, GelenYolu>? = null

    /** Otomatik tekrar aramada kaç deneme yapıldı (numara anahtarına göre); başarı ya da vazgeçince silinir. */
    private val tekrarSayaci = HashMap<String, Int>()
    internal fun tekrardanVazgec(numara: String) { tekrarSayaci.remove(numaraAnahtari(numara)) }

    private var dtmfCagrisi: Call? = null
    private val tonuBirak = Runnable {
        dtmfCagrisi?.let { runCatching { it.stopDtmfTone() } }
        dtmfCagrisi = null
    }

    fun tus(kimlik: String?, c: Char) {
        if (!(c.isDigit() || c == '*' || c == '#')) return
        val call = cagri(kimlik)?.takeIf { it.telecomDurumu == Call.STATE_ACTIVE } ?: return
        ana.removeCallbacks(tonuBirak)
        tonuBirak.run()
        call.playDtmfTone(c)
        dtmfCagrisi = call
        ana.postDelayed(tonuBirak, 160)
    }

    private val _ek = MutableStateFlow(Ek())
    val ek: StateFlow<Ek> = _ek

    /** Telecom yeni arama eklemeye izin veriyor mu (HatServisi günceller). */
    @Volatile internal var aramaEklenebilir: Boolean = true
        set(v) { field = v; ana.post { durumYaz() } }

    private fun acik(): List<Call> = oturumlar.cagrilar.filter {
        val hal = aramaHali(it)
        (hal == AramaHali.GORUSMEDE || hal == AramaHali.ARANIYOR) && it.parent == null
    }

    /** Asıl aramayı bekletir ya da bekletmeden alır. */
    fun beklet(kimlik: String?) {
        val c = cagri(kimlik)?.takeIf { aramaHali(it) == AramaHali.GORUSMEDE } ?: return
        if (c.telecomDurumu == Call.STATE_HOLDING) c.unhold() else c.hold()
    }

    /** İki arama varken bekleyene geçer (süren bekletilir). */
    fun degistir() { acik().firstOrNull { it.telecomDurumu == Call.STATE_HOLDING }?.unhold() }

    /** İki aramayı konferansta birleştirir. */
    fun birlestir() {
        val l = acik()
        val a = l.firstOrNull { it.telecomDurumu == Call.STATE_ACTIVE } ?: return
        val b = l.firstOrNull { it !== a && birlestirilebilir(a, it) }
        if (b != null) a.conference(b) else if (a.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE)) a.mergeConference()
    }

    /** İki arama gerçekten birleştirilebilir mi: biri ötekini birleştirilebilir listesinde gösteriyor. */
    private fun birlestirilebilir(a: Call, b: Call): Boolean =
        a.conferenceableCalls.contains(b) || b.conferenceableCalls.contains(a)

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
        @Suppress("MissingPermission")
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

    /** Seçilen kayıtları siler: kimliği bilinen kayıt satır kimliğiyle, bilinmeyen zaman ve numarayla. */
    fun kayitlariSil(kayitlar: List<Kayit>) {
        val c = ctx ?: return
        if (kayitlar.isEmpty() || !izin(Manifest.permission.WRITE_CALL_LOG)) return
        val kimlikler = kayitlar.mapNotNull { it.kimlik }.toSet()
        _gecmis.value = _gecmis.value.filterNot { k ->
            (k.kimlik != null && k.kimlik in kimlikler) ||
                kayitlar.any { it.kimlik == null && it.zaman == k.zaman && ayniNumara(it.numara, k.numara) }
        }
        isci.execute {
            runCatching {
                val uri = android.provider.CallLog.Calls.CONTENT_URI
                kayitlar.forEach { k ->
                    if (k.kimlik != null) c.contentResolver.delete(uri, android.provider.CallLog.Calls._ID + "=?", arrayOf(k.kimlik.toString()))
                    else c.contentResolver.delete(uri, android.provider.CallLog.Calls.DATE + "=? AND " +
                        android.provider.CallLog.Calls.NUMBER + "=?", arrayOf(k.zaman.toString(), k.numara))
                }
            }
            yenile()
        }
    }

    @Suppress("DEPRECATION")
    private fun titret() {
        val c = ctx ?: return
        runCatching {
            val titresim = if (Build.VERSION.SDK_INT >= 31) {
                c.getSystemService(android.os.VibratorManager::class.java).defaultVibrator
            } else c.getSystemService(android.os.Vibrator::class.java)
            val efekt = if (Build.VERSION.SDK_INT >= 29) {
                android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_DOUBLE_CLICK)
            } else android.os.VibrationEffect.createWaveform(longArrayOf(0, 45, 70, 45), -1)
            titresim?.vibrate(efekt)
        }
    }

    fun sessizDegistir() { servis?.setMuted(!_sessiz.value) }

    fun otomatikHoparloruGuncelle() { servis?.otomatikHoparloruGuncelle() }

    internal fun sesCikisiSec(kimlik: String, cagriKimligi: String?) {
        if (_gorusme.value?.kimlik == cagriKimligi && cagri(cagriKimligi) != null) servis?.sesCikisiSec(kimlik)
    }

    /** Gelen aramanın zilini susturur (arama sürer). */
    fun zilSustur() {
        // Varsayılan telefon uygulaması zil susturmaya yetkilidir; değilse SecurityException yakalanır.
        @Suppress("MissingPermission")
        runCatching { ctx?.getSystemService(TelecomManager::class.java)?.silenceRinger() }
        ZilYardimcisi.etkin?.sustur()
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
        ana.removeCallbacks(tonuBirak)
        tonuBirak.run()
        servis = null
        _sesCikisi.value = SesCikisiDurumu()
        _sessiz.value = false
        durumYaz()
    }

    internal fun eklendi(c: Call) {
        oturumlar.ekle(c); durumYaz(); hatSecimiDenetle()
        val k = oturumlar.kimlik(c)
        ctx?.let { x -> if (k != null) runCatching { KiraTakip.aramaEklendi(x, k, c) } }
        ctx?.let { x -> if (k != null) runCatching { FolioBaglantisi.aramaEklendi(x, k, c) } }
    }
    internal fun cikti(c: Call) {
        if (dtmfCagrisi === c) {
            ana.removeCallbacks(tonuBirak)
            tonuBirak.run()
        }
        val kimlik = oturumlar.kimlik(c)
        if (kimlik != null && kimlik == hoparlorBekleyenKimlik) hoparlorBekleyenKimlik = null
        val bitenBilgi = aramaBilgisi(c)
        val nedenKodu = c.details.disconnectCause?.code ?: 0
        val sureSn = if (bitenBilgi.baglanma > 0L) ((System.currentTimeMillis() - bitenBilgi.baglanma) / 1000L).coerceAtLeast(0L) else 0L
        oturumlar.kaldir(c)
        durumYaz()
        hatSecimiDenetle()
        val giden = runCatching { c.details.callDirection == Call.Details.DIRECTION_OUTGOING }.getOrDefault(false)
        val kendimKapattim = kendimKapattim(nedenKodu)
        // Başarısız: hiç bağlanmadı (süre yuvarlaması değil; 1 sn'den kısa bağlı görüşme başarısız sayılmaz).
        val baglandi = bitenBilgi.baglanma > 0L
        val basarisiz = !baglandi && !kendimKapattim
        val anahtar = numaraAnahtari(bitenBilgi.numara)
        // Otomatik tekrar arama: giden arama bağlanmadıysa (meşgul, cevap yok, ulaşılamıyor) ayardaki sayı kadar.
        val sinir = com.erkan.hat.ui.Gorunum.otoTekrar
        val deneme = if (giden && basarisiz && sinir > 0 && anahtar.isNotBlank()) (tekrarSayaci[anahtar] ?: 0) + 1 else 0
        if (deneme in 1..sinir) tekrarSayaci[anahtar] = deneme else tekrarSayaci.remove(anahtar)
        val kira = ctx?.let { x ->
            kimlik?.let { k ->
                runCatching {
                    KiraTakip.aramaBitti(x, k, KiraMeta(sureSn, c.details.creationTimeMillis.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        baglandi, if (giden) "giden" else "gelen", bitenBilgi.hat, KiraTakip.bitisAdi(nedenKodu, baglandi),
                        if (deneme in 1..sinir) deneme else 0))
                }.getOrNull()
            }
        }
        val folio = ctx?.let { x ->
            kimlik?.let { k ->
                runCatching {
                    FolioBaglantisi.aramaBitti(x, k, KiraMeta(sureSn, c.details.creationTimeMillis.takeIf { it > 0 } ?: System.currentTimeMillis(),
                        baglandi, if (giden) "giden" else "gelen", bitenBilgi.hat, KiraTakip.bitisAdi(nedenKodu, baglandi), 0))
                }.getOrNull()
            }
        }
        val ozetModu = com.erkan.hat.ui.Gorunum.ozetModu
        // Özet ayarı (Her zaman / Başarısızda / Kapalı) kiracı ve müvekkil aramalarında da geçerlidir.
        val ozetGoster = ozetGosterilsin(ozetModu, giden, baglandi, nedenKodu)
        if (_arama.value.hal == AramaHali.BOSTA && (ozetGoster || deneme in 1..sinir)) {
            _sonBiten.value = CagriSonu(bitenBilgi.numara, sureSn, nedenKodu,
                tekrarDenemesi = if (deneme in 1..sinir) deneme else 0, tekrarSiniri = sinir, hatKimligi = bitenBilgi.hatKimligi,
                kira = kira, folio = folio)
        } else ctx?.let { x ->
            // Özet çıkmıyor: görüşme sırasında yazılan not kaybolmasın, özet kapanmış gibi kesinleşir.
            kira?.let { KiraTakip.ozetKapandi(x, it) }
            folio?.let { FolioBaglantisi.ozetKapandi(x, it) }
        }
        yenileyiPlanla(gecmisYenileme)
        // Paket dakikası uyarısı: giden görüşme bittiyse (arka planda).
        if (giden && baglandi && bitenBilgi.hatKimligi.isNotBlank()) ctx?.let { x ->
            isci.execute { runCatching { Istatistik.paketDenetle(x, bitenBilgi.hatKimligi) } }
        }
    }
    internal fun degisti(c: Call) {
        if (oturumlar.kimlik(c) != null) {
            durumYaz()
            hatSecimiDenetle()
            val hedef = hoparlorBekleyenKimlik
            if (hedef != null && oturumlar.kimlik(c) == hedef && c.telecomDurumu == Call.STATE_ACTIVE) {
                hoparlorBekleyenKimlik = null
                _sesCikisi.value.secenekler.firstOrNull { it.tur == SesTuru.HOPARLOR }?.let { servis?.sesCikisiSec(it.kimlik) }
            }
        }
    }

    internal fun sesCikisiGeldi(durum: SesCikisiDurumu) {
        _sesCikisi.value = durum
        val hedef = hoparlorBekleyenKimlik
        if (hedef != null && _gorusme.value?.kimlik == hedef && _gorusme.value?.aktif == true) {
            durum.secenekler.firstOrNull { it.tur == SesTuru.HOPARLOR }?.let {
                hoparlorBekleyenKimlik = null
                servis?.sesCikisiSec(it.kimlik)
            }
        }
    }
    internal fun sessizGeldi(sessiz: Boolean) { _sessiz.value = sessiz }

    /**
     * Görüşme ekranındaki hat adı: o hattın operatörü (Turkcell, Vodafone…). Samsung hesap etiketini çoğu zaman
     * "SIM 1" verir; tek hatlı telefonda bu bilgi gereksiz olduğundan operatör adı öne alınır.
     */
    private fun hatEtiketiBul(c: Call): String {
        val hesap = c.details.accountHandle
        Hatlar.bul(hesap)?.operator?.takeIf { it.isNotBlank() }?.let { return it }
        val etiket = runCatching {
            hesap?.let { ctx?.getSystemService(TelecomManager::class.java)?.getPhoneAccount(it)?.label?.toString() }.orEmpty()
        }.getOrDefault("")
        return if (etiket.isBlank() || Hatlar.genelAd(etiket)) hatAdi() else etiket
    }

    private fun aramaHali(c: Call) =
        when (c.telecomDurumu) {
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
        return Arama(aramaHali(c), gosterilen, oturumlar.kimlik(c), ayrinti.connectTimeMillis,
            aktif = c.telecomDurumu == Call.STATE_ACTIVE,
            hd = ayrinti.hasProperty(Call.Details.PROPERTY_HIGH_DEF_AUDIO),
            wifi = ayrinti.hasProperty(Call.Details.PROPERTY_WIFI),
            hat = hatEtiketiBul(c),
            konferans = ayrinti.hasProperty(Call.Details.PROPERTY_CONFERENCE),
            hatKimligi = ayrinti.accountHandle?.id.orEmpty(),
            dogrulama = if (Build.VERSION.SDK_INT >= 30) when (ayrinti.callerNumberVerificationStatus) {
                android.telecom.Connection.VERIFICATION_STATUS_PASSED -> 1
                android.telecom.Connection.VERIFICATION_STATUS_FAILED -> 2
                else -> 0
            } else 0,
        )
    }

    private fun durumYaz() {
        val l = acik()
        val c = l.firstOrNull { it.telecomDurumu == Call.STATE_ACTIVE }
            ?: l.firstOrNull { aramaHali(it) == AramaHali.ARANIYOR }
            ?: l.firstOrNull()
        _ek.value = if (c == null) Ek() else {
            val diger = l.firstOrNull { it !== c }
            val katilimcilar = if (c.details.hasProperty(Call.Details.PROPERTY_CONFERENCE)) {
                c.children.mapNotNull { cocuk ->
                    val cid = oturumlar.kimlik(cocuk) ?: return@mapNotNull null
                    val cno = if (cocuk.details.handlePresentation == TelecomManager.PRESENTATION_ALLOWED) {
                        cocuk.details.handle?.schemeSpecificPart.orEmpty()
                    } else ""
                    KonferansKatilimcisi(cid, cno, cocuk.details.can(Call.Details.CAPABILITY_SEPARATE_FROM_CONFERENCE),
                        cikarilabilir = cocuk.details.can(Call.Details.CAPABILITY_DISCONNECT_FROM_CONFERENCE))
                }
            } else emptyList()
            Ek(
                beklemede = c.telecomDurumu == Call.STATE_HOLDING,
                diger = diger?.let { aramaBilgisi(it).numara },
                digerKimlik = diger?.let { oturumlar.kimlik(it) },
                digerBaglanma = diger?.details?.connectTimeMillis ?: 0,
                digerBeklemede = diger?.telecomDurumu == Call.STATE_HOLDING,
                // Birleştir: öteki arama bu aramayla birleştirilebilir (ya da süren konferansa katılabilir).
                birlesebilir = diger != null && (birlestirilebilir(c, diger) ||
                    (c.details.hasProperty(Call.Details.PROPERTY_CONFERENCE) && c.details.can(Call.Details.CAPABILITY_MERGE_CONFERENCE))),
                bekletilebilir = c.details.can(Call.Details.CAPABILITY_HOLD) || c.details.can(Call.Details.CAPABILITY_SUPPORT_HOLD),
                katilimcilar = katilimcilar,
                eklenebilir = aramaEklenebilir,
            )
        }
        val gorusme = c?.let(::aramaBilgisi)
        val onceki = _gorusme.value
        if (gorusme?.hal == AramaHali.GORUSMEDE && onceki?.hal == AramaHali.ARANIYOR &&
            gorusme.kimlik == onceki.kimlik && com.erkan.hat.ui.Gorunum.baglanincaTitres) titret()
        _gorusme.value = gorusme
        val calan = oturumlar.cagrilar.firstOrNull { aramaHali(it) == AramaHali.CALIYOR }?.let(::aramaBilgisi)
        _bekleyenGelen.value = if (gorusme != null) calan else null
        _arama.value = calan ?: gorusme ?: Arama(AramaHali.BOSTA)
        if (_arama.value.hal != AramaHali.BOSTA) _sonBiten.value = null
    }
}

/** Aramayı kullanıcı kendisi bitirdi: kapattı, vazgeçti ya da gelen aramayı reddetti. */
internal fun kendimKapattim(nedenKodu: Int): Boolean =
    nedenKodu == android.telecom.DisconnectCause.LOCAL || nedenKodu == android.telecom.DisconnectCause.CANCELED ||
        nedenKodu == android.telecom.DisconnectCause.REJECTED

/**
 * Görüşme sonu özeti çıksın mı. [mod]: 0 her zaman, 1 başarısızda, 2 kapalı. [baglandi]: görüşme hiç bağlandı mı.
 * Bağlanmadan kendi kapattığın ya da reddettiğin aramada hiç çıkmaz. "Başarısızda" yalnız bağlanamayan giden
 * aramalar içindir (meşgul, cevap yok, ulaşılamıyor); reddedilen ya da cevapsız gelen aramada çıkmaz.
 */
internal fun ozetGosterilsin(mod: Int, giden: Boolean, baglandi: Boolean, nedenKodu: Int): Boolean {
    val kendim = kendimKapattim(nedenKodu)
    if (!baglandi && kendim) return false
    return when (mod) {
        0 -> true
        1 -> giden && !baglandi
        else -> false
    }
}
