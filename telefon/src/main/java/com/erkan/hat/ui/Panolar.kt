package com.erkan.hat.ui

import android.provider.ContactsContract
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kayit
import com.erkan.hat.KayitTuru
import com.erkan.hat.Kisi
import com.erkan.hat.R
import com.erkan.hat.Telefon
import com.erkan.hat.numaraAnahtari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Fold iç ekranında sağ bölme, kişi seçili değilken o sekmenin panosunu gösterir. Panodaki bir kişiye dokununca
 * sağda o kişinin profili açılır.
 */

private const val GUN_MS = 24L * 3600 * 1000
private fun gunu(z: Long): LocalDate = Instant.ofEpochMilli(z).atZone(ZoneId.systemDefault()).toLocalDate()
private fun gorunenAd(numara: String, kayitAdi: String = ""): String =
    kayitAdi.ifBlank { Telefon.kisiAdi(numara) ?: numaraBicimi(numara) }

@Composable
private fun PanoCercevesi(baslik: String, alt: String, icerik: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding()
        .padding(start = 28.dp, end = 28.dp, top = 36.dp, bottom = 24.dp)) {
        Text(baslik, style = yazi(28.sp, 800, Renk.Metin, (-0.6).sp), modifier = Modifier.yuksel())
        Text(alt, style = yazi(13.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp).yuksel(40))
        icerik()
        Row(Modifier.padding(top = 18.dp, start = 2.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Ikon(Simge.KISI, Renk.Soluk2, 14.dp)
            Text(stringResource(R.string.pano_ipucu), style = yazi(12.sp, 500, Renk.Soluk2))
        }
    }
}

@Composable
private fun Bolum(baslik: String, gecikme: Int) {
    Text(baslik.uppercase(Locale.forLanguageTag("tr")), style = BolumBasligi,
        modifier = Modifier.padding(top = 22.dp, bottom = 8.dp, start = 2.dp).yuksel(gecikme))
}

@Composable
private fun Kart(gecikme: Int, icerik: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().yuksel(gecikme, 16.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi3, RoundedCornerShape(20.dp))) { icerik() }
}

