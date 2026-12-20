package com.erkan.hat

import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.telecom.Call
import android.telecom.TelecomManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/** Folio'dan gelen müvekkil özeti (yalnız bellekte; Hat bunu hiçbir yere yazmaz, loglamaz). */
data class FolioKarti(
    val mid: String, val ad: String, val kurum: Boolean = false,
    val dosya: Int = 0, val acik: Int = 0, val istinaf: Int = 0, val durdurulmus: Int = 0,
    val guncellemeMs: Long = 0,
)

data class FolioDosya(
    val key: String, val no: String, val birim: String, val tur: String = "", val karsi: String = "",
    /** open / stopped / appeal / closed */
    val durum: String = "open", val durumYazi: String = "",
    val durusmaMs: Long = 0, val durusmaIslem: String = "", val sureMs: Long = 0, val sureTur: String = "",
    val sonEvrak: String = "", val sonEvrakMs: Long = 0, val sonNot: String = "", val sonNotMs: Long = 0,
)

/** Takvimde bir olay: tür durusma / sure / is / taksit. */
data class FolioOlay(
    val tur: String, val zamanMs: Long, val key: String = "", val no: String = "", val birim: String = "",
    val islem: String = "", val karsi: String = "", val tutar: String = "",
)

data class FolioIs(
    val id: String, val metin: String, val key: String = "", val no: String = "", val birim: String = "",
    val asama: String = "", val asamaYazi: String = "", val oncelik: String = "normal", val sonMs: Long = 0,
)

/** Hesap satırı; [key] boşsa bütün dosyaların özeti. */
data class FolioHesap(
    val key: String, val no: String = "", val ucret: String = "", val odenen: String = "", val kalan: String = "",
    val kalanKurus: Long = 0, val geciken: String = "", val gecikenKurus: Long = 0, val gecikenAdet: Int = 0,
    val siradakiMs: Long = 0, val masraf: String = "", val masrafKurus: Long = 0,
)

data class FolioNotSatiri(val key: String, val no: String, val metin: String, val zamanMs: Long, val telefon: Boolean)

data class FolioAyrinti(
    val dosyalar: List<FolioDosya> = emptyList(),
    val takvim: List<FolioOlay> = emptyList(),
    val isler: List<FolioIs> = emptyList(),
    val hesap: List<FolioHesap> = emptyList(),
    val notlar: List<FolioNotSatiri> = emptyList(),
) {
    val durusmalar get() = takvim.filter { it.tur == "durusma" }
    val sureler get() = takvim.filter { it.tur == "sure" }
    val ozet get() = hesap.firstOrNull { it.key.isEmpty() }
}

/** Görüşme notu: seçilen dosyalar (boş = genel müvekkil notu), not, hatırlatma (yok / durusma_once / tarih). */
data class FolioNotu(
    val baslangicMs: Long, val dosyalar: List<String> = emptyList(), val not: String = "",
    val hatirlat: String = "yok", val hatirlatMs: Long = 0, val dokunuldu: Boolean = false,
)

/** Biten Folio aramasının özeti (CagriSonu içinde, yalnız bellekte). */
data class FolioSonu(val kart: FolioKarti, val not: FolioNotu, val meta: KiraMeta, val taslak: String?, val hatId: String,
                     val ayrinti: FolioAyrinti? = null)

/**
 * Folio (avukatlık uygulaması) ile bağ (docs/FOLIO-ENTEGRASYONU.md). Folio yüklü değilse ya da imzası beklenen değilse
 * hiçbir şey yapılmaz. Folio'nun sağlayıcısı da yalnız Hat'ın imzasına cevap verir ve yalnız Folio'da "Hat'a müvekkil
 * bilgisi ver" açıksa, müvekkilin kartında "Arayınca Hat'ta göster" açıksa bilgi verir. Gizli notlar hiç gelmez.
 */
object FolioBaglantisi {
    /** Normal ve ofis sürümü; ikisi de aynı sağlayıcıyı taşır. */
    val PAKETLER = listOf("com.erkanoz.evrak_convert", "com.erkanoz.lifeos_ofis")
    private val IMZA = "E02B921B90661D84BBE3D95B1389371A20828E5CACBD2A76F3AA8644739B4917"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = android.os.Handler(android.os.Looper.getMainLooper())

