package com.erkan.hat

import android.app.Activity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import kotlin.math.roundToInt
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.lifecycle.lifecycleScope
import com.erkan.hat.ui.Avatar
import com.erkan.hat.ui.Gorunum
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.basinca
import com.erkan.hat.ui.yazi
import kotlinx.coroutines.launch

/** Widget'ın kişi kaynağı, görünümü ve arka planı. Sıra kayda yazılır: yeni seçenek sona eklenir. */
enum class WKaynak(val ad: Int) { FAVORI(R.string.wk_favoriler), SIK(R.string.wk_sik), SECILEN(R.string.wk_secilen) }
enum class WGorunum(val ad: Int) { KARO(R.string.wg_karo), YUVARLAK(R.string.wg_yuvarlak), LISTE(R.string.wg_liste), PORTRE(R.string.wg_portre) }
enum class WArka(val ad: Int) { KOYU(R.string.wa_koyu), ACIK(R.string.wa_acik), DUVAR(R.string.wa_duvar), SAYDAM(R.string.wa_saydam), HAT(R.string.wa_hat) }
enum class WSonGorunum(val ad: Int) { ZENGIN(R.string.ws_zengin), KARTLAR(R.string.ws_kartlar), SADE(R.string.ws_sade) }
enum class WAltBilgi(val ad: Int) { SON_ARAMA(R.string.wb_son), NUMARA(R.string.wb_numara), YOK(R.string.w_yok) }
enum class WDugmeTuru(val ad: Int) { ARA(R.string.ara), WHATSAPP(R.string.wd_whatsapp), YOK(R.string.w_yok) }

