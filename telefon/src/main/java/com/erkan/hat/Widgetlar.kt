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
import androidx.compose.ui.unit.sp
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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.erkan.hat.ui.bashHarfler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WMetin = Color(0xFFF4F6F8)
private val WSoluk = Color(0xFFAEB5BD)
private val WKirmizi = Color(0xFFFF8A8C)
private val WYesil = Color(0xFF16A34A)
private val WKarti = Color(0x1FFFFFFF)
private val avatarRenkleri = listOf(0xFFF5C2A8, 0xFFA8D8F5, 0xFFD7C2F5, 0xFFC9F5A8, 0xFFF5E1A8, 0xFFF5A8C4, 0xFFA8F5E0)

/** Widget'ın göstereceği kişi: ad, numara ve (varsa) küçük fotoğraf. */
private class WKisi(val ad: String, val numara: String, val foto: Bitmap?)

/** Arama başlatan dokunuş: Hat'ın kendi etkinliği ACTION_CALL'u Telecom'a iletir. */
private fun aramaNiyeti(c: Context, numara: String) = Intent(c, MainActivity::class.java)
    .setAction(Intent.ACTION_CALL).setData(Uri.fromParts("tel", numara, null))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun acilisNiyeti(c: Context) = Intent(c, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private fun kisiFotosu(c: Context, numara: String): Bitmap? = runCatching {
    val kisi = Telefon.kisiBul(numara)?.takeIf { it.foto && it.kisiId > 0 } ?: return null
    val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, kisi.kisiId)
    ContactsContract.Contacts.openContactPhotoInputStream(c.contentResolver, uri, false)?.use { BitmapFactory.decodeStream(it) }
}.getOrNull()

private fun wKisi(c: Context, numara: String, foto: Boolean) =
    WKisi(Telefon.kisiAdi(numara) ?: numara, numara, if (foto) kisiFotosu(c, numara) else null)

@Composable
private fun WAvatar(k: WKisi, boyut: Int, kose: Int) {
    val mod = GlanceModifier.size(boyut.dp).cornerRadius(kose.dp)
    if (k.foto != null) Image(ImageProvider(k.foto), contentDescription = k.ad, modifier = mod,
        contentScale = androidx.glance.layout.ContentScale.Crop)
    else Box(mod.background(Color(avatarRenkleri[(k.ad.hashCode() and 0x7fffffff) % avatarRenkleri.size])),
        contentAlignment = Alignment.Center) {
        Text(bashHarfler(k.ad), style = TextStyle(color = ColorProvider(Color(0xFF0A0A0A)), fontSize = (boyut * 0.34f).sp,
            fontWeight = FontWeight.Bold))
    }
}

private fun kisiNiyeti(c: Context, numara: String) = Intent(c, MainActivity::class.java)
    .setAction(MainActivity.EYLEM_KISI_AC).putExtra(Bildirim.EK_NUMARA, numara)
    .setData(Uri.fromParts("hat-kisi", numara, null))
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)

private suspend fun ayarOku(c: Context, id: GlanceId): WidgetAyari = runCatching {
    WidgetAyari.oku(c, androidx.glance.appwidget.GlanceAppWidgetManager(c).getAppWidgetId(id))
}.getOrDefault(WidgetAyari())

/** Widget'ın kişileri: ayara göre favoriler, son 90 günün en sık arananları ya da seçilen kişiler. */
private fun kaynakNumaralari(a: WidgetAyari): List<String> = when (a.kaynak) {
    WKaynak.FAVORI -> Telefon.favoriler()
    WKaynak.SECILEN -> a.secilenler
    WKaynak.SIK -> {
        val sinir = System.currentTimeMillis() - 90L * 24 * 3600 * 1000
        Telefon.gecmis.value.filter { it.zaman >= sinir && it.numara.isNotBlank() }.groupBy { numaraAnahtari(it.numara) }
            .entries.sortedByDescending { it.value.size }.map { it.value.first().numara }
    }
}

@Composable
private fun WZemin(a: WidgetAyari, icerik: @Composable () -> Unit) {
    val mod = GlanceModifier.fillMaxSize().cornerRadius(28.dp)
    Box(if (a.arka == WArka.SAYDAM) mod else mod.background(a.zemin())) { icerik() }
}

/**
 * Widget içeriği oturum açıkken yeniden okunsun diye: Glance, oturum sürerken update() çağrısında provideGlance'ı
 * yeniden çalıştırmaz, yalnız içeriği yeniden çizer. Ayar ve veri bu sayaca bağlı okunur; ayar kaydedilince ya da
 * rehber/geçmiş değişince sayaç artar ve açık oturumlar da güncel ayarla yeniden çizer.
 */
object WidgetSurum {
    val deger = androidx.compose.runtime.mutableIntStateOf(0)
    fun art() = androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot { deger.intValue++ }
}

private class FavVeri(val a: WidgetAyari, val kisiler: List<WKisi>, val kacanlar: Set<String>)