    private val _kartlar = MutableStateFlow<Map<String, FolioKarti>>(emptyMap())
    /** Süren aramaların müvekkil kartları (çağrı kimliğine göre). */
    val kartlar: StateFlow<Map<String, FolioKarti>> = _kartlar
    private val _ayrintilar = MutableStateFlow<Map<String, FolioAyrinti>>(emptyMap())
    val ayrintilar: StateFlow<Map<String, FolioAyrinti>> = _ayrintilar
    private val _adaylar = MutableStateFlow<Map<String, List<FolioKarti>>>(emptyMap())
    /**
     * Numarası birden çok müvekkile çıkan süren aramalar (kişi ve şirketi gibi). Avukat [adaySec] ile seçene kadar kart
     * açılmaz ve görüşme taslağı hiçbir müvekkile yazılmaz; yanlış kayda not düşülmesin.
     */
    val adaylar: StateFlow<Map<String, List<FolioKarti>>> = _adaylar
    private val _notlar = MutableStateFlow<Map<String, FolioNotu>>(emptyMap())
    val notlar: StateFlow<Map<String, FolioNotu>> = _notlar
    private val taslaklar = HashMap<String, String>()
    private val hatIdleri = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val _adlar = MutableStateFlow<Map<String, FolioKarti>>(emptyMap())
    /** Aramalar listesi için numara anahtarı → müvekkil (yalnız bu oturumda, bellekte). */
    val adlar: StateFlow<Map<String, FolioKarti>> = _adlar
    private val sorulanlar = HashSet<String>()

    @Volatile private var paketOnbellek: Pair<Long, String?>? = null

    /** Yüklü ve imzası Folio'nun yayın imzası olan paket (bir dakika önbellekte); yoksa null. */
    fun paket(c: Context): String? {
        val simdi = System.currentTimeMillis()
        paketOnbellek?.let { if (simdi - it.first < 60_000) return it.second }
        val p = PAKETLER.firstOrNull { pk ->
            runCatching { c.packageManager.hasSigningCertificate(pk, IMZA, PackageManager.CERT_INPUT_SHA256) }.getOrDefault(false)
        }
        paketOnbellek = simdi to p
        return p
    }

    fun yuklu(c: Context) = paket(c) != null

    private fun uri(p: String, yol: String) = Uri.parse("content://$p.hat/$yol")

    // --- Arama başlarken ---

    internal fun aramaEklendi(c: Context, kimlik: String, call: Call) {
        if (!com.erkan.hat.ui.FolioAyar.kartGoster) return
        val p = paket(c) ?: return
        val d = call.details
        if (d.handlePresentation != TelecomManager.PRESENTATION_ALLOWED) return
        val numara = d.handle?.schemeSpecificPart.orEmpty()
        if (numaraAnahtari(numara).length < 7) return
        val baslangic = d.creationTimeMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
        isci.execute {
            val bulunan = sorgulaHepsi(c, p, listOf(numara))[numara].orEmpty()
            HataKaydi.olay("folio: numara sorgusu " +
                if (bulunan.isNotEmpty()) "${bulunan.size} müvekkil bulundu" else "müvekkil yok · " + durum(c, p))
            val gosterilen = bulunan.filter { com.erkan.hat.ui.FolioAyar.kisi(it.mid).mod != com.erkan.hat.ui.FolioKisiModu.GOSTERME }
            if (gosterilen.isEmpty()) return@execute
            // Birden çok müvekkil: kart, avukat seçince açılır (adaySec); o zamana kadar taslak yazılmaz.
            val k = kendiligindenSecilen(bulunan, gosterilen)
            val ayrinti = k?.let { ayrintiOku(c, p, it.mid) }
            ana.post {
                if (Telefon.cagri(kimlik) == null) return@post
                hatIdleri.putIfAbsent(kimlik, java.util.UUID.randomUUID().toString())
                if (k != null && ayrinti != null) {
                    _kartlar.value = _kartlar.value + (kimlik to k)
                    _ayrintilar.value = _ayrintilar.value + (kimlik to ayrinti)
                } else _adaylar.value = _adaylar.value + (kimlik to gosterilen)
                if (kimlik !in _notlar.value) _notlar.value = _notlar.value + (kimlik to FolioNotu(baslangic))
            }
        }
    }