/** Bir widget'ın ayarları; her widget ([kimlik] = appWidgetId) ayrı saklanır. */
data class WidgetAyari(
    val kaynak: WKaynak = WKaynak.FAVORI, val gorunum: WGorunum = WGorunum.KARO, val arka: WArka = WArka.HAT,
    val opaklik: Int = 88, val adlar: Boolean = true, val hemenAra: Boolean = true, val cevapsizNokta: Boolean = false,
    val secilenler: List<String> = emptyList(), val sadeceCevapsiz: Boolean = false,
    /** Son aramalar widget'ında satır sayısı; 0 = widget boyuna göre. */
    val satirSayisi: Int = 0,
    /** Yazı boyutu (yüzde) ve kalınlığı: 0 ince, 1 orta, 2 kalın. */
    val yaziOlcegi: Int = 100, val kalinlik: Int = 1, val tamAd: Boolean = true,
    /** Hat'ın yazı tipi; değilse telefonunki. */
    val hatYazisi: Boolean = true,
    /** Köşe yuvarlaklığı (dp), satır aralığı (yüzde) ve yan yana kişi (0 otomatik). */
    val kose: Int = 28, val aralik: Int = 100, val sutun: Int = 0,
    /** Vurgu rengi (ARGB); 0 = uygulamanın vurgu rengi. */
    val vurgu: Int = 0,
    val cerceve: Boolean = true, val baslik: Boolean = true,
    val altBilgi: WAltBilgi = WAltBilgi.SON_ARAMA, val dugme: WDugmeTuru = WDugmeTuru.ARA,
    val sonGorunum: WSonGorunum = WSonGorunum.ZENGIN,
) {
    fun zemin(): Color = when (arka) {
        WArka.KOYU -> Color(0xFF121418).copy(alpha = opaklik / 100f)
        WArka.ACIK -> Color(0xFFFAFAFC).copy(alpha = opaklik / 100f)
        WArka.DUVAR -> androidx.compose.ui.graphics.lerp(Gorunum.duvarRengi ?: Renk.Nane, Color.Black, 0.72f).copy(alpha = opaklik / 100f)
        WArka.SAYDAM -> Color.Transparent
        WArka.HAT -> androidx.compose.ui.graphics.lerp(Renk.Zemin, Renk.KartOpak, 0.5f).copy(alpha = opaklik / 100f)
    }
    fun vurguRengi(): Color = if (vurgu == 0) Gorunum.vurguRengi else Color(vurgu)

    /** Kayıt biçimi: "|" ile ayrılmış alanlar; yeni alan sona eklenir. */
    fun metin(): String = listOf(kaynak.ordinal, gorunum.ordinal, arka.ordinal, opaklik, b(adlar), b(hemenAra), b(cevapsizNokta),
        secilenler.joinToString(","), b(sadeceCevapsiz), satirSayisi, yaziOlcegi, kalinlik, b(tamAd), b(hatYazisi), kose, aralik, sutun,
        vurgu, b(cerceve), b(baslik), altBilgi.ordinal, dugme.ordinal, sonGorunum.ordinal).joinToString("|")

    companion object {
        private fun b(v: Boolean) = if (v) 1 else 0
        private fun sp(c: Context) = c.getSharedPreferences("widget_ayar", Context.MODE_PRIVATE)
        /** [son]: Son aramalar widget'ı. */
        fun oku(c: Context, kimlik: Int, son: Boolean): WidgetAyari = coz(sp(c).getString("w$kimlik", null), son)
        fun yaz(c: Context, kimlik: Int, a: WidgetAyari) = sp(c).edit().putString("w$kimlik", a.metin()).apply()

        /** Önceki sürümün kaydında (10 alan) yeni alanlar yoktur: widget eskisi gibi kalır (başlıksız Favoriler, çerçevesiz). */
        internal fun coz(kayit: String?, son: Boolean): WidgetAyari {
            val p = kayit?.split('|') ?: return WidgetAyari()
            fun <T> e(l: List<T>, i: Int, v: T) = p.getOrNull(i)?.toIntOrNull()?.let { l.getOrNull(it) } ?: v
            fun s(i: Int, v: Int, aralik: IntRange) = (p.getOrNull(i)?.toIntOrNull() ?: v).coerceIn(aralik)
            fun m(i: Int, v: Boolean) = when (p.getOrNull(i)) { "1" -> true; "0" -> false; else -> v }
            return WidgetAyari(e(WKaynak.entries, 0, WKaynak.FAVORI), e(WGorunum.entries, 1, WGorunum.KARO), e(WArka.entries, 2, WArka.KOYU),
                s(3, 88, 10..100), m(4, true), m(5, true), m(6, false), p.getOrNull(7).orEmpty().split(',').filter { it.isNotBlank() },
                m(8, false), p.getOrNull(9)?.toIntOrNull()?.takeIf { it in SatirSecenekleri } ?: 0,
                s(10, 100, 80..160), s(11, 1, 0..2), m(12, true), m(13, true), s(14, 28, 0..40), s(15, 100, 50..200), s(16, 0, 0..5),
                p.getOrNull(17)?.toIntOrNull() ?: 0, m(18, false), m(19, son), e(WAltBilgi.entries, 20, WAltBilgi.SON_ARAMA),
                e(WDugmeTuru.entries, 21, WDugmeTuru.ARA), e(WSonGorunum.entries, 22, WSonGorunum.ZENGIN))
        }
        /** Son aramalar widget'ı satır sayısı seçenekleri; 0 otomatik. */
        val SatirSecenekleri = listOf(0, 3, 4, 5, 6, 8)
    }
}