private suspend fun favVeri(c: Context, id: GlanceId): FavVeri = withContext(Dispatchers.IO) {
    val a = ayarOku(c, id)
    val bugun = java.time.LocalDate.now()
    val kacanlar = Telefon.gecmis.value.filter { it.tur == KayitTuru.CEVAPSIZ &&
        java.time.Instant.ofEpochMilli(it.zaman).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == bugun }
        .map { numaraAnahtari(it.numara) }.toSet()
    FavVeri(a, kaynakNumaralari(a).take(12).map { wKisi(c, it, foto = true) }, kacanlar)
}

/** Favoriler: karo, yuvarlak ya da liste; kaynak, arka plan ve dokunma davranışı widget ayarından. */
class FavorilerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ilk = favVeri(context, id)
        provideContent {
            val surum = WidgetSurum.deger.intValue
            val veri by androidx.compose.runtime.produceState(ilk, surum) { if (surum > 0) value = favVeri(context, id) }
            FavorilerIcerik(context, veri)
        }
    }
}

@Composable
private fun FavorilerIcerik(context: Context, veri: FavVeri) {
    val a = veri.a
    val kisiler = veri.kisiler
    val boyut = LocalSize.current
    val metin = ColorProvider(a.yazi())
    val tikla = { k: WKisi -> if (a.hemenAra) aramaNiyeti(context, k.numara) else kisiNiyeti(context, k.numara) }
    WZemin(a) {
        Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
            if (kisiler.isEmpty()) Text(context.getString(R.string.favori_bos), style = TextStyle(color = ColorProvider(a.soluk()), fontSize = 13.sp),
                modifier = GlanceModifier.padding(4.dp).clickable(actionStartActivity(acilisNiyeti(context))))
            if (a.gorunum == WGorunum.LISTE) {
                val satir = ((boyut.height.value - 24f) / 50f).toInt().coerceIn(1, 12)
                kisiler.take(satir).forEach { k ->
                    Row(GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(actionStartActivity(kisiNiyeti(context, k.numara))),
                        verticalAlignment = Alignment.CenterVertically) {
                        WAvatar(k, 38, 19)
                        Spacer(GlanceModifier.width(12.dp))
                        Text(k.ad, maxLines = 1, style = TextStyle(color = metin, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                            modifier = GlanceModifier.defaultWeight())
                        Box(GlanceModifier.size(34.dp).cornerRadius(17.dp).background(WYesil)
                            .clickable(actionStartActivity(aramaNiyeti(context, k.numara))), contentAlignment = Alignment.Center) {
                            Image(ImageProvider(R.drawable.ic_widget_ara), contentDescription = context.getString(R.string.ara),
                                modifier = GlanceModifier.size(16.dp))
                        }
                    }
                }
            } else if (kisiler.isNotEmpty()) {
                // Kişiler widget'ı doldurur: sütun sayısı, avatar en büyük olacak biçimde widget boyuna göre seçilir.
                val en = boyut.width.value - 24f
                val boy = boyut.height.value - 24f
                val etiket = if (a.adlar) 24f else 0f
                val n = kisiler.size
                var enIyi = Triple(1, n, 0f) // sütun, satır, avatar
                for (sutun in 1..6) {
                    val satir = (n + sutun - 1) / sutun
                    val av = minOf(en / sutun - 14f, boy / satir - etiket - 10f)
                    if (av > enIyi.third) enIyi = Triple(sutun, satir, av)
                }
                val sutun = enIyi.first
                // Sığmayan satırlar düşer; en az 44dp avatar.
                val sigan = maxOf(1, (boy / (44f + etiket + 10f)).toInt())
                val satirlar = kisiler.chunked(sutun).take(sigan)
                val av = enIyi.third.coerceIn(44f, 112f).toInt()
                val kose = if (a.gorunum == WGorunum.YUVARLAK) av / 2 else (av * 0.34f).toInt()
                satirlar.forEach { grup ->
                    Row(GlanceModifier.fillMaxWidth().defaultWeight(), verticalAlignment = Alignment.CenterVertically) {
                        grup.forEach { k ->
                            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(tikla(k))),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    WAvatar(k, av, kose)
                                    if (a.cevapsizNokta && numaraAnahtari(k.numara) in veri.kacanlar)
                                        Box(GlanceModifier.size(14.dp).cornerRadius(7.dp).background(Color(0xFFFF5D5F))) {}
                                }
                                if (a.adlar) {
                                    Spacer(GlanceModifier.height(6.dp))
                                    Text(k.ad.substringBefore(' '), maxLines = 1, style = TextStyle(color = metin,
                                        fontSize = (if (av >= 80) 14 else 12).sp, fontWeight = FontWeight.Medium))
                                }
                            }
                        }
                        // Son satır eksikse hücreler aynı genişlikte kalsın.
                        repeat(sutun - grup.size) { Spacer(GlanceModifier.defaultWeight()) }
                    }
                }
            }
        }
    }
}