@Composable
private fun PanoSatiri(
    ilk: Boolean, ad: String, numara: String, alt: String, adRengi: Color = Renk.Metin, ac: () -> Unit,
    sag: (@Composable () -> Unit)? = null, ek: (@Composable () -> Unit)? = null,
) {
    if (!ilk) Box(Modifier.padding(start = 64.dp).fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
    Row(Modifier.fillMaxWidth().basinca(0.98f, ac, ad).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Avatar(ad, 38.dp, numara = numara)
        Column(Modifier.weight(1f)) {
            Text(ad, style = yazi(14.5.sp, 700, adRengi), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (alt.isNotBlank()) Text(alt, style = yazi(12.sp, 500, Renk.Soluk), maxLines = 1)
            ek?.invoke()
        }
        sag?.invoke()
    }
}

@Composable
private fun KucukDugme(simge: String, ad: String, tikla: () -> Unit) {
    Row(Modifier.height(34.dp).clip(RoundedCornerShape(17.dp)).background(Renk.Nane.copy(alpha = 0.16f))
        .basinca(0.95f, tikla, ad).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Ikon(simge, Renk.Nane, 14.dp, dolu = simge == Simge.TELEFON || simge == Simge.YILDIZ)
        Text(ad, style = yazi(12.sp, 800, Renk.Nane))
    }
}

@Composable
private fun SayiKutusu(m: Modifier, deger: String, ad: String, renk: Color = Renk.Metin) {
    // Üç kutu aynı boyda: değer tek satır, sığmazsa yazı küçülür ("1 sa 48 dk" alt satıra kaymaz).
    Column(m.fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(Renk.Kart).border(1.dp, Renk.Cizgi3, RoundedCornerShape(18.dp))
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.SpaceBetween) {
        Text(deger, style = yazi(22.sp, 800, renk).copy(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 22.sp))
        Text(ad, style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1)
    }
}

/** Aramalar panosu: bugünün özeti, geri aranmayı bekleyenler, bu hafta en çok konuşulanlar. */
@Composable
fun AramalarPanosu(gecmis: List<Kayit>, kisiAc: (String) -> Unit, ara: (String) -> Unit) {
    // Adlar rehberden okunur; rehber değişince (yeni kayıt) pano da yenilensin.
    @Suppress("UNUSED_VARIABLE") val rehber = Telefon.rehber.collectAsState().value
    val bugun = LocalDate.now()
    val ozet = remember(gecmis) {
        val b = gecmis.filter { gunu(it.zaman) == bugun }
        Triple(b.size, b.sumOf { it.sure }, b.count { it.tur == KayitTuru.CEVAPSIZ })
    }
    // Son 3 günde cevapsız kalan ve o andan sonra hiç konuşulmamış (gelen ya da giden) numaralar.
    val bekleyen = remember(gecmis) {
        val sinir = System.currentTimeMillis() - 3 * GUN_MS
        gecmis.asSequence().filter { it.tur == KayitTuru.CEVAPSIZ && it.zaman >= sinir && it.numara.isNotBlank() }
            .groupBy { numaraAnahtari(it.numara) }
            .mapNotNull { (_, l) ->
                val son = l.maxBy { it.zaman }
                val konusuldu = gecmis.any { k -> com.erkan.hat.ayniNumara(k.numara, son.numara) && k.zaman > son.zaman &&
                    (k.tur == KayitTuru.GIDEN || k.tur == KayitTuru.GELEN) }
                if (konusuldu) null else son to l.size
            }.sortedByDescending { it.first.zaman }.take(5)
    }
    val enCok = remember(gecmis) {
        val sinir = System.currentTimeMillis() - 7 * GUN_MS
        gecmis.filter { it.zaman >= sinir && it.sure > 0 && it.numara.isNotBlank() }
            .groupBy { numaraAnahtari(it.numara) }
            .map { (_, l) -> l.first() to l.sumOf { it.sure } }.sortedByDescending { it.second }.take(4)
    }
    val gunBicimi = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()) }
    PanoCercevesi(stringResource(R.string.bugun), bugun.format(gunBicimi).replaceFirstChar { it.titlecase() }) {
        Row(Modifier.padding(top = 16.dp).fillMaxWidth().height(80.dp).yuksel(80),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SayiKutusu(Modifier.weight(1f), "${ozet.first}", stringResource(R.string.pano_arama))
            SayiKutusu(Modifier.weight(1f), sureMetni(ozet.second).ifBlank { "0 dk" }, stringResource(R.string.pano_konusma))
            SayiKutusu(Modifier.weight(1f), "${ozet.third}", stringResource(R.string.cevapsiz).lowercase(),
                if (ozet.third > 0) Renk.KirmiziAcik else Renk.Metin)
        }
        Bolum(stringResource(R.string.pano_geri_aranmayi_bekleyen), 120)
        if (bekleyen.isEmpty()) Text(stringResource(R.string.pano_bekleyen_yok), style = yazi(13.5.sp, 500, Renk.Soluk),
            modifier = Modifier.padding(start = 2.dp).yuksel(140))
        else Kart(140) {
            bekleyen.forEachIndexed { i, (k, adet) ->
                PanoSatiri(i == 0, gorunenAd(k.numara, k.ad), k.numara,
                    stringResource(R.string.cevapsiz) + " · " + saat(k.zaman) + if (adet > 1) " · " + stringResource(R.string.kez, adet) else "",
                    Renk.KirmiziAcik, { kisiAc(k.numara) },
                    sag = { KucukDugme(Simge.TELEFON, stringResource(R.string.geri_ara)) { ara(k.numara) } })
            }
        }
        if (enCok.isNotEmpty()) {
            Bolum(stringResource(R.string.pano_en_cok_konusulan), 180)
            val tepe = enCok.first().second.toFloat().coerceAtLeast(1f)
            Kart(200) {
                enCok.forEachIndexed { i, (k, sn) ->
                    PanoSatiri(i == 0, gorunenAd(k.numara, k.ad), k.numara, sureMetni(sn), ac = { kisiAc(k.numara) }, ek = {
                        Box(Modifier.padding(top = 6.dp).fillMaxWidth(sn / tepe).height(7.dp).clip(RoundedCornerShape(4.dp))
                            .background(Renk.Nane))
                    })
                }
            }
        }
    }
}

