package com.erkan.hat

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.unit.ColorProvider
import com.erkan.hat.ui.Gorunum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WKarti = Color(0xFF0C1016)

/** Widget'ın göstereceği kişi: ad, numara ve (varsa) fotoğraf. */
internal class WKisi(val ad: String, val numara: String, val foto: Bitmap?)

/** Arama başlatan dokunuş: Hat'ın kendi etkinliği ACTION_CALL'u Telecom'a iletir. */
private fun aramaNiyeti(c: Context, numara: String) = Intent(c, MainActivity::class.java)
    .setAction(Intent.ACTION_CALL).setData(Uri.fromParts("tel", numara, null))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun acilisNiyeti(c: Context) = Intent(c, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun kisiNiyeti(c: Context, numara: String) = Intent(c, MainActivity::class.java)
    .setAction(MainActivity.EYLEM_KISI_AC).putExtra(Bildirim.EK_NUMARA, numara)
    .setData(Uri.fromParts("hat-kisi", numara, null))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

/** Rehberdeki tam boy fotoğraf, widget'ta gereken boya küçültülerek (küçük resim büyük avatarda bulanık kalıyordu). */
private fun kisiFotosu(c: Context, numara: String): Bitmap? = runCatching {
    val kisi = Telefon.kisiBul(numara)?.takeIf { it.foto && it.kisiId > 0 } ?: return null
    val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, kisi.kisiId)
    val veri = ContactsContract.Contacts.openContactPhotoInputStream(c.contentResolver, uri, true)?.use { it.readBytes() } ?: return null
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(veri, 0, veri.size, o)
    var oran = 1
    while (minOf(o.outWidth, o.outHeight) / (oran * 2) >= 360) oran *= 2
    BitmapFactory.decodeByteArray(veri, 0, veri.size, BitmapFactory.Options().apply { inSampleSize = oran })
}.getOrNull()

private fun wKisi(c: Context, numara: String) = WKisi(Telefon.kisiAdi(numara) ?: com.erkan.hat.ui.numaraBicimi(numara), numara, kisiFotosu(c, numara))

private fun ayarOku(c: Context, id: GlanceId, son: Boolean): WidgetAyari = runCatching {
    WidgetAyari.oku(c, androidx.glance.appwidget.GlanceAppWidgetManager(c).getAppWidgetId(id), son)
}.getOrDefault(WidgetAyari())

/** Widget'ın kişileri: ayara göre favoriler, son 90 günün en sık arananları ya da seçilen kişiler. */
private fun kaynakNumaralari(a: WidgetAyari): List<String> = when (a.kaynak) {
    WKaynak.FAVORI -> Telefon.favoriler()
    WKaynak.SECILEN -> a.secilenler
    WKaynak.SIK -> {
        sikArananlar(Telefon.gecmis.value, SikArananlar.gizlenen.value, 90, Int.MAX_VALUE).map { it.first.numara }
    }
}

/**
 * Widget içeriği oturum açıkken yeniden okunsun diye: Glance, oturum sürerken update() çağrısında provideGlance'ı
 * yeniden çalıştırmaz, yalnız içeriği yeniden çizer. Ayar ve veri bu sayaca bağlı okunur; ayar kaydedilince ya da
 * rehber/geçmiş değişince sayaç artar ve açık oturumlar da güncel ayarla yeniden çizer.
 */
object WidgetSurum {
    val deger = androidx.compose.runtime.mutableIntStateOf(0)
    /** Sırayla: aynı anda iki yenileme (sistem ve rehber) çakışırsa Compose hata fırlatır, uygulama kapanırdı. */
    @Synchronized fun art() = androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot { deger.intValue++ }
}

@Composable
private fun WYazi(r: WResim, tanim: String?, mod: GlanceModifier = GlanceModifier) =
    Image(ImageProvider(r.bmp), contentDescription = tanim, modifier = mod.size(r.en.dp, r.boy.dp),
        contentScale = androidx.glance.layout.ContentScale.FillBounds)

