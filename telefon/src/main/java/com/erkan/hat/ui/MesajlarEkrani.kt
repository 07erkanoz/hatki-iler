package com.erkan.hat.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Konusma
import com.erkan.hat.Mesaj
import com.erkan.hat.Mesajlar
import com.erkan.hat.R
import com.erkan.hat.Telefon
import com.erkan.hat.numaraAnahtari
import com.erkan.hat.sade
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val gunAy = DateTimeFormatter.ofPattern("d MMM")

/** Bugünse saat, değilse gün ve ay. */
fun kisaZaman(z: Long): String {
    val t = Instant.ofEpochMilli(z).atZone(ZoneId.systemDefault())
    return if (t.toLocalDate() == LocalDate.now()) saat(z) else t.format(gunAy)
}

private fun kisiAdi(numara: String) = Telefon.kisiAdi(numara) ?: numara

/** Konuşma listesi: her kişi tek satır, en son mesaj ve okunmamış sayısı. İzin yoksa izin ister. */
@Composable
fun MesajlarEkrani(konusmalar: List<Konusma>, izinVar: Boolean, izinIste: () -> Unit, ac: (String) -> Unit) {
    var sorgu by rememberSaveable { mutableStateOf("") }
    val suzulmus = remember(konusmalar, sorgu) {
        val q = sade(sorgu.trim())
        if (q.isEmpty()) konusmalar else konusmalar.filter {
            sade(kisiAdi(it.numara)).contains(q) || sade(it.son.metin).contains(q) || it.numara.contains(q)
        }
    }
    LazyColumn(Modifier.fillMaxSize().background(Renk.Zemin), contentPadding = PaddingValues(bottom = AltBosluk)) {
        item {
            Text(stringResource(R.string.mesajlar_baslik), style = yazi(34.sp, 800, Renk.Metin, (-1).sp),
                modifier = Modifier.statusBarsPadding().padding(top = 14.dp, start = 22.dp).yuksel())
        }
        if (!izinVar) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(84.dp).clip(Yuvarlak26).background(Renk.Yuzey).border(1.dp, Renk.Cizgi, Yuvarlak26),
                        contentAlignment = Alignment.Center) { Ikon(Simge.MESAJ, Renk.Soluk, 34.dp) }
                    Text(stringResource(R.string.sms_izin_baslik), style = yazi(20.sp, 800), modifier = Modifier.padding(top = 20.dp))
                    Text(stringResource(R.string.sms_izin_aciklama), style = yazi(14.sp, 500, Renk.Soluk).copy(lineHeight = 21.sp),
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    Box(Modifier.padding(top = 24.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Nane)
                        .basinca(0.95f, izinIste).padding(horizontal = 26.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.izin_ver), style = yazi(15.sp, 800, Renk.NaneKoyu))
                    }
                }
            }
            return@LazyColumn
        }
        item { AramaKutusu(sorgu, { sorgu = it }, Modifier.padding(top = 18.dp, start = 22.dp, end = 22.dp, bottom = 8.dp).yuksel(50)) }
        if (suzulmus.isEmpty()) item {
            Text(stringResource(R.string.mesaj_yok), style = yazi(14.sp, 600, Renk.Soluk2),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp))
        }
        items(suzulmus, key = { it.konu }) { k -> KonusmaSatiri(k) { ac(k.numara) } }
    }
}