/** Tek dokunuşla görünüm; kişiler, dokunma ve içerik seçimleri değişmez. */
enum class WHazir(val ad: Int, val uygula: (WidgetAyari) -> WidgetAyari) {
    HAT(R.string.app_name, { it.copy(arka = WArka.HAT, opaklik = 88, kose = 28, gorunum = WGorunum.KARO, sonGorunum = WSonGorunum.ZENGIN,
        yaziOlcegi = 100, kalinlik = 1, cerceve = true) }),
    PORTRE(R.string.wg_portre, { it.copy(arka = WArka.SAYDAM, kose = 28, gorunum = WGorunum.PORTRE, sonGorunum = WSonGorunum.KARTLAR,
        yaziOlcegi = 100, kalinlik = 2, cerceve = false) }),
    CAM(R.string.wh_cam, { it.copy(arka = WArka.DUVAR, opaklik = 45, kose = 34, gorunum = WGorunum.YUVARLAK, sonGorunum = WSonGorunum.SADE,
        yaziOlcegi = 100, kalinlik = 1, cerceve = true) }),
    BUYUK(R.string.wh_buyuk, { it.copy(arka = WArka.KOYU, opaklik = 95, kose = 24, gorunum = WGorunum.LISTE, sonGorunum = WSonGorunum.ZENGIN,
        yaziOlcegi = 140, kalinlik = 2, cerceve = false) }),
    AYDINLIK(R.string.wh_aydinlik, { it.copy(arka = WArka.ACIK, opaklik = 94, kose = 28, gorunum = WGorunum.YUVARLAK, sonGorunum = WSonGorunum.SADE,
        yaziOlcegi = 105, kalinlik = 1, cerceve = false) }),
}

/**
 * Widget eklenirken (ve Android 12+'da widget'a uzun basıp "Ayarlar" ile) açılan düzenleyici. Üstte canlı önizleme;
 * "Kaydet" widget'ı hemen yeniler.
 */
class WidgetAyarActivity : ComponentActivity() {
    // Android 12 ve öncesinde uygulama içinden seçilen dil (13+ sistem kendisi uygular).
    override fun attachBaseContext(taban: android.content.Context) = super.attachBaseContext(Dil.sar(taban))

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        ekranYonunuIzle()
        val kimlik = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, kimlik))
        if (kimlik == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val sinif = AppWidgetManager.getInstance(this).getAppWidgetInfo(kimlik)?.provider?.className.orEmpty()
        val sonAramalar = sinif.endsWith("SonAramalarWidgetAlici")
        setContent {
            WidgetDuzenleyici(WidgetAyari.oku(this, kimlik, sonAramalar), sonAramalar, widgetBoyu(kimlik, sonAramalar)) { ayar ->
                WidgetAyari.yaz(this, kimlik, ayar)
                lifecycleScope.launch {
                    runCatching {
                        val gm = GlanceAppWidgetManager(this@WidgetAyarActivity)
                        val gid = gm.getGlanceIdBy(kimlik)
                        WidgetSurum.art()
                        if (sonAramalar) SonAramalarWidget().update(this@WidgetAyarActivity, gid)
                        else FavorilerWidget().update(this@WidgetAyarActivity, gid)
                    }
                    setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, kimlik))
                    finish()
                }
            }
        }
    }

    /** Widget'ın ana ekrandaki boyu (dp): önizleme aynı boyda çizilir. Henüz yerleşmediyse varsayılan boy. */
    private fun widgetBoyu(kimlik: Int, son: Boolean): DpSize {
        val o = AppWidgetManager.getInstance(this).getAppWidgetOptions(kimlik)
        val yatay = resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val en = o.getInt(if (yatay) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val boy = o.getInt(if (yatay) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return if (en > 80 && boy > 60) DpSize(en.dp, boy.dp) else DpSize(360.dp, if (son) 260.dp else 190.dp)
    }
}

private enum class WSekme(val ad: Int) { GORUNUM(R.string.w_gorunum), YAZI(R.string.w_yazi), RENK(R.string.w_renk), ICERIK(R.string.w_icerik) }

/** Vurgu seçenekleri; 0 uygulamanın kendi rengi. */
private val WVurgular = listOf(0, 0xFF6FB4FF.toInt(), 0xFF7EF5C6.toInt(), 0xFFC79BF0.toInt(), 0xFFFFB86B.toInt(), 0xFFFF8FB0.toInt(), 0xFFF4F6F8.toInt())

/** Üstte (geniş ekranda solda) widget'ın kendisi, yanında dört sekmede ayarlar. */
@Composable
internal fun WidgetDuzenleyici(ilk: WidgetAyari, sonAramalar: Boolean, boyut: DpSize, kaydet: (WidgetAyari) -> Unit) {
    var a by remember { mutableStateOf(ilk) }
    var sekme by remember { mutableStateOf(WSekme.GORUNUM) }
    var acikZemin by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 10.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(if (sonAramalar) R.string.son_aramalar else R.string.sekme_favoriler), style = yazi(18.sp, 800, Renk.Metin),
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(if (acikZemin) R.string.w_koyu_zemin else R.string.w_acik_zemin), style = yazi(13.sp, 650, Renk.Metin),
                modifier = Modifier.clip(RoundedCornerShape(22.dp)).background(Renk.Yuzey2).basinca(0.95f, { acikZemin = !acikZemin })
                    .padding(horizontal = 14.dp, vertical = 12.dp))
            Text(stringResource(R.string.kaydet), style = yazi(14.sp, 800, Renk.NaneKoyu), modifier = Modifier.clip(RoundedCornerShape(22.dp))
                .background(Renk.Nane).basinca(0.95f, { kaydet(a) }).padding(horizontal = 20.dp, vertical = 12.dp))
        }
        BoxWithConstraints(Modifier.weight(1f)) {
            val ayarlar: @Composable (Modifier) -> Unit = { m ->
                Column(m) {
                    Sekmeler(sekme) { sekme = it }
                    androidx.compose.runtime.key(sekme) { WidgetAyarlari(sekme, a, sonAramalar, Modifier.weight(1f)) { a = it } }
                }
            }
            if (maxWidth >= 600.dp) Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 4.dp, bottom = 14.dp)) {
                Sahne(a, sonAramalar, boyut, acikZemin, Modifier.weight(0.48f).fillMaxHeight())
                ayarlar(Modifier.weight(0.52f).fillMaxHeight())
            } else Column(Modifier.fillMaxSize()) {
                Sahne(a, sonAramalar, boyut, acikZemin, Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(minOf(this@BoxWithConstraints.maxHeight * 0.38f, 300.dp)))
                Spacer(Modifier.height(10.dp))
                ayarlar(Modifier.weight(1f))
            }
        }
    }
}