/** Widget'ın kutusu; [zeminli] değilse (portre, ayrı kartlar) yalnız içerik görünür. */
@Composable
private fun WKutu(z: WidgetCizim, zeminli: Boolean, icerik: @Composable (en: Float, boy: Float) -> Unit) {
    val b = LocalSize.current
    val kenar = if (zeminli) 14f else 2f
    val mod = GlanceModifier.fillMaxSize()
    Box(if (zeminli && z.a.arka != WArka.SAYDAM) mod.background(ImageProvider(z.zemin(b.width.value, b.height.value)),
        androidx.glance.layout.ContentScale.FillBounds) else mod) {
        Column(GlanceModifier.fillMaxSize().padding(kenar.dp)) { icerik(b.width.value - 2 * kenar, b.height.value - 2 * kenar) }
    }
}

private const val BASLIK_SP = 13f
/** Başlığın yüksekliği; altında en az [gereken] kadar yer kalmıyorsa başlık hiç konmaz (0). */
private fun baslikBoyu(z: WidgetCizim, tumBoy: Float, gereken: Float) =
    (z.satirBoyu(BASLIK_SP) + 8f).takeIf { z.a.baslik && tumBoy - it >= gereken } ?: 0f
/** Yazıya bundan az yer kalıyorsa satırın düğmesi gizlenir. */
private const val EN_AZ_YAZI = 90f

/** Portre ve ayrı kartlarda başlık doğrudan duvar kâğıdının üstündedir: rengi ona göre seçilir. */
private fun baslikCizimi(c: Context, a: WidgetAyari, duvarAcik: Boolean, z: WidgetCizim, zeminsiz: Boolean) =
    if (zeminsiz) WidgetCizim(c, a.copy(arka = WArka.SAYDAM), duvarAcik) else z

@Composable
private fun WBaslik(c: Context, z: WidgetCizim, en: Float, boy: Float, ad: String, sag: String?) {
    if (boy <= 0f) return
    Row(GlanceModifier.fillMaxWidth().height(boy.dp).padding(horizontal = 4.dp).clickable(actionStartActivity(acilisNiyeti(c)))) {
        val s = sag?.let { z.yazi(it, BASLIK_SP, 700, z.kirmizi, en - 8f) }
        // İkisi yan yana sığmıyorsa yalnız sayı kalır.
        if (s == null || z.yaziEni(ad, BASLIK_SP, 700) + s.en <= en - 16f) Box(GlanceModifier.defaultWeight()) { WYazi(z.yazi(ad, BASLIK_SP, 700, z.soluk, en - 16f - (s?.en ?: 0f)), ad) }
        s?.let { WYazi(it, sag) }
    }
}

/**
 * Satırın sağındaki düğmenin açacağı şey; null: düğme yok. WhatsApp seçiliyken açılamıyorsa düğme arama düğmesine
 * dönüşmez: mesaj yazmak isteyen istemeden arama başlatmasın.
 */
internal fun dugmeNiyeti(c: Context, a: WidgetAyari, numara: String): Intent? = when {
    numara.isBlank() -> null
    a.dugme == WDugmeTuru.ARA -> aramaNiyeti(c, numara)
    a.dugme == WDugmeTuru.WHATSAPP -> Kisiler.whatsappNiyeti(c, numara, yalnizGecerli = true)
    else -> null
}

/** Satıra dokununca hemen arama yalnız düğme "Yok" seçiliyken; düğme yer darlığından gizlendiyse kişi kartı açılır. */
internal fun dokununcaArar(a: WidgetAyari) = a.hemenAra && (a.gorunum != WGorunum.LISTE || a.dugme == WDugmeTuru.YOK)

@Composable
private fun WDugme(c: Context, z: WidgetCizim, niyet: Intent, araTanimi: String) {
    val wa = z.a.dugme == WDugmeTuru.WHATSAPP
    val renk = if (wa) z.yesil else z.vurgu
    Box(GlanceModifier.size(40.dp).cornerRadius(20.dp).background(renk.copy(alpha = 0.18f))
        .clickable(actionStartActivity(niyet)), contentAlignment = Alignment.Center) {
        Image(ImageProvider(if (wa) R.drawable.ic_widget_whatsapp else R.drawable.ic_widget_ara),
            contentDescription = if (wa) c.getString(R.string.whatsapp_mesaj) else araTanimi,
            modifier = GlanceModifier.size(19.dp), colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(renk)))
    }
}

