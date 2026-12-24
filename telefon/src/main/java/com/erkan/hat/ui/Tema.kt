package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.erkan.hat.Tercih
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R

/** Bir karanlık temanın renkleri. [vurgu] tasarımdaki nane rengi yerine geçer, [vurgu2] halkadaki ikinci renk. */
class TemaRenkleri(
    val ad: Int, val zemin: Color, val yuzey: Color, val yuzey2: Color, val kart: Color,
    val cizgi: Color, val cizgi2: Color, val cizgi3: Color, val metin: Color, val metin2: Color,
    val soluk: Color, val soluk2: Color, val vurgu: Color, val vurguKoyu: Color, val vurgu2: Color,
)

val Temalar = listOf(
    TemaRenkleri(R.string.tema_gece, Color(0xFF000000), Color(0xFF0E0E10), Color(0xFF121215), Color(0xFF0C0C0E),
        Color(0xFF26262B), Color(0xFF1F1F23), Color(0xFF1C1C20), Color(0xFFF4F4F5), Color(0xFFD4D4D8),
        Color(0xFFA1A1AA), Color(0xFF8B8B94), Color(0xFF7CF5C9), Color(0xFF04130D), Color(0xFFA8D8F5)),
    TemaRenkleri(R.string.tema_okyanus, Color(0xFF040A14), Color(0xFF0A1322), Color(0xFF0E1828), Color(0xFF08101C),
        Color(0xFF1E2C42), Color(0xFF182438), Color(0xFF152031), Color(0xFFEAF2FF), Color(0xFFC9D6EA),
        Color(0xFF8FA3BF), Color(0xFF7489A6), Color(0xFF6FD3FF), Color(0xFF021522), Color(0xFF9DB4FF)),
    TemaRenkleri(R.string.tema_ametist, Color(0xFF0A0612), Color(0xFF130C1E), Color(0xFF181024), Color(0xFF100A19),
        Color(0xFF2E2240), Color(0xFF261C36), Color(0xFF21182F), Color(0xFFF3EEFF), Color(0xFFD9CFEE),
        Color(0xFFA79BBF), Color(0xFF8D80A6), Color(0xFFC4A1FF), Color(0xFF170A2A), Color(0xFFF5A8C4)),
    TemaRenkleri(R.string.tema_kor, Color(0xFF0D0806), Color(0xFF17100C), Color(0xFF1C140F), Color(0xFF130D0A),
        Color(0xFF3A2A20), Color(0xFF30231B), Color(0xFF2A1F18), Color(0xFFFFF3EA), Color(0xFFEBD8CA),
        Color(0xFFBFA594), Color(0xFFA28A7A), Color(0xFFFFB45A), Color(0xFF241303), Color(0xFFFF8A6B)),
    TemaRenkleri(R.string.tema_orman, Color(0xFF050C08), Color(0xFF0B150F), Color(0xFF0F1A13), Color(0xFF09120D),
        Color(0xFF1F3326), Color(0xFF1A2B20), Color(0xFF16251B), Color(0xFFEEFAF0), Color(0xFFCFE6D4),
        Color(0xFF93AE9A), Color(0xFF7A947F), Color(0xFF8BE38B), Color(0xFF061806), Color(0xFFD6F5A8)),
    TemaRenkleri(R.string.tema_grafit, Color(0xFF141518), Color(0xFF1B1C20), Color(0xFF202227), Color(0xFF18191C),
        Color(0xFF34363D), Color(0xFF2C2E34), Color(0xFF272930), Color(0xFFF4F4F5), Color(0xFFD4D4D8),
        Color(0xFF9A9CA3), Color(0xFF83858C), Color(0xFFE4E4E7), Color(0xFF141518), Color(0xFF9DB4FF)),
)

/** Temadan bağımsız seçilebilen vurgu renkleri (düğmeler, seçili öğeler, halka). İlki "temanın kendi rengi". */
val VurguRenkleri = listOf(
    Color.Unspecified, Color(0xFF7CF5C9), Color(0xFFFF9F43), Color(0xFFFFC24B), Color(0xFF6FB7FF),
    Color(0xFFB79CFF), Color(0xFFFF8AC2), Color(0xFFFF6B6B), Color(0xFFC6F36B), Color(0xFFECECEF),
)

/** Görüşme ekranındaki ışıma. */
enum class Isima { KISI, TEMA, YOK }

/** Görüşme ekranının teması. HAT bugünkü görünümdür ve varsayılandır. */
enum class GorusmeTemasi { HAT, HALKALAR, PANO, YILDIZ, KART, TOPO, KUM }

/**
 * Seçili tema ve arama ekranı seçenekleri. Compose durumu olduğundan değişince bütün ekranlar hemen yeniden çizilir;
 * her değişiklik [Tercih]'e yazılır.
 */
