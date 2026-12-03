package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Gorev
import com.erkan.hat.GorevSuresi
import com.erkan.hat.Gorevler
import com.erkan.hat.Kayit
import com.erkan.hat.R
import com.erkan.hat.gorevZamani
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Görev ve zaman çizelgesi için kısa zaman: "Bugün 20:00", "Yarın 10:00", "Dün 18:00", "12 Ara 10:00". */
@Composable
internal fun kisaZaman(ms: Long): String {
    val z = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    val bugun = LocalDate.now()
    val saat = "%02d:%02d".format(z.hour, z.minute)
    return when (z.toLocalDate()) {
        bugun -> stringResource(R.string.bugun) + " " + saat
        bugun.plusDays(1) -> stringResource(R.string.yarin) + " " + saat
        bugun.minusDays(1) -> stringResource(R.string.dun) + " " + saat
        else -> z.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", androidx.compose.ui.platform.LocalConfiguration.current.locales[0])) + " " + saat
    }
}

/**
 * Görüşme sonrası özetinde "GERİ ARA": hazır süreler ve tarih seçimi. Görev metni o an yazılmış not (varsa).
 * [dokunuldu]: özetin kendiliğinden kapanmasını durdurmak için.
 */
@Composable
internal fun GeriAraSecimi(numara: String, metin: () -> String, dokunuldu: () -> Unit) {
    val ctx = LocalContext.current
    var eklenen by remember(numara) { mutableStateOf<Gorev?>(null) }
    val ekle = { zaman: Long -> dokunuldu(); eklenen = Gorevler.ekle(numara, metin(), zaman) }
    Text(stringResource(R.string.gorev_geri_ara).uppercase(java.util.Locale.forLanguageTag("tr")),
        style = yazi(11.sp, 800, Renk.Nane, 1.2.sp), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
    val g = eklenen
    if (g != null) {
        Text("✓ " + stringResource(R.string.gorev_eklendi, kisaZaman(g.zaman)), style = yazi(13.5.sp, 750, Renk.Nane),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Nane.copy(alpha = 0.14f))
                .padding(horizontal = 14.dp, vertical = 10.dp))
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(GorevSuresi.BIR_SAAT to R.string.gorev_bir_saat, GorevSuresi.BU_AKSAM to R.string.gorev_bu_aksam,
            GorevSuresi.YARIN_SABAH to R.string.gorev_yarin).forEach { (s, ad) ->
            HafizaCipi(stringResource(ad)) { ekle(gorevZamani(s).toInstant().toEpochMilli()) }
        }
        HafizaCipi("📅 " + stringResource(R.string.gorev_tarih)) {
            dokunuldu()
            val simdi = java.util.Calendar.getInstance()
            android.app.DatePickerDialog(ctx, { _, y, a, gun ->
                android.app.TimePickerDialog(ctx, { _, sa, dk ->
                    val c = java.util.Calendar.getInstance().apply { set(y, a, gun, sa, dk, 0) }
                    ekle(c.timeInMillis)
                }, 10, 0, true).show()
            }, simdi.get(java.util.Calendar.YEAR), simdi.get(java.util.Calendar.MONTH), simdi.get(java.util.Calendar.DAY_OF_MONTH)).show()
        }
    }
}

@Composable
private fun HafizaCipi(ad: String, renk: Color = Renk.Metin2, tikla: () -> Unit) {
    Text(ad, style = yazi(12.5.sp, 700, renk), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey2).basinca(0.95f, tikla, ad)
            .padding(horizontal = 11.dp, vertical = 7.dp))
}

