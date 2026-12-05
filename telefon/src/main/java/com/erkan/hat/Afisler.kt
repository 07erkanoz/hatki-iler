package com.erkan.hat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import com.erkan.hat.ui.GelenArka
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Arama afişinin arka planı: rehberdeki fotoğraf, galeriden seçilen resim, hazır renk paleti, sırayla değişen
 * resimler (slayt) ya da sessiz döngüde oynayan video.
 */
enum class AfisTuru { FOTO, RESIM, RENK, SLAYT, VIDEO }

/** Kişiye özel afişli gelen aramada temanın animasyonu nerede durur. Sıra numarası saklanır: sona ekle. */
enum class AfisEkrani(@param:androidx.annotation.StringRes val ad: Int, @param:androidx.annotation.StringRes val aciklama: Int) {
    /** Ekranın kenarı tema renginde ışıldar; yüz açık kalır. */
    KENAR(R.string.afis_ekrani_kenar, R.string.afis_ekrani_kenar_aciklama),
    /** Temanın animasyonu adın üstünde küçük bir halkada, ortasında rehber fotoğrafı. */
    HALKA(R.string.afis_ekrani_halka, R.string.afis_ekrani_halka_aciklama),
    /** Eski görünüm: animasyon ekranın üst üçte birinde. */
    KLASIK(R.string.afis_ekrani_klasik, R.string.afis_ekrani_klasik_aciklama),
}

/**
 * Kişiye özel gelen arama görünümü. [tema] null ise Ayarlar'daki gelen arama teması oynar.
 * Afişi olmayan kişiler eskisi gibi Ayarlar'daki temayla açılır.
 */
data class Afis(val tur: AfisTuru, val palet: Int = 0, val tema: GelenArka? = null, val adet: Int = 0, val numara: String = "",
                /** Videoda oynayan 15 sn'lik bölümün başı ve kapak karesinin zamanı (ms); videonun dosya adı. */
                val baslangicMs: Long = 0, val kapakMs: Long = 0, val videoAdi: String = "",
                /** Videonun sesi (seçili bölüm) kişinin zil sesi olsun mu; yalnız kişiye özel videoda. */
                val zilSesi: Boolean = false)

/** Seçilen videonun süresi ve diskte kapladığı yer. */
data class VideoBilgisi(val sureMs: Long, val boyut: Long)

/** Hazır renk paletleri: radyal ışık merkezinden kenara (sıcak sahil, gece mavisi, orman, lavanta). */
val AfisPaletleri: List<IntArray> = listOf(
    intArrayOf(0xFFFFD29A.toInt(), 0xFFF08A5D.toInt(), 0xFF7A3550.toInt(), 0xFF1B0F1E.toInt()),
    intArrayOf(0xFF7AA8FF.toInt(), 0xFF3B4FB8.toInt(), 0xFF12163A.toInt(), 0xFF05060F.toInt()),
    intArrayOf(0xFFB6F0A8.toInt(), 0xFF3F9A6A.toInt(), 0xFF0F3A2C.toInt(), 0xFF04110C.toInt()),
    intArrayOf(0xFFF1C6FF.toInt(), 0xFFA073E0.toInt(), 0xFF3A2468.toInt(), 0xFF0C0818.toInt()),
)