object Gorunum {
    private val _tema = mutableIntStateOf(0)
    private val _gelenArka = mutableIntStateOf(0)
    private val _gelenHareket = mutableStateOf(true)
    private var cevaplamalar by mutableStateOf(emptyMap<GelenArka, GelenCevaplama>())
    private val _akanYazi = mutableStateOf(false)
    private val _hepDik = mutableStateOf(false)
    private val _ikiAramaYanYana = mutableStateOf(false)
    private val _isima = mutableIntStateOf(0)
    private val _gorusmeTemasi = mutableIntStateOf(0)
    private val _kumDakika = mutableIntStateOf(10)
    private val _yuvarlak = mutableStateOf(true)
    private val _buyukAvatar = mutableStateOf(true)
    private val _iliskiSeridi = mutableStateOf(false)
    private val _avatarIzi = mutableStateOf(false)
    private val _atmosfer = mutableStateOf(false)
    private val _atmosferAfis = mutableStateOf(false)
    private val _tamEkran = mutableStateOf(false)
    private val _vurgu = mutableIntStateOf(0)
    private val _duvarVurgu = mutableStateOf(false)
    private val _duvarRengi = mutableStateOf<Color?>(null)
    private val _otoHoparlor = mutableStateOf(false)
    private val _baglaninca = mutableStateOf(true)
    private val _arkaPlan = mutableIntStateOf(0)
    private val _ozetModu = mutableIntStateOf(0)
    private val _otoTekrar = mutableIntStateOf(0)
    private val _koyuluk = mutableIntStateOf(45)
    private val _bulaniklik = mutableIntStateOf(1)
    private val _duvarRenkleri = mutableStateOf<List<Color>>(emptyList())
    /** Cihaz pencere bulanıklığını şu an destekliyor mu (Android 12+, güç tasarrufu ya da erişilebilirlik kapatabilir). */
    val bulaniklikDestekli = mutableStateOf(false)
    /**
     * Hat'ın bir ekranı (ana ekran ya da arama ekranı) görünür mü: saydam kartlar yalnız o zaman; hiçbiri açık değilken
     * başka uygulamaların üstünde duran yüzer pencereler opak kalır. Ekranlar [sayfaGorunur] ile bildirir.
     */
    val saydamSayfa = mutableStateOf(false)
    private val gorunurSayfalar = HashSet<Any>()

    /**
     * Etkinlik onStart'ta true, onStop'ta false bildirir. onPause'da değil: Android son görüntüyü ekran kapanırken alır
     * ve açılışta önce onu gösterir; o anda opağa dönülürse açılışta renkler değişir. Sayfalar ayrı ayrı tutulur, çünkü
     * bir ekrandan diğerine geçerken yenisi eskisi durmadan başlar.
     */
    fun sayfaGorunur(sayfa: Any, gorunur: Boolean) {
        if (gorunur) gorunurSayfalar += sayfa else gorunurSayfalar -= sayfa
        saydamSayfa.value = gorunurSayfalar.isNotEmpty()
    }
    private val rehberListesi = mutableStateOf(ListeGorunumu())
    private val aramalarListesi = mutableStateOf(ListeGorunumu())

