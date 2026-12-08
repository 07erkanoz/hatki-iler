package com.erkan.hat.ui

import android.provider.ContactsContract
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.sqrt

/*
 * İlişki şeridi (Ayarlar › Kişi kaydetme › Kişi sayfası): kişiyle ilk aramadan bugüne görüşmeler, notlar, doğum günleri
 * ve uzun sessizlikler tek yatay şeritte. Yalnız telefondaki veriler; açık değilse ya da az arama varsa hiç çizilmez.
 */

private const val GUN_MS = 86_400_000L

/** Şeridin hesaplanmış hali. [sessizlik]: en uzun ara (60 günden uzunsa). */
class SeritVerisi(
    val ilk: Long, val son: Long, val aramalar: List<Kayit>, val notlar: List<com.erkan.hat.Not>, val dogumlar: List<Long>,
    val sessizlik: Pair<Long, Long>?, val enUzun: Kayit?, val enCokGun: DayOfWeek?, val enCokDilim: Int, val degisim: Int?,
)

/** En az 5 kayıt ve 30 günlük geçmiş yoksa null (şerit görünmez). */
internal fun seritHesapla(kayitlar: List<Kayit>, notlar: List<com.erkan.hat.Not>, dogum: String?, simdi: Long,
                          bolge: ZoneId = ZoneId.systemDefault()): SeritVerisi? {
    val l = kayitlar.filter { it.tur != KayitTuru.ENGELLI }.sortedBy { it.zaman }
    if (l.size < 5) return null
    val ilk = l.first().zaman
    if (simdi - ilk < 30 * GUN_MS) return null
    // Doğum günleri: şeridin içine düşen her yıl.
    val dogumlar = buildList {
        val p = dogum?.trim()?.removePrefix("--")?.split('-').orEmpty()
        val ay = p.getOrNull(p.size - 2)?.toIntOrNull()
        val gun = p.getOrNull(p.size - 1)?.take(2)?.toIntOrNull()
        if (ay != null && gun != null) {
            val basYil = Instant.ofEpochMilli(ilk).atZone(bolge).year
            val sonYil = Instant.ofEpochMilli(simdi).atZone(bolge).year
            for (y in basYil..sonYil) runCatching { LocalDate.of(y, ay, gun) }.getOrNull()
                ?.atStartOfDay(bolge)?.toInstant()?.toEpochMilli()?.takeIf { it in ilk..simdi }?.let { add(it) }
        }
    }
    var sessizlik: Pair<Long, Long>? = null
    for (i in 1 until l.size) {
        val a = l[i - 1].zaman; val b = l[i].zaman
        if (b - a >= 60 * GUN_MS && (sessizlik == null || b - a > sessizlik.second - sessizlik.first)) sessizlik = a to b
    }
    val konusulan = l.filter { it.sure > 0 }
    // En çok konuşulan gün ve dilim (sabah, öğleden sonra, akşam, gece); en az 3 görüşme.
    val sayac = konusulan.groupingBy {
        val z = Instant.ofEpochMilli(it.zaman).atZone(bolge)
        z.dayOfWeek to when (z.hour) { in 6..11 -> 0; in 12..16 -> 1; in 17..21 -> 2; else -> 3 }
    }.eachCount()
    val enCok = sayac.maxByOrNull { it.value }?.takeIf { it.value >= 3 }?.key
    val son90 = l.count { it.zaman >= simdi - 90 * GUN_MS }
    val onceki90 = l.count { it.zaman in (simdi - 180 * GUN_MS) until (simdi - 90 * GUN_MS) }
    val degisim = if (onceki90 >= 3) ((son90 - onceki90) * 100f / onceki90).toInt() else null
    return SeritVerisi(ilk, simdi, l, notlar.filter { it.zaman in ilk..simdi }, dogumlar, sessizlik,
        konusulan.maxByOrNull { it.sure }, enCok?.first, enCok?.second ?: -1, degisim)
}