    /**
     * Numaranın tek müvekkili varsa kart doğrudan açılır. Birden çoksa biri "gösterme" olsa da kalan kendiliğinden
     * seçilmez: arama gizlenen tarafla ilgili olabilir, not yanlış kayda gitmesin.
     */
    internal fun kendiligindenSecilen(bulunan: List<FolioKarti>, gosterilen: List<FolioKarti>): FolioKarti? =
        if (bulunan.size == 1) gosterilen.singleOrNull() else null

    /** Birden çok müvekkile çıkan aramada avukatın seçtiği müvekkil: kart açılır, not taslağı ona yazılır. */
    fun adaySec(c: Context, kimlik: String, kart: FolioKarti) {
        if (_adaylar.value[kimlik]?.any { it.mid == kart.mid } != true) return
        _adaylar.value = _adaylar.value - kimlik
        _kartlar.value = _kartlar.value + (kimlik to kart)
        val app = c.applicationContext
        isci.execute {
            val p = paket(app) ?: return@execute
            val ayrinti = ayrintiOku(app, p, kart.mid)
            ana.post { if (_kartlar.value[kimlik]?.mid == kart.mid) _ayrintilar.value = _ayrintilar.value + (kimlik to ayrinti) }
        }
    }

    // --- Okuma ---

    private inline fun <T> oku(c: Context, u: Uri, satir: (Cursor) -> T?): List<T> = runCatching {
        c.contentResolver.query(u, null, null, null, null)?.use { k ->
            val l = ArrayList<T>()
            while (k.moveToNext()) satir(k)?.let(l::add)
            l
        } ?: emptyList()
    }.getOrElse { HataKaydi.olay("folio: sorgu hatası " + it.javaClass.simpleName); emptyList() }

    private fun Cursor.s(ad: String) = getColumnIndex(ad).takeIf { it >= 0 }?.let { getString(it) }.orEmpty()
    private fun Cursor.n(ad: String) = getColumnIndex(ad).takeIf { it >= 0 }?.let { getLong(it) } ?: 0L

    /** Toplu numara sorgusu (en çok 200). Dönen: istenen numara → en öncelikli kart (yalnız ad göstermek için). */
    internal fun sorgula(c: Context, p: String, numaralar: List<String>): Map<String, FolioKarti> =
        sorgulaHepsi(c, p, numaralar).mapValues { it.value.first() }

    /**
     * Bir numara birden çok müvekkilin olabilir (kişi ve şirketi): önce açık dosyası, sonra dosyası çok olan. Aynı
     * müvekkil bir kez sayılır.
     */
    internal fun oncelikSirasi(l: List<FolioKarti>): List<FolioKarti> =
        l.distinctBy { it.mid }.sortedWith(compareByDescending<FolioKarti> { it.acik }.thenByDescending { it.dosya })

    /** Toplu numara sorgusu (en çok 200). Dönen: istenen numara → o numaranın bütün müvekkilleri, öncelik sırasıyla. */
    internal fun sorgulaHepsi(c: Context, p: String, numaralar: List<String>): Map<String, List<FolioKarti>> {
        val sonuc = HashMap<String, MutableList<FolioKarti>>()
        numaralar.distinct().chunked(200).forEach { parca ->
            val u = uri(p, "muvekkil").buildUpon()
                .appendQueryParameter("numara", parca.joinToString(",") { it.filter { ch -> ch.isDigit() || ch == '+' } }).build()
            oku(c, u) { k ->
                val kart = FolioKarti(k.s("MID"), k.s("AD"), k.n("KURUM") == 1L, k.n("DOSYA").toInt(), k.n("ACIK").toInt(),
                    k.n("ISTINAF").toInt(), k.n("DURDURULMUS").toInt(), k.n("GUNCELLEME_MS"))
                val istenen = k.s("NUMARA")
                parca.firstOrNull { ayniNumara(it, istenen) || it.filter { ch -> ch.isDigit() || ch == '+' } == istenen }
                    ?.takeIf { kart.mid.isNotEmpty() }?.let { it to kart }
            }.forEach { (n, k) -> sonuc.getOrPut(n) { ArrayList() } += k }
        }
        return sonuc.mapValues { oncelikSirasi(it.value) }
    }