    fun baslat() {
        _tema.intValue = Tercih.sayi("tema", 0).coerceIn(0, Temalar.size - 1)
        _gelenArka.intValue = Tercih.sayi("gelen_arka", 0).coerceIn(0, GelenArka.entries.size - 1)
        _gelenHareket.value = Tercih.sayi("gelen_hareket", 1) == 1
        val oncekiCevaplama = if (Tercih.sayi("kaydirici", 1) == 1) GelenCevaplama.KAYDIRICI else GelenCevaplama.YUVARLAK
        cevaplamalar = GelenArka.entries.associateWith { tema ->
            val varsayilan = when (tema) {
                GelenArka.YORUNGE -> GelenCevaplama.KAYDIRICI
                GelenArka.ISIK -> GelenCevaplama.GENIS
                else -> oncekiCevaplama
            }
            val saklanan = Tercih.sayi("gelen_cevaplama_" + tema.name, varsayilan.ordinal)
            GelenCevaplama.entries.getOrElse(saklanan) { varsayilan }
        }
        _akanYazi.value = Tercih.sayi("akan_yazi", 0) == 1
        _hepDik.value = Tercih.sayi("hep_dik", 0) == 1
        _ikiAramaYanYana.value = Tercih.sayi("iki_arama_yan_yana", 0) == 1
        _isima.intValue = Tercih.sayi("isima", 0).coerceIn(0, Isima.entries.size - 1)
        _gorusmeTemasi.intValue = Tercih.sayi("gorusme_temasi", 0).coerceIn(0, GorusmeTemasi.entries.size - 1)
        _kumDakika.intValue = Tercih.sayi("kum_dakika", 10).coerceIn(1, 120)
        _yuvarlak.value = Tercih.sayi("yuvarlak", 1) == 1
        _buyukAvatar.value = Tercih.sayi("buyuk_avatar", 1) == 1
        _iliskiSeridi.value = Tercih.sayi("iliski_seridi", 0) == 1
        _avatarIzi.value = Tercih.sayi("avatar_izi", 0) == 1
        _atmosfer.value = Tercih.sayi("atmosfer", 0) == 1
        _atmosferAfis.value = Tercih.sayi("atmosfer_afis", 0) == 1
        // Telefon kullanılırken gelen arama: One UI gibi varsayılan yüzen pencere. Eski "tam_ekran" tercihi varsayılanı
        // tam ekrandı ve çoğu kullanıcı hiç değiştirmedi; yeni anahtarla herkes yüzen pencereden başlar.
        _tamEkran.value = Tercih.sayi("kullanirken_tam_ekran", 0) == 1
        _vurgu.intValue = Tercih.sayi("vurgu", 0).coerceIn(0, VurguRenkleri.size - 1)
        _duvarVurgu.value = Tercih.sayi("vurgu_duvar", 0) == 1
        _otoHoparlor.value = Tercih.sayi("oto_hoparlor", 0) == 1
        _baglaninca.value = Tercih.sayi("baglaninca_titres", 1) == 1
        _arkaPlan.intValue = Tercih.sayi("arka_plan", 0).coerceIn(0, ArkaPlan.entries.size - 1)
        _ozetModu.intValue = Tercih.sayi("ozet_modu", 0).coerceIn(0, 2)
        _otoTekrar.intValue = Tercih.sayi("oto_tekrar", 0).coerceIn(0, 3)
        _koyuluk.intValue = Tercih.sayi("arka_koyuluk", 45).coerceIn(KOYULUK_EN_AZ, KOYULUK_EN_COK)
        _bulaniklik.intValue = Tercih.sayi("arka_bulaniklik", 1).coerceIn(0, 2)
        rehberListesi.value = ListeGorunumu.oku(ListeTuru.REHBER)
        aramalarListesi.value = ListeGorunumu.oku(ListeTuru.ARAMALAR)
        FolioAyar.baslat()
    }

    private fun listeDurumu(tur: ListeTuru) = when (tur) {
        ListeTuru.REHBER -> rehberListesi
        ListeTuru.ARAMALAR -> aramalarListesi
    }

    internal fun liste(tur: ListeTuru): ListeGorunumu = listeDurumu(tur).value

    internal fun listeGuncelle(tur: ListeTuru, gorunum: ListeGorunumu) {
        listeDurumu(tur).value = gorunum
        gorunum.kaydet(tur)
    }

    var tema: Int
        get() = _tema.intValue
        set(v) { _tema.intValue = v; Tercih.sayiYaz("tema", v) }
    val renk: TemaRenkleri get() = Temalar[_tema.intValue]
    /** 0: temanın kendi vurgusu; öteki: [VurguRenkleri] sırası. */
    var vurgu: Int
        get() = _vurgu.intValue
        set(v) { _vurgu.intValue = v; Tercih.sayiYaz("vurgu", v) }
    /** Açıkken vurgu rengi duvar kağıdından alınır ([duvarRenginiOku]); okunamazsa seçili vurgu kullanılır. */
    var duvarVurgu: Boolean
        get() = _duvarVurgu.value
        set(v) { _duvarVurgu.value = v; Tercih.sayiYaz("vurgu_duvar", if (v) 1 else 0) }
    val duvarRengi: Color? get() = _duvarRengi.value
    private val duvardan: Color? get() = _duvarRengi.value?.takeIf { _duvarVurgu.value }

    val vurguRengi: Color get() = duvardan ?: if (_vurgu.intValue == 0) renk.vurgu else VurguRenkleri[_vurgu.intValue]
    val vurguKoyu: Color get() = duvardan?.let { androidx.compose.ui.graphics.lerp(it, Color.Black, 0.88f) }
        ?: if (_vurgu.intValue == 0) renk.vurguKoyu
        else androidx.compose.ui.graphics.lerp(VurguRenkleri[_vurgu.intValue], Color.Black, 0.88f)

