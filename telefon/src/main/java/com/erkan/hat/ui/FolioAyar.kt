package com.erkan.hat.ui

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.erkan.hat.Tercih
import org.json.JSONArray
import org.json.JSONObject

/** Kişi sayfasındaki "Folio görünümü": genel ayar, kişiye özel ayar ya da hiç gösterme. */
enum class FolioKisiModu { GENEL, OZEL, GOSTERME }

/** Müvekkil sayfasının sekmeleri (sıra numarası Tercih'te saklanır, değiştirme). */
enum class FolioSekme { DOSYALAR, TAKVIM, HESAP, NOTLAR }

/**
 * Bir müvekkil için kişiye özel ayar; null alan genel ayarı kullanır. [dosyalar]: yalnız bu dosyalar (null = hepsi).
 * Müvekkilin Folio kimliğine (MID) göre saklanır; kişi rehberde olmasa da aynı müvekkil aynı ayarı bulur.
 */
data class FolioKisi(
    val mod: FolioKisiModu = FolioKisiModu.GENEL,
    val durusmaAdet: Int? = null, val isAdet: Int? = null, val sureGun: Int? = null,
    val ucret: Boolean? = null, val sonNot: Boolean? = null, val acilisSekme: Int? = null,
    val dosyalar: Set<String>? = null,
) {
    fun json(): String = JSONObject().apply {
        put("mod", mod.name)
        durusmaAdet?.let { put("durusma", it) }
        isAdet?.let { put("is", it) }
        sureGun?.let { put("sure", it) }
        ucret?.let { put("ucret", it) }
        sonNot?.let { put("son_not", it) }
        acilisSekme?.let { put("sekme", it) }
        dosyalar?.let { put("dosyalar", JSONArray(it.toList())) }
    }.toString()

    companion object {
        fun coz(s: String): FolioKisi = runCatching {
            val j = JSONObject(s)
            fun int(a: String) = if (j.has(a)) j.getInt(a) else null
            fun bool(a: String) = if (j.has(a)) j.getBoolean(a) else null
            FolioKisi(
                mod = runCatching { FolioKisiModu.valueOf(j.optString("mod")) }.getOrDefault(FolioKisiModu.GENEL),
                durusmaAdet = int("durusma"), isAdet = int("is"), sureGun = int("sure"),
                ucret = bool("ucret"), sonNot = bool("son_not"), acilisSekme = int("sekme"),
                dosyalar = j.optJSONArray("dosyalar")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() },
            )
        }.getOrDefault(FolioKisi())
    }
}

/** Bir arama için geçerli olan görünüm (genel + kişiye özel birleşmiş). Adetlerde -1 "hepsi", 0 "yok". */
data class FolioGorunumu(
    val sayilar: Boolean, val durusmaAdet: Int, val isAdet: Int, val sureGun: Int, val ucret: Boolean, val sonNot: Boolean,
    val acilisSekme: FolioSekme, val dosyaSirasi: Int, val sekmeler: List<FolioSekme>, val kilit: Int,
    val dosyalar: Set<String>?,
)

/**
 * Ayarlar › Bağlı uygulamalar › Folio (genel) ve kişiye özel Folio görünümü. Hepsi Tercih'te ("folio_" önekiyle),
 * yedeğe girer. Folio'da kapalı bir bilgi (ör. para) burada açılsa da gelmez.
 */
object FolioAyar {
    private val _kartGoster = mutableStateOf(true)
    private val _sayilar = mutableStateOf(true)
    private val _durusmaAdet = mutableIntStateOf(3)
    private val _isAdet = mutableIntStateOf(3)
    private val _sureGun = mutableIntStateOf(15)
    private val _ucret = mutableStateOf(false)
    private val _sonNot = mutableStateOf(true)
    private val _acilisSekme = mutableIntStateOf(0)
    private val _dosyaSirasi = mutableIntStateOf(0)
    private val _sekmeler = mutableStateOf("0,1,2,3")
    private val _gizliSekmeler = mutableStateOf("")
    private val _kilit = mutableIntStateOf(1)
    private val kisiler = mutableStateMapOf<String, FolioKisi>()

    fun baslat() {
        _kartGoster.value = Tercih.sayi("folio_kart", 1) == 1
        _sayilar.value = Tercih.sayi("folio_sayilar", 1) == 1
        _durusmaAdet.intValue = Tercih.sayi("folio_durusma", 3)
        _isAdet.intValue = Tercih.sayi("folio_is", 3)
        _sureGun.intValue = Tercih.sayi("folio_sure", 15)
        _ucret.value = Tercih.sayi("folio_ucret", 0) == 1
        _sonNot.value = Tercih.sayi("folio_son_not", 1) == 1
        _acilisSekme.intValue = Tercih.sayi("folio_sekme", 0).coerceIn(0, 3)
        _dosyaSirasi.intValue = Tercih.sayi("folio_sira", 0).coerceIn(0, 2)
        _sekmeler.value = Tercih.metin("folio_sekmeler").ifBlank { "0,1,2,3" }
        _gizliSekmeler.value = Tercih.metin("folio_gizli_sekmeler")
        _kilit.intValue = Tercih.sayi("folio_kilit", 1).coerceIn(0, 2)
        kisiler.clear()
    }

