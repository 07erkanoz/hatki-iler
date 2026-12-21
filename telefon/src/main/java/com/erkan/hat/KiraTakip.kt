package com.erkan.hat

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.Call
import android.telecom.TelecomManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

/** Kira Takip'ten gelen kiracı özeti (yalnız bellekte; Hat bunu hiçbir yere yazmaz, loglamaz). */
data class KiraKarti(
    val kid: Int, val msid: Int, val ad: String, val mulk: String,
    val kalan: String = "", val geciken: String = "", val gecikenAdet: String = "", val siradaki: String = "",
    val sonNot: String = "", val guncellemeMs: Long = 0,
)

/** Kira'daki "Yeni Görüşme Notu" alanları. [dokunuldu]: kullanıcı bir şey girdi (yalnız o zaman taslak yazılır). */
data class KiraNotu(
    val gorusmeMs: Long, val beklenenMs: Long = 0, val kategori: String = "odeme", val durum: String = "bekliyor",
    val not: String = "", val dokunuldu: Boolean = false,
)

/** Görüşmenin Hat'ın bildiği bilgileri (Kira'ya meta olarak gider). */
data class KiraMeta(
    val sureSn: Long, val baslangicMs: Long, val cevaplandi: Boolean, val yon: String, val hat: String,
    val bitis: String, val deneme: Int,
)

/** Biten Kira aramasının özeti (CagriSonu içinde, yalnız bellekte). */
/**
 * Biten aramanın taslağı: adresi arka plandaki yazım bitince dolar. Arama biterken ana iş parçacığı onu beklemez;
 * güncelleme, silme ve kesinleştirme aynı kuyrukta sırayla yapılır. [islendi]: Kaydet, Atla ya da kapanışla sonuçlandı.
 */
class Taslak(@Volatile var uri: String? = null) { @Volatile var islendi = false }

data class KiraSonu(val kart: KiraKarti, val not: KiraNotu, val meta: KiraMeta, val taslak: Taslak, val hatId: String)

/**
 * Kira Takip (com.sbyazilim.kira_takip) ile bağ. Kira yüklü değilse ya da imzası beklenen değilse hiçbir şey yapılmaz.
 * Kira'nın sağlayıcısı da yalnız Hat'ın imzasına cevap verir; kiracı bilgisi Kira'daki ayar açıksa gelir.
 */
object KiraTakip {
    const val PAKET = "com.sbyazilim.kira_takip"
    private const val AUTHORITY = "com.sbyazilim.kira_takip.hat"
    private const val ONEK = "tr.kiratakip."
    private val IMZA = "AB5C8ED273F58695A626CA95074D0D02CD87F56C7A9713B06854AC486A433053"
        .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private val isci = Executors.newSingleThreadExecutor()
    private val ana = android.os.Handler(android.os.Looper.getMainLooper())

    private val _kartlar = MutableStateFlow<Map<String, KiraKarti>>(emptyMap())
    /** Süren aramaların kartları (çağrı kimliğine göre). */
    val kartlar: StateFlow<Map<String, KiraKarti>> = _kartlar
    private val _notlar = MutableStateFlow<Map<String, KiraNotu>>(emptyMap())
    val notlar: StateFlow<Map<String, KiraNotu>> = _notlar
    private val taslaklar = HashMap<String, String>()
    /** Her Kira aramasının Hat'taki tekil kimliği (Kira günlükte çift kaydı bununla önler). */
    private val hatIdleri = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val _adlar = MutableStateFlow<Map<String, KiraKarti>>(emptyMap())
    /** Aramalar listesi için numara anahtarı → kiracı (yalnız bu oturumda, bellekte). */
    val adlar: StateFlow<Map<String, KiraKarti>> = _adlar
    private val sorulanlar = HashSet<String>()

    @Volatile private var yukluOnbellek: Pair<Long, Boolean>? = null