    /**
     * Duvar kağıdının baskın rengini okur (izin gerektirmez). Koyu zeminde okunur kalsın diye çok koyu renkler
     * açılır, çok soluk renkler biraz doyurulur.
     */
    fun duvarRenginiOku(c: android.content.Context) {
        // Önce duvar kağıdının kendi renkleri (ana ekran, yoksa kilit ekranı). Bazı telefonlarda (ör. Samsung'da
        // canlı/video duvar kağıdı ya da tema) bunlar boş döner; o zaman Android 12+'nın duvar kağıdından ürettiği
        // sistem renklerine (Material You) bakılır.
        val duvarin: List<Int> = runCatching {
            val wm = android.app.WallpaperManager.getInstance(c)
            val r = wm.getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)
                ?: wm.getWallpaperColors(android.app.WallpaperManager.FLAG_LOCK)
            r?.let { listOfNotNull(it.primaryColor, it.secondaryColor, it.tertiaryColor).map { k -> k.toArgb() } }
        }.getOrNull().orEmpty()
        // Mica ve yüzer kart yalnız duvar kağıdının kendi renklerini kullanır; okunamazsa eskisi gibi nane/mavi
        // yedeğe düşerler (sistem renkleri Mica'nın görünümünü değiştiriyordu). Sistem renkleri yalnız vurgu içindir.
        _duvarRenkleri.value = duvarin.map { Color(it) }
        val renkler = duvarin.ifEmpty { sistemRenkleri(c) }
        if (renkler.isEmpty()) { _duvarRengi.value = null; return }
        val secilen = renkler.take(2).maxByOrNull { renkCanliligi(it) } ?: renkler.first()
        val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(secilen, it) }
        hsv[1] = hsv[1].coerceIn(0.35f, 0.75f)
        hsv[2] = hsv[2].coerceAtLeast(0.86f)
        _duvarRengi.value = Color(android.graphics.Color.HSVToColor(hsv))
    }

    /** Android 12+: duvar kağıdından üretilen sistem vurgu renkleri. */
    private fun sistemRenkleri(c: android.content.Context): List<Int> {
        if (android.os.Build.VERSION.SDK_INT < 31) return emptyList()
        return runCatching {
            listOf(android.R.color.system_accent1_500, android.R.color.system_accent2_500, android.R.color.system_accent3_500)
                .map { c.getColor(it) }
        }.getOrDefault(emptyList())
    }

    private fun renkCanliligi(argb: Int): Float =
        FloatArray(3).also { android.graphics.Color.colorToHSV(argb, it) }.let { it[1] * it[2] }
    var gelenArka: GelenArka
        get() = GelenArka.entries[_gelenArka.intValue]
        set(v) { _gelenArka.intValue = v.ordinal; Tercih.sayiYaz("gelen_arka", v.ordinal) }
    var gelenHareket: Boolean
        get() = _gelenHareket.value
        set(v) { _gelenHareket.value = v; Tercih.sayiYaz("gelen_hareket", if (v) 1 else 0) }
    fun gelenCevaplama(tema: GelenArka): GelenCevaplama = cevaplamalar[tema] ?: GelenCevaplama.KAYDIRICI

    fun gelenTemasiniUygula(tema: GelenArka, cevaplama: GelenCevaplama) {
        cevaplamalar = cevaplamalar + (tema to cevaplama)
        Tercih.sayiYaz("gelen_cevaplama_" + tema.name, cevaplama.ordinal)
        gelenArka = tema
    }
    var akanYazi: Boolean
        get() = _akanYazi.value
        set(v) { _akanYazi.value = v; Tercih.sayiYaz("akan_yazi", if (v) 1 else 0) }
    /** Hep dik: telefon yan çevrilse de kapak ve iç ekranda uygulama dik kalır. */
    var hepDik: Boolean
        get() = _hepDik.value
        set(v) { _hepDik.value = v; Tercih.sayiYaz("hep_dik", if (v) 1 else 0) }
    /** Fold iç ekranında görüşmedeyken ikinci arama: ekran ikiye bölünür. Varsayılan kapalı (üstte kart). */
    var ikiAramaYanYana: Boolean
        get() = _ikiAramaYanYana.value
        set(v) { _ikiAramaYanYana.value = v; Tercih.sayiYaz("iki_arama_yan_yana", if (v) 1 else 0) }
    var isima: Isima
        get() = Isima.entries[_isima.intValue]
        set(v) { _isima.intValue = v.ordinal; Tercih.sayiYaz("isima", v.ordinal) }
    var gorusmeTemasi: GorusmeTemasi
        get() = GorusmeTemasi.entries[_gorusmeTemasi.intValue]
        set(v) { _gorusmeTemasi.intValue = v.ordinal; Tercih.sayiYaz("gorusme_temasi", v.ordinal) }
    /** Dolan kum temasında ekranın kaç dakikada dolacağı. */
    var kumDakika: Int
        get() = _kumDakika.intValue
        set(v) { _kumDakika.intValue = v.coerceIn(1, 120); Tercih.sayiYaz("kum_dakika", _kumDakika.intValue) }
    var yuvarlak: Boolean
        get() = _yuvarlak.value
        set(v) { _yuvarlak.value = v; Tercih.sayiYaz("yuvarlak", if (v) 1 else 0) }
    /** Gelen arama telefon açıkken de tam ekran mı açılır; değilse üstte bildirim olarak görünür (kilitliyken hep tam ekran). */
    var tamEkran: Boolean
        get() = _tamEkran.value
        set(v) { _tamEkran.value = v; Tercih.sayiYaz("kullanirken_tam_ekran", if (v) 1 else 0) }
    /** Görüşmede telefon kulaktan uzaklaşınca hoparlör açılır, kulağa gelince kapanır. */
    /** Giden arama karşı tarafça açılınca kısa titreşim. */
    var baglanincaTitres: Boolean
        get() = _baglaninca.value
        set(v) { _baglaninca.value = v; Tercih.sayiYaz("baglaninca_titres", if (v) 1 else 0) }

    var otoHoparlor: Boolean
        get() = _otoHoparlor.value
        set(v) { _otoHoparlor.value = v; Tercih.sayiYaz("oto_hoparlor", if (v) 1 else 0) }
    /** Uygulamanın arka planı: düz, duvar kâğıdı, bulanık duvar kâğıdı ya da Mica (duvar kâğıdı renklerinden). */
    var arkaPlan: ArkaPlan
        get() = ArkaPlan.entries[_arkaPlan.intValue]
        set(v) { _arkaPlan.intValue = v.ordinal; Tercih.sayiYaz("arka_plan", v.ordinal) }
    /** Duvar kâğıdı üstündeki koyu katmanın yüzdesi; yazılar açık duvar kâğıdında da okunsun diye en az %25. */
    var koyuluk: Int
        get() = _koyuluk.intValue
        set(v) { _koyuluk.intValue = v.coerceIn(KOYULUK_EN_AZ, KOYULUK_EN_COK); Tercih.sayiYaz("arka_koyuluk", _koyuluk.intValue) }
    /** 0 hafif, 1 orta, 2 yoğun. */
    var bulaniklik: Int
        get() = _bulaniklik.intValue
        set(v) { _bulaniklik.intValue = v.coerceIn(0, 2); Tercih.sayiYaz("arka_bulaniklik", _bulaniklik.intValue) }
    /** Bulanıklık yarıçapı (piksel), seçilen düzeye göre. */
    fun bulaniklikPiksel(yogunluk: Float): Int = ((when (_bulaniklik.intValue) { 0 -> 24; 1 -> 48; else -> 90 }) * yogunluk).toInt()
    /** Duvar kâğıdının baskın renkleri (Mica için; izin gerektirmez). */
    val duvarRenkleri: List<Color> get() = _duvarRenkleri.value
    /** Ana ekran saydam mı çizilir: arka plan düz değilse ve ana uygulama öndeyse. */
    val saydam: Boolean get() = saydamSayfa.value && _arkaPlan.intValue != 0

    /** Görüşme sonu özeti: 0 her zaman, 1 yalnız başarısız aramalarda, 2 kapalı. */
    var ozetModu: Int
        get() = _ozetModu.intValue
        set(v) { _ozetModu.intValue = v.coerceIn(0, 2); Tercih.sayiYaz("ozet_modu", _ozetModu.intValue) }
    /** Giden arama bağlanmazsa (meşgul, cevap yok…) otomatik tekrar arama sayısı; 0 kapalı. */
    var otoTekrar: Int
        get() = _otoTekrar.intValue
        set(v) { _otoTekrar.intValue = v.coerceIn(0, 3); Tercih.sayiYaz("oto_tekrar", _otoTekrar.intValue) }

    var buyukAvatar: Boolean
        get() = _buyukAvatar.value
        set(v) { _buyukAvatar.value = v; Tercih.sayiYaz("buyuk_avatar", if (v) 1 else 0) }

    /** Kişi sayfasında ilişki şeridi (varsayılan kapalı). */
    var iliskiSeridi: Boolean
        get() = _iliskiSeridi.value
        set(v) { _iliskiSeridi.value = v; Tercih.sayiYaz("iliski_seridi", if (v) 1 else 0) }
    /** Fotoğrafı olmayan kişinin avatarında baş harfler yerine kişinin Hat izi ([HatIzi]). Varsayılan kapalı. */
    var avatarIzi: Boolean
        get() = _avatarIzi.value
        set(v) { _avatarIzi.value = v; Tercih.sayiYaz("avatar_izi", if (v) 1 else 0) }
    /** Atmosfer: gelen aramada temanın zemini günün saatine göre gökyüzü olur. */
    var atmosfer: Boolean
        get() = _atmosfer.value
        set(v) { _atmosfer.value = v; Tercih.sayiYaz("atmosfer", if (v) 1 else 0) }
    /** Atmosfer açıkken afişin ve videonun üstüne de saatin ışığı düşer. */
    var atmosferAfis: Boolean
        get() = _atmosferAfis.value
        set(v) { _atmosferAfis.value = v; Tercih.sayiYaz("atmosfer_afis", if (v) 1 else 0) }
}