/** Rehber panosu: sık aranan kişiler, son eklenen/değiştirilen kişiler, rehberde olmayan sık numaralar. */
@Composable
fun RehberPanosu(rehber: List<Kisi>, gecmis: List<Kayit>, kisiAc: (String) -> Unit) {
    val ctx = LocalContext.current
    val tekil = remember(rehber) { rehber.distinctBy { if (it.kisiId > 0) "id${it.kisiId}" else it.ad + it.numara } }
    val fotografsiz = remember(tekil) { tekil.count { !it.foto } }
    val sik = remember(gecmis, rehber) {
        val sinir = System.currentTimeMillis() - 90 * GUN_MS
        gecmis.filter { it.zaman >= sinir && it.numara.isNotBlank() && Telefon.kisiBul(it.numara) != null }
            .groupBy { numaraAnahtari(it.numara) }.entries.sortedByDescending { it.value.size }.take(6).map { it.value.first().numara }
    }
    val rehberdeYok = remember(gecmis, rehber) {
        val sinir = System.currentTimeMillis() - 30 * GUN_MS
        gecmis.filter { it.zaman >= sinir && it.numara.isNotBlank() && Telefon.kisiBul(it.numara) == null }
            .groupBy { numaraAnahtari(it.numara) }.filter { it.value.size >= 2 }
            .entries.sortedByDescending { it.value.size }.take(3).map { it.value.first().numara to it.value.size }
    }
    // Android rehberi eklenme zamanını tutmaz; son değiştirilme zamanına göre en yeni kişiler.
    val sonDegisen by produceState(emptyList<Pair<Kisi, Long>>(), rehber) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val sonuc = ArrayList<Pair<Kisi, Long>>()
                ctx.contentResolver.query(ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP),
                    "${ContactsContract.Contacts.HAS_PHONE_NUMBER} = 1", null,
                    "${ContactsContract.Contacts.CONTACT_LAST_UPDATED_TIMESTAMP} DESC")?.use { c ->
                    while (c.moveToNext() && sonuc.size < 3) {
                        val id = c.getLong(0)
                        tekil.firstOrNull { it.kisiId == id }?.let { sonuc.add(it to c.getLong(1)) }
                    }
                }
                sonuc
            }.getOrDefault(emptyList())
        }
    }
    val tarih = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }
    PanoCercevesi(stringResource(R.string.rehber), stringResource(R.string.pano_rehber_alt, tekil.size, fotografsiz)) {
        if (sik.isNotEmpty()) {
            Bolum(stringResource(R.string.pano_sik_aradiklarin), 80)
            Row(Modifier.fillMaxWidth().yuksel(100), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                sik.take(5).forEach { n ->
                    val ad = gorunenAd(n)
                    Column(Modifier.widthIn(max = 76.dp).clip(RoundedCornerShape(16.dp)).basinca(0.95f, { kisiAc(n) }, ad),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Avatar(ad, 64.dp, numara = n)
                        Text(ad.substringBefore(' '), style = yazi(12.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (sonDegisen.isNotEmpty()) {
            Bolum(stringResource(R.string.pano_son_eklenen), 140)
            Kart(160) {
                sonDegisen.forEachIndexed { i, (k, z) ->
                    val gun = gunu(z)
                    val ne = when (gun) {
                        LocalDate.now() -> stringResource(R.string.bugun)
                        LocalDate.now().minusDays(1) -> stringResource(R.string.dun)
                        else -> gun.format(tarih)
                    }
                    PanoSatiri(i == 0, k.ad, k.numara, ne, ac = { kisiAc(k.numara) })
                }
            }
        }
        if (rehberdeYok.isNotEmpty()) {
            Bolum(stringResource(R.string.pano_rehberde_olmayan), 200)
            Kart(220) {
                rehberdeYok.forEachIndexed { i, (n, adet) ->
                    PanoSatiri(i == 0, numaraBicimi(n), n, stringResource(R.string.pano_bu_ay_arama, adet), ac = { kisiAc(n) },
                        sag = { KucukDugme(Simge.KISI_EKLE, stringResource(R.string.kisi_ekle)) { com.erkan.hat.Kisiler.yeni(ctx, n) } })
                }
            }
        }
    }
}

/** Favoriler panosu: hızlı arama tuşları (2–9) ve favorilere eklenebilecek sık aranan kişiler. */
@Composable
fun FavorilerPanosu(gecmis: List<Kayit>, surum: Int, kisiAc: (String) -> Unit, favorile: (String) -> Unit) {
    val rehber = Telefon.rehber.collectAsState().value
    val favoriler = remember(surum, gecmis, rehber) { Telefon.favoriler() }
    val oneriler = remember(gecmis, favoriler, rehber) {
        val sinir = System.currentTimeMillis() - 30 * GUN_MS
        gecmis.filter { k -> k.zaman >= sinir && k.numara.isNotBlank() && Telefon.kisiBul(k.numara) != null &&
            favoriler.none { com.erkan.hat.ayniNumara(it, k.numara) } }
            .groupBy { numaraAnahtari(it.numara) }.filter { it.value.size >= 2 }
            .entries.sortedByDescending { it.value.size }.take(4).map { it.value.first().numara to it.value.size }
    }
    PanoCercevesi(stringResource(R.string.sekme_favoriler), stringResource(R.string.pano_favori_alt)) {
        Bolum(stringResource(R.string.pano_hizli_arama), 80)
        Column(Modifier.fillMaxWidth().yuksel(100), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ('2'..'9').chunked(4).forEach { satir ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    satir.forEach { d ->
                        val n = favoriler.getOrNull(d - '2')
                        val ad = n?.let { gorunenAd(it) }
                        Row(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Kart)
                            .border(1.dp, Renk.Cizgi3, RoundedCornerShape(16.dp))
                            .then(if (n != null) Modifier.basinca(0.96f, { kisiAc(n) }, ad.orEmpty()) else Modifier)
                            .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("$d", style = yazi(18.sp, 800, Renk.Nane), modifier = Modifier.width(14.dp))
                            if (n != null && ad != null) {
                                Avatar(ad, 26.dp, numara = n)
                                Text(ad.substringBefore(' '), style = yazi(12.5.sp, 700, Renk.Metin), maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            } else Text("—", style = yazi(12.5.sp, 600, Renk.Soluk2))
                        }
                    }
                }
            }
        }
        Text(stringResource(R.string.pano_hizli_arama_aciklama), style = yazi(12.sp, 500, Renk.Soluk2),
            modifier = Modifier.padding(top = 8.dp, start = 2.dp))
        if (oneriler.isNotEmpty()) {
            Bolum(stringResource(R.string.pano_favori_oneri), 160)
            Kart(180) {
                oneriler.forEachIndexed { i, (n, adet) ->
                    PanoSatiri(i == 0, gorunenAd(n), n, stringResource(R.string.pano_bu_ay_arama, adet), ac = { kisiAc(n) },
                        sag = { KucukDugme(Simge.YILDIZ, stringResource(R.string.favorile)) { favorile(n) } })
                }
            }
        }
    }
}

/** Sağ bölmede açık kişi profilinin sağ üstünde: panoya dönüş. */
@Composable
fun PanoyaDonDugmesi(modifier: Modifier, tikla: () -> Unit) {
    Box(modifier.statusBarsPadding().padding(12.dp).size(40.dp).clip(CircleShape).background(Renk.Yuzey2.copy(alpha = 0.9f))
        .border(1.dp, Renk.Cizgi, CircleShape).basinca(0.92f, tikla, stringResource(R.string.kapat)),
        contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Renk.Metin, 18.dp, kalinlik = 2.4f) }
}

