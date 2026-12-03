package com.erkan.hat

import android.app.Activity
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
import com.erkan.hat.ui.BolumBasligi
import com.erkan.hat.ui.Gorunum
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.basinca
import com.erkan.hat.ui.yazi
import kotlinx.coroutines.launch

/** Widget'ın kişi kaynağı, görünümü ve arka planı. */
enum class WKaynak(val ad: Int) { FAVORI(R.string.wk_favoriler), SIK(R.string.wk_sik), SECILEN(R.string.wk_secilen) }
enum class WGorunum(val ad: Int) { KARO(R.string.wg_karo), YUVARLAK(R.string.wg_yuvarlak), LISTE(R.string.wg_liste) }
enum class WArka(val ad: Int) { KOYU(R.string.wa_koyu), ACIK(R.string.wa_acik), DUVAR(R.string.wa_duvar), SAYDAM(R.string.wa_saydam) }

/** Bir widget'ın ayarları; her widget ([kimlik] = appWidgetId) ayrı saklanır. */
data class WidgetAyari(
    val kaynak: WKaynak = WKaynak.FAVORI, val gorunum: WGorunum = WGorunum.KARO, val arka: WArka = WArka.KOYU,
    val opaklik: Int = 88, val adlar: Boolean = true, val hemenAra: Boolean = true, val cevapsizNokta: Boolean = false,
    val secilenler: List<String> = emptyList(), val sadeceCevapsiz: Boolean = false,
    /** Son aramalar widget'ında satır sayısı; 0 = widget boyuna göre. */
    val satirSayisi: Int = 0,
) {
    /** Arka plan rengi ve üstündeki yazı rengi. */
    fun zemin(): Color = when (arka) {
        WArka.KOYU -> Color(0xFF121418).copy(alpha = opaklik / 100f)
        WArka.ACIK -> Color(0xFFFAFAFC).copy(alpha = opaklik / 100f)
        WArka.DUVAR -> androidx.compose.ui.graphics.lerp(Gorunum.duvarRengi ?: Renk.Nane, Color.Black, 0.72f).copy(alpha = opaklik / 100f)
        WArka.SAYDAM -> Color.Transparent
    }
    fun yazi(): Color = if (arka == WArka.ACIK) Color(0xFF111317) else Color(0xFFF4F6F8)
    fun soluk(): Color = if (arka == WArka.ACIK) Color(0xFF4C535C) else Color(0xFFB6BDC5)

    companion object {
        private fun sp(c: Context) = c.getSharedPreferences("widget_ayar", Context.MODE_PRIVATE)
        fun oku(c: Context, kimlik: Int): WidgetAyari {
            val p = sp(c).getString("w$kimlik", null)?.split('|') ?: return WidgetAyari()
            fun <T> e(l: List<T>, i: Int, v: T) = p.getOrNull(i)?.toIntOrNull()?.let { l.getOrNull(it) } ?: v
            return WidgetAyari(e(WKaynak.entries, 0, WKaynak.FAVORI), e(WGorunum.entries, 1, WGorunum.KARO),
                e(WArka.entries, 2, WArka.KOYU), p.getOrNull(3)?.toIntOrNull() ?: 88, p.getOrNull(4) != "0",
                p.getOrNull(5) != "0", p.getOrNull(6) == "1", p.getOrNull(7).orEmpty().split(',').filter { it.isNotBlank() },
                p.getOrNull(8) == "1", p.getOrNull(9)?.toIntOrNull()?.takeIf { it in SatirSecenekleri } ?: 0)
        }
        fun yaz(c: Context, kimlik: Int, a: WidgetAyari) = sp(c).edit().putString("w$kimlik", listOf(a.kaynak.ordinal,
            a.gorunum.ordinal, a.arka.ordinal, a.opaklik, if (a.adlar) 1 else 0, if (a.hemenAra) 1 else 0,
            if (a.cevapsizNokta) 1 else 0, a.secilenler.joinToString(","), if (a.sadeceCevapsiz) 1 else 0, a.satirSayisi).joinToString("|")).apply()
        /** Son aramalar widget'ı satır sayısı seçenekleri; 0 otomatik. */
        val SatirSecenekleri = listOf(0, 3, 4, 5, 6, 8)
    }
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
            WidgetDuzenleyici(WidgetAyari.oku(this, kimlik), sonAramalar) { ayar ->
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
}

@Composable
private fun WidgetDuzenleyici(ilk: WidgetAyari, sonAramalar: Boolean, kaydet: (WidgetAyari) -> Unit) {
    var a by remember { mutableStateOf(ilk) }
    var arama by remember { mutableStateOf("") }
    val rehber by Telefon.rehber.collectAsState()
    Column(Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(start = 22.dp, end = 16.dp, top = 14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (sonAramalar) R.string.son_aramalar else R.string.sekme_favoriler), style = yazi(22.sp, 800, Renk.Metin),
                modifier = Modifier.weight(1f))
            Text(stringResource(R.string.kaydet), style = yazi(14.sp, 800, Renk.NaneKoyu), modifier = Modifier.clip(RoundedCornerShape(16.dp))
                .background(Renk.Nane).basinca(0.95f, { kaydet(a) }).padding(horizontal = 18.dp, vertical = 10.dp))
        }
        // Canlı önizleme: duvar kağıdını andıran zeminde.
        Box(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF3B6FD8), Color(0xFF7A4FD6), Color(0xFF0F8F8A)))).padding(16.dp)) {
            WidgetOnizleme(a, sonAramalar)
        }
        LazyColumn(Modifier.weight(1f)) {
            item {
                if (!sonAramalar) {
                    Baslik(R.string.w_kaynak)
                    Ciplar(WKaynak.entries.map { it.ad }, a.kaynak.ordinal) { a = a.copy(kaynak = WKaynak.entries[it]) }
                    Baslik(R.string.w_gorunum)
                    Ciplar(WGorunum.entries.map { it.ad }, a.gorunum.ordinal) { a = a.copy(gorunum = WGorunum.entries[it]) }
                }
                if (sonAramalar) {
                    Baslik(R.string.w_satir_sayisi)
                    val secenekler = WidgetAyari.SatirSecenekleri
                    Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        secenekler.forEach { n ->
                            val secili = a.satirSayisi == n
                            val ad = if (n == 0) stringResource(R.string.w_otomatik) else "$n"
                            Text(ad, style = yazi(12.5.sp, 650, if (secili) Renk.Siyah10 else Renk.Metin), maxLines = 1,
                                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (secili) Renk.Metin else Renk.Yuzey2)
                                    .basinca(0.95f, { a = a.copy(satirSayisi = n) }).padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
                Baslik(R.string.w_arka_plan)
                Ciplar(WArka.entries.map { it.ad }, a.arka.ordinal) { a = a.copy(arka = WArka.entries[it]) }
                if (a.arka != WArka.SAYDAM) Row(Modifier.padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.w_opaklik), style = yazi(13.sp, 600, Renk.Metin2))
                    Slider(a.opaklik.toFloat(), { a = a.copy(opaklik = it.toInt()) }, valueRange = 20f..100f,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        colors = SliderDefaults.colors(thumbColor = Renk.Metin, activeTrackColor = Renk.Nane, inactiveTrackColor = Renk.Yuzey2))
                    Text("%${a.opaklik}", style = yazi(13.sp, 700, Renk.Metin), modifier = Modifier.width(44.dp))
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Kart)) {
                    if (sonAramalar) Anahtar(R.string.w_sadece_cevapsiz, a.sadeceCevapsiz) { a = a.copy(sadeceCevapsiz = it) }
                    else {
                        Anahtar(R.string.w_adlar, a.adlar) { a = a.copy(adlar = it) }
                        Anahtar(R.string.w_hemen_ara, a.hemenAra) { a = a.copy(hemenAra = it) }
                        Anahtar(R.string.w_cevapsiz_nokta, a.cevapsizNokta) { a = a.copy(cevapsizNokta = it) }
                    }
                }
            }
            if (!sonAramalar && a.kaynak == WKaynak.SECILEN) {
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
                        SiraDugmesi("↑", i > 0) { a = a.copy(secilenler = a.secilenler.toMutableList().apply { add(i - 1, removeAt(i)) }) }
                        SiraDugmesi("↓", i < a.secilenler.size - 1) { a = a.copy(secilenler = a.secilenler.toMutableList().apply { add(i + 1, removeAt(i)) }) }
                        SiraDugmesi("×", true) { a = a.copy(secilenler = a.secilenler.filterIndexed { j, _ -> j != i }) }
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
                val q = arama.trim().lowercase(tr)
                val kisiler = rehber.distinctBy { if (it.kisiId > 0) it.kisiId.toString() else it.numara }
                    .filter { k -> a.secilenler.none { ayniNumara(it, k.numara) } }
                    .filter { q.isEmpty() || it.ad.lowercase(tr).contains(q) || it.numara.filter(Char::isDigit).contains(q.filter(Char::isDigit).ifEmpty { "\u0000" }) }
                    .sortedBy { it.ad.lowercase(tr) }
                items(kisiler, key = { "${it.kisiId}-${it.numara}" }) { k ->
                    val dolu = a.secilenler.size >= 12
                    Row(Modifier.fillMaxWidth().clickable(enabled = !dolu) {
                        a = a.copy(secilenler = a.secilenler + k.numara)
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
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun WidgetOnizleme(a: WidgetAyari, sonAramalar: Boolean) {
    val ornek = listOf("Aşkım" to "05551112233", "Kadir Amca" to "05321234567", "İdris" to "05449998877", "Annem" to "05301112233")
    val sekil = RoundedCornerShape(24.dp)
    Column(Modifier.fillMaxWidth().clip(sekil).background(a.zemin())
        .then(if (a.arka == WArka.SAYDAM) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = 0.08f), sekil)).padding(12.dp)) {
        if (sonAramalar) {
            Text(stringResource(R.string.son_aramalar), style = yazi(12.sp, 700, a.soluk()), modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
            val ornekler = (ornek + ornek).take(if (a.satirSayisi == 0) 3 else a.satirSayisi.coerceAtMost(5))
            ornekler.forEachIndexed { i, (ad, n) ->
                val kacan = a.sadeceCevapsiz || i == 0
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(ad, 32.dp, numara = n)
                    Column(Modifier.weight(1f)) {
                        Text(ad, style = yazi(13.sp, 650, if (kacan) Color(0xFFFF7B7E) else a.yazi()))
                        Text(stringResource(if (kacan) R.string.cevapsiz else R.string.giden), style = yazi(11.sp, 500, a.soluk()))
                    }
                }
            }
        } else if (a.gorunum == WGorunum.LISTE) ornek.take(3).forEach { (ad, n) ->
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(ad, 34.dp, numara = n)
                Text(ad, style = yazi(13.sp, 650, a.yazi()), modifier = Modifier.weight(1f))
                Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF16A34A)))
            }
        } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            ornek.forEachIndexed { i, (ad, n) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box {
                        Avatar(ad, 54.dp, if (a.gorunum == WGorunum.YUVARLAK) CircleShape else RoundedCornerShape(19.dp), numara = n)
                        if (a.cevapsizNokta && i == 1) Box(Modifier.align(Alignment.TopEnd).offset(2.dp, (-2).dp).size(12.dp).clip(CircleShape)
                            .background(Color(0xFFFF5D5F)))
                    }
                    if (a.adlar) Text(ad.substringBefore(' '), style = yazi(11.sp, 650, a.yazi()), modifier = Modifier.padding(top = 5.dp))
                }
            }
        }
    }
}

@Composable
private fun Baslik(ad: Int) = Text(stringResource(ad).uppercase(), style = BolumBasligi,
    modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 8.dp))

@Composable
private fun Ciplar(adlar: List<Int>, secili: Int, sec: (Int) -> Unit) {
    Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        adlar.forEachIndexed { i, ad ->
            Text(stringResource(ad), style = yazi(12.5.sp, 650, if (i == secili) Renk.Siyah10 else Renk.Metin), maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (i == secili) Renk.Metin else Renk.Yuzey2)
                    .basinca(0.95f, { sec(i) }).padding(horizontal = 12.dp, vertical = 8.dp))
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