enum class ArkaPlan { DUZ, DUVAR, BULANIK, MICA }
const val KOYULUK_EN_AZ = 25
const val KOYULUK_EN_COK = 90

/** Tasarımdaki renkler; tema renkleri seçili temadan okunur. */
object Renk {
    private val t get() = Gorunum.renk
    val Zemin get() = t.zemin
    val Yuzey get() = t.yuzey
    val Yuzey2 get() = t.yuzey2
    /** Saydam arka planda kartlar yarı saydam cam olur; arama ekranlarında ve düz arka planda opak. */
    val Kart get() = if (Gorunum.saydam) t.kart.copy(alpha = if (Gorunum.arkaPlan == ArkaPlan.DUVAR) 0.72f else 0.55f) else t.kart
    /** Sayfanın üstünde doğrudan duran küçük yüzeyler (arama kutusu, süzgeç çubuğu): saydam arka planda cam. */
    val YuzeyCam get() = if (Gorunum.saydam) t.yuzey.copy(alpha = 0.55f) else t.yuzey
    /** Alttan açılan sayfalar ve iletişim kutuları: her zaman opak. */
    val KartOpak get() = t.kart
    /** Sayfaların zemini: saydam arka planda boş (arkadaki duvar kâğıdı / Mica görünür). */
    val Sayfa get() = if (Gorunum.saydam) Color.Transparent else t.zemin
    /** Üste yapışan çubuklar (küçük başlık, harf başlığı) için zemin. */
    val Cubuk get() = if (Gorunum.saydam) t.zemin.copy(alpha = 0.62f) else t.zemin.copy(alpha = 0.985f)
    val Cizgi get() = t.cizgi
    val Cizgi2 get() = t.cizgi2
    val Cizgi3 get() = t.cizgi3
    val Basili get() = t.cizgi
    val Metin get() = t.metin
    val Metin2 get() = t.metin2
    val Soluk get() = t.soluk
    val Soluk2 get() = t.soluk2
    val Nane get() = Gorunum.vurguRengi
    val NaneKoyu get() = Gorunum.vurguKoyu
    val Bebek get() = t.vurgu2
    val Kirmizi = Color(0xFFFF5A5A)
    val KirmiziAcik = Color(0xFFFF8A8A)
    val KirmiziKoyu = Color(0xFF1A0505)
    val Rozet = Color(0xFFFF6B6B)
    val Mavi = Color(0xFF9DB4FF)
    val Sari = Color(0xFFF5D76E)
    val Siyah10 = Color(0xFF0A0A0A)