internal class FavVeri(val kisiler: List<WKisi>, val kacanlar: Set<String>, val sonlar: Map<String, Long>, val duvarAcik: Boolean)

private fun gun(z: Long) = java.time.Instant.ofEpochMilli(z).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

internal suspend fun favVeri(c: Context, a: WidgetAyari): FavVeri = withContext(Dispatchers.IO) {
    val bugun = java.time.LocalDate.now()
    val gecmis = Telefon.gecmis.value
    val kacanlar = gecmis.filter { it.tur == KayitTuru.CEVAPSIZ && gun(it.zaman) == bugun }.map { numaraAnahtari(it.numara) }.toSet()
    val sonlar = HashMap<String, Long>()
    gecmis.forEach { k -> numaraAnahtari(k.numara).let { n -> if ((sonlar[n] ?: 0L) < k.zaman) sonlar[n] = k.zaman } }
    FavVeri(kaynakNumaralari(a).take(12).map { wKisi(c, it) }, kacanlar, sonlar, WidgetCizim.duvarAcik(c))
}

/** Favoriler: karo, yuvarlak, portre ya da liste; görünümün tamamı widget ayarından. */
class FavorilerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        suspend fun oku() = ayarOku(context, id, false).let { it to favVeri(context, it) }
        val ilk = oku()
        provideContent {
            val surum = WidgetSurum.deger.intValue
            val veri by androidx.compose.runtime.produceState(ilk, surum) { if (surum > 0) value = oku() }
            FavorilerIcerik(context, veri.first, veri.second)
        }
    }
}