/** Aramalar'ın üstünde: geciken ve bugünkü geri dönüşler. Ara, Ertele (1 saat), Tamamlandı. Yoksa hiçbir şey. */
@Composable
internal fun GeriDonuslerBolumu(ara: (String) -> Unit, kisiAc: (String) -> Unit, modifier: Modifier = Modifier) {
    val liste by Gorevler.liste.collectAsState()
    val gunSonu = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val simdi = System.currentTimeMillis()
    val gosterilen = liste.filter { !it.tamam && it.zaman < gunSonu }
    if (gosterilen.isEmpty()) return
    Column(modifier) {
        Text(stringResource(R.string.geri_donusler).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        Column(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
            gosterilen.forEachIndexed { i, g ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
                val ad = com.erkan.hat.Telefon.kisiAdi(g.numara) ?: numaraBicimi(g.numara)
                val geciken = g.zaman < simdi
                Row(Modifier.fillMaxWidth().basinca(0.99f, { kisiAc(g.numara) }, ad).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Avatar(ad, 36.dp, numara = g.numara)
                    Column(Modifier.weight(1f)) {
                        Text(ad, style = yazi(14.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(listOf(kisaZaman(g.zaman), g.metin).filter { it.isNotBlank() }.joinToString(" · "),
                            style = yazi(12.sp, 600, if (geciken) Renk.KirmiziAcik else Renk.Soluk), maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    GorevDugmesi(Simge.SAAT, Renk.Soluk, stringResource(R.string.ertele)) {
                        Gorevler.ertele(g.id, maxOf(simdi, g.zaman) + 3_600_000L)
                    }
                    GorevDugmesi(Simge.TAMAM, Renk.Nane, stringResource(R.string.gorev_tamamlandi)) { Gorevler.tamamla(g.id) }
                    GorevDugmesi(Simge.TELEFON, Renk.Nane, stringResource(R.string.ara), dolu = true) { ara(g.numara) }
                }
            }
        }
    }
}

@Composable
private fun GorevDugmesi(simge: String, renk: Color, ad: String, dolu: Boolean = false, tikla: () -> Unit) {
    Box(Modifier.size(34.dp).clip(CircleShape).background(Renk.Yuzey2).basinca(0.9f, tikla, ad), contentAlignment = Alignment.Center) {
        Ikon(simge, renk, 15.dp, dolu = dolu)
    }
}

/** Kişi sayfası: görevler, notlar ve son aramalar tek akışta, en yeni üstte. Not ve görev buradan silinir / tamamlanır. */
@Composable
internal fun KisiZamanCizelgesi(numara: String, kayitlar: List<Kayit>) {
    val gorevler by Gorevler.liste.collectAsState()
    val notSurum by com.erkan.hat.Notlar.surum.collectAsState()
    val notlar = remember(numara, notSurum) { com.erkan.hat.Notlar.oku(numara) }
    val benimGorevler = remember(gorevler, numara) { gorevler.filter { com.erkan.hat.ayniNumara(it.numara, numara) } }
    if (benimGorevler.isEmpty() && notlar.isEmpty()) return
    data class Olay(val zaman: Long, val ust: String, val metin: String, val renk: Color, val eylem: (() -> Unit)?, val eylemSimge: String)
    val olaylar = buildList {
        benimGorevler.forEach { g ->
            add(Olay(if (g.tamam) g.tamamZamani else g.zaman,
                if (g.tamam) "☑ " + stringResource(R.string.cizelge_gorev_tamam, kisaZaman(g.tamamZamani))
                else "☐ " + stringResource(R.string.cizelge_gorev, kisaZaman(g.zaman)),
                g.metin.ifBlank { stringResource(R.string.gorev_geri_ara) }, if (g.tamam) Renk.Soluk else Renk.Nane,
                if (g.tamam) ({ Gorevler.sil(g.id) }) else ({ Gorevler.tamamla(g.id) }), if (g.tamam) Simge.KAPAT else Simge.TAMAM))
        }
        notlar.forEach { n ->
            add(Olay(n.zaman, "✎ " + stringResource(R.string.cizelge_not, kisaZaman(n.zaman)), n.metin, Renk.Soluk,
                { com.erkan.hat.Notlar.sil(numara, n.zaman) }, Simge.KAPAT))
        }
        kayitlar.take(5).forEach { k ->
            add(Olay(k.zaman, turAdi(k.tur) + " · " + kisaZaman(k.zaman) + (if (k.sure > 0) " · " + sure(k.sure.toLong()) else ""),
                "", Renk.Soluk, null, ""))
        }
    }.sortedByDescending { it.zaman }
    Text(stringResource(R.string.zaman_cizelgesi).uppercase(java.util.Locale.forLanguageTag("tr")), style = BolumBasligi,
        modifier = Modifier.padding(top = 28.dp, start = 22.dp, end = 22.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = 22.dp)) {
        olaylar.forEach { o ->
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(o.renk))
                Column(Modifier.weight(1f).padding(start = 12.dp, bottom = 14.dp)) {
                    Text(o.ust, style = yazi(11.5.sp, 700, o.renk))
                    if (o.metin.isNotBlank()) Text(o.metin, style = yazi(14.5.sp, 500, Renk.Metin), modifier = Modifier.padding(top = 2.dp))
                }
                if (o.eylem != null) Box(Modifier.size(30.dp).clip(CircleShape).basinca(0.9f, o.eylem), contentAlignment = Alignment.Center) {
                    Ikon(o.eylemSimge, Renk.Soluk, 14.dp)
                }
            }
        }
        Box(Modifier.width(1.dp))
    }
}

/** Gelen aramada (kilit açıkken) tek satır: açık görev, yoksa son not. Kilitliyken null. */
@Composable
internal fun gelenHatirlatma(numara: String): String? {
    val ctx = LocalContext.current
    if (numara.isBlank()) return null
    val kilitli = ctx.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true
    if (kilitli) return null
    val gorevler by Gorevler.liste.collectAsState()
    val gorev = remember(gorevler, numara) { Gorevler.acik(numara).minByOrNull { it.zaman } }
    if (gorev != null) return "☐ " + stringResource(R.string.acik_gorev,
        listOf(gorev.metin.ifBlank { stringResource(R.string.gorev_geri_ara) }, kisaZaman(gorev.zaman)).joinToString(" · "))
    val not = remember(numara) { com.erkan.hat.Notlar.oku(numara).firstOrNull() } ?: return null
    return "✎ " + stringResource(R.string.son_not, not.metin.lines().first())
}
