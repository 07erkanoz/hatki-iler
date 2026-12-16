package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.FolioAyrinti
import com.erkan.hat.FolioDosya
import com.erkan.hat.FolioKarti
import com.erkan.hat.FolioNotu
import com.erkan.hat.FolioOlay
import com.erkan.hat.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Folio'nun vurgusu (Kira'nın naneden ayrılsın diye çivit); kart zemini temanın. */
internal val FolioRenk = Color(0xFFA5B4FC)
internal val FolioKoyu = Color(0xFF1E2140)

private val tr = Locale.forLanguageTag("tr")
private fun fZaman(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
private fun fGunAy(ms: Long) = fZaman(ms).format(DateTimeFormatter.ofPattern("dd.MM"))
private fun fGunAdi(ms: Long) = fZaman(ms).format(DateTimeFormatter.ofPattern("EEE", tr))
private fun fSaat(ms: Long) = fZaman(ms).format(DateTimeFormatter.ofPattern("HH:mm"))
private fun fSaatli(ms: Long) = fZaman(ms).let { it.hour != 0 || it.minute != 0 }
private fun fKalanGun(ms: Long, bugun: LocalDate = LocalDate.now()) = ChronoUnit.DAYS.between(bugun, fZaman(ms).toLocalDate())
private fun fBuyuk(s: String) = s.uppercase(tr)

/** Seçilen dosyalara (kişiye özel "Seçilenler") süzülmüş ayrıntı. */
internal fun FolioAyrinti.suz(dosyalar: Set<String>?): FolioAyrinti = if (dosyalar == null) this else FolioAyrinti(
    this.dosyalar.filter { it.key in dosyalar }, takvim.filter { it.key.isEmpty() || it.key in dosyalar },
    isler.filter { it.key.isEmpty() || it.key in dosyalar }, hesap.filter { it.key.isEmpty() || it.key in dosyalar },
    notlar.filter { it.key.isEmpty() || it.key in dosyalar })

private fun adetKadar(n: Int) = if (n < 0) 50 else n

@Composable
private fun oncelikAdi(o: String) = stringResource(when (o) {
    "urgent" -> R.string.folio_oncelik_urgent
    "high" -> R.string.folio_oncelik_high
    else -> R.string.folio_oncelik_normal
})

@Composable
private fun OncelikEtiketi(o: String) {
    val (zemin, yazi) = when (o) {
        "urgent" -> Renk.KirmiziAcik.copy(alpha = 0.16f) to Renk.KirmiziAcik
        "high" -> Renk.Sari.copy(alpha = 0.14f) to Renk.Sari
        else -> Renk.Yuzey2 to Renk.Soluk
    }
    Text(fBuyuk(oncelikAdi(o)), style = yazi(9.sp, 800, yazi), maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(zemin).padding(horizontal = 6.dp, vertical = 2.dp))
}

@Composable
private fun BolumBasligi(baslik: String, sag: String? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Text(fBuyuk(baslik), style = yazi(10.sp, 800, Renk.Soluk, 1.2.sp), modifier = Modifier.weight(1f))
        if (sag != null) Text(sag, style = yazi(10.sp, 800, FolioRenk, 0.6.sp))
    }
}

/** Solda tarih (ya da kalan gün), sağda iki satır. */
@Composable
private fun OlaySatiri(ust: String, alt: String, baslik: @Composable () -> Unit, aciklama: String, ustRenk: Color = Renk.Metin,
                       sag: (@Composable () -> Unit)? = null, cizgi: Boolean = true, tikla: (() -> Unit)? = null) {
    Column {
        if (cizgi) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi.copy(alpha = 0.6f)))
        Row(Modifier.fillMaxWidth().then(if (tikla != null) Modifier.basinca(0.98f, tikla) else Modifier).padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.width(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(ust, style = yazi(15.sp, 800, ustRenk), maxLines = 1)
                if (alt.isNotBlank()) Text(alt, style = yazi(10.sp, 500, Renk.Soluk), maxLines = 2, textAlign = TextAlign.Center)
            }
            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                baslik()
                if (aciklama.isNotBlank()) Text(aciklama, style = yazi(11.sp, 500, Renk.Soluk), maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            if (sag != null) Box(Modifier.padding(start = 6.dp)) { sag() }
        }
    }
}

@Composable
private fun Sayac(metin: String) = Text(metin, style = yazi(11.sp, 800, Renk.Metin2), maxLines = 1,
    modifier = Modifier.clip(RoundedCornerShape(9.dp)).background(Renk.Yuzey2).padding(horizontal = 8.dp, vertical = 4.dp))