    /** Müvekkilin ayrıntısı: dosyalar, takvim (120 gün), işler, hesap (Folio izin verdiyse), notlar. */
    internal fun ayrintiOku(c: Context, p: String, mid: String): FolioAyrinti {
        val m = Uri.encode(mid)
        return FolioAyrinti(
            dosyalar = oku(c, uri(p, "muvekkil/$m/dosyalar")) { k ->
                FolioDosya(k.s("DOSYA_KEY"), k.s("NO"), k.s("BIRIM"), k.s("TUR"), k.s("KARSI"), k.s("DURUM"), k.s("DURUM_YAZI"),
                    k.n("DURUSMA_MS"), k.s("DURUSMA_ISLEM"), k.n("SURE_MS"), k.s("SURE_TUR"), k.s("SON_EVRAK"), k.n("SON_EVRAK_MS"),
                    k.s("SON_NOT"), k.n("SON_NOT_MS"))
            },
            takvim = oku(c, uri(p, "muvekkil/$m/takvim?gun=120")) { k ->
                FolioOlay(k.s("TUR"), k.n("ZAMAN_MS"), k.s("DOSYA_KEY"), k.s("NO"), k.s("BIRIM"), k.s("ISLEM"), k.s("KARSI"), k.s("TUTAR"))
            },
            isler = oku(c, uri(p, "muvekkil/$m/isler")) { k ->
                FolioIs(k.s("IS_ID"), k.s("METIN"), k.s("DOSYA_KEY"), k.s("NO"), k.s("BIRIM"), k.s("ASAMA"), k.s("ASAMA_YAZI"),
                    k.s("ONCELIK").ifBlank { "normal" }, k.n("SON_MS"))
            },
            hesap = oku(c, uri(p, "muvekkil/$m/hesap")) { k ->
                FolioHesap(k.s("DOSYA_KEY"), k.s("NO"), k.s("UCRET"), k.s("ODENEN"), k.s("KALAN"), k.n("KALAN_KURUS"), k.s("GECIKEN"),
                    k.n("GECIKEN_KURUS"), k.n("GECIKEN_ADET").toInt(), k.n("SIRADAKI_MS"), k.s("MASRAF_AVANS"), k.n("MASRAF_AVANS_KURUS"))
            },
            notlar = oku(c, uri(p, "muvekkil/$m/notlar")) { k ->
                FolioNotSatiri(k.s("DOSYA_KEY"), k.s("NO"), k.s("METIN"), k.n("ZAMAN_MS"), k.n("TELEFON") == 1L)
            },
        )
    }

    /** Kişi sayfası için: kişinin numaralarından müvekkil ve dosyaları (Folio yoksa ya da müvekkil değilse null). */
    fun kisidenBul(c: Context, numaralar: List<String>): Pair<FolioKarti, FolioAyrinti>? {
        val p = paket(c) ?: return null
        val k = sorgula(c, p, numaralar).values.firstOrNull() ?: return null
        return k to ayrintiOku(c, p, k.mid)
    }

    /** Teşhis: müvekkil bulunamayınca nedeni (kişisel veri yok). */
    internal fun durum(c: Context, p: String): String = runCatching {
        c.contentResolver.query(uri(p, "durum"), null, null, null, null)?.use { k ->
            if (!k.moveToFirst()) return@use "Folio durum vermedi"
            val adet = k.n("OZET_ADET")
            val ms = k.n("OZET_MS")
            val once = if (ms > 0) " · özet " + ((System.currentTimeMillis() - ms) / 60_000).coerceAtLeast(0) + " dk önce" else ""
            when {
                k.n("BILGI") != 1L -> "Folio'da \"Hat'a müvekkil bilgisi ver\" kapalı"
                adet < 0 -> "Folio özeti hiç yazılmamış (Folio'yu açın)"
                else -> "özette $adet müvekkil$once (numara yok ya da Hat'ta gizli)"
            }
        } ?: "Folio cevap vermedi"
    }.getOrElse { "durum sorulamadı (" + it.javaClass.simpleName + ")" }