object Afisler {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("afisler", Context.MODE_PRIVATE) }
    private val _surum = MutableStateFlow(0)
    /** Her değişiklikte artar; önizlemeler ve resimler yeniden yüklenir. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { ctx = c.applicationContext }

    /** Genel video: kendine özel görseli olmayan herkes için; kişi afişleriyle aynı dosya düzeninde "_genel" adıyla saklanır. */
    const val GENEL = "_genel"

    private fun anahtar(numara: String) = if (numara == GENEL) GENEL else numaraAnahtari(numara)

    fun oku(numara: String): Afis? {
        if (!::ctx.isInitialized) return null
        val k = anahtar(numara).ifBlank { return null }
        val p = sp.getString(k, null)?.split('|') ?: return null
        val tur = AfisTuru.entries.firstOrNull { it.name == p.getOrNull(0) } ?: return null
        return Afis(tur, p.getOrNull(1)?.toIntOrNull()?.coerceIn(0, AfisPaletleri.lastIndex) ?: 0,
            GelenArka.entries.firstOrNull { it.name == p.getOrNull(2) }, p.getOrNull(3)?.toIntOrNull() ?: 0,
            p.getOrNull(4)?.takeIf { it.isNotBlank() } ?: numara,
            p.getOrNull(5)?.toLongOrNull() ?: 0, p.getOrNull(6)?.toLongOrNull() ?: 0, p.getOrNull(7).orEmpty(),
            p.getOrNull(8) == "1")
    }

    /** Afişi olan bütün kişiler (Ayarlar > Arama görselleri listesi için). */
    fun hepsi(): List<Afis> {
        if (!::ctx.isInitialized) return emptyList()
        return sp.all.keys.filter { it.isNotBlank() && !it.startsWith("_") }.mapNotNull { k ->
            val p = (sp.all[k] as? String)?.split('|') ?: return@mapNotNull null
            val n = p.getOrNull(4)?.takeIf { it.isNotBlank() } ?: k
            oku(n)?.copy(numara = n)
        }
    }

    fun yaz(numara: String, afis: Afis?) {
        val k = anahtar(numara).ifBlank { return }
        val eski = oku(numara)
        sp.edit().apply {
            if (afis == null) remove(k)
            else putString(k, listOf(afis.tur.name, afis.palet.toString(), afis.tema?.name.orEmpty(), afis.adet.toString(),
                numara, afis.baslangicMs.toString(), afis.kapakMs.toString(), afis.videoAdi.replace('|', ' '),
                if (afis.zilSesi) "1" else "0").joinToString("|"))
        }.apply()
        // Artık kullanılmayan dosyalar silinir (tür değişince eski resim, slayt ya da video yer kaplamasın).
        if (afis == null || afis.tur != AfisTuru.RESIM) resimDosyasi(numara).delete()
        if (afis == null || afis.tur != AfisTuru.VIDEO) { videoDosyasi(numara).delete(); kapakDosyasi(numara).delete() }
        // Video sesi zil sesiyse: kapatılınca, video ya da bölüm değişince rehberdeki zil sesi güncellenir.
        if (numara != GENEL) VideoZili.degisti(ctx, numara, eski, afis)
        val slayt = if (afis?.tur == AfisTuru.SLAYT) afis.adet else 0
        for (i in slayt until maxOf(eski?.adet ?: 0, SLAYT_EN_COK)) slaytDosyasi(numara, i).delete()
        _surum.value++
    }

    private fun klasor() = File(ctx.filesDir, "afis").apply { mkdirs() }
    fun slaytDosyasi(numara: String, i: Int) = File(klasor(), anahtar(numara) + "_s$i.jpg")
    fun videoDosyasi(numara: String) = File(klasor(), anahtar(numara) + ".mp4")
    fun kapakDosyasi(numara: String) = File(klasor(), anahtar(numara) + "_kapak.jpg")

    /** Afiş dosyalarının diskte kapladığı alan (bayt). */
    fun kullanilanAlan(): Long = if (!::ctx.isInitialized) 0 else klasor().listFiles()?.sumOf { it.length() } ?: 0

    /** Seçilen resimleri slaytın sonuna ekler (en çok [SLAYT_EN_COK]); yeni resim sayısını döner, hata olursa null. */
    suspend fun slaytEkle(numara: String, kaynaklar: List<Uri>, mevcut: Int): Int? = withContext(Dispatchers.IO) {
        var adet = mevcut.coerceIn(0, SLAYT_EN_COK)
        for (u in kaynaklar) {
            if (adet >= SLAYT_EN_COK) break
            if (resimKopyala(u, slaytDosyasi(numara, adet))) adet++
        }
        if (adet == mevcut) null else adet
    }

    /** Slayttan [i]. resmi çıkarır, arkadakileri bir öne kaydırır; kalan resim sayısını döner. */
    suspend fun slaytSil(numara: String, i: Int, adet: Int): Int = withContext(Dispatchers.IO) {
        slaytDosyasi(numara, i).delete()
        for (j in i + 1 until adet) slaytDosyasi(numara, j).renameTo(slaytDosyasi(numara, j - 1))
        (adet - 1).coerceAtLeast(0)
    }

    /** Slayt resimleri, sırayla (arka planda çağır). */
    suspend fun slaytResimleri(numara: String, adet: Int, sinir: Int = 1600): List<Bitmap> = withContext(Dispatchers.IO) {
        (0 until adet).mapNotNull { i -> slaytDosyasi(numara, i).takeIf { it.exists() }?.let { kucult(it, sinir) } }
    }

    /**
     * Galeriden seçilen videoyu uygulamanın alanına kopyalar ve ilk karesini kapak olarak saklar. Çok büyük dosya
     * ([VIDEO_EN_BUYUK]) ya da okunamayan video kabul edilmez.
     */
    suspend fun videoKaydet(numara: String, kaynak: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val boyut = ctx.contentResolver.openAssetFileDescriptor(kaynak, "r")?.use { it.length } ?: -1L
            if (boyut > VIDEO_EN_BUYUK) return@runCatching false
            val gecici = File(klasor(), anahtar(numara) + ".tmp")
            ctx.contentResolver.openInputStream(kaynak)?.use { g -> gecici.outputStream().use { g.copyTo(it) } } ?: return@runCatching false
            val kapak = android.media.MediaMetadataRetriever().run {
                try { setDataSource(gecici.path); getFrameAtTime(0) } finally { release() }
            }
            if (kapak == null) { gecici.delete(); return@runCatching false }
            val olcek = minOf(1f, 1280f / maxOf(kapak.width, kapak.height))
            val kucuk = if (olcek < 1f) Bitmap.createScaledBitmap(kapak, (kapak.width * olcek).toInt(), (kapak.height * olcek).toInt(), true) else kapak
            kapakDosyasi(numara).outputStream().use { kucuk.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            gecici.renameTo(videoDosyasi(numara))
        }.getOrDefault(false)
    }

    /** Videonun süresi ve boyutu (arka planda çağır). */
    suspend fun videoBilgisi(numara: String): VideoBilgisi? = withContext(Dispatchers.IO) {
        val f = videoDosyasi(numara).takeIf { it.exists() } ?: return@withContext null
        runCatching {
            android.media.MediaMetadataRetriever().run {
                try {
                    setDataSource(f.path)
                    VideoBilgisi(extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0, f.length())
                } finally { release() }
            }
        }.getOrNull()
    }

    /** Videonun verilen zamanlardaki kareleri, en uzun kenarı [sinir] px (film şeridi, kapak seçimi). */
    suspend fun videoKareleri(numara: String, zamanlar: List<Long>, sinir: Int = 160): List<Bitmap?> = withContext(Dispatchers.IO) {
        val f = videoDosyasi(numara).takeIf { it.exists() } ?: return@withContext zamanlar.map { null }
        runCatching {
            android.media.MediaMetadataRetriever().run {
                try {
                    setDataSource(f.path)
                    zamanlar.map { ms -> runCatching { kareAl(this, ms, sinir) }.getOrNull() }
                } finally { release() }
            }
        }.getOrDefault(zamanlar.map { null })
    }

    private fun kareAl(r: android.media.MediaMetadataRetriever, ms: Long, sinir: Int): Bitmap? {
        val ham = r.getFrameAtTime(ms * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
        val olcek = minOf(1f, sinir.toFloat() / maxOf(ham.width, ham.height))
        return if (olcek < 1f) Bitmap.createScaledBitmap(ham, (ham.width * olcek).toInt().coerceAtLeast(1),
            (ham.height * olcek).toInt().coerceAtLeast(1), true) else ham
    }

    /** Kapak resmini videonun [ms] anındaki kareden yeniden üretir (kilit ekranı, pil tasarrufu, rehber fotoğrafı). */
    suspend fun kapakYap(numara: String, ms: Long): Boolean = withContext(Dispatchers.IO) {
        val f = videoDosyasi(numara).takeIf { it.exists() } ?: return@withContext false
        runCatching {
            val kare = android.media.MediaMetadataRetriever().run {
                try { setDataSource(f.path); kareAl(this, ms, 1280) } finally { release() }
            } ?: return@runCatching false
            kapakDosyasi(numara).outputStream().use { kare.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            _surum.value++
            true
        }.getOrDefault(false)
    }

    private fun resimKopyala(kaynak: Uri, hedef: File): Boolean = runCatching {
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, kaynak)) { d, bilgi, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val en = bilgi.size.width; val boy = bilgi.size.height; val uzun = maxOf(en, boy)
            if (uzun > 1600) d.setTargetSize((en * 1600f / uzun).toInt(), (boy * 1600f / uzun).toInt())
        }
        hedef.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        true
    }.getOrDefault(false)

    private fun kucult(f: File, sinir: Int): Bitmap? = runCatching {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(f.path, o)
        var oran = 1
        while (maxOf(o.outWidth, o.outHeight) / (oran * 2) >= sinir) oran *= 2
        android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = oran })
    }.getOrNull()

    // Genel ayarlar (Ayarlar > Arama görselleri). Compose durumu: değişince ekranlar hemen yenilenir.
    private val ayar by lazy { ctx.getSharedPreferences("afis_ayar", Context.MODE_PRIVATE) }
    private fun bayrak(ad: String, varsayilan: Boolean) = androidx.compose.runtime.mutableStateOf(
        if (::ctx.isInitialized) ayar.getBoolean(ad, varsayilan) else varsayilan)
    private val _kullan by lazy { bayrak("kullan", true) }
    private val _gorusmede by lazy { bayrak("gorusmede", true) }
    private val _kilitte by lazy { bayrak("kilitte", true) }
    private val _pilde by lazy { bayrak("pilde", false) }
    private val _genelKayitsiz by lazy { bayrak("genel_kayitsiz", false) }
    private val _sure by lazy { androidx.compose.runtime.mutableIntStateOf(if (::ctx.isInitialized) ayar.getInt("sure", 1) else 1) }
    private val _ekranStili by lazy { androidx.compose.runtime.mutableIntStateOf(if (::ctx.isInitialized) ayar.getInt("ekran_stili", 0) else 0) }
    private val _afisRengi by lazy { bayrak("afis_rengi", false) }
    private val _yuzuOneAl by lazy { bayrak("yuzu_one_al", true) }
    /** Kişiye özel afişli gelen aramanın görünümü (genel videoyu etkilemez). */
    var ekranStili: AfisEkrani
        get() = AfisEkrani.entries.getOrElse(_ekranStili.intValue) { AfisEkrani.KENAR }
        set(v) { _ekranStili.intValue = v.ordinal; ayar.edit().putInt("ekran_stili", v.ordinal).apply() }
    /** Ad ve düğmeler afişin baskın rengini alsın mı. */
    var afisRengi: Boolean get() = _afisRengi.value; set(v) { _afisRengi.value = v; ayar.edit().putBoolean("afis_rengi", v).apply() }
    /** Geniş ekranda afiş, yüz sol sütunda kalacak şekilde kaysın mı. */
    var yuzuOneAl: Boolean get() = _yuzuOneAl.value; set(v) { _yuzuOneAl.value = v; ayar.edit().putBoolean("yuzu_one_al", v).apply() }
    /** Arama görselleri (afişler) kullanılsın mı; kapalıysa her kişi Ayarlar'daki temayla açılır. */
    var kullan: Boolean get() = _kullan.value; set(v) { _kullan.value = v; ayar.edit().putBoolean("kullan", v).apply() }
    /** Genel video rehberde kayıtlı olmayan numaralar arayınca da oynasın mı. */
    var genelKayitsiz: Boolean get() = _genelKayitsiz.value
        set(v) { _genelKayitsiz.value = v; ayar.edit().putBoolean("genel_kayitsiz", v).apply() }

    /** Genel video (yoksa ya da dosyası silinmişse null). */
    fun genel(): Afis? = oku(GENEL)?.takeIf { it.tur == AfisTuru.VIDEO && videoDosyasi(GENEL).exists() }

    /** Bu numaraya genel video oynar mı: genel video varsa, görseller açıksa ve numara rehberdeyse (ya da kayıtsızlara da açıksa). */
    fun genelFor(numara: String): Afis? {
        val g = genel() ?: return null
        if (!kullan) return null
        val kayitli = numara.isNotBlank() && runCatching { Telefon.kisiBul(numara) != null }.getOrDefault(false)
        return g.takeIf { kayitli || genelKayitsiz }
    }

    /** Gelen aramada kullanılacak afiş: kişinin kendisi, yoksa genel video. */
    fun gelenAfisi(numara: String): Afis? = oku(numara) ?: genelFor(numara)

    /** Görüşme ekranında avatarın yerinde de afiş gösterilsin mi. */
    var gorusmede: Boolean get() = _gorusmede.value; set(v) { _gorusmede.value = v; ayar.edit().putBoolean("gorusmede", v).apply() }
    /** Ekran kilitliyken video oynasın mı (kapalıysa kapak resmi). */
    var kilitte: Boolean get() = _kilitte.value; set(v) { _kilitte.value = v; ayar.edit().putBoolean("kilitte", v).apply() }
    /** Pil tasarrufu açıkken de video oynasın mı (varsayılan kapalı: kapak resmi). */
    var pilde: Boolean get() = _pilde.value; set(v) { _pilde.value = v; ayar.edit().putBoolean("pilde", v).apply() }
    /** Slayt geçiş süresi seçimi: [SLAYT_SURELERI] içindeki sıra. */
    var sureSecimi: Int get() = _sure.intValue; set(v) { _sure.intValue = v; ayar.edit().putInt("sure", v).apply() }
    val slaytSuresiMs: Long get() = SLAYT_SURELERI[sureSecimi.coerceIn(SLAYT_SURELERI.indices)] * 1000L

    /** Şu an video oynatılabilir mi: kilit ekranı ve pil tasarrufu ayarlarına göre. */
    fun videoOynasin(): Boolean {
        if (!::ctx.isInitialized) return false
        val kilitli = ctx.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true
        val tasarruf = ctx.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true
        return (!kilitli || kilitte) && (!tasarruf || pilde)
    }

    const val SLAYT_EN_COK = 10
    const val VIDEO_EN_BUYUK = 80L * 1024 * 1024
    /** Videonun döngüde oynayan bölümü: baştan en çok bu kadar. */
    const val VIDEO_SURE_MS = 15_000L
    val SLAYT_SURELERI = intArrayOf(3, 4, 6, 8)

    fun resimDosyasi(numara: String) = File(klasor(), anahtar(numara) + ".jpg")

    /** Galeriden seçilen resmi en uzun kenarı 1600 px olacak şekilde küçültüp uygulamanın kendi alanına kopyalar. */
    suspend fun resimKaydet(numara: String, kaynak: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, kaynak)) { d, bilgi, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val en = bilgi.size.width; val boy = bilgi.size.height; val uzun = maxOf(en, boy)
                if (uzun > 1600) d.setTargetSize((en * 1600f / uzun).toInt(), (boy * 1600f / uzun).toInt())
            }
            resimDosyasi(numara).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            true
        }.getOrDefault(false)
    }

    /** Afişin gelen arama ekranında tam ekran gösterilecek görseli (rehber fotoğrafı ayrıca yüklenir). */
    suspend fun gorsel(numara: String, afis: Afis): Bitmap? = withContext(Dispatchers.IO) {
        when (afis.tur) {
            AfisTuru.FOTO -> null
            AfisTuru.RESIM -> runCatching {
                resimDosyasi(numara).takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
            }.getOrNull()
            AfisTuru.RENK -> paletGorseli(afis.palet)
            AfisTuru.SLAYT -> slaytDosyasi(numara, 0).takeIf { it.exists() }?.let { kucult(it, 1600) }
            AfisTuru.VIDEO -> kapakDosyasi(numara).takeIf { it.exists() }?.let { kucult(it, 1600) }
        }
    }

    /** Renk paletinden dikey ekran oranında yumuşak bir ışık görseli üretir. */
    fun paletGorseli(palet: Int, en: Int = 540, boy: Int = 1170): Bitmap {
        val p = AfisPaletleri[palet.coerceIn(0, AfisPaletleri.lastIndex)]
        val bmp = Bitmap.createBitmap(en, boy, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        c.drawColor(p[3])
        val boya = Paint(Paint.ANTI_ALIAS_FLAG)
        boya.shader = RadialGradient(en * 0.5f, boy * 0.30f, boy * 0.62f, p, floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, en.toFloat(), boy.toFloat(), boya)
        boya.shader = LinearGradient(0f, 0f, 0f, boy.toFloat(), 0x00000000, 0x66000000, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, en.toFloat(), boy.toFloat(), boya)
        return bmp
    }
}