    /** Kişi kartlarının renkleri; ada göre sabit seçilir. */
    val kisiler = listOf(
        Color(0xFFF5C2A8), Color(0xFFA8D8F5), Color(0xFFD7C2F5), Color(0xFFC9F5A8),
        Color(0xFFF5E1A8), Color(0xFFF5A8C4), Color(0xFFA8F5E0)
    )

    fun kisi(ad: String): Color =
        if (ad.isBlank() || ad.first().isDigit() || ad.first() == '+') Color(0xFF3A3A40)
        else kisiler[(ad.hashCode() and 0x7fffffff) % kisiler.size]
}

/**
 * Uygulama yazı tipi: Manrope, her ağırlık ayrı sabit dosya. (Değişken Inter dosyasında bazı cihazlar ağırlığı
 * uygulamıyor, her şey aynı kalınlıkta çıkıyordu.) 900 istenirse en yakın 800 kullanılır.
 */
val Manrope = FontFamily(
    Font(R.font.manrope_300, FontWeight.Light), Font(R.font.manrope_400, FontWeight.Normal),
    Font(R.font.manrope_500, FontWeight.Medium), Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold), Font(R.font.manrope_800, FontWeight.ExtraBold),
)

fun yazi(boyut: TextUnit, kalinlik: Int = 600, renk: Color = Renk.Metin, aralik: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontFamily = Manrope, fontSize = boyut, fontWeight = FontWeight(kalinlik), color = renk, letterSpacing = aralik)

/** Bölüm başlığı: 13 px, kalın, büyük harf, aralıklı. */
val BolumBasligi get() = TextStyle(fontFamily = Manrope, fontSize = 13.sp, fontWeight = FontWeight(700), color = Renk.Soluk,
    letterSpacing = 1.04.sp)

fun bashHarfler(ad: String): String {
    if (ad.isBlank() || ad.first().isDigit() || ad.first() == '+') return "#"
    val p = ad.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (p.size == 1) p[0].take(1).uppercase() else (p[0].take(1) + p.last().take(1)).uppercase()
}

