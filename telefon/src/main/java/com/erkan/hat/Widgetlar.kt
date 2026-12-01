package com.erkan.hat

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.compose.runtime.Composable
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

private val WZemin = Color(0xE6121418)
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

/** Favoriler: fotoğraflı karolar; dokununca arar. Genişliğe göre 3–6 kişi. */
class FavorilerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val kisiler = withContext(Dispatchers.IO) { Telefon.favoriler().take(6).map { wKisi(context, it, foto = true) } }
        provideContent {
            val sutun = ((LocalSize.current.width.value - 24f) / 78f).toInt().coerceIn(3, 6)
            Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(WZemin).padding(12.dp)) {
                Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(context.getString(R.string.sekme_favoriler), style = TextStyle(color = ColorProvider(WSoluk),
                        fontSize = 12.sp, fontWeight = FontWeight.Medium), modifier = GlanceModifier.defaultWeight()
                        .clickable(actionStartActivity(acilisNiyeti(context))))
                }
                if (kisiler.isEmpty()) Text(context.getString(R.string.favori_bos), style = TextStyle(color = ColorProvider(WSoluk), fontSize = 13.sp),
                    modifier = GlanceModifier.padding(4.dp).clickable(actionStartActivity(acilisNiyeti(context))))
                Row(GlanceModifier.fillMaxWidth()) {
                    kisiler.take(sutun).forEach { k ->
                        Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(aramaNiyeti(context, k.numara))),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                WAvatar(k, 58, 20)
                                Box(GlanceModifier.size(22.dp).cornerRadius(11.dp).background(WYesil), contentAlignment = Alignment.Center) {
                                    Image(ImageProvider(R.drawable.ic_widget_ara), contentDescription = null, modifier = GlanceModifier.size(12.dp))
                                }
                            }
                            Spacer(GlanceModifier.height(6.dp))
                            Text(k.ad.substringBefore(' '), maxLines = 1, style = TextStyle(color = ColorProvider(WMetin),
                                fontSize = 11.5.sp, fontWeight = FontWeight.Medium))
                        }
                    }
                }
            }
        }
    }
}

/** Son aramalar: en yeni üç-beş kayıt; cevapsızlar kırmızı, sağda geri arama. */
class SonAramalarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val kayitlar = withContext(Dispatchers.IO) {
            Telefon.gecmis.value.distinctBy { numaraAnahtari(it.numara).ifBlank { it.zaman.toString() } }.take(5)
                .map { it to wKisi(context, it.numara, foto = true) }
        }
        val bugun = java.time.LocalDate.now()
        val cevapsiz = Telefon.gecmis.value.count { it.tur == KayitTuru.CEVAPSIZ &&
            java.time.Instant.ofEpochMilli(it.zaman).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == bugun }
        provideContent {
            val satir = ((LocalSize.current.height.value - 40f) / 48f).toInt().coerceIn(2, 5)
            Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(WZemin).padding(start = 6.dp, end = 6.dp, top = 12.dp, bottom = 6.dp)) {
                Row(GlanceModifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 6.dp)
                    .clickable(actionStartActivity(acilisNiyeti(context)))) {
                    Text(context.getString(R.string.son_aramalar), style = TextStyle(color = ColorProvider(WSoluk),
                        fontSize = 12.sp, fontWeight = FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
                    if (cevapsiz > 0) Text(context.getString(R.string.widget_cevapsiz, cevapsiz),
                        style = TextStyle(color = ColorProvider(WKirmizi), fontSize = 12.sp, fontWeight = FontWeight.Medium))
                }
                kayitlar.take(satir).forEach { (k, kisi) ->
                    val kacan = k.tur == KayitTuru.CEVAPSIZ
                    Row(GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)
                        .clickable(actionStartActivity(acilisNiyeti(context))), verticalAlignment = Alignment.CenterVertically) {
                        WAvatar(kisi, 34, 17)
                        Spacer(GlanceModifier.width(10.dp))
                        Column(GlanceModifier.defaultWeight()) {
                            Text(kisi.ad.ifBlank { context.getString(R.string.bilinmeyen) }, maxLines = 1,
                                style = TextStyle(color = ColorProvider(if (kacan) WKirmizi else WMetin), fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium))
                            Text(turAdi(context, k.tur) + " · " + saat(k.zaman), maxLines = 1,
                                style = TextStyle(color = ColorProvider(WSoluk), fontSize = 11.5.sp))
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
                runCatching { FavorilerWidget().updateAll(a) }
                runCatching { SonAramalarWidget().updateAll(a) }
            }
        }
    }
}