    var kartGoster: Boolean get() = _kartGoster.value
        set(v) { _kartGoster.value = v; Tercih.sayiYaz("folio_kart", if (v) 1 else 0) }
    var sayilar: Boolean get() = _sayilar.value
        set(v) { _sayilar.value = v; Tercih.sayiYaz("folio_sayilar", if (v) 1 else 0) }
    var durusmaAdet: Int get() = _durusmaAdet.intValue
        set(v) { _durusmaAdet.intValue = v; Tercih.sayiYaz("folio_durusma", v) }
    var isAdet: Int get() = _isAdet.intValue
        set(v) { _isAdet.intValue = v; Tercih.sayiYaz("folio_is", v) }
    var sureGun: Int get() = _sureGun.intValue
        set(v) { _sureGun.intValue = v; Tercih.sayiYaz("folio_sure", v) }
    var ucret: Boolean get() = _ucret.value
        set(v) { _ucret.value = v; Tercih.sayiYaz("folio_ucret", if (v) 1 else 0) }
    var sonNot: Boolean get() = _sonNot.value
        set(v) { _sonNot.value = v; Tercih.sayiYaz("folio_son_not", if (v) 1 else 0) }
    var acilisSekme: Int get() = _acilisSekme.intValue
        set(v) { _acilisSekme.intValue = v; Tercih.sayiYaz("folio_sekme", v) }
    /** 0 Açık, 1 Tümü, 2 Duruşması yakın. */
    var dosyaSirasi: Int get() = _dosyaSirasi.intValue
        set(v) { _dosyaSirasi.intValue = v; Tercih.sayiYaz("folio_sira", v) }
    /** 0 Hiçbir şey, 1 Müvekkil yazısı, 2 Duruşma tarihi. */
    var kilit: Int get() = _kilit.intValue
        set(v) { _kilit.intValue = v; Tercih.sayiYaz("folio_kilit", v) }

    /** Sekmelerin sırası (gizliler dahil). */
    var sekmeSirasi: List<FolioSekme>
        get() = sirala(_sekmeler.value)
        set(v) { val s = v.joinToString(",") { it.ordinal.toString() }; _sekmeler.value = s; Tercih.metinYaz("folio_sekmeler", s) }

    var gizliSekmeler: Set<FolioSekme>
        get() = _gizliSekmeler.value.split(',').mapNotNull { it.toIntOrNull()?.let(FolioSekme.entries::getOrNull) }.toSet()
        set(v) { val s = v.joinToString(",") { it.ordinal.toString() }; _gizliSekmeler.value = s; Tercih.metinYaz("folio_gizli_sekmeler", s) }

    internal fun sirala(s: String): List<FolioSekme> {
        val l = s.split(',').mapNotNull { it.trim().toIntOrNull()?.let(FolioSekme.entries::getOrNull) }.distinct()
        return l + FolioSekme.entries.filter { it !in l }
    }

    fun kisi(mid: String): FolioKisi = kisiler.getOrPut(mid) { FolioKisi.coz(Tercih.metin("folio_kisi_$mid")) }

    fun kisiYaz(mid: String, k: FolioKisi) {
        kisiler[mid] = k
        Tercih.metinYaz("folio_kisi_$mid", if (k == FolioKisi()) "" else k.json())
    }

    /** Genel ayar ile kişiye özelin birleşimi. */
    fun gorunum(mid: String?): FolioGorunumu {
        val k = mid?.let { kisi(it) }?.takeIf { it.mod == FolioKisiModu.OZEL }
        val gizli = gizliSekmeler
        val sekmeler = sekmeSirasi.filter { it !in gizli }.ifEmpty { listOf(FolioSekme.DOSYALAR) }
        val acilis = FolioSekme.entries[(k?.acilisSekme ?: acilisSekme).coerceIn(0, 3)]
        return FolioGorunumu(
            sayilar = sayilar,
            durusmaAdet = k?.durusmaAdet ?: durusmaAdet,
            isAdet = k?.isAdet ?: isAdet,
            sureGun = k?.sureGun ?: sureGun,
            ucret = k?.ucret ?: ucret,
            sonNot = k?.sonNot ?: sonNot,
            acilisSekme = if (acilis in sekmeler) acilis else sekmeler.first(),
            dosyaSirasi = dosyaSirasi,
            sekmeler = sekmeler,
            kilit = kilit,
            dosyalar = k?.dosyalar,
        )
    }
}
