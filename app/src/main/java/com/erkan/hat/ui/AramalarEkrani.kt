package com.erkan.hat.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Baglanti
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun BaglantiSatiri(b: Baglanti) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (b) {
            Baglanti.BAGLI -> CanliNokta()
            Baglanti.BAGLANIYOR -> CanliNokta(Renk.Sari)
            else -> YanipSonen()
        }
        val m = when (b) {
            Baglanti.BAGLI -> R.string.durum_bagli
            Baglanti.BAGLANIYOR -> R.string.durum_baglaniyor
            Baglanti.KAPALI -> R.string.durum_kapali
            Baglanti.AYAR_YOK, Baglanti.ANAHTAR_YANLIS -> R.string.durum_ayar_yok
        }
        Text(stringResource(m), style = yazi(12.sp, 600, Renk.Soluk, 0.24.sp))
    }
}

@Composable
fun AramaKutusu(deger: String, degis: (String) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().height(48.dp).clip(Yuvarlak16).background(Renk.Yuzey)
            .border(1.dp, Renk.Cizgi2, Yuvarlak16).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Ikon(Simge.ARA, Renk.Soluk, 18.dp)
        Box(Modifier.weight(1f)) {
            if (deger.isEmpty()) Text(stringResource(R.string.ara_ipucu), style = yazi(15.sp, 500, Renk.Soluk))
            BasicTextField(deger, degis, singleLine = true, textStyle = yazi(15.sp, 500, Renk.Metin),
                cursorBrush = SolidColor(Renk.Nane), modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun EksikIzinSeridi(tikla: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 22.dp).fillMaxWidth().clip(Yuvarlak16).background(Color(0xFF2A1F08))
            .border(1.dp, Color(0xFF4A3A12), Yuvarlak16).clickable(onClick = tikla).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Ikon(Simge.UYARI, Renk.Sari, 18.dp)
        Text(stringResource(R.string.eksik_izin), style = yazi(13.sp, 700, Renk.Sari), modifier = Modifier.weight(1f))
        Text(stringResource(R.string.izin_ver), style = yazi(13.sp, 800, Renk.Metin))
    }
}

private data class Grup(val gun: String, val kayitlar: List<Kayit>)

@Composable
private fun gunAdi(zaman: Long): String {
    val g = Instant.ofEpochMilli(zaman).atZone(ZoneId.systemDefault()).toLocalDate()
    val bugun = LocalDate.now()
    return when (g) {
        bugun -> stringResource(R.string.bugun)
        bugun.minusDays(1) -> stringResource(R.string.dun)
        else -> g.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
    }
}

private val saatBicimi = DateTimeFormatter.ofPattern("HH:mm")
fun saat(zaman: Long): String = Instant.ofEpochMilli(zaman).atZone(ZoneId.systemDefault()).format(saatBicimi)

@Composable
fun turAdi(t: KayitTuru) = stringResource(when (t) {
    KayitTuru.GELEN -> R.string.gelen
    KayitTuru.GIDEN -> R.string.giden
    KayitTuru.CEVAPSIZ -> R.string.cevapsiz
    KayitTuru.REDDEDILEN -> R.string.reddedilen
})

@Composable
fun TurSimgesi(t: KayitTuru, boyut: androidx.compose.ui.unit.Dp = 14.dp) = when (t) {
    KayitTuru.GELEN -> Ikon(Simge.GELEN_OK, Renk.Nane, boyut, kalinlik = 2.2f)
    KayitTuru.GIDEN -> Ikon(Simge.GIDEN_OK, Renk.Mavi, boyut, kalinlik = 2.2f)
    KayitTuru.CEVAPSIZ, KayitTuru.REDDEDILEN -> Ikon(Simge.CEVAPSIZ_OK, Renk.Rozet, boyut, kalinlik = 2.2f)
}

@Composable
fun AramalarEkrani(
    gecmis: List<Kayit>, rehber: List<com.erkan.hat.Kisi>, baglanti: Baglanti, eksikIzin: Boolean,
    kisiAc: (String) -> Unit, ayarlarAc: () -> Unit, rehberAc: () -> Unit,
) {
    var suzgec by rememberSaveable { mutableStateOf(0) } // 0 tümü, 1 cevapsız
    var arama by rememberSaveable { mutableStateOf("") }
    val cevapsizSayi = remember(gecmis) {
        val bugun = LocalDate.now()
        gecmis.count { it.tur == KayitTuru.CEVAPSIZ &&
            Instant.ofEpochMilli(it.zaman).atZone(ZoneId.systemDefault()).toLocalDate() == bugun }
    }
    val suzulmus = remember(gecmis, suzgec, arama) {
        val q = arama.trim().lowercase()
        // Art arda aynı numaradan aynı türde aramalar tek satır: "Cevapsız (2)".
        val l = gecmis.filter { (suzgec == 0 || it.tur == KayitTuru.CEVAPSIZ) &&
            (q.isEmpty() || it.ad.lowercase().contains(q) || it.numara.contains(q)) }
        val birlesik = ArrayList<Pair<Kayit, Int>>()
        for (k in l) {
            val son = birlesik.lastOrNull()
            if (son != null && son.first.numara == k.numara && son.first.tur == k.tur && k.tur == KayitTuru.CEVAPSIZ)
                birlesik[birlesik.size - 1] = son.first to son.second + 1
            else birlesik += k to 1
        }
        birlesik
    }
    val gruplar = suzulmus.groupBy { Instant.ofEpochMilli(it.first.zaman).atZone(ZoneId.systemDefault()).toLocalDate() }

    LazyColumn(Modifier.fillMaxSize().background(Renk.Zemin), contentPadding = PaddingValues(bottom = AltBosluk)) {
        item {
            Row(
                Modifier.statusBarsPadding().padding(top = 18.dp, start = 22.dp, end = 22.dp).fillMaxWidth().yuksel(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BaglantiSatiri(baglanti)
                    Text(stringResource(R.string.sekme_aramalar), style = yazi(34.sp, 800, Renk.Metin, (-1.02).sp))
                }
                YuvarlakDugme(Simge.KISI, stringResource(R.string.rehber), tikla = rehberAc)
            }
        }
        if (eksikIzin) item { Spacer(Modifier.height(16.dp)); EksikIzinSeridi(ayarlarAc) }
        item {
            AramaKutusu(arama, { arama = it }, Modifier.padding(top = 20.dp, start = 22.dp, end = 22.dp).yuksel(50))
        }
        // Yazınca rehberdeki kişiler de çıkar (en fazla 6).
        val q = arama.trim().lowercase()
        if (q.isNotEmpty()) {
            val rakam = q.filter { it.isDigit() }
            val kisiler = rehber.asSequence().filter {
                it.ad.lowercase().contains(q) || (rakam.length >= 3 && it.numara.filter(Char::isDigit).contains(rakam))
            }.distinctBy { if (it.kisiId > 0) it.kisiId.toString() else it.numara }.take(6).toList()
            if (kisiler.isNotEmpty()) {
                item { Text(stringResource(R.string.rehber).uppercase(), style = BolumBasligi,
                    modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 4.dp)) }
                items(kisiler, key = { "r${it.kisiId}-${it.numara}" }) { k ->
                    Row(Modifier.fillMaxWidth().clickable { kisiAc(k.numara) }.padding(horizontal = 22.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Avatar(k.ad, 46.dp, yaziBoyutu = 16.sp, numara = k.numara)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(k.ad, style = yazi(16.sp, 700))
                            Text(numaraBicimi(k.numara), style = yazi(13.sp, 500, Renk.Soluk))
                        }
                    }
                }
            }
        }
        item {
            Row(
                Modifier.padding(top = 24.dp, start = 22.dp, end = 22.dp, bottom = 6.dp).fillMaxWidth().yuksel(200),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.gecmis).uppercase(), style = BolumBasligi, modifier = Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey)
                        .border(1.dp, Renk.Cizgi2, RoundedCornerShape(12.dp)).padding(3.dp)
                ) {
                    Segment(stringResource(R.string.tumu), suzgec == 0, Renk.Basili, Renk.Metin) { suzgec = 0 }
                    Segment(stringResource(R.string.cevapsiz) + if (cevapsizSayi > 0) " · $cevapsizSayi" else "",
                        suzgec == 1, Color(0xFF3A1416), Renk.KirmiziAcik) { suzgec = 1 }
                }
            }
        }
        if (gruplar.isEmpty()) item {
            Text(stringResource(R.string.gecmis_bos), style = yazi(14.sp, 600, Renk.Soluk2),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp))
        }
        var n = 0
        gruplar.forEach { (gun, satirlar) ->
            item(key = "g$gun") {
                Text(gunAdi(satirlar.first().first.zaman), style = yazi(12.sp, 600, Renk.Soluk2),
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 6.dp))
            }
            items(satirlar, key = { "${it.first.zaman}-${it.first.numara}" }) { (k, adet) ->
                val sira = remember(k) { n++ }
                AramaSatiri(k, adet, (250 + 50 * sira).coerceAtMost(900)) { kisiAc(k.numara) }
            }
        }
    }
}