/** Duvar kâğıdını andıran zeminde widget'ın kendisi: ana ekrana gidecek içerik aynı kodla, aynı boyda çizilir. */
@OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
@Composable
private fun Sahne(a: WidgetAyari, son: Boolean, boyut: DpSize, acikZemin: Boolean, modifier: Modifier) {
    val c = LocalContext.current
    val rehber by Telefon.rehber.collectAsState()
    val gecmis by Telefon.gecmis.collectAsState()
    var gorunum by remember { mutableStateOf<android.widget.RemoteViews?>(null) }
    val cizer = remember { androidx.glance.appwidget.GlanceRemoteViews() }
    // Kişi ve kayıtlar yalnız kaynağı değişince okunur: kaydırıcı oynarken fotoğraflar yeniden açılmaz.
    val fav by androidx.compose.runtime.produceState<FavVeri?>(null, a.kaynak, a.secilenler, rehber, gecmis) { if (!son) value = favVeri(c, a) }
    val sonlar by androidx.compose.runtime.produceState<SonVeri?>(null, a.sadeceCevapsiz, rehber, gecmis) { if (son) value = sonVeri(c, a) }
    LaunchedEffect(a, fav, sonlar, acikZemin) {
        if (fav == null && sonlar == null) return@LaunchedEffect
        val rv = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                cizer.compose(c, boyut) {
                    fav?.let { FavorilerIcerik(c, a, FavVeri(it.kisiler, it.kacanlar, it.sonlar, acikZemin)) }
                    sonlar?.let { SonAramalarIcerik(c, a, SonVeri(it.kayitlar, it.cevapsiz, acikZemin)) }
                }.remoteViews
            }
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; HataKaydi.olay("widget önizleme: ${it.javaClass.simpleName}") }
        rv.getOrNull()?.let { gorunum = it }
    }
    val r = Gorunum.duvarRenkleri
    val zemin = if (acikZemin) listOf(Color(0xFF9CC8EC), Color(0xFFD7E6EE), Color(0xFFEBDCC8))
        else listOf(r.getOrNull(0) ?: Color(0xFF16305A), r.getOrNull(1) ?: Color(0xFF33246A), r.getOrNull(2) ?: Color(0xFF5A2347))
            .map { androidx.compose.ui.graphics.lerp(it, Color.Black, 0.35f) }
    BoxWithConstraints(modifier.clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(zemin)), contentAlignment = Alignment.Center) {
        val oran = minOf(1f, (maxWidth - 28.dp) / boyut.width, (maxHeight - 28.dp) / boyut.height)
        androidx.compose.ui.viewinterop.AndroidView({ android.widget.FrameLayout(it) }, Modifier.requiredSize(boyut)
            .graphicsLayer { scaleX = oran; scaleY = oran }, update = { kap ->
            gorunum?.let { rv ->
                if (kap.tag === rv) return@let
                runCatching { rv.apply(kap.context, kap) }.onSuccess { v ->
                    kap.tag = rv
                    kap.removeAllViews()
                    kap.addView(v, android.widget.FrameLayout.LayoutParams(-1, -1))
                }.onFailure { HataKaydi.olay("widget önizleme: ${it.javaClass.simpleName}") }
            }
        })
        // Önizlemeye dokununca arama başlamasın.
        Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(
            androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() } } })
    }
}