    // --- Görüşme notu ve taslak ---

    fun notDegisti(c: Context, kimlik: String, yeni: FolioNotu) {
        val n = yeni.copy(dokunuldu = true)
        _notlar.value = _notlar.value + (kimlik to n)
        val kart = _kartlar.value[kimlik] ?: return
        taslakPlanla(c.applicationContext, kimlik, kart, n, null)
    }

    private val bekleyenTaslak = HashMap<String, Runnable>()

    private fun taslakPlanla(c: Context, kimlik: String, kart: FolioKarti, n: FolioNotu, meta: KiraMeta?) {
        bekleyenTaslak.remove(kimlik)?.let { ana.removeCallbacks(it) }
        val is_ = Runnable {
            bekleyenTaslak.remove(kimlik)
            isci.execute { taslakYaz(c, kimlik, kart, n, meta) }
        }
        bekleyenTaslak[kimlik] = is_
        ana.postDelayed(is_, 800)
    }

    internal fun degerler(kart: FolioKarti, hatId: String?, n: FolioNotu, meta: KiraMeta?) = ContentValues().apply {
        put("MID", kart.mid)
        hatId?.let { put("HAT_ID", it) }
        put("DOSYA_KEYLER", n.dosyalar.joinToString(","))
        put("NOT", n.not)
        put("BASLANGIC_MS", meta?.baslangicMs ?: n.baslangicMs)
        put("HATIRLAT", n.hatirlat)
        put("HATIRLAT_MS", n.hatirlatMs)
        meta?.let { m ->
            put("SURE_SN", m.sureSn); put("YON", m.yon); put("CEVAPLANDI", if (m.cevaplandi) 1 else 0)
        }
    }

    private fun taslakYaz(c: Context, kimlik: String, kart: FolioKarti, n: FolioNotu, meta: KiraMeta?) {
        val p = paket(c) ?: return
        val d = degerler(kart, hatIdleri[kimlik], n, meta)
        runCatching {
            val mevcut = synchronized(taslaklar) { taslaklar[kimlik] }
            if (mevcut != null) c.contentResolver.update(Uri.parse(mevcut), d, null, null)
            else c.contentResolver.insert(uri(p, "gorusme"), d)?.let { synchronized(taslaklar) { taslaklar[kimlik] = it.toString() } }
        }
    }