    /** Kira Takip yüklü ve imzası Kira'nın yayın imzası mı (bir dakika önbellekte). */
    fun yuklu(c: Context): Boolean {
        val simdi = System.currentTimeMillis()
        yukluOnbellek?.let { if (simdi - it.first < 60_000) return it.second }
        val sonuc = runCatching {
            c.packageManager.hasSigningCertificate(PAKET, IMZA, PackageManager.CERT_INPUT_SHA256)
        }.getOrDefault(false)
        yukluOnbellek = simdi to sonuc
        return sonuc
    }

    // --- Arama başlarken ---

    /** Kira'dan başlatılan aramanın ekstralarından kart (KAYNAK yoksa null). */
    internal fun ekstralardan(e: Bundle?): KiraKarti? {
        if (e == null) return null
        val b = e.getBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS)?.takeIf { it.containsKey(ONEK + "KAYNAK") } ?: e
        if (b.getString(ONEK + "KAYNAK") != "kira-takip") return null
        val kid = b.getInt(ONEK + "KID", 0)
        if (kid <= 0) return null
        return KiraKarti(kid, b.getInt(ONEK + "MSID", 0), b.getString(ONEK + "AD").orEmpty(), b.getString(ONEK + "MULK").orEmpty(),
            b.getString(ONEK + "KALAN").orEmpty(), b.getString(ONEK + "GECIKEN").orEmpty(), b.getString(ONEK + "GECIKEN_ADET").orEmpty(),
            b.getString(ONEK + "SIRADAKI").orEmpty(), b.getString(ONEK + "SON_NOT").orEmpty())
    }

    // --- Kira numarayı Hat'ın tuş takımına verdiyse (DIAL / tel:) ekstralar burada bekler ---
    private var bekleyen: Triple<String, Bundle, Long>? = null

    /** DIAL / VIEW tel: isteğinde Kira ekstraları varsa saklanır; kullanıcı 10 dk içinde o numarayı ararsa aramaya eklenir. */
    fun numaraIstegi(i: Intent) {
        val e = runCatching { i.extras }.getOrNull() ?: return
        if (ekstralardan(e) == null) return
        val numara = i.data?.schemeSpecificPart.orEmpty()
        if (numaraAnahtari(numara).length < 7) return
        val ic = e.getBundle(TelecomManager.EXTRA_OUTGOING_CALL_EXTRAS)?.takeIf { it.containsKey(ONEK + "KAYNAK") }
            ?: Bundle().also { b -> e.keySet().filter { it.startsWith(ONEK) }.forEach { k -> copyKey(e, b, k) } }
        bekleyen = Triple(numaraAnahtari(numara), ic, System.currentTimeMillis())
    }

    private fun copyKey(from: Bundle, to: Bundle, k: String) {
        @Suppress("DEPRECATION")
        when (val v = from.get(k)) {
            is String -> to.putString(k, v)
            is Int -> to.putInt(k, v)
            is Long -> to.putLong(k, v)
            is Boolean -> to.putBoolean(k, v)
        }
    }

    /** Hat bu numarayı ararken: bekleyen Kira ekstraları (bir kez kullanılır). */
    fun aramaEkstrasi(numara: String): Bundle? {
        val b = bekleyen ?: return null
        if (System.currentTimeMillis() - b.third > 10 * 60 * 1000L) { bekleyen = null; return null }
        if (b.first != numaraAnahtari(numara)) return null
        bekleyen = null
        return b.second
    }

    /** Arama eklenince: Kira'dan başlatıldıysa ekstralardan, değilse (Kira yüklüyse) numaradan sorarak kart. */
    internal fun aramaEklendi(c: Context, kimlik: String, call: Call) {
        val d = call.details
        if (!yuklu(c)) { HataKaydi.olay("kira: Kira Takip yok ya da imza farklı"); return }
        val baslangic = d.creationTimeMillis.takeIf { it > 0 } ?: System.currentTimeMillis()
        ekstralardan(runCatching { d.intentExtras }.getOrNull())?.let {
            HataKaydi.olay("kira: kart aramanın ekstralarından")
            kartKoy(kimlik, it, baslangic); return
        }
        if (d.handlePresentation != TelecomManager.PRESENTATION_ALLOWED) return
        val numara = d.handle?.schemeSpecificPart.orEmpty()
        if (numaraAnahtari(numara).length < 7) return
        isci.execute {
            val k = sorgula(c, listOf(numara))[numara]
            // Kişisel veri yazılmaz: yalnız sonuç.
            HataKaydi.olay("kira: numara sorgusu " + if (k != null) "kiracı bulundu" else "kiracı yok · " + durum(c))
            if (k == null) return@execute
            ana.post { if (Telefon.cagri(kimlik) != null) kartKoy(kimlik, k, baslangic) }
        }
    }

    private fun kartKoy(kimlik: String, k: KiraKarti, baslangic: Long) {
        hatIdleri.putIfAbsent(kimlik, java.util.UUID.randomUUID().toString())
        _kartlar.value = _kartlar.value + (kimlik to k)
        if (kimlik !in _notlar.value) _notlar.value = _notlar.value + (kimlik to KiraNotu(baslangic))
    }

    // --- Görüşme notu ve taslak ---

    /** Not değişti: bellekte tutulur; kullanıcı bir şey girdiyse Kira'ya taslak olarak yazılır (kısa beklemeyle). */
    fun notDegisti(c: Context, kimlik: String, yeni: KiraNotu) {
        val n = yeni.copy(dokunuldu = true)
        _notlar.value = _notlar.value + (kimlik to n)
        val kart = _kartlar.value[kimlik] ?: return
        taslakPlanla(c.applicationContext, kimlik, kart, n, null)
    }

    private val bekleyenTaslak = HashMap<String, Runnable>()

    private fun taslakPlanla(c: Context, kimlik: String, kart: KiraKarti, n: KiraNotu, meta: KiraMeta?) {
        bekleyenTaslak.remove(kimlik)?.let { ana.removeCallbacks(it) }
        val is_ = Runnable {
            bekleyenTaslak.remove(kimlik)
            isci.execute { taslakYaz(c, kimlik, kart, n, meta, hatIdleri[kimlik]) }
        }
        bekleyenTaslak[kimlik] = is_
        ana.postDelayed(is_, 800)
    }

    private fun taslakYaz(c: Context, kimlik: String, kart: KiraKarti, n: KiraNotu, meta: KiraMeta?, hatId: String?) {
        val d = ContentValues().apply {
            put("KID", kart.kid); put("MSID", kart.msid)
            hatId?.let { put("HAT_ID", it) }
            put("GORUSME_MS", n.gorusmeMs)
            if (n.beklenenMs > 0) put("BEKLENEN_MS", n.beklenenMs)
            put("KATEGORI", n.kategori); put("DURUM", n.durum); put("NOT", n.not)
            meta?.let { m ->
                put("SURE_SN", m.sureSn); put("BASLANGIC_MS", m.baslangicMs); put("CEVAPLANDI", if (m.cevaplandi) 1 else 0)
                put("YON", m.yon); put("HAT", m.hat); put("BITIS", m.bitis); put("DENEME", m.deneme)
            }
        }
        runCatching {
            val mevcut = synchronized(taslaklar) { taslaklar[kimlik] }
            if (mevcut != null) c.contentResolver.update(Uri.parse(mevcut), d, null, null)
            else c.contentResolver.insert(Uri.parse("content://$AUTHORITY/gorusme"), d)?.let {
                synchronized(taslaklar) { taslaklar[kimlik] = it.toString() }
            }
        }
    }

    /** Arama bitti: kart varsa özet için KiraSonu döner ve aramanın bellekteki bilgisi silinir. */
    internal fun aramaBitti(c: Context, kimlik: String, meta: KiraMeta): KiraSonu? {
        val kart = _kartlar.value[kimlik]
        val not = _notlar.value[kimlik]
        _kartlar.value = _kartlar.value - kimlik
        _notlar.value = _notlar.value - kimlik
        val hatId = hatIdleri.remove(kimlik)
        if (kart == null || not == null || hatId == null) { synchronized(taslaklar) { taslaklar.remove(kimlik) }; return null }
        // Arama günlüğü: kiracı olduğu bilinen her arama, not olmadan, arka planda (Kira'da ayar kapalıysa yazılmaz).
        val app = c.applicationContext
        isci.execute {
            runCatching {
                app.contentResolver.insert(Uri.parse("content://$AUTHORITY/arama"), ContentValues().apply {
                    put("KID", kart.kid); put("MSID", kart.msid); put("ZAMAN_MS", meta.baslangicMs); put("SURE_SN", meta.sureSn)
                    put("YON", meta.yon); put("CEVAPLANDI", if (meta.cevaplandi) 1 else 0); put("BITIS", meta.bitis); put("HAT_ID", hatId)
                })
            }
        }
        // Açılmayan aramada not önceden dolar (kullanıcı bir şey yazmadıysa).
        val hazir = if (!not.dokunuldu && !meta.cevaplandi) not.copy(not = c.getString(
            if (meta.bitis == "mesgul") R.string.kira_not_mesgul else R.string.kira_not_cevapsiz)) else not
        bekleyenTaslak.remove(kimlik)?.let { ana.removeCallbacks(it) }
        // Son hâli aramanın süresi ve sonucuyla yazılır (özet kapalıysa Kira başka yerden öğrenemez).
        if (not.dokunuldu) isci.execute { taslakYaz(app, kimlik, kart, not, meta, hatId) }
        // Taslak yazıldıysa (ya da yazılmak üzereyse) adresi özette kalır; Kira kaydı onunla birleştirir.
        val taslak = Taslak()
        isci.execute { taslak.uri = synchronized(taslaklar) { taslaklar.remove(kimlik) } }
        return KiraSonu(kart, hazir, meta, taslak, hatId)
    }

    /** Görüşme sonrası formda değişiklik: taslak varsa güncellenir, yoksa (bir şey girildiyse) yazılır. */
    fun sonrakiNotDegisti(c: Context, sonu: KiraSonu, yeni: KiraNotu): KiraSonu {
        val n = yeni.copy(dokunuldu = true)
        val app = c.applicationContext
        isci.execute {
            runCatching {
                val d = ContentValues().apply {
                    put("KID", sonu.kart.kid); put("MSID", sonu.kart.msid); put("HAT_ID", sonu.hatId); put("GORUSME_MS", n.gorusmeMs)
                    if (n.beklenenMs > 0) put("BEKLENEN_MS", n.beklenenMs)
                    put("KATEGORI", n.kategori); put("DURUM", n.durum); put("NOT", n.not)
                    val m = sonu.meta
                    put("SURE_SN", m.sureSn); put("BASLANGIC_MS", m.baslangicMs); put("CEVAPLANDI", if (m.cevaplandi) 1 else 0)
                    put("YON", m.yon); put("HAT", m.hat); put("BITIS", m.bitis); put("DENEME", m.deneme)
                }
                sonu.taslak.uri?.let { app.contentResolver.update(Uri.parse(it), d, null, null) }
            }
        }
        return sonu.copy(not = n)
    }

    /** Atla: görüşme sırasında yazılmış taslak silinir, Kira'ya hiçbir şey kaydedilmez. */
    fun taslakSil(c: Context, sonu: KiraSonu) {
        sonu.taslak.islendi = true
        val app = c.applicationContext
        isci.execute { sonu.taslak.uri?.let { u -> runCatching { app.contentResolver.delete(Uri.parse(u), null, null) } } }
    }

    /**
     * Özet kartı kapandı (dokunulmadan ya da ✕ ile): görüşme sırasında yazılmış taslak tamamlandı sayılır, Kira
     * BITTI=1 görünce kaydeder. Kaydet ya da Atla ile işlenmişse bir şey yapılmaz. Önceki güncellemelerden sonra gider.
     */
    fun ozetKapandi(c: Context, sonu: KiraSonu) {
        val app = c.applicationContext
        // Taslağın adresi bu kuyrukta belli olur (yazım bitmeden sorulmaz); not kaybolmasın diye denetim de burada.
        isci.execute {
            val u = sonu.taslak.uri ?: return@execute
            if (sonu.taslak.islendi) return@execute
            sonu.taslak.islendi = true
            runCatching { app.contentResolver.update(Uri.parse(u), ContentValues().apply { put("BITTI", 1) }, null, null) }
        }
    }

    /** "Kira Takip'e kaydet": Kira açılır, kiracının Görüşme ekle penceresi bu değerlerle dolu gelir; onay orada. */
    fun kaydet(c: Context, sonu: KiraSonu): Boolean {
        val n = sonu.not
        val m = sonu.meta
        val i = Intent("tr.kiratakip.action.GORUSME_KAYDI").setPackage(PAKET).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(ONEK + "KID", sonu.kart.kid).putExtra(ONEK + "MSID", sonu.kart.msid).putExtra(ONEK + "HAT_ID", sonu.hatId)
            .putExtra(ONEK + "GORUSME_MS", n.gorusmeMs)
            .putExtra(ONEK + "KATEGORI", n.kategori).putExtra(ONEK + "DURUM", n.durum).putExtra(ONEK + "NOT", n.not)
            .putExtra(ONEK + "SURE_SN", m.sureSn).putExtra(ONEK + "BASLANGIC_MS", m.baslangicMs)
            .putExtra(ONEK + "CEVAPLANDI", m.cevaplandi).putExtra(ONEK + "YON", m.yon).putExtra(ONEK + "HAT", m.hat)
            .putExtra(ONEK + "BITIS", m.bitis).putExtra(ONEK + "DENEME", m.deneme)
        if (n.beklenenMs > 0) i.putExtra(ONEK + "BEKLENEN_MS", n.beklenenMs)
        sonu.taslak.uri?.let { i.putExtra(ONEK + "TASLAK_URI", it); sonu.taslak.islendi = true }
        return yuklu(c) && runCatching { c.startActivity(i) }.isSuccess
    }

    // --- Numaradan kiracı ---

    /** Toplu sorgu (en çok 200 numara). Dönen: istenen numara → kart. Ayar kapalıysa ya da kiracı değilse boş. */
    internal fun sorgula(c: Context, numaralar: List<String>): Map<String, KiraKarti> {
        if (numaralar.isEmpty() || !yuklu(c)) return emptyMap()
        val sonuc = HashMap<String, KiraKarti>()
        numaralar.distinct().chunked(200).forEach { parca ->
            val uri = Uri.parse("content://$AUTHORITY/kiraci").buildUpon()
                .appendQueryParameter("numara", parca.joinToString(",") { it.filter { ch -> ch.isDigit() || ch == '+' } }).build()
            runCatching {
                val imlec = c.contentResolver.query(uri, null, null, null, null)
                if (imlec == null) HataKaydi.olay("kira: sağlayıcı cevap vermedi")
                imlec?.use { k ->
                    fun s(ad: String) = k.getColumnIndex(ad).takeIf { it >= 0 }?.let { k.getString(it) }.orEmpty()
                    fun n(ad: String) = k.getColumnIndex(ad).takeIf { it >= 0 }?.let { k.getLong(it) } ?: 0L
                    while (k.moveToNext()) {
                        val istenen = s("NUMARA")
                        val kart = KiraKarti(n("KID").toInt(), n("MSID").toInt(), s("AD"), s("MULK"), s("KALAN"), s("GECIKEN"),
                            s("GECIKEN_ADET"), s("SIRADAKI"), s("SON_NOT"), n("GUNCELLEME_MS"))
                        if (kart.kid <= 0) continue
                        parca.firstOrNull { ayniNumara(it, istenen) || it.filter { ch -> ch.isDigit() || ch == '+' } == istenen }
                            ?.let { sonuc[it] = kart }
                    }
                }
            }.onFailure { HataKaydi.olay("kira: sorgu hatası " + it.javaClass.simpleName) }
        }
        return sonuc
    }

    /**
     * Kiracı bulunamayınca nedeni: Kira'nın ayarları, oturumu, özetin kiracı sayısı ve yaşı, son yenileme hatası.
     * Kişisel veri yok. Eski Kira sürümü bu sorguyu bilmez; o zaman yalnız bu söylenir.
     */
    internal fun durum(c: Context, simdi: Long = System.currentTimeMillis()): String = runCatching {
        c.contentResolver.query(Uri.parse("content://$AUTHORITY/durum"), null, null, null, null)?.use { k ->
            if (k.getColumnIndex("OZET_ADET") < 0 || !k.moveToFirst()) return@use "Kira eski sürüm, durum bilinmiyor"
            fun n(ad: String) = k.getColumnIndex(ad).takeIf { it >= 0 }?.let { k.getLong(it) } ?: 0L
            fun s(ad: String) = k.getColumnIndex(ad).takeIf { it >= 0 }?.let { k.getString(it) }.orEmpty()
            durumMetni(n("BILGI") == 1L, n("TASLAK") == 1L, n("GUNLUK") == 1L, n("OTURUM") == 1L, n("OZET_ADET").toInt(),
                n("OZET_MS").takeIf { it > 0 } ?: n("YAZILDI_MS"), s("HATA"), n("HATA_MS"), simdi)
        } ?: "Kira cevap vermedi"
    }.getOrElse { "durum sorulamadı (" + it.javaClass.simpleName + ")" }

    internal fun durumMetni(bilgi: Boolean, taslak: Boolean, gunluk: Boolean, oturum: Boolean, adet: Int, ozetMs: Long,
                            hata: String, hataMs: Long, simdi: Long): String {
        fun once(ms: Long): String {
            val dk = ((simdi - ms) / 60_000).coerceAtLeast(0)
            return when {
                dk < 60 -> "$dk dk önce"
                dk < 48 * 60 -> "${dk / 60} sa önce"
                else -> "${dk / (24 * 60)} gün önce"
            }
        }
        fun ac(b: Boolean) = if (b) "açık" else "kapalı"
        val parca = mutableListOf<String>()
        parca += "Kira ayarları: bilgi ${ac(bilgi)}, not ${ac(taslak)}, günlük ${ac(gunluk)}"
        if (!bilgi && !taslak && !gunluk) parca += "üçü de kapalı, Kira hiçbir şey vermez"
        parca += if (oturum) "oturum var" else "oturum yok (Kira'da giriş gerekli)"
        parca += when {
            adet < 0 -> "özet hiç yazılmamış (Kira'yı açın)"
            adet == 0 -> "özet boş, 0 kiracı" + (if (ozetMs > 0) ", " + once(ozetMs) else "")
            else -> "özette $adet kiracı, " + (if (ozetMs > 0) once(ozetMs) + " yenilendi" else "yenilenme zamanı yok") + " (numara özette yok)"
        }
        if (hata.isNotBlank()) parca += "son yenileme hatası " + (if (hataMs > 0) once(hataMs) + ": " else ": ") + hata
        return parca.joinToString(" · ")
    }

    /** Aramalar listesi: rehberde olmayan numaraları (daha önce sorulmamışsa) topluca sorar. */
    fun adlariSor(c: Context, numaralar: Collection<String>) {
        val yeni = synchronized(sorulanlar) { numaralar.filter { numaraAnahtari(it).length >= 7 && sorulanlar.add(numaraAnahtari(it)) } }
        if (yeni.isEmpty()) return
        val app = c.applicationContext
        isci.execute {
            if (!yuklu(app)) { synchronized(sorulanlar) { sorulanlar.removeAll(yeni.map(::numaraAnahtari).toSet()) }; return@execute }
            val bulunan = sorgula(app, yeni)
            if (bulunan.isNotEmpty()) _adlar.value = _adlar.value + bulunan.mapKeys { numaraAnahtari(it.key) }
        }
    }

    fun adlardan(numara: String): KiraKarti? = _adlar.value[numaraAnahtari(numara)]

    /** Telecom'un bitiş nedeni → Kira'nın BITIS değeri. */
    internal fun bitisAdi(kod: Int, baglandi: Boolean): String = when {
        baglandi -> "normal"
        kod == android.telecom.DisconnectCause.BUSY -> "mesgul"
        kod == android.telecom.DisconnectCause.MISSED -> "cevapsiz"
        kod == android.telecom.DisconnectCause.REJECTED -> "reddedildi"
        kod == android.telecom.DisconnectCause.ERROR || kod == android.telecom.DisconnectCause.RESTRICTED -> "hata"
        else -> "cevapsiz"
    }
}