@Composable
private fun Sekmeler(secili: WSekme, sec: (WSekme) -> Unit) {
    Row(Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey2).padding(4.dp)) {
        WSekme.entries.forEach { s ->
            Text(stringResource(s.ad), style = yazi(13.5.sp, 700, if (s == secili) Renk.Siyah10 else Renk.Metin2), maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .background(if (s == secili) Renk.Metin else Color.Transparent)
                    .clickable(role = androidx.compose.ui.semantics.Role.Tab) { sec(s) }.padding(vertical = 12.dp))
        }
    }
}

@Composable
private fun WidgetAyarlari(sekme: WSekme, a: WidgetAyari, son: Boolean, modifier: Modifier, degis: (WidgetAyari) -> Unit) {
    var arama by remember { mutableStateOf("") }
    val rehber by Telefon.rehber.collectAsState()
    val liste = !son && a.gorunum == WGorunum.LISTE
    LazyColumn(modifier.fillMaxWidth()) {
        when (sekme) {
            WSekme.GORUNUM -> item {
                Baslik(R.string.w_hazir)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WHazir.entries.forEach { h -> HazirKart(h, h.uygula(a) == a) { degis(h.uygula(a)) } }
                }
                Baslik(R.string.w_bicim)
                if (son) Ciplar(WSonGorunum.entries.map { it.ad }, a.sonGorunum.ordinal) { degis(a.copy(sonGorunum = WSonGorunum.entries[it])) }
                else Ciplar(WGorunum.entries.map { it.ad }, a.gorunum.ordinal) { degis(a.copy(gorunum = WGorunum.entries[it])) }
                if (son) {
                    Baslik(R.string.w_satir_sayisi)
                    val oto = stringResource(R.string.w_otomatik)
                    val l = WidgetAyari.SatirSecenekleri
                    CipMetin(l.map { if (it == 0) oto else "$it" }, l.indexOf(a.satirSayisi)) { degis(a.copy(satirSayisi = l[it])) }
                } else if (!liste) {
                    Baslik(R.string.w_sutun)
                    val l = listOf(0, 2, 3, 4, 5)
                    val oto = stringResource(R.string.w_otomatik)
                    CipMetin(l.map { if (it == 0) oto else "$it" }, l.indexOf(a.sutun)) { degis(a.copy(sutun = l[it])) }
                }
                Kaydirici(R.string.w_kose, a.kose, 0..40, 2, { "$it" }) { degis(a.copy(kose = it)) }
                if ((son && a.sonGorunum != WSonGorunum.KARTLAR) || (!son && a.gorunum != WGorunum.PORTRE))
                    Kaydirici(R.string.w_aralik, a.aralik, 50..200, 10, { "%$it" }) { degis(a.copy(aralik = it)) }
            }
            WSekme.YAZI -> item {
                Kaydirici(R.string.w_yazi_boyu, a.yaziOlcegi, 80..160, 5, { "%$it" }) { degis(a.copy(yaziOlcegi = it)) }
                Baslik(R.string.w_kalinlik)
                Ciplar(listOf(R.string.w_ince, R.string.w_orta, R.string.w_kalin), a.kalinlik) { degis(a.copy(kalinlik = it)) }
                Baslik(R.string.w_yazi_tipi)
                Ciplar(listOf(R.string.app_name, R.string.w_telefon_yazisi), if (a.hatYazisi) 0 else 1) { degis(a.copy(hatYazisi = it == 0)) }
                Baslik(R.string.w_kisi_adi)
                Ciplar(listOf(R.string.w_tam_ad, R.string.w_ilk_ad), if (a.tamAd) 0 else 1) { degis(a.copy(tamAd = it == 0)) }
                if (!son && !liste) Grup { Anahtar(R.string.w_adlar, a.adlar) { degis(a.copy(adlar = it)) } }
            }
            // Portrede widget'ın kendi zemini yoktur: renk ayarlarının etkisi olmaz.
            WSekme.RENK -> if (!son && a.gorunum == WGorunum.PORTRE) item {
                Text(stringResource(R.string.w_portre_renk), style = yazi(14.sp, 500, Renk.Soluk), modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp))
            } else item {
                Baslik(R.string.w_arka_plan)
                val l = listOf(WArka.HAT, WArka.KOYU, WArka.ACIK, WArka.DUVAR, WArka.SAYDAM)
                Ciplar(l.map { it.ad }, l.indexOf(a.arka)) { degis(a.copy(arka = l[it])) }
                if (a.arka != WArka.SAYDAM) Kaydirici(R.string.w_opaklik, a.opaklik, 10..100, 5, { "%$it" }) { degis(a.copy(opaklik = it)) }
                Baslik(R.string.w_vurgu)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WVurgular.forEach { v ->
                        val secili = a.vurgu == v
                        val ad = if (v == 0) stringResource(R.string.w_vurgu_hat) else "#%06X".format(v and 0xFFFFFF)
                        Box(Modifier.size(48.dp).clip(CircleShape).border(2.dp, if (secili) Renk.Metin else Color.Transparent, CircleShape)
                            .clickable(onClickLabel = ad) { degis(a.copy(vurgu = v)) }.padding(5.dp).clip(CircleShape)
                            .background(if (v == 0) Gorunum.vurguRengi else Color(v)), contentAlignment = Alignment.Center) {
                            if (v == 0) Text("H", style = yazi(15.sp, 800, Gorunum.vurguKoyu))
                        }
                    }
                }
                if (a.arka != WArka.SAYDAM && !(son && a.sonGorunum == WSonGorunum.KARTLAR))
                    Grup { Anahtar(R.string.w_cerceve, a.cerceve) { degis(a.copy(cerceve = it)) } }
            }
            WSekme.ICERIK -> {
                item {
                    if (!son) {
                        Baslik(R.string.w_kaynak)
                        Ciplar(WKaynak.entries.map { it.ad }, a.kaynak.ordinal) { degis(a.copy(kaynak = WKaynak.entries[it])) }
                    }
                    if (liste || (son && a.sonGorunum != WSonGorunum.SADE)) {
                        Baslik(R.string.w_dugme)
                        Ciplar(WDugmeTuru.entries.map { it.ad }, a.dugme.ordinal) { degis(a.copy(dugme = WDugmeTuru.entries[it])) }
                    }
                    if (liste) {
                        Baslik(R.string.w_alt_bilgi)
                        Ciplar(WAltBilgi.entries.map { it.ad }, a.altBilgi.ordinal) { degis(a.copy(altBilgi = WAltBilgi.entries[it])) }
                    }
                    Grup {
                        Anahtar(if (son) R.string.w_baslik_son else R.string.w_baslik, a.baslik) { degis(a.copy(baslik = it)) }
                        if (son) Anahtar(R.string.w_sadece_cevapsiz, a.sadeceCevapsiz) { degis(a.copy(sadeceCevapsiz = it)) }
                        else {
                            if (!liste || a.dugme == WDugmeTuru.YOK) Anahtar(R.string.w_hemen_ara, a.hemenAra) { degis(a.copy(hemenAra = it)) }
                            Anahtar(R.string.w_cevapsiz_nokta, a.cevapsizNokta) { degis(a.copy(cevapsizNokta = it)) }
                        }
                    }
                }
                if (!son && a.kaynak == WKaynak.SECILEN) {
                    // Seçilenler sırasıyla üstte: yukarı/aşağı ile sıralanır, × ile çıkarılır. Widget bu sırayla gösterir.
                        item {
                            Baslik(R.string.w_secilenler)
                            if (a.secilenler.isEmpty()) Text(stringResource(R.string.w_secilen_bos), style = yazi(13.sp, 500, Renk.Soluk),
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 6.dp))
                        }
                        itemsIndexed(a.secilenler, key = { _, n -> "s-$n" }) { i, n ->
                            val ad = Telefon.kisiAdi(n) ?: com.erkan.hat.ui.numaraBicimi(n)
                            Row(Modifier.animateItem().padding(horizontal = 12.dp, vertical = 3.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                                .background(Renk.Kart).padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("${i + 1}", style = yazi(13.sp, 800, Renk.Nane), modifier = Modifier.width(18.dp))
                                Avatar(ad, 38.dp, numara = n)
                                Text(ad, style = yazi(15.sp, 650, Renk.Metin), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                SiraDugmesi("↑", i > 0) { degis(a.copy(secilenler = a.secilenler.toMutableList().apply { add(i - 1, removeAt(i)) })) }
                                SiraDugmesi("↓", i < a.secilenler.size - 1) { degis(a.copy(secilenler = a.secilenler.toMutableList().apply { add(i + 1, removeAt(i)) })) }
                                SiraDugmesi("×", true) { degis(a.copy(secilenler = a.secilenler.filterIndexed { j, _ -> j != i })) }
                            }
                        }
                        item {
                            Baslik(R.string.w_kisi_ekle)
                            androidx.compose.material3.OutlinedTextField(arama, { arama = it }, singleLine = true,
                                placeholder = { Text(stringResource(R.string.ara_ipucu), style = yazi(14.sp, 500, Renk.Soluk)) },
                                shape = RoundedCornerShape(18.dp), textStyle = yazi(15.sp, 600, Renk.Metin),
                                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Renk.Nane, unfocusedBorderColor = Renk.Cizgi, cursorColor = Renk.Nane,
                                    focusedContainerColor = Renk.Kart, unfocusedContainerColor = Renk.Kart),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth())
                        }
                        val tr = java.util.Locale.forLanguageTag("tr")
                        val kisiler = AkilliArama.kisileriSirala(arama, rehber.sortedBy { it.ad.lowercase(tr) }, emptyMap(), Telefon.kisiEkleri.value)
                            .filter { k -> a.secilenler.none { ayniNumara(it, k.numara) } }
                        items(kisiler, key = { "${it.kisiId}-${it.numara}" }) { k ->
                            val dolu = a.secilenler.size >= 12
                            Row(Modifier.fillMaxWidth().clickable(enabled = !dolu) {
                                degis(a.copy(secilenler = a.secilenler + k.numara))
                            }.padding(horizontal = 22.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Avatar(k.ad, 38.dp, numara = k.numara)
                                Text(k.ad, style = yazi(15.sp, 600, if (dolu) Renk.Soluk else Renk.Metin), modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Box(Modifier.size(30.dp).clip(CircleShape).background(if (dolu) Renk.Yuzey2 else Renk.Nane.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center) { Text("+", style = yazi(18.sp, 800, if (dolu) Renk.Soluk else Renk.Nane)) }
                            }
                        }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Hazır görünümün küçük örneği. */
@Composable
private fun HazirKart(h: WHazir, secili: Boolean, sec: () -> Unit) {
    val a = h.uygula(WidgetAyari())
    val zemin = when (h) {
        WHazir.PORTRE -> Brush.linearGradient(listOf(Color(0xFFF3A77C), Color(0xFF7C3A52)))
        WHazir.HAT -> Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(Gorunum.vurguRengi, Color.Black, 0.65f), Color(0xFF0B1016)))
        else -> androidx.compose.ui.graphics.SolidColor(a.zemin())
    }
    Column(Modifier.width(100.dp).clickable(interactionSource = null, indication = null, onClick = sec), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Yuzey2).background(zemin)
            .border(2.dp, if (secili) Renk.Nane else Renk.Cizgi, RoundedCornerShape(20.dp)), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            Text("Aa", style = yazi(if (h == WHazir.BUYUK) 28.sp else 19.sp, if (a.kalinlik == 2) 800 else 650,
                if (a.arka == WArka.ACIK) Color(0xFF111317) else Color(0xFFF4F6F8)))
        }
        Text(stringResource(h.ad), style = yazi(12.5.sp, if (secili) 800 else 600, if (secili) Renk.Metin else Renk.Metin2), maxLines = 1,
            modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun Kaydirici(ad: Int, deger: Int, aralik: IntRange, adim: Int, yaz: (Int) -> String, degis: (Int) -> Unit) {
    Baslik(ad)
    val etiket = stringResource(ad)
    Row(Modifier.padding(start = 22.dp, end = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Slider(deger.toFloat(), { v -> ((v / adim).roundToInt() * adim).coerceIn(aralik).let { if (it != deger) degis(it) } },
            valueRange = aralik.first.toFloat()..aralik.last.toFloat(),
            modifier = Modifier.weight(1f).padding(end = 12.dp).semantics { contentDescription = etiket },
            colors = SliderDefaults.colors(thumbColor = Renk.Metin, activeTrackColor = Renk.Nane, inactiveTrackColor = Renk.Yuzey2))
        Text(yaz(deger), style = yazi(14.sp, 700, Renk.Metin), modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun Grup(icerik: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 18.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Kart), content = icerik)

@Composable
private fun Baslik(ad: Int) = Text(stringResource(ad), style = yazi(13.5.sp, 700, Renk.Soluk),
    modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 8.dp))

@Composable
private fun Ciplar(adlar: List<Int>, secili: Int, sec: (Int) -> Unit) = CipMetin(adlar.map { stringResource(it) }, secili, sec)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CipMetin(adlar: List<String>, secili: Int, sec: (Int) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        adlar.forEachIndexed { i, ad ->
            Text(ad, style = yazi(13.5.sp, if (i == secili) 800 else 650, if (i == secili) Renk.NaneKoyu else Renk.Metin), maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(15.dp)).background(if (i == secili) Renk.Nane else Renk.Yuzey2)
                    .basinca(0.95f, { sec(i) }).padding(horizontal = 15.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun SiraDugmesi(isaret: String, etkin: Boolean, tikla: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).background(Renk.Yuzey2).clickable(enabled = etkin, onClick = tikla),
        contentAlignment = Alignment.Center) {
        Text(isaret, style = yazi(17.sp, 800, if (etkin) Renk.Metin else Renk.Soluk.copy(alpha = 0.4f)))
    }
}

@Composable
private fun Anahtar(ad: Int, acik: Boolean, degis: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { degis(!acik) }.padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(ad), style = yazi(14.sp, 600, Renk.Metin), modifier = Modifier.weight(1f))
        Box(Modifier.size(44.dp, 24.dp).clip(RoundedCornerShape(12.dp)).background(if (acik) Renk.Nane else Renk.Yuzey2).padding(3.dp)) {
            Box(Modifier.offset(x = if (acik) 20.dp else 0.dp).size(18.dp).clip(CircleShape).background(if (acik) Renk.NaneKoyu else Renk.Soluk))
        }
    }
}