@Composable
internal fun FavorilerIcerik(c: Context, a: WidgetAyari, veri: FavVeri) {
    val z = WidgetCizim(c, a, veri.duvarAcik)
    val kisiler = veri.kisiler
    fun ad(k: WKisi) = if (a.tamAd) k.ad else kisaAd(k.ad)
    fun nokta(k: WKisi) = a.cevapsizNokta && numaraAnahtari(k.numara) in veri.kacanlar
    fun dokun(k: WKisi) = actionStartActivity(if (dokununcaArar(a)) aramaNiyeti(c, k.numara) else kisiNiyeti(c, k.numara))
    val listeBoyu = maxOf(44f, z.satirBoyu(15.5f) + if (a.altBilgi != WAltBilgi.YOK) z.satirBoyu(12.5f) else 0f)
    val adliHucre = 46f + z.satirBoyu(12.5f)
    WKutu(z, a.gorunum != WGorunum.PORTRE || kisiler.isEmpty()) { en, tumBoy ->
        val baslik = baslikBoyu(z, tumBoy, when (a.gorunum) {
            WGorunum.LISTE -> listeBoyu; WGorunum.PORTRE -> 72f; else -> if (a.adlar) adliHucre else 40f })
        WBaslik(c, baslikCizimi(c, a, veri.duvarAcik, z, a.gorunum == WGorunum.PORTRE), en, baslik, c.getString(a.kaynak.ad), null)
        val boy = tumBoy - baslik
        if (kisiler.isEmpty()) {
            val m = c.getString(R.string.favori_bos)
            WYazi(z.yazi(m, 13f, 600, z.soluk, en - 8f, 2), m, GlanceModifier.clickable(actionStartActivity(acilisNiyeti(c))))
            return@WKutu
        }
        val aralik = 10f * a.aralik / 100f
        when (a.gorunum) {
            WGorunum.LISTE -> {
                val icBoy = listeBoyu
                val sigan = (boy / (icBoy + aralik)).toInt().coerceIn(1, 8)
                val yaziYeri = en - 8f - 44f - 12f
                kisiler.take(sigan).forEach { k ->
                    val dugme = if (yaziYeri - 50f >= EN_AZ_YAZI) dugmeNiyeti(c, a, k.numara) else null
                    val yaziEni = yaziYeri - if (dugme != null) 50f else 0f
                    val altYazi = when (a.altBilgi) {
                        WAltBilgi.SON_ARAMA -> veri.sonlar[numaraAnahtari(k.numara)]?.let { zamanYazisi(c, it) }.orEmpty()
                        WAltBilgi.NUMARA -> com.erkan.hat.ui.numaraBicimi(k.numara)
                        WAltBilgi.YOK -> ""
                    }
                    Row(GlanceModifier.fillMaxWidth().height(minOf(boy / minOf(sigan, kisiler.size), icBoy + aralik * 2f).dp).padding(horizontal = 4.dp)
                        .clickable(dokun(k)), verticalAlignment = Alignment.CenterVertically) {
                        Image(ImageProvider(z.avatar(k, 44f, 0.5f, nokta(k), sigan)), null, GlanceModifier.size(44.dp))
                        Spacer(GlanceModifier.width(12.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            WYazi(z.yazi(ad(k), 15.5f, z.agirlik(), z.metin, yaziEni), k.ad)
                            if (altYazi.isNotEmpty()) WYazi(z.yazi(altYazi, 12.5f, z.agirlik(true), z.soluk, yaziEni), altYazi)
                        }
                        if (dugme != null) WDugme(c, z, dugme, c.getString(R.string.ara) + " " + k.ad)
                    }
                }
            }
            WGorunum.PORTRE -> {
                val bosluk = 8f
                val (sutun, satir) = portreDuzeni(kisiler.size, en, boy, bosluk, a.sutun)
                val ken = (en - bosluk * (sutun - 1)) / sutun; val kboy = (boy - bosluk * (satir - 1)) / satir
                val sp = z.sigacakSp(kisiler.map(::ad), 13f, ken - 18f)
                kisiler.take(sutun * satir).chunked(sutun).forEachIndexed { s, grup ->
                    Row(GlanceModifier.fillMaxWidth().padding(top = if (s == 0) 0.dp else bosluk.dp)) {
                        grup.forEachIndexed { i, k ->
                            if (i > 0) Spacer(GlanceModifier.width(bosluk.dp))
                            Image(ImageProvider(z.portre(k, ken, kboy, if (a.adlar) ad(k) else null, sp, nokta(k), sutun * satir)), k.ad,
                                GlanceModifier.size(ken.dp, kboy.dp).clickable(dokun(k)), androidx.glance.layout.ContentScale.FillBounds)
                        }
                    }
                }
            }
            else -> {
                val adlar = a.adlar && boy >= adliHucre
                val ikiSatir = boy >= 46f + z.satirBoyu(12.5f) * 1.9f
                fun etiket(hucre: Float) = if (!adlar) 0f
                    else 6f + z.satirBoyu(12.5f) * if (ikiSatir && kisiler.any { z.yaziEni(ad(it), 12.5f, z.agirlik()) > hucre - 6f }) 1.9f else 1f
                val d = izgaraDuzeni(kisiler.size, en, boy, aralik, a.sutun, ::etiket)
                val hucre = en / d.sutun
                val etiketBoyu = etiket(hucre) - 6f
                val sp = z.sigacakSp(kisiler.map(::ad), 12.5f, hucre - 6f)
                kisiler.take(d.sutun * d.satir).chunked(d.sutun).forEach { grup ->
                    Row(GlanceModifier.fillMaxWidth().height((boy / d.satir).dp), verticalAlignment = Alignment.CenterVertically) {
                        grup.forEach { k ->
                            Column(GlanceModifier.width(hucre.dp).clickable(dokun(k)), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(ImageProvider(z.avatar(k, d.avatar, if (a.gorunum == WGorunum.YUVARLAK) 0.5f else 0.34f, nokta(k),
                                    d.sutun * d.satir)), if (adlar) null else k.ad, GlanceModifier.size(d.avatar.dp))
                                if (adlar) {
                                    Spacer(GlanceModifier.height(6.dp))
                                    // Bir ve iki satırlı adlarda avatarlar aynı hizada kalsın.
                                    Box(GlanceModifier.width(hucre.dp).height((etiketBoyu + 1f).dp), contentAlignment = Alignment.TopCenter) {
                                        WYazi(z.yazi(ad(k), sp, z.agirlik(), z.metin, hucre - 6f, if (ikiSatir) 2 else 1), k.ad)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class Izgara(val sutun: Int, val satir: Int, val avatar: Float)

/** Avatar en büyük olacak sütun sayısı; [istenen] 0 değilse o kadar sütun. Sığmayan satırlar düşer (avatar en az 40 dp). */
internal fun izgaraDuzeni(n: Int, en: Float, boy: Float, aralik: Float, istenen: Int, etiket: (hucre: Float) -> Float): Izgara =
    (if (istenen > 0) listOf(minOf(istenen, n)) else (1..minOf(6, n)).toList()).map { minOf(it, maxOf(1, (en / 50f).toInt())) }.map { s ->
        val e = etiket(en / s)
        val satir = minOf((n + s - 1) / s, maxOf(1, (boy / (40f + e + aralik)).toInt()), 8)
        Izgara(s, satir, minOf(en / s - 10f, boy / satir - e - aralik).coerceIn(28f, 112f))
    }.maxWith(compareBy({ minOf(n, it.sutun * it.satir) }, { it.avatar }))

/** Portre karoları kareye en yakın olacak düzen; karo en az 60 dp geniş, 72 dp yüksek kalır. */
internal fun portreDuzeni(n: Int, en: Float, boy: Float, bosluk: Float, istenen: Int): Pair<Int, Int> =
    (if (istenen > 0) listOf(minOf(istenen, n)) else (1..minOf(5, n)).toList()).map { minOf(it, maxOf(1, ((en + bosluk) / (60f + bosluk)).toInt())) }.map { s ->
        s to minOf((n + s - 1) / s, maxOf(1, ((boy + bosluk) / (72f + bosluk)).toInt()), 8)
    }.maxWith(compareBy({ (s, r) -> minOf(n, s * r) }, { (s, r) ->
        val e = (en - bosluk * (s - 1)) / s; val b = (boy - bosluk * (r - 1)) / r
        -kotlin.math.abs(kotlin.math.ln(e / b))
    }))

/** Son aramalar: en yeni kayıtlar (isteğe göre yalnız cevapsızlar); cevapsızlar kırmızı, hat rozeti, sağda düğme. */
class SonAramalarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        suspend fun oku() = ayarOku(context, id, true).let { it to sonVeri(context, it) }
        val ilk = oku()
        provideContent {
            val surum = WidgetSurum.deger.intValue
            val veri by androidx.compose.runtime.produceState(ilk, surum) { if (surum > 0) value = oku() }
            SonAramalarIcerik(context, veri.first, veri.second)
        }
    }
}

@Composable
internal fun SonAramalarIcerik(c: Context, a: WidgetAyari, veri: SonVeri) {
    val kartli = a.sonGorunum == WSonGorunum.KARTLAR
    val z = WidgetCizim(c, a, veri.duvarAcik)
    // Ayrı kartların kendi koyu zemini vardır: içlerindeki yazı her zaman açık renk (Açık arka planda kart da açık).
    val y = if (kartli && a.arka == WArka.SAYDAM) WidgetCizim(c, a, false) else z
    WKutu(z, !kartli) { en, tumBoy ->
        val sade = a.sonGorunum == WSonGorunum.SADE
        val aralik = 8f * a.aralik / 100f
        val icBoy = if (sade) z.satirBoyu(15.5f) else maxOf(44f, z.satirBoyu(15.5f) + z.satirBoyu(12.5f))
        // Ayrı kartlarda kartın iç payı (16) ve aradaki boşluk (6) da sayılır.
        val satirBoyu = icBoy + if (kartli) 22f else aralik * 1.4f
        val baslik = baslikBoyu(z, tumBoy, satirBoyu)
        WBaslik(c, baslikCizimi(c, a, veri.duvarAcik, z, kartli), en, baslik, c.getString(R.string.son_aramalar), veri.cevapsiz.takeIf { it > 0 }?.let { c.getString(R.string.widget_cevapsiz, it) })
        val boy = tumBoy - baslik
        val sigan = (boy / satirBoyu).toInt().coerceIn(1, 8)
        // Seçilen satır sayısı; widget o kadar uzun değilse sığan kadarı (taşan satır kesilmesin).
        val satir = if (a.satirSayisi > 0) minOf(a.satirSayisi, sigan) else sigan
        val gosterilen = veri.kayitlar.take(satir)
        val hucre = minOf(boy / gosterilen.size.coerceAtLeast(1), satirBoyu * 1.35f)
        val coklu = Hatlar.coklu
        gosterilen.forEach { (k, kisi) ->
            val kacan = k.tur == KayitTuru.CEVAPSIZ
            val hat = if (coklu) Hatlar.bul(k.hat) else null
            val ham = kisi.ad.ifBlank { c.getString(R.string.bilinmeyen) }
            val ad = if (a.tamAd) ham else kisaAd(ham)
            val zaman = (hat?.let { "SIM ${it.sira} · " } ?: "") +
                (if (k.tur == KayitTuru.REDDEDILEN || k.tur == KayitTuru.ENGELLI) turAdi(c, k.tur) + " · " else "") + zamanYazisi(c, k.zaman)
            val yonRengi = when (k.tur) { KayitTuru.GIDEN -> y.vurgu; KayitTuru.GELEN -> y.yesil; else -> y.kirmizi }
            val icEn = en - if (kartli) 24f else 8f
            val dugme = if (!sade && icEn - 44f - 12f - 50f >= EN_AZ_YAZI) dugmeNiyeti(c, a, k.numara) else null
            val ok: @Composable () -> Unit = {
                Image(ImageProvider(if (k.tur == KayitTuru.GIDEN) R.drawable.ic_widget_giden else R.drawable.ic_widget_gelen), turAdi(c, k.tur),
                    GlanceModifier.size((13f * z.yaziOlcegi).coerceIn(11f, 22f).dp), colorFilter = androidx.glance.ColorFilter.tint(ColorProvider(yonRengi)))
            }
            Box(GlanceModifier.fillMaxWidth().height(hucre.dp).padding(bottom = if (kartli) 6.dp else 0.dp)) {
                var mod = GlanceModifier.fillMaxSize()
                if (kartli) mod = mod.cornerRadius(maxOf(10f, a.kose * 0.75f).dp).background(kartRengi(a)).padding(horizontal = 8.dp)
                Row(mod.padding(horizontal = 4.dp).clickable(actionStartActivity(kisiNiyeti(c, k.numara))), verticalAlignment = Alignment.CenterVertically) {
                    val adRengi = if (kacan) y.kirmizi else y.metin
                    if (sade) {
                        ok()
                        Spacer(GlanceModifier.width(10.dp))
                        val sag = y.yazi(zaman, 12.5f, y.agirlik(true), hat?.takeIf { !y.koyuYazi }?.let { Color(it.renk) } ?: y.soluk, icEn * 0.5f)
                        Box(GlanceModifier.defaultWeight()) { WYazi(y.yazi(ad, 15.5f, y.agirlik(), adRengi, icEn - sag.en - 42f), ham) }
                        WYazi(sag, zaman)
                    } else {
                        val yaziEni = icEn - 44f - 12f - if (dugme != null) 50f else 0f
                        Image(ImageProvider(y.avatar(kisi, 44f, 0.5f, false, satir)), null, GlanceModifier.size(44.dp))
                        Spacer(GlanceModifier.width(12.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            WYazi(y.yazi(ad, 15.5f, y.agirlik(), adRengi, yaziEni), ham)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ok()
                                Spacer(GlanceModifier.width(4.dp))
                                WYazi(y.yazi(zaman, 12.5f, y.agirlik(true), hat?.takeIf { !y.koyuYazi }?.let { Color(it.renk) } ?: y.soluk, yaziEni - 26f), zaman)
                            }
                        }
                        if (dugme != null) WDugme(c, y, dugme, c.getString(R.string.geri_ara) + " " + ham)
                    }
                }
            }
        }
    }
}

/** Ayrı kartların zemini: seçilen arka planın rengi, okunacak kadar dolu. */
private fun kartRengi(a: WidgetAyari) = if (a.arka == WArka.SAYDAM) WKarti.copy(alpha = 0.72f)
    else a.zemin().let { it.copy(alpha = maxOf(0.6f, it.alpha)) }

private fun turAdi(c: Context, t: KayitTuru) = c.getString(when (t) {
    KayitTuru.GELEN -> R.string.gelen
    KayitTuru.GIDEN -> R.string.giden
    KayitTuru.CEVAPSIZ -> R.string.cevapsiz
    KayitTuru.REDDEDILEN -> R.string.reddedilen
    KayitTuru.ENGELLI -> R.string.engelli_aradi
})

/** Bugün 17:15 · Dün 20:12 · 12.12. */
private fun zamanYazisi(c: Context, z: Long): String {
    val t = java.time.Instant.ofEpochMilli(z).atZone(java.time.ZoneId.systemDefault())
    val bugun = java.time.LocalDate.now()
    val saat = "%02d:%02d".format(t.hour, t.minute)
    return when (t.toLocalDate()) {
        bugun -> c.getString(R.string.bugun) + " " + saat
        bugun.minusDays(1) -> c.getString(R.string.dun) + " " + saat
        else -> "%d.%02d".format(t.dayOfMonth, t.monthValue)
    }
}

internal class SonVeri(val kayitlar: List<Pair<Kayit, WKisi>>, val cevapsiz: Int, val duvarAcik: Boolean)

internal suspend fun sonVeri(c: Context, a: WidgetAyari): SonVeri = withContext(Dispatchers.IO) {
    val kayitlar = Telefon.gecmis.value.filter { !a.sadeceCevapsiz || it.tur == KayitTuru.CEVAPSIZ }
        .distinctBy { numaraAnahtari(it.numara).ifBlank { it.zaman.toString() } }.take(8)
        .map { it to wKisi(c, it.numara) }
    val bugun = java.time.LocalDate.now()
    SonVeri(kayitlar, Telefon.gecmis.value.count { it.tur == KayitTuru.CEVAPSIZ && gun(it.zaman) == bugun }, WidgetCizim.duvarAcik(c))
}

/** Sistem widget'ı birkaç saatte bir yeniler ("Bugün" / "Dün" eskimesin): açık oturum da veriyi yeniden okur. */
abstract class HatWidgetAlici : GlanceAppWidgetReceiver() {
    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        WidgetSurum.art()
        super.onUpdate(context, appWidgetManager, appWidgetIds)
    }
}

class FavorilerWidgetAlici : HatWidgetAlici() { override val glanceAppWidget: GlanceAppWidget = FavorilerWidget() }
class SonAramalarWidgetAlici : HatWidgetAlici() { override val glanceAppWidget: GlanceAppWidget = SonAramalarWidget() }

/** Rehber, arama geçmişi ya da görünüm değişince widget'lar yenilenir (art arda değişiklikler tek yenilemede birleşir). */
object Widgetlar {
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun baslat(c: Context) {
        val a = c.applicationContext
        kapsam.launch {
            // Tema, vurgu ya da duvar kâğıdı rengi değişince de: "Hat teması" zeminli widget'lar uygulamayla aynı kalsın.
            val gorunum = androidx.compose.runtime.snapshotFlow {
                listOf(Gorunum.tema, Gorunum.vurguRengi, Gorunum.arkaPlan, Gorunum.duvarRengi, Gorunum.duvarRenkleri)
            }
            combine(Telefon.rehber, Telefon.gecmis, gorunum) { _, _, _ -> Unit }.debounce(1500).collect {
                WidgetSurum.art()
                runCatching { FavorilerWidget().updateAll(a) }
                runCatching { SonAramalarWidget().updateAll(a) }
            }
        }
    }
}