@Composable
private fun Segment(ad: String, secili: Boolean, seciliZemin: Color, seciliYazi: Color, tikla: () -> Unit) {
    val z by animateColorAsState(if (secili) seciliZemin else Color.Transparent, tween(250), label = "z")
    val y by animateColorAsState(if (secili) seciliYazi else Renk.Soluk, tween(250), label = "y")
    Box(
        Modifier.height(32.dp).clip(RoundedCornerShape(9.dp)).background(z).clickable(onClick = tikla)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(ad, style = yazi(12.sp, 700, y)) }
}

@Composable
private fun AramaSatiri(k: Kayit, adet: Int, gecikme: Int, tikla: () -> Unit) {
    val ad = k.ad.ifBlank { k.numara }
    val cevapsiz = k.tur == KayitTuru.CEVAPSIZ
    val meta = if (cevapsiz) turAdi(k.tur) + if (adet > 1) " ($adet)" else ""
    else turAdi(k.tur) + if (k.sure > 0) " · " + sureMetni(k.sure) else ""
    Row(
        Modifier.fillMaxWidth().clickable(onClick = tikla).padding(horizontal = 22.dp, vertical = 10.dp)
            .yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Avatar(ad, 46.dp, yaziBoyutu = 16.sp, numara = k.numara)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(ad, style = yazi(16.sp, 700, if (cevapsiz) Renk.KirmiziAcik else Renk.Metin),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TurSimgesi(k.tur)
                Text(meta, style = yazi(13.sp, 500, Renk.Soluk))
            }
        }
        Text(saat(k.zaman), style = yazi(13.sp, 600, Renk.Soluk2))
        Spacer(Modifier.width(0.dp).size(0.dp))
    }
}