/** Tasarımdaki satır içi SVG simgeleri (24×24 bakış kutusu). */
object Simge {
    const val TELEFON = "M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"
    const val MESAJ = "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"
    const val YILDIZ = "m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z"
    const val ARA = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14 M20 20l-3.5-3.5"
    const val GERI = "m15 18-6-6 6-6"
    const val YAPISTIR = "M9 4h6v3H9z M8 5H6a1 1 0 0 0-1 1v14a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V6a1 1 0 0 0-1-1h-2"
    const val PAYLAS = "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6z M8.6 13.5l6.8 4 M15.4 6.5l-6.8 4"
    const val SAG_OK = "M9 5l7 7-7 7"
    const val GELEN_OK = "M17 7 7 17 M16 17H7V8"
    const val GIDEN_OK = "M7 17 17 7 M8 7h9v9"
    const val CEVAPSIZ_OK = "M3 7l6 6 4-4 8 8 M3 12V7h5"
    const val KOPYALA = "M11 9h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"
    const val KISI = "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8 M4 21a8 8 0 0 1 16 0"
    const val SIL = "M21 4H8l-7 8 7 8h13a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2z M18 9l-6 6 M12 9l6 6"
    const val GONDER = "M22 2 11 13 M22 2l-7 20-4-9-9-4z"
    const val AYAR = "M4 6h10 M18 6h2 M16 4a2 2 0 1 0 0 4a2 2 0 1 0 0-4 M4 12h4 M12 12h8 M10 10a2 2 0 1 0 0 4a2 2 0 1 0 0-4 M4 18h12 M18 16a2 2 0 1 0 0 4a2 2 0 1 0 0-4"
    const val SESSIZ = "M11 5 6 9H2v6h4l5 4V5z M23 9l-6 6 M17 9l6 6"
    const val SAAT = "M12 5a8 8 0 1 0 0 16a8 8 0 1 0 0-16 M12 9v4l2 2 M5 3 2 6 M22 6l-3-3"
    const val MIKROFON = "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3z M19 10v2a7 7 0 0 1-14 0v-2 M12 19v3"
    const val MIKROFON_KAPALI = "M2 2l20 20 M9 9v3a3 3 0 0 0 5.1 2.1 M15 9.3V5a3 3 0 0 0-5.9-.6 M17 16.9A7 7 0 0 1 5 12v-2 M19 10v2a7 7 0 0 1-.1 1.2 M12 19v3"
    const val HOPARLOR = "M11 5 6 9H2v6h4l5 4V5z M15.5 8.5a5 5 0 0 1 0 7 M19 5a10 10 0 0 1 0 14"
    const val EKSI = "M5 12h14"
    const val BEKLET = "M9 5v14 M15 5v14"
    const val ARTI = "M12 5v14 M5 12h14"
    const val BIRLESTIR = "M6 3v6a6 6 0 0 0 6 6 M18 3v6a6 6 0 0 1-6 6 M12 15v6"
    const val DEGISTIR = "M7 4 3 8l4 4 M3 8h14 M17 20l4-4-4-4 M21 16H7"
    const val ENGEL = "M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18 M5.6 5.6l12.8 12.8"
    const val VIDEO = "M23 7l-7 5 7 5V7z M3 5h11a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z"
    const val KALEM = "M12 20h9 M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"
    const val KISI_EKLE = "M10 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8 M2 21a8 8 0 0 1 13.3-6 M19 14v6 M16 17h6"
    const val TELEFON_KUCUK = "M9.5 2h5A2.5 2.5 0 0 1 17 4.5v15a2.5 2.5 0 0 1-2.5 2.5h-5A2.5 2.5 0 0 1 7 19.5v-15A2.5 2.5 0 0 1 9.5 2z M11 18h2"
    const val UYARI = "M12 9v4 M12 17h.01 M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z"
    const val TAMAM = "M20 6 9 17l-5-5"
    const val YUKARI = "M12 19V5 M5 12l7-7 7 7"
    const val TUS_TAKIMI = "M6 5h.01 M12 5h.01 M18 5h.01 M6 11h.01 M12 11h.01 M18 11h.01 M6 17h.01 M12 17h.01 M18 17h.01 M12 22h.01"
    const val DAHA = "M5 12h.01 M12 12h.01 M19 12h.01"
    const val KAPAT = "M18 6 6 18 M6 6l12 12"
    const val COP = "M4 7h16 M10 11v6 M14 11v6 M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2-2l1-12 M9 7V4h6v3"
    const val KISI_DOLU = "M12 3.5a4.5 4.5 0 1 1 0 9a4.5 4.5 0 1 1 0-9z M3.5 21a8.5 8.5 0 0 1 17 0z"
    const val WIFI = "M5 12.6a10 10 0 0 1 14 0 M8.5 16.1a5 5 0 0 1 7 0 M2 8.8a15 15 0 0 1 20 0 M12 20h.01"
    const val BLUETOOTH = "m6.5 6.5 11 11L12 23V1l5.5 5.5-11 11"
    const val KULAKLIK = "M3 18v-6a9 9 0 0 1 18 0v6 M21 19a2 2 0 0 1-2 2h-1a2 2 0 0 1-2-2v-3a2 2 0 0 1 2-2h3z M3 19a2 2 0 0 0 2 2h1a2 2 0 0 0 2-2v-3a2 2 0 0 0-2-2H3z"
    const val BUYUT = "M15 3h6v6 M9 21H3v-6 M21 3l-7 7 M3 21l7-7"
    const val KISILER = "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2 M9 7a4 4 0 1 0 0-8a4 4 0 1 0 0 8 M22 21v-2a4 4 0 0 0-3-3.87 M16 3.13a4 4 0 0 1 0 7.75"
}