/** Rehberdeki doğum günü ("1990-12-12" ya da yılsız "--12-12"); yoksa null. */
private fun dogumTarihi(c: android.content.Context, kisiId: Long): String? {
    if (kisiId <= 0 || c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) !=
        android.content.pm.PackageManager.PERMISSION_GRANTED) return null
    return runCatching {
        c.contentResolver.query(ContactsContract.Data.CONTENT_URI, arrayOf(ContactsContract.Data.DATA1),
            "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} = ? AND ${ContactsContract.Data.DATA2} = ?",
            arrayOf(kisiId.toString(), ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Event.TYPE_BIRTHDAY.toString()), null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
}

private fun turRengi(t: KayitTuru): Color = when (t) {
    KayitTuru.GELEN -> Renk.Nane
    KayitTuru.GIDEN -> Renk.Mavi
    else -> Renk.KirmiziAcik
}

/** Aramanın şeritte ve sayfada aynı kalan küçük dikey kayması (noktalar üst üste binmesin). */
private fun kayma(k: Kayit): Float = ((k.zaman / 1000 % 97).toFloat() / 96f - 0.5f)

private fun noktaYaricapi(k: Kayit, en: Float): Float = en * (0.35f + 0.65f * sqrt((k.sure.coerceAtMost(3600)) / 3600f))

@Composable
private fun sureYazisi(sn: Int): String = when {
    sn >= 3600 -> "%d:%02d:%02d".format(sn / 3600, sn % 3600 / 60, sn % 60)
    else -> sure(sn.toLong())
}

@Composable
private fun birlikteYazisi(ilk: Long, simdi: Long): String {
    val bolge = ZoneId.systemDefault()
    val ay = ChronoUnit.MONTHS.between(Instant.ofEpochMilli(ilk).atZone(bolge).toLocalDate(), Instant.ofEpochMilli(simdi).atZone(bolge).toLocalDate()).toInt()
    return when {
        ay >= 12 && ay % 12 != 0 -> stringResource(R.string.serit_yil_ay, ay / 12, ay % 12)
        ay >= 12 -> stringResource(R.string.serit_yil, ay / 12)
        else -> stringResource(R.string.serit_ay, ay.coerceAtLeast(1))
    }
}

@Composable
private fun enCokYazisi(v: SeritVerisi): String? {
    val gun = v.enCokGun ?: return null
    val yerel = LocalConfiguration.current.locales[0]
    val dilim = stringResource(when (v.enCokDilim) { 0 -> R.string.serit_sabah; 1 -> R.string.serit_ogle; 2 -> R.string.serit_aksam; else -> R.string.serit_gece })
    return stringResource(R.string.serit_en_cok_bicim, gun.getDisplayName(TextStyle.FULL, yerel), dilim)
}

/** Kişi sayfasındaki kart. [ornek]: yalnız ekran görüntüsü testleri (doğum günü ve notlar dahil hazır veri). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun IliskiSeridi(ad: String, numara: String, kisiId: Long, kayitlar: List<Kayit>, ara: () -> Unit,
                          ornek: SeritVerisi? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val notSurum by com.erkan.hat.Notlar.surum.collectAsState()
    val dogum by produceState<String?>(null, kisiId) { value = withContext(Dispatchers.IO) { dogumTarihi(ctx, kisiId) } }
    val v = ornek ?: remember(kayitlar, notSurum, dogum) {
        seritHesapla(kayitlar, com.erkan.hat.Notlar.oku(numara), dogum, System.currentTimeMillis())
    } ?: return
    var sayfa by remember { mutableStateOf(false) }
    var secilen by remember { mutableStateOf<Kayit?>(null) }
    val acilis = remember { Animatable(0f) }
    LaunchedEffect(Unit) { acilis.animateTo(1f, tween(900, 200)) }
    val olcer = rememberTextMeasurer()
    val yilYazisi = yazi(10.5.sp, 700, Renk.Soluk)
    val bugunYazisi = yazi(10.5.sp, 800, Renk.Nane)
    val sessizYazisi = yazi(10.sp, 600, Renk.Soluk)
    val bugun = stringResource(R.string.serit_bugun)
    val sessizlikAy = v.sessizlik?.let { ((it.second - it.first) / (30 * GUN_MS)).toInt() }
    val sessizlikEtiketi = sessizlikAy?.let { stringResource(R.string.serit_sessizlik, it) }
    val bolge = ZoneId.systemDefault()
    val ilkAy = DateTimeFormatter.ofPattern("MMM yyyy", LocalConfiguration.current.locales[0])
        .format(Instant.ofEpochMilli(v.ilk).atZone(bolge))

    Column(modifier.padding(top = 26.dp, start = 18.dp, end = 18.dp).fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi3, Yuvarlak22).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.serit_baslik, birlikteYazisi(v.ilk, v.son)).uppercase(LocalConfiguration.current.locales[0]),
                style = yazi(11.5.sp, 800, Renk.Nane, 1.3.sp), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.serit_tumu) + " ›", style = yazi(12.5.sp, 700, Renk.Soluk),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).basinca(0.94f, { sayfa = true }).padding(horizontal = 6.dp, vertical = 4.dp))
        }
        // Yıllar soldan sağa; noktalar aramalar (büyüklüğü süre, rengi tür), üstte not ve doğum günü işaretleri.
        Canvas(Modifier.padding(top = 10.dp).fillMaxWidth().height(118.dp).pointerInput(v) {
            detectTapGestures { p ->
                val sol = 6.dp.toPx(); val sag = size.width - 6.dp.toPx()
                val x = { z: Long -> sol + (z - v.ilk).toFloat() / (v.son - v.ilk).coerceAtLeast(1) * (sag - sol) }
                secilen = v.aramalar.minByOrNull { abs(x(it.zaman) - p.x) }?.takeIf { abs(x(it.zaman) - p.x) < 24.dp.toPx() }
            }
        }) {
            val sol = 6.dp.toPx(); val sag = size.width - 6.dp.toPx()
            val orta = 64.dp.toPx()
            val x = { z: Long -> sol + (z - v.ilk).toFloat() / (v.son - v.ilk).coerceAtLeast(1) * (sag - sol) }
            val gorunen = acilis.value
            drawLine(Color.White.copy(alpha = 0.12f), Offset(sol, orta), Offset(sol + (sag - sol) * gorunen, orta), 1.5.dp.toPx())
            // Yıl çizgileri.
            val basYil = Instant.ofEpochMilli(v.ilk).atZone(bolge).year
            val sonYil = Instant.ofEpochMilli(v.son).atZone(bolge).year
            for (y in (basYil + 1)..sonYil) {
                val z = LocalDate.of(y, 1, 1).atStartOfDay(bolge).toInstant().toEpochMilli()
                val xx = x(z)
                drawLine(Color.White.copy(alpha = 0.22f), Offset(xx, orta - 7.dp.toPx()), Offset(xx, orta + 7.dp.toPx()), 1.dp.toPx())
                val t = olcer.measure("$y", yilYazisi)
                if (xx - t.size.width / 2 > sol + 50.dp.toPx() && xx + t.size.width / 2 < sag - 36.dp.toPx())
                    drawText(t, topLeft = Offset(xx - t.size.width / 2, orta + 20.dp.toPx()))
            }
            drawText(olcer.measure(ilkAy, yilYazisi), topLeft = Offset(sol, orta + 20.dp.toPx()))
            val bt = olcer.measure(bugun, bugunYazisi)
            drawText(bt, topLeft = Offset(sag - bt.size.width, orta + 20.dp.toPx()))
            // En uzun sessizlik: kesik çizgi ve etiket.
            v.sessizlik?.let { (a, b) ->
                val x1 = x(a); val x2 = x(b)
                drawLine(Renk.Kart, Offset(x1, orta), Offset(x2, orta), 5.dp.toPx())
                drawLine(Renk.Soluk.copy(alpha = 0.6f), Offset(x1 + 6.dp.toPx(), orta), Offset(x2 - 6.dp.toPx(), orta), 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                if (sessizlikEtiketi != null && x2 - x1 > 40.dp.toPx()) {
                    val t = olcer.measure(sessizlikEtiketi, sessizYazisi)
                    drawText(t, topLeft = Offset(((x1 + x2) / 2 - t.size.width / 2).coerceIn(sol, sag - t.size.width), orta + 6.dp.toPx()))
                }
            }
            for (k in v.aramalar) {
                val xx = x(k.zaman)
                if (xx > sol + (sag - sol) * gorunen) continue
                val r = noktaYaricapi(k, 5.5.dp.toPx())
                drawCircle(turRengi(k.tur).copy(alpha = 0.6f), r, Offset(xx, orta + kayma(k) * 14.dp.toPx()))
            }
            v.enUzun?.let { k ->
                val c = Offset(x(k.zaman), orta + kayma(k) * 14.dp.toPx())
                drawCircle(Renk.Sari, 9.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
            }
            // İşaretler: notlar ve doğum günleri, çizginin üstünde.
            fun isaret(z: Long, renk: Color, simge: DrawScope.(Offset) -> Unit) {
                val xx = x(z); val ust = orta - 38.dp.toPx()
                drawLine(renk.copy(alpha = 0.45f), Offset(xx, orta - 12.dp.toPx()), Offset(xx, ust + 9.dp.toPx()), 1.dp.toPx())
                drawCircle(Renk.Kart, 9.dp.toPx(), Offset(xx, ust))
                drawCircle(renk, 9.dp.toPx(), Offset(xx, ust), style = Stroke(1.3.dp.toPx()))
                simge(Offset(xx, ust))
            }
            for (z in v.dogumlar) isaret(z, Renk.Sari) { c ->
                drawRect(Renk.Sari, Offset(c.x - 4.dp.toPx(), c.y - 1.dp.toPx()), androidx.compose.ui.geometry.Size(8.dp.toPx(), 4.dp.toPx()))
                drawLine(Renk.Sari, Offset(c.x, c.y - 2.dp.toPx()), Offset(c.x, c.y - 5.dp.toPx()), 1.dp.toPx(), StrokeCap.Round)
            }
            for (n in v.notlar) isaret(n.zaman, Renk.Metin2) { c ->
                drawLine(Renk.Metin2, Offset(c.x - 3.dp.toPx(), c.y + 3.dp.toPx()), Offset(c.x + 3.dp.toPx(), c.y - 3.dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
            }
        }
        Row(Modifier.padding(top = 6.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            v.enUzun?.let { OzetSayi(sureYazisi(it.sure), stringResource(R.string.serit_en_uzun)) }
            enCokYazisi(v)?.let { OzetSayi(it, stringResource(R.string.serit_en_cok)) }
            v.degisim?.let {
                OzetSayi((if (it >= 0) "↑ %" else "↓ %") + abs(it), stringResource(R.string.serit_son_3_ay),
                    if (it >= 0) Renk.Nane else Renk.KirmiziAcik, Alignment.End)
            }
        }
    }

    if (sayfa) Dialog({ sayfa = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        SeritSayfasi(ad, v, { sayfa = false }) { secilen = it }
    }
    secilen?.let { k ->
        ModalBottomSheet(onDismissRequest = { secilen = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Renk.Yuzey2, contentColor = Renk.Metin) {
            GunKarti(ad, k, v, { secilen = null; sayfa = false; ara() })
        }
    }
}

@Composable
private fun OzetSayi(deger: String, ad: String, renk: Color = Renk.Metin, hiza: Alignment.Horizontal = Alignment.Start) {
    Column(horizontalAlignment = hiza) {
        Text(deger, style = yazi(13.5.sp, 800, renk), maxLines = 1)
        Text(ad, style = yazi(11.sp, 600, Renk.Soluk), maxLines = 1)
    }
}

/** "Tümü": aylar alt alta, her ayın satırında o ayın aramaları; öne çıkan anlar etiketli. */
@Composable
internal fun SeritSayfasi(ad: String, v: SeritVerisi, kapat: () -> Unit, sec: (Kayit) -> Unit) {
    val bolge = ZoneId.systemDefault()
    val yerel = LocalConfiguration.current.locales[0]
    val aylar = remember(v) {
        val bas = YearMonth.from(Instant.ofEpochMilli(v.ilk).atZone(bolge))
        val son = YearMonth.from(Instant.ofEpochMilli(v.son).atZone(bolge))
        generateSequence(son) { it.minusMonths(1) }.takeWhile { !it.isBefore(bas) }.toList()
    }
    val ayaGore = remember(v) { v.aramalar.groupBy { YearMonth.from(Instant.ofEpochMilli(it.zaman).atZone(bolge)) } }
    val toplamSaat = v.aramalar.sumOf { it.sure } / 3600
    val ilkGun = DateTimeFormatter.ofPattern("d MMMM yyyy", yerel).format(Instant.ofEpochMilli(v.ilk).atZone(bolge))
    val sessizBas = v.sessizlik?.let { YearMonth.from(Instant.ofEpochMilli(it.first).atZone(bolge)) }
    val sessizSon = v.sessizlik?.let { YearMonth.from(Instant.ofEpochMilli(it.second).atZone(bolge)) }
    val enUzunAy = v.enUzun?.let { YearMonth.from(Instant.ofEpochMilli(it.zaman).atZone(bolge)) }
    Box(Modifier.fillMaxSize().background(Renk.Sayfa)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).basinca(0.9f, kapat, stringResource(R.string.kapat)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Metin, 20.dp) }
            }
            Text(stringResource(R.string.serit_sayfa_baslik, ad), style = yazi(28.sp, 800, Renk.Metin, (-0.6).sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 22.dp))
            Text(stringResource(R.string.serit_sayfa_alt, ilkGun, v.aramalar.size, toplamSaat), style = yazi(13.sp, 600, Renk.Soluk),
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 10.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth().widthIn(max = 720.dp)) {
                items(aylar) { ay ->
                    val l = ayaGore[ay].orEmpty()
                    val yilBasi = ay == aylar.first() || ay.monthValue == 12
                    if (yilBasi) Text("${ay.year}", style = yazi(12.sp, 800, Renk.Nane, 1.5.sp),
                        modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 2.dp))
                    val sessiz = l.isEmpty() && sessizBas != null && sessizSon != null && ay.isAfter(sessizBas) && ay.isBefore(sessizSon)
                    val aradanSonra = sessizSon == ay && v.sessizlik != null
                    Row(Modifier.fillMaxWidth().height(40.dp).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(ay.month.getDisplayName(TextStyle.SHORT, yerel), style = yazi(13.sp, 600, Renk.Soluk),
                            modifier = Modifier.widthIn(min = 44.dp))
                        Box(Modifier.weight(1f).height(40.dp)) {
                            Canvas(Modifier.fillMaxSize().pointerInput(l) {
                                detectTapGestures { p ->
                                    val gunSayisi = ay.lengthOfMonth()
                                    l.minByOrNull { abs((Instant.ofEpochMilli(it.zaman).atZone(bolge).dayOfMonth - 0.5f) / gunSayisi * size.width - p.x) }
                                        ?.let(sec)
                                }
                            }) {
                                val orta = size.height / 2
                                if (sessiz) drawLine(Renk.Soluk.copy(alpha = 0.4f), Offset(0f, orta), Offset(size.width, orta), 1.5.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                                else drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, orta), Offset(size.width, orta), 1.dp.toPx())
                                for (k in l) {
                                    val g = Instant.ofEpochMilli(k.zaman).atZone(bolge).dayOfMonth
                                    val xx = (g - 0.5f) / ay.lengthOfMonth() * size.width
                                    drawCircle(turRengi(k.tur).copy(alpha = 0.6f), noktaYaricapi(k, 7.dp.toPx()), Offset(xx, orta + kayma(k) * 10.dp.toPx()))
                                }
                            }
                            val etiket = when {
                                ay == enUzunAy && v.enUzun != null -> "★ " + stringResource(R.string.serit_en_uzun_etiket, sureYazisi(v.enUzun.sure)) to Renk.Sari
                                aradanSonra -> stringResource(R.string.serit_aradan_sonra, (((v.sessizlik!!.second - v.sessizlik.first) / (30 * GUN_MS)).toInt())) to Renk.Metin2
                                else -> null
                            }
                            if (etiket != null) Text(etiket.first, style = yazi(11.sp, 800, etiket.second), maxLines = 1,
                                modifier = Modifier.align(Alignment.CenterEnd).clip(RoundedCornerShape(14.dp)).background(Renk.Kart)
                                    .border(1.dp, etiket.second.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

/** Bir aramaya dokununca: günü, süresi, kimin aradığı, o günün notu ve aynı haftadaki görüşmeler. */
@Composable
internal fun GunKarti(ad: String, k: Kayit, v: SeritVerisi, ara: () -> Unit) {
    val bolge = ZoneId.systemDefault()
    val yerel = LocalConfiguration.current.locales[0]
    val an = Instant.ofEpochMilli(k.zaman).atZone(bolge)
    val onceki = v.aramalar.lastOrNull { it.zaman < k.zaman }
    val araGun = onceki?.let { ChronoUnit.DAYS.between(Instant.ofEpochMilli(it.zaman).atZone(bolge).toLocalDate(), an.toLocalDate()).toInt() }
    val gununNotlari = v.notlar.filter { Instant.ofEpochMilli(it.zaman).atZone(bolge).toLocalDate() == an.toLocalDate() }
    val hafta = v.aramalar.filter { it !== k && abs(it.zaman - k.zaman) <= 3 * GUN_MS }
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(DateTimeFormatter.ofPattern("d MMMM yyyy", yerel).format(an), style = yazi(22.sp, 800, Renk.Metin))
            Text(DateTimeFormatter.ofPattern("EEEE · HH:mm", yerel).format(an), style = yazi(13.sp, 600, Renk.Soluk))
        }
        val enUzun = v.enUzun === k
        Column(Modifier.fillMaxWidth().clip(Yuvarlak22).background(if (enUzun) Renk.Nane.copy(alpha = 0.08f) else Renk.Kart)
            .border(1.dp, if (enUzun) Renk.Nane.copy(alpha = 0.3f) else Renk.Cizgi3, Yuvarlak22).padding(16.dp)) {
            if (enUzun) Text(stringResource(R.string.serit_en_uzun_gorusme).uppercase(yerel), style = yazi(11.sp, 800, Renk.Nane, 1.3.sp))
            Text(if (k.sure > 0) sureYazisi(k.sure) else "—", style = yazi(40.sp, 300, Renk.Metin, (-1).sp))
            Text(when (k.tur) {
                KayitTuru.GELEN -> stringResource(R.string.serit_o_aradi, ad)
                KayitTuru.GIDEN -> stringResource(R.string.serit_sen_aradin)
                else -> stringResource(R.string.cevapsiz)
            }, style = yazi(13.sp, 600, turRengi(k.tur)))
            if (araGun != null && araGun > 1) Text(stringResource(R.string.serit_onceki, araGun), style = yazi(12.5.sp, 500, Renk.Soluk),
                modifier = Modifier.padding(top = 2.dp))
        }
        gununNotlari.forEach { n ->
            Column(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22).padding(16.dp)) {
                Text(stringResource(R.string.serit_gunun_notu).uppercase(yerel), style = yazi(11.sp, 800, Renk.Sari, 1.3.sp))
                Text(n.metin, style = yazi(14.sp, 600, Renk.Metin), modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (hafta.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
            .border(1.dp, Renk.Cizgi3, Yuvarlak22).padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.serit_ayni_hafta).uppercase(yerel), style = yazi(11.sp, 800, Renk.Soluk, 1.3.sp))
            hafta.take(5).forEach { h ->
                val z = Instant.ofEpochMilli(h.zaman).atZone(bolge)
                Text((when (h.tur) { KayitTuru.GELEN -> "↙ "; KayitTuru.GIDEN -> "↗ "; else -> "✕ " }) +
                    DateTimeFormatter.ofPattern("d MMM", yerel).format(z) + " · " + (if (h.sure > 0) sureYazisi(h.sure) else "—"),
                    style = yazi(13.sp, 600, turRengi(h.tur)))
            }
        }
        Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp)).background(Renk.Nane).basinca(0.97f, ara),
            contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.ara), style = yazi(16.sp, 800, Renk.NaneKoyu))
        }
        Spacer(Modifier.height(8.dp))
    }
}