/** Son aramalar: en yeni kayıtlar (isteğe göre yalnız cevapsızlar); cevapsızlar kırmızı, hat rozeti, sağda geri arama. */
class SonAramalarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val ilk = sonVeri(context, id)
        provideContent {
            val surum = WidgetSurum.deger.intValue
            val veri by androidx.compose.runtime.produceState(ilk, surum) { if (surum > 0) value = sonVeri(context, id) }
            val a = veri.a
            val kayitlar = veri.kayitlar
            val cevapsiz = veri.cevapsiz
            val coklu = Hatlar.coklu
            val sigan = ((LocalSize.current.height.value - 40f) / 48f).toInt().coerceIn(1, 8)
            // Seçilen satır sayısı; widget o kadar uzun değilse sığan kadarı (taşan satır kesilmesin).
            val satir = if (a.satirSayisi > 0) minOf(a.satirSayisi, sigan) else sigan.coerceAtMost(6)
            val metin = ColorProvider(a.yazi()); val soluk = ColorProvider(a.soluk())
            WZemin(a) {
                Column(GlanceModifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
                    Row(GlanceModifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                        .clickable(actionStartActivity(acilisNiyeti(context)))) {
                        Text(context.getString(R.string.son_aramalar), style = TextStyle(color = soluk,
                            fontSize = 12.sp, fontWeight = FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
                        if (cevapsiz > 0) Text(context.getString(R.string.widget_cevapsiz, cevapsiz),
                            style = TextStyle(color = ColorProvider(WKirmizi), fontSize = 12.sp, fontWeight = FontWeight.Medium))
                    }
                    kayitlar.take(satir).forEach { (k, kisi) ->
                        val kacan = k.tur == KayitTuru.CEVAPSIZ
                        val hat = if (coklu) Hatlar.bul(k.hat) else null
                        Row(GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)
                            .clickable(actionStartActivity(kisiNiyeti(context, k.numara))), verticalAlignment = Alignment.CenterVertically) {
                            WAvatar(kisi, 34, 17)
                            Spacer(GlanceModifier.width(10.dp))
                            Column(GlanceModifier.defaultWeight()) {
                                Text(kisi.ad.ifBlank { context.getString(R.string.bilinmeyen) }, maxLines = 1,
                                    style = TextStyle(color = if (kacan) ColorProvider(WKirmizi) else metin, fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Medium))
                                Text((hat?.let { "SIM ${it.sira} · " } ?: "") + turAdi(context, k.tur) + " · " + saat(k.zaman), maxLines = 1,
                                    style = TextStyle(color = hat?.let { ColorProvider(Color(it.renk)) } ?: soluk, fontSize = 11.5.sp))
                            }
                            if (k.numara.isNotBlank()) Box(GlanceModifier.size(34.dp).cornerRadius(17.dp).background(WKarti)
                                .clickable(actionStartActivity(aramaNiyeti(context, k.numara))), contentAlignment = Alignment.Center) {
                                Image(ImageProvider(R.drawable.ic_widget_ara), contentDescription = context.getString(R.string.geri_ara),
                                    modifier = GlanceModifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun turAdi(c: Context, t: KayitTuru) = c.getString(when (t) {
        KayitTuru.GELEN -> R.string.gelen
        KayitTuru.GIDEN -> R.string.giden
        KayitTuru.CEVAPSIZ -> R.string.cevapsiz
        KayitTuru.REDDEDILEN -> R.string.reddedilen
        KayitTuru.ENGELLI -> R.string.engelli_aradi
    })

    private fun saat(z: Long) = java.time.Instant.ofEpochMilli(z).atZone(java.time.ZoneId.systemDefault()).let {
        if (it.toLocalDate() == java.time.LocalDate.now()) "%02d:%02d".format(it.hour, it.minute)
        else "%d.%02d".format(it.dayOfMonth, it.monthValue)
    }
}

private class SonVeri(val a: WidgetAyari, val kayitlar: List<Pair<Kayit, WKisi>>, val cevapsiz: Int)

private suspend fun sonVeri(c: Context, id: GlanceId): SonVeri = withContext(Dispatchers.IO) {
    val a = ayarOku(c, id)
    val kayitlar = Telefon.gecmis.value.filter { !a.sadeceCevapsiz || it.tur == KayitTuru.CEVAPSIZ }
        .distinctBy { numaraAnahtari(it.numara).ifBlank { it.zaman.toString() } }.take(8)
        .map { it to wKisi(c, it.numara, foto = true) }
    val bugun = java.time.LocalDate.now()
    val cevapsiz = Telefon.gecmis.value.count { it.tur == KayitTuru.CEVAPSIZ &&
        java.time.Instant.ofEpochMilli(it.zaman).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == bugun }
    SonVeri(a, kayitlar, cevapsiz)
}

class FavorilerWidgetAlici : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = FavorilerWidget() }
class SonAramalarWidgetAlici : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SonAramalarWidget() }

/** Rehber ya da arama geçmişi değişince widget'lar yenilenir (art arda değişiklikler tek yenilemede birleşir). */
object Widgetlar {
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @OptIn(FlowPreview::class)
    fun baslat(c: Context) {
        val a = c.applicationContext
        kapsam.launch {
            combine(Telefon.rehber, Telefon.gecmis) { _, _ -> Unit }.debounce(1500).collect {
                WidgetSurum.art()
                runCatching { FavorilerWidget().updateAll(a) }
                runCatching { SonAramalarWidget().updateAll(a) }
            }
        }
    }
}