@Composable
private fun DegerKutusu(baslik: String, deger: String, alt: String, modifier: Modifier, degerRengi: Color = Renk.Metin) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2).padding(horizontal = 9.dp, vertical = 8.dp)) {
        Text(fBuyuk(baslik), style = yazi(9.5.sp, 800, Renk.Soluk, 0.8.sp), maxLines = 1)
        Text(deger, style = yazi(15.sp, 800, degerRengi), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
        if (alt.isNotBlank()) Text(alt, style = yazi(10.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun KartBasligi(sol: String, notAc: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("⚖ " + fBuyuk(sol), style = yazi(11.sp, 800, FolioRenk, 1.3.sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f))
        if (notAc != null) Text("✎ " + stringResource(R.string.folio_gorusme_notu), style = yazi(12.5.sp, 800, FolioKoyu),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(FolioRenk).basinca(0.95f, notAc)
                .padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

/**
 * Gelen aramada ve görüşmede Folio kartı (52c/52d): dosya sayıları, yaklaşan duruşmalar, yapılacak işler, süreler, ücret
 * ve masraf, son not; neyin kaç tane görüneceği [g]'den. [kisa]: kiracı kartıyla alt alta, yalnız en yakın duruşma ve süre.
 * Kilitliyken ayara göre hiçbir şey, yalnız "Folio · müvekkil" ya da sıradaki duruşmanın tarihi.
 */
/**
 * Numara birden çok müvekkile çıkınca (kişi ve şirketi gibi): hangisiyle konuşulduğunu avukat seçer. Seçilene kadar
 * görüşme notu hiçbir müvekkile yazılmaz. Kilitliyken yalnız kilit ekranında gösterilmesine izin verilen müvekkiller çıkar.
 */
@Composable
internal fun FolioAdaySecimi(adaylar: List<FolioKarti>, sec: (FolioKarti) -> Unit, modifier: Modifier = Modifier,
                             kilitli: Boolean = false) {
    val gorunen = if (kilitli) adaylar.filter { FolioAyar.gorunum(it.mid).kilit != 0 } else adaylar
    if (gorunen.isEmpty()) return
    val sekil = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil)
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        KartBasligi(stringResource(R.string.folio_baslik) + " · " + stringResource(R.string.folio_coklu_baslik, adaylar.size), null)
        Text(stringResource(R.string.folio_coklu_aciklama), style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
        gorunen.forEach { k ->
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey2)
                .basinca(0.98f, { sec(k) }, etiket = k.ad).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (k.kurum) "🏢 " else "") + k.ad.ifBlank { stringResource(R.string.folio_muvekkil) },
                        style = yazi(15.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!kilitli) Text(listOfNotNull(stringResource(R.string.folio_dosya_sayisi, k.dosya),
                            k.acik.takeIf { it > 0 }?.let { stringResource(R.string.folio_acik_sayisi, it) }).joinToString(" · "),
                        style = yazi(11.5.sp, 600, Renk.Soluk), maxLines = 1, modifier = Modifier.padding(top = 2.dp))
                }
                Text(stringResource(R.string.folio_coklu_sec), style = yazi(12.5.sp, 800, FolioKoyu),
                    modifier = Modifier.padding(start = 8.dp).clip(RoundedCornerShape(12.dp)).background(FolioRenk)
                        .padding(horizontal = 10.dp, vertical = 5.dp))
            }
        }
    }
}

@Composable
internal fun FolioKartiGorunumu(
    kart: FolioKarti, ayrinti: FolioAyrinti?, g: FolioGorunumu, modifier: Modifier = Modifier, kilitli: Boolean = false,
    adGoster: Boolean = false, kisa: Boolean = false, notAc: (() -> Unit)? = null, ac: (() -> Unit)? = null,
    /** Kart bundan uzunsa içinde kaydırılır (gelen aramada avatar ve düğmeler yerinde kalsın). */
    enCokBoy: androidx.compose.ui.unit.Dp? = null,
) {
    if (kilitli && g.kilit == 0) return
    val a = ayrinti?.suz(g.dosyalar)
    val sekil = RoundedCornerShape(20.dp)
    Column(modifier.fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi, sekil)
        .then(if (ac != null && !kilitli) Modifier.basinca(0.99f, ac) else Modifier)
        .then(if (enCokBoy != null) Modifier.heightIn(max = enCokBoy).verticalScroll(rememberScrollState()) else Modifier)
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        KartBasligi(stringResource(R.string.folio_baslik) + " · " + stringResource(R.string.folio_muvekkil), notAc.takeIf { !kilitli })
        if (adGoster && kart.ad.isNotBlank()) Text(kart.ad, style = yazi(18.sp, 800, Renk.Metin), maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        if (kilitli) {
            val siradaki = a?.durusmalar?.firstOrNull()
            Text(if (g.kilit == 2 && siradaki != null) stringResource(R.string.folio_kilitli_durusma,
                    fGunAy(siradaki.zamanMs) + " " + fGunAdi(siradaki.zamanMs) + (if (fSaatli(siradaki.zamanMs)) " " + fSaat(siradaki.zamanMs) else ""))
                else stringResource(R.string.folio_kilitli),
                style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
            return@Column
        }
        if (g.sayilar) Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Sayac(stringResource(R.string.folio_dosya_sayisi, kart.dosya))
            if (kart.acik > 0) Sayac(stringResource(R.string.folio_acik_sayisi, kart.acik))
            if (kart.istinaf > 0) Sayac(stringResource(R.string.folio_istinaf_sayisi, kart.istinaf))
            if (kart.durdurulmus > 0) Sayac(stringResource(R.string.folio_durdurulmus_sayisi, kart.durdurulmus))
        }
        if (a == null) return@Column
        val bugun = LocalDate.now()
        val sureler = a.sureler.filter { g.sureGun > 0 && fKalanGun(it.zamanMs, bugun) <= g.sureGun }
        if (kisa) {
            val d = a.durusmalar.firstOrNull()
            val s = sureler.firstOrNull()
            if (d != null || s != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (d != null) DegerKutusu(stringResource(R.string.folio_olay_durusma), fGunAy(d.zamanMs) + (if (fSaatli(d.zamanMs)) " · " + fSaat(d.zamanMs) else ""),
                    stringResource(R.string.folio_n_gun, fKalanGun(d.zamanMs, bugun).toInt()), Modifier.weight(1f))
                if (s != null) { val k = fKalanGun(s.zamanMs, bugun)
                    DegerKutusu(stringResource(R.string.folio_sure), stringResource(R.string.folio_n_gun, k.toInt()), s.islem, Modifier.weight(1f),
                        if (k < 3) Renk.Sari else Renk.Metin) }
            }
            return@Column
        }
        // Yaklaşan duruşmalar
        val durusmalar = a.durusmalar
        if (g.durusmaAdet != 0 && durusmalar.isNotEmpty()) {
            BolumBasligi(stringResource(R.string.folio_durusmalar), stringResource(R.string.folio_durusma_adet, durusmalar.size))
            durusmalar.take(adetKadar(g.durusmaAdet)).forEachIndexed { i, d ->
                val kalan = fKalanGun(d.zamanMs, bugun)
                OlaySatiri(fGunAy(d.zamanMs), fGunAdi(d.zamanMs) + if (fSaatli(d.zamanMs)) "\n" + fSaat(d.zamanMs) else "", {
                    Text(d.no + if (kalan in 0..14) " · " + stringResource(R.string.folio_n_gun, kalan.toInt()) else "",
                        style = yazi(12.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }, listOf(d.birim, d.islem).filter(String::isNotBlank).joinToString(" · "), cizgi = i > 0, tikla = ac)
            }
            val fazla = durusmalar.size - adetKadar(g.durusmaAdet)
            if (fazla > 0) Text(stringResource(R.string.folio_durusma_daha, fazla), style = yazi(11.sp, 700, FolioRenk),
                modifier = Modifier.padding(start = 56.dp, top = 2.dp).then(if (ac != null) Modifier.basinca(0.97f, ac) else Modifier))
        }
        // Yapılacak işler
        if (g.isAdet != 0 && a.isler.isNotEmpty()) {
            BolumBasligi(stringResource(R.string.folio_isler), stringResource(R.string.folio_is_adet, a.isler.size))
            a.isler.take(adetKadar(g.isAdet)).forEachIndexed { i, s ->
                Column {
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi.copy(alpha = 0.6f)))
                    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(58.dp), contentAlignment = Alignment.Center) { OncelikEtiketi(s.oncelik) }
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(s.metin, style = yazi(12.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(s.no.takeIf(String::isNotBlank), s.asamaYazi.takeIf(String::isNotBlank),
                                s.sonMs.takeIf { it > 0 }?.let { stringResource(R.string.folio_son_gun, fGunAy(it)) }).joinToString(" · "),
                                style = yazi(11.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            val fazla = a.isler.size - adetKadar(g.isAdet)
            if (fazla > 0) Text(stringResource(R.string.folio_is_daha, fazla), style = yazi(11.sp, 700, FolioRenk),
                modifier = Modifier.padding(start = 56.dp, top = 2.dp))
        }
        // Süreler
        if (sureler.isNotEmpty()) {
            BolumBasligi(stringResource(R.string.folio_sureler), stringResource(R.string.folio_sure_adet, sureler.size))
            sureler.take(3).forEachIndexed { i, s ->
                val kalan = fKalanGun(s.zamanMs, bugun)
                OlaySatiri(kalan.toString(), stringResource(R.string.folio_gun), {
                    Text(s.islem + (if (s.no.isNotBlank()) " · " + s.no else ""), style = yazi(12.5.sp, 700, if (kalan < 3) Renk.Sari else Renk.Metin),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }, s.birim, ustRenk = if (kalan < 3) Renk.Sari else Renk.Metin, cizgi = i > 0)
            }
        }
        // Ücret ve masraf (Folio'da izin verildiyse gelir)
        val ozet = a.ozet
        if (g.ucret && ozet != null) Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DegerKutusu(stringResource(R.string.folio_ucret_kalan), ozet.kalan,
                if (ozet.gecikenAdet > 0) stringResource(R.string.folio_taksit_gecikti, ozet.gecikenAdet) else "", Modifier.weight(1f))
            DegerKutusu(stringResource(R.string.folio_masraf), ozet.masraf, stringResource(R.string.folio_avans), Modifier.weight(1f),
                if (ozet.masrafKurus < 0) Renk.KirmiziAcik else Renk.Metin)
        }
        if (g.sonNot) a.notlar.firstOrNull()?.let { n ->
            Text(stringResource(R.string.folio_son_not, n.metin), style = yazi(12.sp, 500, Renk.Metin2), maxLines = 2,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
        }
        val eski = kart.guncellemeMs > 0 && System.currentTimeMillis() - kart.guncellemeMs > 6 * 60 * 60 * 1000L
        if (eski) Text(stringResource(R.string.folio_ozet_zamani,
            android.text.format.DateUtils.getRelativeTimeSpanString(kart.guncellemeMs).toString()),
            style = yazi(10.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 6.dp))
    }
}

// --- Müvekkil sayfası ---

@Composable
private fun Sekmeler(sekmeler: List<FolioSekme>, secili: FolioSekme, sec: (FolioSekme) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Renk.Yuzey2).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        sekmeler.forEach { s ->
            val on = s == secili
            Text(stringResource(when (s) {
                FolioSekme.DOSYALAR -> R.string.folio_dosyalar
                FolioSekme.TAKVIM -> R.string.folio_takvim
                FolioSekme.HESAP -> R.string.folio_hesap
                FolioSekme.NOTLAR -> R.string.folio_notlar
            }), style = yazi(12.sp, 800, if (on) Renk.Metin else Renk.Soluk), textAlign = TextAlign.Center, maxLines = 1,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(if (on) FolioRenk.copy(alpha = 0.18f) else Color.Transparent).basinca(0.97f, { sec(s) })
                    .padding(vertical = 8.dp))
        }
    }
}

@Composable
private fun Cip(metin: String, on: Boolean, tikla: () -> Unit) {
    val sekil = RoundedCornerShape(11.dp)
    Text((if (on) "✓ " else "") + metin, style = yazi(12.sp, 750, if (on) FolioRenk else Renk.Metin), maxLines = 1,
        modifier = Modifier.clip(sekil).background(if (on) FolioRenk.copy(alpha = 0.14f) else Color.Transparent)
            .border(1.dp, if (on) FolioRenk else Renk.Cizgi, sekil).basinca(0.95f, tikla).padding(horizontal = 11.dp, vertical = 7.dp))
}

@Composable
private fun DurumEtiketi(d: FolioDosya) {
    if (d.durumYazi.isBlank()) return
    val renk = when (d.durum) { "appeal" -> FolioRenk; "stopped" -> Renk.Sari; "closed" -> Renk.Soluk; else -> Renk.Nane }
    Text(d.durumYazi, style = yazi(9.5.sp, 800, renk), maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(renk.copy(alpha = 0.14f)).padding(horizontal = 6.dp, vertical = 2.dp))
}

/** Dosyaları arama metnine göre süzer: numara, mahkeme ya da karşı taraf. */
internal fun dosyaUyar(d: FolioDosya, ara: String): Boolean {
    val q = ara.trim().lowercase(tr)
    if (q.isEmpty()) return true
    return listOf(d.no, d.birim, d.karsi, d.tur).any { it.lowercase(tr).contains(q) }
}

@Composable
private fun DosyalarSekmesi(a: FolioAyrinti, g: FolioGorunumu, buDosyayaNot: (String) -> Unit, folioAc: () -> Unit) {
    var ara by rememberSaveable { mutableStateOf("") }
    var suz by rememberSaveable { mutableStateOf(if (g.dosyaSirasi == 1) 1 else 0) } // 0 açık, 1 tümü, 2 istinaf, 3 kapanan
    var acik by rememberSaveable { mutableStateOf<String?>(null) }
    AramaAlani(ara, { ara = it }, stringResource(R.string.folio_ara_ipucu))
    Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(R.string.folio_suz_acik, R.string.folio_suz_tumu, R.string.folio_suz_istinaf, R.string.folio_suz_kapanan)
            .forEachIndexed { i, ad -> Cip(stringResource(ad), suz == i) { suz = i } }
    }
    val liste = a.dosyalar.filter { d ->
        dosyaUyar(d, ara) && when (suz) {
            0 -> d.durum != "closed"
            2 -> d.durum == "appeal"
            3 -> d.durum == "closed"
            else -> true
        }
    }.let { l -> if (g.dosyaSirasi == 2) l.sortedBy { if (it.durusmaMs > 0) it.durusmaMs else Long.MAX_VALUE } else l }
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        liste.forEach { d ->
            val buAcik = acik == d.key
            val sekil = RoundedCornerShape(14.dp)
            Column(Modifier.fillMaxWidth().clip(sekil).background(Renk.Yuzey2.copy(alpha = 0.45f))
                .border(1.dp, if (buAcik) FolioRenk else Renk.Cizgi, sekil).basinca(0.99f, { acik = if (buAcik) null else d.key })
                .padding(horizontal = 11.dp, vertical = 9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(d.no, style = yazi(13.sp, 800, Renk.Metin), maxLines = 1, modifier = Modifier.weight(1f))
                    DurumEtiketi(d)
                }
                Text(listOf(d.birim, d.tur, d.karsi.takeIf(String::isNotBlank)?.let { stringResource(R.string.folio_karsi, it) }.orEmpty())
                    .filter(String::isNotBlank).joinToString(" · "), style = yazi(11.sp, 500, Renk.Soluk), maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                if (!buAcik) {
                    val satir = when {
                        d.durusmaMs > 0 -> "▢ " + stringResource(R.string.folio_olay_durusma) + " " + fGunAy(d.durusmaMs) +
                            (if (fSaatli(d.durusmaMs)) " · " + fSaat(d.durusmaMs) else "")
                        d.sureMs > 0 -> "⧗ " + d.sureTur + " · " + stringResource(R.string.folio_n_gun, fKalanGun(d.sureMs).toInt())
                        else -> ""
                    }
                    if (satir.isNotBlank()) Text(satir, style = yazi(11.sp, 600, Renk.Metin2), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                }
                AnimatedVisibility(buAcik) {
                    Column(Modifier.padding(top = 8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DegerKutusu(stringResource(R.string.folio_siradaki_durusma),
                                if (d.durusmaMs > 0) fGunAy(d.durusmaMs) + (if (fSaatli(d.durusmaMs)) " · " + fSaat(d.durusmaMs) else "") else "—",
                                d.durusmaIslem, Modifier.weight(1f))
                            DegerKutusu(stringResource(R.string.folio_sure), if (d.sureMs > 0) stringResource(R.string.folio_n_gun, fKalanGun(d.sureMs).toInt()) else "—",
                                d.sureTur, Modifier.weight(1f))
                        }
                        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DegerKutusu(stringResource(R.string.folio_son_evrak), d.sonEvrak.ifBlank { "—" },
                                if (d.sonEvrakMs > 0) fGunAy(d.sonEvrakMs) else "", Modifier.weight(1f))
                            DegerKutusu(stringResource(R.string.folio_dosya_notu), d.sonNot.ifBlank { "—" },
                                if (d.sonNotMs > 0) fGunAy(d.sonNotMs) else "", Modifier.weight(1f))
                        }
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("✎ " + stringResource(R.string.folio_bu_dosyaya_not), style = yazi(12.sp, 800, FolioKoyu),
                                modifier = Modifier.clip(RoundedCornerShape(11.dp)).background(FolioRenk).basinca(0.95f, { buDosyayaNot(d.key) })
                                    .padding(horizontal = 10.dp, vertical = 6.dp))
                            Text(stringResource(R.string.folio_folioda_ac), style = yazi(12.sp, 750, FolioRenk),
                                modifier = Modifier.basinca(0.95f, folioAc).padding(vertical = 6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AramaAlani(deger: String, degis: (String) -> Unit, ipucu: String) {
    BasicTextField(deger, degis, singleLine = true, textStyle = yazi(13.sp, 500, Renk.Metin), cursorBrush = SolidColor(FolioRenk),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2)
            .border(1.dp, Renk.Cizgi, RoundedCornerShape(12.dp)).padding(horizontal = 11.dp, vertical = 9.dp),
        decorationBox = { alan ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⌕ ", style = yazi(13.sp, 600, Renk.Soluk))
                Box { if (deger.isEmpty()) Text(ipucu, style = yazi(13.sp, 500, Renk.Soluk), maxLines = 1); alan() }
            }
        })
}

@Composable
private fun olayAdi(tur: String) = stringResource(when (tur) {
    "durusma" -> R.string.folio_olay_durusma
    "sure" -> R.string.folio_olay_sure
    "taksit" -> R.string.folio_olay_taksit
    else -> R.string.folio_olay_is
})

@Composable
private fun TakvimSekmesi(a: FolioAyrinti, dosyaAc: (String) -> Unit) {
    var turler by rememberSaveable { mutableStateOf(setOf("durusma", "sure", "taksit", "is")) }
    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("durusma" to R.string.folio_t_durusma, "sure" to R.string.folio_t_sure, "taksit" to R.string.folio_t_taksit,
            "is" to R.string.folio_t_is).forEach { (t, ad) ->
            val adet = a.takvim.count { it.tur == t }
            if (adet > 0) Cip(stringResource(ad) + " · " + adet, t in turler) { turler = if (t in turler) turler - t else turler + t }
        }
    }
    val liste = a.takvim.filter { it.tur in turler }
    if (liste.isEmpty()) {
        Text(stringResource(R.string.folio_takvim_bos), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 14.dp))
        return
    }
    val bugun = LocalDate.now()
    var oncekiAy = ""
    liste.forEachIndexed { i, o ->
        val ay = fZaman(o.zamanMs).format(DateTimeFormatter.ofPattern("LLLL", tr))
        val ayAdi = fBuyuk(ay)
        if (ayAdi != oncekiAy) { BolumBasligi(ayAdi, modifier = Modifier.padding(top = 4.dp)); oncekiAy = ayAdi }
        val kalan = fKalanGun(o.zamanMs, bugun)
        val sari = o.tur == "sure" && kalan < 3
        OlaySatiri(fGunAy(o.zamanMs), if (o.tur == "sure") stringResource(R.string.folio_n_gun, kalan.toInt())
            else fGunAdi(o.zamanMs) + if (fSaatli(o.zamanMs)) " " + fSaat(o.zamanMs) else "", {
            Text(olayAdi(o.tur) + (if (o.no.isNotBlank()) " · " + o.no else "") + (if (o.birim.isNotBlank()) " · " + o.birim else ""),
                style = yazi(12.5.sp, 700, if (sari) Renk.Sari else Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }, listOf(o.islem, o.tutar, o.karsi.takeIf(String::isNotBlank)?.let { stringResource(R.string.folio_karsi, it) }.orEmpty())
            .filter(String::isNotBlank).joinToString(" · "), ustRenk = if (sari) Renk.Sari else Renk.Metin, cizgi = i > 0,
            tikla = o.key.takeIf(String::isNotBlank)?.let { k -> { dosyaAc(k) } })
    }
}

@Composable
private fun HesapSekmesi(a: FolioAyrinti) {
    val ozet = a.ozet
    if (ozet == null) {
        Text(stringResource(R.string.folio_para_kapali), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 14.dp))
        return
    }
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DegerKutusu(stringResource(R.string.folio_ucret), ozet.ucret, stringResource(R.string.folio_dosya_sayisi, a.hesap.size - 1), Modifier.weight(1f))
        DegerKutusu(stringResource(R.string.folio_odenen), ozet.odenen, "", Modifier.weight(1f))
    }
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DegerKutusu(stringResource(R.string.folio_kalan), ozet.kalan,
            if (ozet.gecikenAdet > 0) stringResource(R.string.folio_taksit_gecikti, ozet.gecikenAdet) else "", Modifier.weight(1f))
        DegerKutusu(stringResource(R.string.folio_masraf_avansi), ozet.masraf, stringResource(R.string.folio_avans), Modifier.weight(1f),
            if (ozet.masrafKurus < 0) Renk.KirmiziAcik else Renk.Metin)
    }
    BolumBasligi(stringResource(R.string.folio_dosya_basina), modifier = Modifier.padding(top = 6.dp))
    a.hesap.filter { it.key.isNotEmpty() }.forEach { h ->
        Column(Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2.copy(alpha = 0.6f))
            .padding(horizontal = 11.dp, vertical = 8.dp)) {
            Row {
                Text(h.no.ifBlank { "—" }, style = yazi(12.5.sp, 800, Renk.Metin), modifier = Modifier.weight(1f), maxLines = 1)
                Text(if (h.gecikenAdet > 0) h.geciken else h.kalan, style = yazi(12.5.sp, 800, if (h.gecikenAdet > 0) Renk.KirmiziAcik else Renk.Metin))
            }
            Text(stringResource(R.string.folio_ucret) + " " + h.ucret + " · " + stringResource(R.string.folio_odenen).lowercase(tr) + " " + h.odenen,
                style = yazi(11.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun NotlarSekmesi(a: FolioAyrinti) {
    if (a.notlar.isEmpty()) {
        Text(stringResource(R.string.folio_notlar_bos), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 14.dp))
    }
    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        a.notlar.forEach { n ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2.copy(alpha = 0.6f))
                .padding(horizontal = 11.dp, vertical = 9.dp)) {
                Text(n.metin, style = yazi(12.5.sp, 700, Renk.Metin), maxLines = 4, overflow = TextOverflow.Ellipsis)
                Text(listOf(n.no.ifBlank { stringResource(R.string.folio_genel_not) },
                    if (n.telefon) stringResource(R.string.folio_telefon_notu) else "", if (n.zamanMs > 0) fGunAy(n.zamanMs) else "")
                    .filter(String::isNotBlank).joinToString(" · "), style = yazi(10.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 3.dp))
            }
        }
        Text(stringResource(R.string.folio_gizli_yok), style = yazi(11.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
    }
}

/**
 * Görüşmede müvekkil sayfası (52b): Dosyalar · Takvim · Hesap · Notlar; "Görüşme notu" ya da "Bu dosyaya not" formu
 * aynı sayfada açar. Telefonda alttan açılan sayfada, Fold açıkken sağ yarıda.
 */
@Composable
internal fun FolioMuvekkilSayfasi(
    kart: FolioKarti, ayrinti: FolioAyrinti, g: FolioGorunumu, not: FolioNotu?, notDegis: ((FolioNotu) -> Unit)?,
    sureYazisi: String, kapat: () -> Unit, modifier: Modifier = Modifier, notIle: Boolean = false,
) {
    val ctx = LocalContext.current
    val a = remember(ayrinti, g.dosyalar) { ayrinti.suz(g.dosyalar) }
    var sekme by rememberSaveable { mutableStateOf(g.acilisSekme) }
    var notModu by rememberSaveable { mutableStateOf(notIle) }
    val folioAc = {
        com.erkan.hat.FolioBaglantisi.paket(ctx)?.let { p -> ctx.packageManager.getLaunchIntentForPackage(p) }
            ?.let { runCatching { ctx.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        Unit
    }
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        KartBasligi(stringResource(R.string.folio_baslik) + " · " + kart.ad,
            if (notDegis != null && not != null && !notModu) ({ notModu = true }) else null)
        if (notModu && not != null && notDegis != null) {
            Text(fBuyuk(stringResource(R.string.folio_gorusme_notu)) + " · " + sureYazisi, style = yazi(11.5.sp, 800, FolioRenk, 1.2.sp),
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
            FolioNotFormu(not, a.dosyalar, notDegis)
            Text(stringResource(R.string.folio_not_aciklama), style = yazi(11.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 10.dp))
            GeriDugmesi(stringResource(R.string.kira_gorusmeye_don)) { notModu = false; kapat() }
            return@Column
        }
        Spacer(Modifier.height(10.dp))
        Sekmeler(g.sekmeler, sekme) { sekme = it }
        val buDosyayaNot: (String) -> Unit = { key ->
            if (not != null && notDegis != null) { notDegis(not.copy(dosyalar = listOf(key))); notModu = true }
        }
        when (sekme) {
            FolioSekme.DOSYALAR -> DosyalarSekmesi(a, g, buDosyayaNot, folioAc)
            FolioSekme.TAKVIM -> TakvimSekmesi(a) { sekme = FolioSekme.DOSYALAR }
            FolioSekme.HESAP -> HesapSekmesi(a)
            FolioSekme.NOTLAR -> NotlarSekmesi(a)
        }
        GeriDugmesi(stringResource(R.string.kira_gorusmeye_don), kapat)
    }
}

@Composable
private fun GeriDugmesi(metin: String, tikla: () -> Unit) {
    Box(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi, RoundedCornerShape(22.dp)).basinca(0.97f, tikla).padding(vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        Text(metin, style = yazi(14.5.sp, 750, Renk.Metin))
    }
}

/**
 * Görüşme notu (52b son): dosya seçimi aranarak (numara, mahkeme, karşı taraf), birden çok dosya ya da genel; not;
 * hatırlatma (yok / duruşmadan önce / tarih).
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun FolioNotFormu(not: FolioNotu, dosyalar: List<FolioDosya>, degis: (FolioNotu) -> Unit, modifier: Modifier = Modifier) {
    var ara by rememberSaveable { mutableStateOf("") }
    var takvim by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.folio_hangi_dosya), style = yazi(11.5.sp, 700, Renk.Soluk))
        if (dosyalar.size > 4) AramaAlani(ara, { ara = it }, stringResource(R.string.folio_dosya_ara))
        val secilenler = dosyalar.filter { it.key in not.dosyalar }
        val uyan = dosyalar.filter { it.key !in not.dosyalar && it.durum != "closed" && dosyaUyar(it, ara) }
            .take(if (ara.isBlank()) 3 else 8)
        (secilenler + uyan).forEach { d ->
            val on = d.key in not.dosyalar
            val sekil = RoundedCornerShape(12.dp)
            Column(Modifier.fillMaxWidth().clip(sekil).background(if (on) FolioRenk.copy(alpha = 0.14f) else Color.Transparent)
                .border(1.dp, if (on) FolioRenk else Renk.Cizgi, sekil)
                .basinca(0.98f, { degis(not.copy(dosyalar = if (on) not.dosyalar - d.key else not.dosyalar + d.key)) })
                .padding(horizontal = 11.dp, vertical = 8.dp)) {
                Text((if (on) "✓ " else "") + d.no + (if (d.birim.isNotBlank()) " · " + d.birim else ""),
                    style = yazi(12.5.sp, 750, if (on) FolioRenk else Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val alt = listOf(d.tur, d.karsi).filter(String::isNotBlank).joinToString(" · ")
                if (alt.isNotBlank()) Text(alt, style = yazi(10.5.sp, 500, Renk.Soluk), maxLines = 1)
            }
        }
        val genel = not.dosyalar.isEmpty()
        Cip(stringResource(R.string.folio_genel), genel) { degis(not.copy(dosyalar = emptyList())) }
        if (dosyalar.size > 1) Text(stringResource(R.string.folio_birden_cok), style = yazi(10.5.sp, 500, Renk.Soluk))
        Text(stringResource(R.string.folio_not), style = yazi(11.5.sp, 700, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
        BasicTextField(not.not, { degis(not.copy(not = it.take(2000))) },
            textStyle = yazi(14.5.sp, 500, Renk.Metin), cursorBrush = SolidColor(FolioRenk),
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey2).padding(12.dp),
            decorationBox = { alan ->
                if (not.not.isEmpty()) Text(stringResource(R.string.folio_not_ipucu), style = yazi(14.5.sp, 500, Renk.Soluk))
                alan()
            })
        Text(stringResource(R.string.folio_hatirlat), style = yazi(11.5.sp, 700, Renk.Soluk), modifier = Modifier.padding(top = 4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Cip(stringResource(R.string.folio_h_yok), not.hatirlat == "yok") { degis(not.copy(hatirlat = "yok", hatirlatMs = 0)) }
            Cip(stringResource(R.string.folio_h_durusma), not.hatirlat == "durusma_once") { degis(not.copy(hatirlat = "durusma_once", hatirlatMs = 0)) }
            Cip(if (not.hatirlat == "tarih" && not.hatirlatMs > 0) fGunAy(not.hatirlatMs) else stringResource(R.string.folio_h_tarih),
                not.hatirlat == "tarih") { takvim = !takvim }
        }
        AnimatedVisibility(takvim) {
            val durum = androidx.compose.material3.rememberDatePickerState(
                initialSelectedDateMillis = not.hatirlatMs.takeIf { it > 0 } ?: (System.currentTimeMillis() + 86_400_000L))
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey2)) {
                androidx.compose.material3.DatePicker(durum, title = null, headline = null, showModeToggle = false,
                    colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Renk.Yuzey2,
                        selectedDayContainerColor = FolioRenk, selectedDayContentColor = FolioKoyu, todayDateBorderColor = FolioRenk,
                        todayContentColor = FolioRenk, dayContentColor = Renk.Metin, weekdayContentColor = Renk.Soluk,
                        navigationContentColor = Renk.Metin, subheadContentColor = Renk.Metin2, yearContentColor = Renk.Metin))
                Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.End) {
                    Text(stringResource(R.string.tamam), style = yazi(14.sp, 800, FolioKoyu),
                        modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(FolioRenk).basinca(0.95f, {
                            durum.selectedDateMillis?.let { secilen ->
                                val gun = Instant.ofEpochMilli(secilen).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                                degis(not.copy(hatirlat = "tarih",
                                    hatirlatMs = gun.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()))
                            }
                            takvim = false
                        }).padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** Görüşme sonrası özetteki tek satır; dokununca form açılır. Kaydet kesinleştirir, Atla hiçbir şey göndermez. */
@Composable
internal fun FolioOzetBolumu(sonu: com.erkan.hat.FolioSonu, tutuldu: () -> Unit, bitti: () -> Unit) {
    val ctx = LocalContext.current
    var acik by remember { mutableStateOf(false) }
    var s by remember { mutableStateOf(sonu) }
    // Özet kapanınca (Kaydet / Atla ile işlenmediyse) özette yazılan not da kesinleşir.
    val sonHal = androidx.compose.runtime.rememberUpdatedState(s)
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { com.erkan.hat.FolioBaglantisi.ozetKapandi(ctx, sonHal.value) }
    }
    val sekil = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(sekil).background(Renk.Yuzey2.copy(alpha = 0.6f))
        .border(1.dp, FolioRenk.copy(alpha = 0.35f), sekil)) {
        Row(Modifier.fillMaxWidth().basinca(0.98f, { acik = !acik; tutuldu() }).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("⚖", style = yazi(16.sp, 700, FolioRenk), modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.folio_not_ekle), style = yazi(14.5.sp, 800, FolioRenk))
                if (!acik) Text(if (s.not.dokunuldu && s.not.not.isNotBlank()) (s.not.dosyalar.mapNotNull { k ->
                        s.ayrinti?.dosyalar?.firstOrNull { it.key == k }?.no }.joinToString(", ").ifBlank { stringResource(R.string.folio_genel) } +
                        " · " + stringResource(R.string.folio_kaydedilecek))
                    else stringResource(R.string.folio_istege_bagli),
                    style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp), maxLines = 2)
            }
            Text(if (acik) "⌃" else "›", style = yazi(18.sp, 700, FolioRenk))
        }
        AnimatedVisibility(acik) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                FolioNotFormu(s.not, s.ayrinti?.dosyalar.orEmpty(), { yeni -> s = com.erkan.hat.FolioBaglantisi.sonrakiNotDegisti(ctx, s, yeni) })
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(FolioRenk)
                        .basinca(0.96f, { com.erkan.hat.FolioBaglantisi.ozetKapandi(ctx, s); bitti() }).padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.folio_kaydet), style = yazi(14.5.sp, 800, FolioKoyu))
                    }
                    Box(Modifier.width(88.dp).clip(RoundedCornerShape(22.dp)).background(Renk.Yuzey2)
                        .basinca(0.96f, { com.erkan.hat.FolioBaglantisi.taslakSil(ctx, s); bitti() }).padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.kira_atla), style = yazi(14.sp, 700, Renk.Metin))
                    }
                }
            }
        }
    }
}