    /** Arama bitti: kart varsa özet için FolioSonu döner ve aramanın bellekteki bilgisi silinir. */
    internal fun aramaBitti(c: Context, kimlik: String, meta: KiraMeta): FolioSonu? {
        val kart = _kartlar.value[kimlik]
        val not = _notlar.value[kimlik]
        val ayrinti = _ayrintilar.value[kimlik]
        _kartlar.value = _kartlar.value - kimlik
        _adaylar.value = _adaylar.value - kimlik
        _notlar.value = _notlar.value - kimlik
        _ayrintilar.value = _ayrintilar.value - kimlik
        val hatId = hatIdleri.remove(kimlik)
        if (kart == null || not == null || hatId == null) { synchronized(taslaklar) { taslaklar.remove(kimlik) }; return null }
        bekleyenTaslak.remove(kimlik)?.let { ana.removeCallbacks(it) }
        if (not.dokunuldu) isci.execute { taslakYazHat(c, kimlik, kart, not, meta, hatId) }
        val taslak = isci.submit<String?> { synchronized(taslaklar) { taslaklar.remove(kimlik) } }
            .let { runCatching { it.get(500, java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull() }
        return FolioSonu(kart, not, meta, taslak, hatId, ayrinti)
    }

    private fun taslakYazHat(c: Context, kimlik: String, kart: FolioKarti, n: FolioNotu, meta: KiraMeta, hatId: String) {
        val p = paket(c) ?: return
        val d = degerler(kart, hatId, n, meta)
        runCatching {
            val mevcut = synchronized(taslaklar) { taslaklar[kimlik] }
            if (mevcut != null) c.contentResolver.update(Uri.parse(mevcut), d, null, null)
            else c.contentResolver.insert(uri(p, "gorusme"), d)?.let { synchronized(taslaklar) { taslaklar[kimlik] = it.toString() } }
        }
    }

    /** Görüşme sonrası formda değişiklik: taslak varsa güncellenir, yoksa yazılır. */
    fun sonrakiNotDegisti(c: Context, sonu: FolioSonu, yeni: FolioNotu): FolioSonu {
        val n = yeni.copy(dokunuldu = true)
        val app = c.applicationContext
        val p = paket(app) ?: return sonu.copy(not = n)
        val d = degerler(sonu.kart, sonu.hatId, n, sonu.meta)
        val gelecek = isci.submit<String?> {
            runCatching {
                if (sonu.taslak != null) { app.contentResolver.update(Uri.parse(sonu.taslak), d, null, null); sonu.taslak }
                else app.contentResolver.insert(uri(p, "gorusme"), d)?.toString()
            }.getOrNull()
        }
        val taslak = sonu.taslak ?: runCatching { gelecek.get(500, java.util.concurrent.TimeUnit.MILLISECONDS) }.getOrNull()
        return sonu.copy(not = n, taslak = taslak)
    }

    private val islenenTaslaklar = java.util.Collections.synchronizedSet(HashSet<String>())

    /** Atla: taslak silinir, Folio'ya hiçbir şey kaydedilmez. */
    fun taslakSil(c: Context, sonu: FolioSonu) {
        val u = sonu.taslak ?: return
        islenenTaslaklar += u
        val app = c.applicationContext
        isci.execute { runCatching { app.contentResolver.delete(Uri.parse(u), null, null) } }
    }

    /** Kaydet ya da özet kapandı: taslak kesinleşir (BITTI=1); Folio açılınca görüşme tutanağı olur. */
    fun ozetKapandi(c: Context, sonu: FolioSonu) {
        val u = sonu.taslak ?: return
        if (!islenenTaslaklar.add(u)) return
        val app = c.applicationContext
        isci.execute { runCatching { app.contentResolver.update(Uri.parse(u), ContentValues().apply { put("BITTI", 1) }, null, null) } }
    }

    // --- Aramalar listesi ---

    fun adlariSor(c: Context, numaralar: Collection<String>) {
        if (!com.erkan.hat.ui.FolioAyar.kartGoster) return
        val yeni = synchronized(sorulanlar) { numaralar.filter { numaraAnahtari(it).length >= 7 && sorulanlar.add(numaraAnahtari(it)) } }
        if (yeni.isEmpty()) return
        val app = c.applicationContext
        isci.execute {
            val p = paket(app)
            if (p == null) { synchronized(sorulanlar) { sorulanlar.removeAll(yeni.map(::numaraAnahtari).toSet()) }; return@execute }
            val bulunan = sorgula(app, p, yeni)
            if (bulunan.isNotEmpty()) _adlar.value = _adlar.value + bulunan.mapKeys { numaraAnahtari(it.key) }
        }
    }

    /** Bir numara Folio'da eşleştirilince: Aramalar listesindeki adlar yeniden sorulur. */
    fun adlariUnut() { synchronized(sorulanlar) { sorulanlar.clear() } }

    // --- Testler ---

    /** Yalnız ekran görüntüsü testleri: bir aramaya örnek kart ve ayrıntı. */
    internal fun ornekKoy(kimlik: String, k: FolioKarti?, a: FolioAyrinti?, n: FolioNotu? = null) {
        _kartlar.value = if (k == null) _kartlar.value - kimlik else _kartlar.value + (kimlik to k)
        _ayrintilar.value = if (a == null) _ayrintilar.value - kimlik else _ayrintilar.value + (kimlik to a)
        _notlar.value = if (n == null) _notlar.value - kimlik else _notlar.value + (kimlik to n)
    }

    /** Yalnız testler: bir aramaya birden çok müvekkil adayı (boş liste = yok). */
    internal fun ornekAdaylar(kimlik: String, l: List<FolioKarti>) {
        _adaylar.value = if (l.isEmpty()) _adaylar.value - kimlik else _adaylar.value + (kimlik to l)
    }
}