@Composable
fun ikon(yol: String, dolu: Boolean = false, kalinlik: Float = 2f): ImageVector = remember(yol, dolu, kalinlik) {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        addPath(
            pathData = addPathNodes(yol),
            pathFillType = PathFillType.NonZero,
            fill = if (dolu) SolidColor(Color.White) else null,
            stroke = if (dolu) null else SolidColor(Color.White),
            strokeLineWidth = if (dolu) 0f else kalinlik,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

@Composable
fun Ikon(yol: String, renk: Color, boyut: Dp = 22.dp, dolu: Boolean = false, kalinlik: Float = 2f, modifier: Modifier = Modifier) {
    Icon(ikon(yol, dolu, kalinlik), contentDescription = null, tint = renk, modifier = modifier.size(boyut))
}

/**
 * Kişi görseli: rehberde fotoğrafı varsa o, yoksa renkli zemin ve baş harfler (tasarımdaki gibi).
 * [numara] verilirse kişi numaradan, verilmezse addan bulunur.
 */
@Composable
fun Avatar(ad: String, boyut: Dp, sekil: Shape = CircleShape, yaziBoyutu: TextUnit = (boyut.value * 0.35f).sp,
           yaziRengi: Color = Color.Unspecified, kalinlik: Int = 700, modifier: Modifier = Modifier, numara: String? = null) {
    val foto = kisiFotosu(ad, numara)
    val harfler = bashHarfler(ad)
    val adsiz = harfler == "#"
    // Hat izi açıksa fotoğrafsız (adı olan) kişide harfler yerine kişinin izi; numara verilmemişse rehberdeki numarası.
    val iz = if (foto == null && !adsiz && Gorunum.avatarIzi) izAnahtari(ad, numara) else null
    // Fotoğrafsız kişi: kendi renginde yumuşak degrade, baş harfler aynı tonun koyusuyla. Adsız numara: kişi silueti.
    val renk = if (adsiz) Color(0xFF8E9AAF) else Renk.kisi(ad)
    val on = if (yaziRengi != Color.Unspecified) yaziRengi else androidx.compose.ui.graphics.lerp(renk, Color.Black, 0.68f)
    Box(
        modifier
            .size(boyut)
            .clip(sekil)
            .then(if (iz != null) Modifier.background(izZemini(iz)) else Modifier.background(Brush.linearGradient(listOf(
                androidx.compose.ui.graphics.lerp(renk, Color.White, 0.18f),
                androidx.compose.ui.graphics.lerp(renk, Color.Black, 0.12f),
            )))),
        contentAlignment = Alignment.Center
    ) {
        when {
            foto != null -> androidx.compose.foundation.Image(foto, null, Modifier.matchParentSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            iz != null -> IzAvatarIci(iz, boyut, Modifier.matchParentSize())
            adsiz -> Ikon(Simge.KISI_DOLU, on, boyut * 0.56f, dolu = true)
            else -> androidx.compose.material3.Text(harfler, style = yazi(yaziBoyutu, kalinlik, on))
        }
        Box(Modifier.matchParentSize().border(1.dp, if (iz != null) HatIzi.renk(iz).copy(alpha = 0.33f) else Color.White.copy(alpha = 0.14f), sekil))
    }
}

/** İzin anahtarı: verilen numara, yoksa addan bulunan kişinin numarası, o da yoksa ad. */
@Composable
internal fun izAnahtari(ad: String, numara: String?): String {
    if (!numara.isNullOrBlank()) return numara
    val rehber by com.erkan.hat.Telefon.rehber.collectAsState()
    return remember(ad, rehber) { com.erkan.hat.Telefon.kisiAdla(ad)?.numara ?: ad }
}

@Composable
fun kisiFotosu(ad: String, numara: String?, portre: Boolean = false): androidx.compose.ui.graphics.ImageBitmap? {
    val rehber by com.erkan.hat.Telefon.rehber.collectAsState()
    val surum by com.erkan.hat.Foto.surum.collectAsState()
    val kisi = remember(ad, numara, rehber) {
        (numara?.let { com.erkan.hat.Telefon.kisiBul(it) } ?: com.erkan.hat.Telefon.kisiAdla(ad))?.takeIf { it.foto && it.kisiId > 0 }
    } ?: return null
    return androidx.compose.runtime.key(kisi.kisiId, portre, surum) {
        val hazir = com.erkan.hat.Foto.bellekte(kisi.kisiId, portre)
        val b by produceState(hazir) {
            if (value == null) value = withContext(Dispatchers.IO) { com.erkan.hat.Foto.yukle(kisi.kisiId, portre) }
        }
        b
    }
}

val Yuvarlak16 = RoundedCornerShape(16.dp)
val Yuvarlak22 = RoundedCornerShape(22.dp)
val Yuvarlak26 = RoundedCornerShape(26.dp)