@Composable
private fun KonusmaSatiri(k: Konusma, tikla: () -> Unit) {
    val ad = kisiAdi(k.numara)
    val yeni = k.okunmamis > 0
    Row(
        Modifier.fillMaxWidth().clickable(onClick = tikla).padding(horizontal = 22.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Avatar(ad, 48.dp, yaziBoyutu = 16.sp, numara = k.numara)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ad, style = yazi(16.sp, if (yeni) 800 else 700), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                Text(kisaZaman(k.son.zaman), style = yazi(12.sp, 600, if (yeni) Renk.Nane else Renk.Soluk2))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text((if (k.son.giden) stringResource(R.string.sen) + ": " else "") + k.son.metin.replace('\n', ' '),
                    style = yazi(14.sp, 500, if (yeni) Renk.Metin2 else Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                if (yeni) Box(Modifier.heightIn(min = 20.dp).clip(RoundedCornerShape(10.dp)).background(Renk.Nane)
                    .padding(horizontal = 7.dp, vertical = 2.dp), contentAlignment = Alignment.Center) {
                    Text("${k.okunmamis}", style = yazi(11.sp, 900, Renk.NaneKoyu))
                }
            }
        }
    }
}

/** Bir kişiyle yazışma: balonlar, altta yazma alanı ve gönder. Üstte arama düğmesi. */
@Composable
fun KonusmaEkrani(numara: String, mesajlar: List<Mesaj>, geri: () -> Unit, ara: () -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = geri)
    val ad = kisiAdi(numara)
    val anahtar = numaraAnahtari(numara)
    val liste = remember(mesajlar, anahtar) {
        mesajlar.filter { com.erkan.hat.ayniNumara(it.numara, numara) }
    }
    androidx.compose.runtime.LaunchedEffect(numara, liste.size) { Mesajlar.okunduYap(numara) }
    var metin by rememberSaveable(numara) { mutableStateOf("") }
    var hata by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Renk.Zemin).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(ad, 40.dp, yaziBoyutu = 14.sp, numara = numara)
            Column(Modifier.weight(1f)) {
                Text(ad, style = yazi(17.sp, 800), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (ad != numara) Text(numaraBicimi(numara), style = yazi(12.sp, 600, Renk.Soluk), maxLines = 1)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(liste, key = { it.id }) { m -> Balon(m) }
        }
        if (hata) Text(stringResource(R.string.gonderilemedi), style = yazi(13.sp, 700, Renk.KirmiziAcik),
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp))
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 4.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Geri ve ara düğmeleri altta (üst dokunmatik bozuk olabilir): geri solda, boşken sağdaki düğme arar.
            Box(Modifier.size(48.dp).clip(CircleShape).background(Renk.Yuzey2).basinca(0.9f, geri, stringResource(R.string.geri)),
                contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.4f) }
            Box(Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Yuzey)
                .border(1.dp, Renk.Cizgi2, RoundedCornerShape(24.dp)).padding(horizontal = 18.dp, vertical = 13.dp)) {
                if (metin.isEmpty()) Text(stringResource(R.string.mesaj_yaz), style = yazi(15.sp, 500, Renk.Soluk))
                BasicTextField(metin, { metin = it; hata = false }, textStyle = yazi(15.sp, 500, Renk.Metin), maxLines = 5,
                    cursorBrush = SolidColor(Renk.Nane), modifier = Modifier.fillMaxWidth())
            }
            val dolu = metin.isNotBlank()
            Box(Modifier.size(48.dp).clip(CircleShape).background(if (dolu) Renk.Nane else Renk.Yuzey2)
                .basinca(0.9f, {
                    if (dolu) { if (Mesajlar.gonder(numara, metin.trim())) metin = "" else hata = true } else ara()
                }, stringResource(if (dolu) R.string.gonder else R.string.ara)),
                contentAlignment = Alignment.Center) {
                if (dolu) Ikon(Simge.GONDER, Renk.NaneKoyu, 20.dp, kalinlik = 2.4f)
                else Ikon(Simge.TELEFON, Renk.Nane, 18.dp, dolu = true)
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") ctx
}

@Composable
private fun Balon(m: Mesaj) {
    val sekil = if (m.giden) RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp) else RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.giden) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 290.dp).clip(sekil).background(if (m.giden) Renk.Nane else Renk.Yuzey2)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = if (m.giden) Alignment.End else Alignment.Start
        ) {
            Text(m.metin, style = yazi(15.sp, 500, if (m.giden) Renk.NaneKoyu else Renk.Metin).copy(lineHeight = 20.sp))
            Spacer(Modifier.size(2.dp))
            Text(kisaZaman(m.zaman), style = yazi(10.sp, 600, if (m.giden) Renk.NaneKoyu.copy(alpha = 0.6f) else Renk.Soluk2))
        }
    }
}
