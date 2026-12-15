package com.erkan.hat.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Eslesmemis
import com.erkan.hat.FolioEslestirme
import com.erkan.hat.Kisi
import com.erkan.hat.Oneri
import com.erkan.hat.OneriGucu
import com.erkan.hat.R
import com.erkan.hat.RehberKisisi
import com.erkan.hat.Telefon
import com.erkan.hat.numaraAnahtari
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Yuvarlak18 = RoundedCornerShape(18.dp)
private val GucluRenk = Color(0xFF3DDC97)
private val ZayifRenk = Color(0xFFF4B26A)

/** Eşleştirme ekranının verisi: numarasız müvekkiller ve her birinin önerileri. */
internal class EslestirmeVerisi(
    val muvekkiller: List<Pair<Eslesmemis, List<Oneri>>>,
    val eslesmis: Int,
    val kisiler: List<RehberKisisi>,
    val eslesmisler: List<com.erkan.hat.Eslesmis> = emptyList(),
)

/** Arama geçmişinde kişinin numaralarının kaydı. */
private fun aramaSayilari(): (RehberKisisi) -> Int {
    val sayac = Telefon.gecmis.value.groupingBy { numaraAnahtari(it.numara) }.eachCount()
    return { k -> k.numaralar.sumOf { sayac[numaraAnahtari(it.numara)] ?: 0 } }
}

/** Okuma hiçbir durumda ekranı çökertmez: hata kaydına düşer, ekran boş liste gösterir. */
private fun veriOku(ctx: android.content.Context): EslestirmeVerisi = runCatching { oku(ctx) }.getOrElse {
    com.erkan.hat.HataKaydi.olay("folio: eşleştirme verisi okunamadı " + it.javaClass.simpleName + " " + it.stackTrace.firstOrNull())
    EslestirmeVerisi(emptyList(), 0, emptyList())
}

private fun oku(ctx: android.content.Context): EslestirmeVerisi {
    val kisiler = FolioEslestirme.kisilereTopla(Telefon.rehber.value)
    val bagli = FolioEslestirme.eslesmisNumaralar(ctx, kisiler)
    val bos = kisiler.filter { k -> k.numaralar.none { numaraAnahtari(it.numara) in bagli } }
    val etiket = FolioEslestirme.etiketler(kisiler)
    val yok = FolioEslestirme.yokSayilanlar(ctx)
    val red = FolioEslestirme.reddedilenler(ctx)
    val arama = aramaSayilari()
    val liste = FolioEslestirme.eslesmemisler(ctx).distinctBy { it.mid }.filter { FolioEslestirme.katla(it.ad) !in yok }
        .map { m -> m to FolioEslestirme.oneriler(m, bos, etiket, red[FolioEslestirme.katla(m.ad)].orEmpty(), arama) }
        .sortedWith(compareByDescending<Pair<Eslesmemis, List<Oneri>>> { it.second.firstOrNull()?.guc == OneriGucu.GUCLU }
            .thenByDescending { it.first.dosya }.thenBy { it.first.ad })
    val eslesmisler = FolioEslestirme.eslesmisler(ctx).distinctBy { it.mid + "|" + numaraAnahtari(it.numara) }
    val adet = eslesmisler.map { it.mid }.distinct().size.takeIf { it > 0 } ?: FolioEslestirme.eslesmisAdet(ctx)
    return EslestirmeVerisi(liste, adet, kisiler, eslesmisler)
}

/** Ayarlar › Folio › Rehberle eşleştir (mockup 79, 1). Saydam temada alttaki sayfalar gizlenir. */
@Composable
internal fun FolioEslestirmeEkrani(kapat: () -> Unit, ornek: EslestirmeVerisi? = null) {
    BackHandler(onBack = kapat)
    val ctx = LocalContext.current
    var surum by remember { mutableIntStateOf(0) }
    val veri by produceState(ornek, surum) { if (ornek == null) value = withContext(Dispatchers.IO) { veriOku(ctx) } }
    var yalnizGuclu by remember { mutableStateOf(false) }
    var onay by remember { mutableStateOf<Pair<Eslesmemis, RehberKisisi>?>(null) }
    var arama by remember { mutableStateOf<Eslesmemis?>(null) }
    var acikDiger by remember { mutableStateOf(setOf<String>()) }
    var sekme by remember { mutableIntStateOf(0) }
    var ayrilacak by remember { mutableStateOf<com.erkan.hat.Eslesmis?>(null) }
    val kapsam = rememberCoroutineScope()

    Box(Modifier.fillMaxSize().background(Renk.Sayfa).clickable(interactionSource = null, indication = null, onClick = {})) {
        val v = veri
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
                    Row(Modifier.padding(top = 10.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, kapat, stringResource(R.string.geri)),
                            contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.2f) }
                        Text(stringResource(R.string.folio_eslestir_baslik), style = yazi(24.sp, 800, Renk.Metin),
                            modifier = Modifier.padding(start = 12.dp))
                    }
                    if (v != null) {
                        val guclu = v.muvekkiller.count { it.second.firstOrNull()?.guc == OneriGucu.GUCLU }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Sayac(v.muvekkiller.size.toString(), stringResource(R.string.folio_eslestir_numarasiz), Renk.Metin, Modifier.weight(1f))
                            Sayac(guclu.toString(), stringResource(R.string.folio_eslestir_guclu), GucluRenk, Modifier.weight(1f))
                            Sayac(v.eslesmis.toString(), stringResource(R.string.folio_eslestir_eslesmis), Renk.Metin, Modifier.weight(1f))
                        }
                        Sekmeler(listOf(stringResource(R.string.folio_eslestir_sekme_bekleyen, v.muvekkiller.size),
                            stringResource(R.string.folio_eslestir_sekme_eslesmis, v.eslesmis)), sekme) { sekme = it }
                    }
                    if (v != null && sekme == 0) {
                        val guclu = v.muvekkiller.count { it.second.firstOrNull()?.guc == OneriGucu.GUCLU }
                        if (guclu > 0 || yalnizGuclu) Box(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 46.dp).clip(RoundedCornerShape(23.dp))
                            .background(if (yalnizGuclu) Renk.Kart else FolioRenk)
                            .basinca(0.97f, { yalnizGuclu = !yalnizGuclu }), contentAlignment = Alignment.Center) {
                            Text(if (yalnizGuclu) stringResource(R.string.folio_eslestir_hepsi) else stringResource(R.string.folio_eslestir_gozden, guclu),
                                style = yazi(14.5.sp, 800, if (yalnizGuclu) Renk.Metin else FolioKoyu))
                        }
                        Text("⚖ " + stringResource(R.string.folio_eslestir_liste_baslik).uppercase(java.util.Locale.getDefault()),
                            style = yazi(11.sp, 800, FolioRenk, 1.3.sp), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 6.dp))
                        if (v.muvekkiller.isEmpty()) Text(stringResource(R.string.folio_eslestir_bos), style = yazi(13.sp, 500, Renk.Soluk),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp))
                    } else if (v == null) Text(stringResource(R.string.yukleniyor), style = yazi(13.sp, 500, Renk.Soluk), modifier = Modifier.padding(6.dp))
                    else if (v.eslesmisler.isEmpty()) Text(stringResource(R.string.folio_eslestir_eslesmis_bos), style = yazi(13.sp, 500, Renk.Soluk),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 16.dp))
                }
            }
            if (sekme == 1) {
                val gruplar = v?.eslesmisler.orEmpty().groupBy { it.mid }.toList()
                items(gruplar, key = { "e|" + it.first }) { (_, l) ->
                    EslesmisKarti(l) { ayrilacak = it }
                }
            }
            val gorunen = if (sekme != 0) emptyList() else v?.muvekkiller.orEmpty().filter { !yalnizGuclu || it.second.firstOrNull()?.guc == OneriGucu.GUCLU }
            items(gorunen, key = { it.first.mid }) { (m, oneriler) ->
                val hepsiAcik = m.mid in acikDiger
                val gosterilen = if (yalnizGuclu || hepsiAcik) oneriler.filter { !yalnizGuclu || it.guc == OneriGucu.GUCLU }
                    else if (oneriler.firstOrNull()?.guc == OneriGucu.GUCLU) oneriler.take(1) else oneriler
                MuvekkilKarti(m, gosterilen, digerAdet = if (hepsiAcik || yalnizGuclu) 0 else oneriler.size - gosterilen.size,
                    eslestir = { k -> onay = m to k.kisi },
                    digerleri = { acikDiger = acikDiger + m.mid },
                    ara = { arama = m },
                    yokSay = { FolioEslestirme.yokSay(ctx, m.ad); surum++ })
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    onay?.let { (m, k) ->
        EslestirmeOnayi(m, k, kapat = { onay = null }) { surum++; onay = null }
    }
    arama?.let { m ->
        RehberdeAra(veri?.kisiler.orEmpty(), kapat = { arama = null }) { k -> arama = null; onay = m to k }
    }
    ayrilacak?.let { e ->
        AyirOnayi(e, kapat = { ayrilacak = null }) {
            ayrilacak = null
            kapsam.launch {
                val oldu = withContext(Dispatchers.IO) { FolioEslestirme.ayir(ctx, e.mid, e.numara) }
                android.widget.Toast.makeText(ctx, if (oldu) ctx.getString(R.string.folio_ayir_tamam, e.ad)
                    else ctx.getString(R.string.folio_eslestir_hata), android.widget.Toast.LENGTH_SHORT).show()
                if (oldu) surum++
            }
        }
    }
}

@Composable
private fun Sekmeler(adlar: List<String>, secili: Int, sec: (Int) -> Unit) {
    val sekil = RoundedCornerShape(16.dp)
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(sekil).background(Renk.Kart).border(1.dp, Renk.Cizgi3, sekil).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        adlar.forEachIndexed { i, ad ->
            val on = i == secili
            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) FolioRenk.copy(alpha = 0.18f) else Color.Transparent)
                .basinca(0.96f, { sec(i) }, ad).padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                Text(ad, style = yazi(13.5.sp, 800, if (on) FolioRenk else Renk.Metin2), maxLines = 1)
            }
        }
    }
}

/** Eşleşmiş müvekkil: numaraları, rehberdeki adları ve her numarada "Ayır". */
@Composable
private fun EslesmisKarti(l: List<com.erkan.hat.Eslesmis>, ayir: (com.erkan.hat.Eslesmis) -> Unit) {
    val m = l.first()
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 9.dp).clip(Yuvarlak18).background(Renk.Kart)
        .border(1.dp, Renk.Cizgi3, Yuvarlak18).padding(horizontal = 12.dp, vertical = 11.dp)) {
        Text(m.ad, style = yazi(14.5.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
        l.forEach { e ->
            val rehberde = Telefon.kisiAdi(e.numara)
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Avatar(rehberde ?: e.numara, 32.dp, numara = e.numara)
                Column(Modifier.weight(1f)) {
                    Text(rehberde ?: stringResource(R.string.folio_eslestir_rehberde_yok), style = yazi(13.5.sp, 700,
                        if (rehberde != null) Renk.Metin else Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(numaraBicimi(e.numara), if (e.bekliyor) stringResource(R.string.folio_eslestir_bekliyor) else null)
                        .joinToString(" · "), style = yazi(11.5.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(stringResource(R.string.folio_ayir), style = yazi(12.sp, 800, Renk.KirmiziAcik),
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, Renk.KirmiziAcik.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .basinca(0.95f, { ayir(e) }).padding(horizontal = 11.dp, vertical = 6.dp))
            }
        }
    }
}

/** "Ayır" onayı: numara Folio'daki müvekkil kartından da silinir. */
@Composable
private fun AyirOnayi(e: com.erkan.hat.Eslesmis, kapat: () -> Unit, ayir: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(interactionSource = null, indication = null, onClick = kapat),
        contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).widthIn(max = 440.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Renk.KartOpak)
            .clickable(interactionSource = null, indication = null, onClick = {}).padding(20.dp)) {
            Text(stringResource(R.string.folio_ayir_soru, numaraBicimi(e.numara), e.ad), style = yazi(17.sp, 800, Renk.Metin))
            Text(stringResource(R.string.folio_ayir_aciklama), style = yazi(12.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Yuzey)
                    .basinca(0.97f, kapat), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.vazgec), style = yazi(13.5.sp, 800, Renk.Metin))
                }
                Box(Modifier.weight(1f).heightIn(min = 46.dp).clip(RoundedCornerShape(14.dp)).background(Renk.Kirmizi)
                    .basinca(0.97f, ayir), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.folio_ayir), style = yazi(13.5.sp, 800, Color.White))
                }
            }
        }
    }
}

@Composable
private fun Sayac(sayi: String, ad: String, renk: Color, modifier: Modifier) {
    Column(modifier.clip(Yuvarlak18).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak18).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(sayi, style = yazi(22.sp, 800, renk))
        Text(ad, style = yazi(11.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MuvekkilKarti(m: Eslesmemis, oneriler: List<Oneri>, digerAdet: Int, eslestir: (Oneri) -> Unit, digerleri: () -> Unit,
                          ara: () -> Unit, yokSay: () -> Unit) {
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 9.dp).clip(Yuvarlak18).background(FolioKoyu.copy(alpha = 0.55f))
        .border(1.dp, FolioRenk.copy(alpha = 0.22f), Yuvarlak18).padding(horizontal = 12.dp, vertical = 11.dp)) {
        Text(m.ad, style = yazi(14.5.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(muvekkilAlti(m), style = yazi(11.5.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
        oneriler.forEach { o -> OneriSatiri(o) { eslestir(o) } }
        Row(Modifier.padding(top = 9.dp, start = 2.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (oneriler.isEmpty()) Text(stringResource(R.string.folio_eslestir_benzer_yok), style = yazi(12.sp, 700, Renk.Soluk))
            if (digerAdet > 0) Text(stringResource(R.string.folio_eslestir_diger, digerAdet), style = yazi(12.sp, 700, FolioRenk),
                modifier = Modifier.basinca(0.95f, digerleri))
            Text(stringResource(R.string.folio_eslestir_ara), style = yazi(12.sp, 700, FolioRenk), modifier = Modifier.basinca(0.95f, ara))
            Text(stringResource(R.string.folio_eslestir_yok_say), style = yazi(12.sp, 700, Renk.Soluk), modifier = Modifier.basinca(0.95f, yokSay))
        }
    }
}

@Composable
private fun muvekkilAlti(m: Eslesmemis): String {
    val l = mutableListOf<String>()
    if (m.kurum) l += stringResource(R.string.folio_eslestir_kurum)
    l += stringResource(R.string.folio_dosya_sayisi, m.dosya)
    if (m.acik > 0) l += stringResource(R.string.folio_eslestir_acik, m.acik)
    if (m.durusmaMs > 0) l += stringResource(R.string.folio_eslestir_durusma,
        java.text.SimpleDateFormat("d MMMM", java.util.Locale.getDefault()).format(java.util.Date(m.durusmaMs)))
    return l.joinToString(" · ")
}

@Composable
private fun OneriSatiri(o: Oneri, eslestir: () -> Unit) {
    val guclu = o.guc == OneriGucu.GUCLU
    Row(Modifier.padding(top = 9.dp).fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(FolioKoyu)
        .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Avatar(o.kisi.ad, 34.dp, numara = o.kisi.numaralar.firstOrNull()?.numara)
        Column(Modifier.weight(1f)) {
            Text(o.kisi.ad, style = yazi(13.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 2.dp)) {
                val r = if (guclu) GucluRenk else ZayifRenk
                Text(stringResource(if (guclu) R.string.folio_eslestir_rozet_guclu else R.string.folio_eslestir_rozet_ad),
                    style = yazi(9.5.sp, 800, r, 0.5.sp), modifier = Modifier.clip(RoundedCornerShape(6.dp))
                        .background(r.copy(alpha = 0.15f)).padding(horizontal = 6.dp, vertical = 1.dp))
                Text(listOfNotNull(o.kisi.numaralar.firstOrNull()?.let { numaraBicimi(it.numara) },
                    if (o.arama > 0) stringResource(R.string.folio_eslestir_arandi, o.arama) else null).joinToString(" · "),
                    style = yazi(11.sp, 500, Renk.Soluk), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text(stringResource(R.string.folio_eslestir_dugme), style = yazi(12.sp, 800, if (guclu) FolioKoyu else FolioRenk),
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (guclu) FolioRenk else Color.Transparent)
                .border(1.dp, if (guclu) FolioRenk else FolioRenk.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .basinca(0.95f, eslestir).padding(horizontal = 11.dp, vertical = 6.dp))
    }
}

/** Telefon türünün adı (Cep, İş…). */
@Composable
private fun turAdi(k: Kisi): String {
    val ctx = LocalContext.current
    return if (k.tur == 0) stringResource(R.string.mobil)
    else android.provider.ContactsContract.CommonDataKinds.Phone.getTypeLabel(ctx.resources, k.tur, "").toString()
}

/** Eşleştir'e basınca (mockup 79, 2): hangi numara(lar) Folio'ya yazılsın. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun EslestirmeOnayi(m: Eslesmemis, k: RehberKisisi, kapat: () -> Unit, tamam: () -> Unit) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var secili by remember(k) { mutableStateOf(setOf(numaraAnahtari(k.numaralar.firstOrNull()?.numara.orEmpty()))) }
    var yaziliyor by remember { mutableStateOf(false) }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = kapat,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Text(stringResource(R.string.folio_eslestir_soru, k.ad, m.ad), style = yazi(19.sp, 800, Renk.Metin))
            Text(stringResource(R.string.folio_eslestir_aciklama), style = yazi(12.5.sp, 500, Renk.Soluk),
                modifier = Modifier.padding(top = 6.dp))
            Text(stringResource(R.string.folio_eslestir_yazilacak).uppercase(java.util.Locale.getDefault()),
                style = yazi(11.sp, 800, Renk.Nane, 1.3.sp), modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp))
            Column(Modifier.fillMaxWidth().clip(Yuvarlak18).background(Renk.Yuzey).border(1.dp, Renk.Cizgi3, Yuvarlak18)) {
                k.numaralar.forEachIndexed { i, n ->
                    val a = numaraAnahtari(n.numara)
                    val on = a in secili
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi3))
                    Row(Modifier.fillMaxWidth().basinca(0.98f, {
                        secili = if (on) secili - a else if (secili.size < 2) secili + a else secili
                    }).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (on) Renk.Nane else Color.Transparent)
                            .border(2.dp, if (on) Renk.Nane else Renk.Cizgi2, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                            if (on) Ikon(Simge.TAMAM, Renk.NaneKoyu, 13.dp, kalinlik = 3f)
                        }
                        Column {
                            Text(numaraBicimi(n.numara), style = yazi(15.sp, 700, Renk.Metin))
                            Text(turAdi(n), style = yazi(11.5.sp, 500, Renk.Soluk))
                        }
                    }
                }
            }
            Text(stringResource(R.string.folio_eslestir_ad_kalir, k.ad), style = yazi(11.5.sp, 500, Renk.Soluk),
                modifier = Modifier.padding(top = 10.dp, start = 4.dp))
            Box(Modifier.padding(top = 14.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .background(if (secili.isEmpty() || yaziliyor) Renk.Yuzey2 else FolioRenk)
                .basinca(0.97f, {
                    if (secili.isEmpty() || yaziliyor) return@basinca
                    yaziliyor = true
                    val numaralar = k.numaralar.filter { numaraAnahtari(it.numara) in secili }.map { it.numara }
                    kapsam.launch {
                        val oldu = withContext(Dispatchers.IO) { numaralar.all { FolioEslestirme.numaraYaz(ctx, m.mid, it) } }
                        yaziliyor = false
                        android.widget.Toast.makeText(ctx, if (oldu) ctx.getString(R.string.folio_eslestir_tamam, m.ad)
                            else ctx.getString(R.string.folio_eslestir_hata), android.widget.Toast.LENGTH_SHORT).show()
                        if (oldu) tamam()
                    }
                }), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.folio_eslestir_dugme), style = yazi(15.sp, 800, if (secili.isEmpty()) Renk.Soluk else FolioKoyu))
            }
            Box(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .background(Renk.Yuzey).border(1.dp, Renk.Cizgi2, RoundedCornerShape(24.dp))
                .basinca(0.97f, kapat), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.vazgec), style = yazi(15.sp, 800, Renk.Metin))
            }
        }
    }
}

/** "Rehberde ara": öneri tutmayınca kişiyi elle seçmek için. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun RehberdeAra(kisiler: List<RehberKisisi>, kapat: () -> Unit, sec: (RehberKisisi) -> Unit) {
    var sorgu by remember { mutableStateOf("") }
    val bulunan = remember(sorgu, kisiler) {
        val s = FolioEslestirme.katla(sorgu)
        if (s.isBlank()) emptyList() else kisiler.filter { k ->
            FolioEslestirme.katla(k.ad).contains(s) || k.numaralar.any { numaraAnahtari(it.numara).contains(s.filter(Char::isDigit).ifEmpty { "-" }) }
        }.sortedBy { it.ad }.take(40)
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = kapat,
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey).border(1.dp, Renk.Cizgi2, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Ikon(Simge.ARA, Renk.Soluk, 18.dp)
                Box(Modifier.weight(1f).padding(start = 10.dp)) {
                    if (sorgu.isEmpty()) Text(stringResource(R.string.folio_eslestir_ara_ipucu), style = yazi(15.sp, 500, Renk.Soluk))
                    BasicTextField(sorgu, { sorgu = it }, singleLine = true, textStyle = yazi(15.sp, 500, Renk.Metin),
                        cursorBrush = SolidColor(Renk.Nane), modifier = Modifier.fillMaxWidth())
                }
            }
            LazyColumn(Modifier.padding(top = 8.dp).heightIn(max = 420.dp)) {
                items(bulunan, key = { it.kisiId }) { k ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).basinca(0.98f, { sec(k) }, k.ad)
                        .padding(horizontal = 6.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Avatar(k.ad, 36.dp, numara = k.numaralar.firstOrNull()?.numara)
                        Column(Modifier.weight(1f)) {
                            Text(k.ad, style = yazi(14.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(k.numaralar.joinToString(" · ") { numaraBicimi(it.numara) }, style = yazi(11.5.sp, 500, Renk.Soluk),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Kişi sayfasındaki ipucu (mockup 79, 3): kişiye güçlü önerisi olan tek bir numarasız müvekkil varsa "AYLA TAŞ mı?".
 * "Hayır" bir daha sormaz; "Evet" tek numarada hemen yazar, birden çok numarada hangisi diye sorar.
 */
@Composable
internal fun FolioIpucu(kisiId: Long, ornek: Pair<Eslesmemis, RehberKisisi>? = null) {
    if ((kisiId <= 0 || !FolioAyar.kartGoster) && ornek == null) return
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var surum by remember { mutableIntStateOf(0) }
    val bulunan by produceState(ornek, kisiId, surum) {
        if (ornek == null) value = withContext(Dispatchers.IO) {
            runCatching {
                val hepsi = FolioEslestirme.kisilereTopla(Telefon.rehber.value)
                val k = hepsi.firstOrNull { it.kisiId == kisiId } ?: return@runCatching null
                if (FolioEslestirme.eslesmisNumaralar(ctx, listOf(k)).isNotEmpty()) return@runCatching null
                FolioEslestirme.kisiIcin(ctx, k, hepsi)?.let { it to k }
            }.getOrNull()
        }
    }
    val (m, k) = bulunan ?: return
    var onay by remember { mutableStateOf(false) }
    Column(Modifier.padding(top = 16.dp, start = 18.dp, end = 18.dp).fillMaxWidth().clip(Yuvarlak22)
        .background(FolioKoyu.copy(alpha = 0.55f)).border(1.dp, FolioRenk.copy(alpha = 0.3f), Yuvarlak22)
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("⚖ " + stringResource(R.string.folio_ipucu_baslik).uppercase(java.util.Locale.getDefault()),
            style = yazi(10.5.sp, 800, FolioRenk, 1.3.sp))
        Text(stringResource(R.string.folio_ipucu_soru, m.ad), style = yazi(15.sp, 800, Renk.Metin), modifier = Modifier.padding(top = 6.dp))
        Text(muvekkilAlti(m), style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.padding(top = 11.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(FolioRenk)
                .basinca(0.97f, {
                    if (k.numaralar.size > 1) { onay = true; return@basinca }
                    val n = k.numaralar.firstOrNull()?.numara ?: return@basinca
                    kapsam.launch {
                        val oldu = withContext(Dispatchers.IO) { FolioEslestirme.numaraYaz(ctx, m.mid, n) }
                        android.widget.Toast.makeText(ctx, if (oldu) ctx.getString(R.string.folio_eslestir_tamam, m.ad)
                            else ctx.getString(R.string.folio_eslestir_hata), android.widget.Toast.LENGTH_SHORT).show()
                        if (oldu) surum++
                    }
                }), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.folio_ipucu_evet), style = yazi(13.sp, 800, FolioKoyu))
            }
            Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, FolioRenk.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                .basinca(0.97f, { FolioEslestirme.reddet(ctx, m.ad, k.kisiId); surum++ }), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.folio_ipucu_hayir), style = yazi(13.sp, 800, FolioRenk))
            }
        }
    }
    if (onay) EslestirmeOnayi(m, k, kapat = { onay = false }) { onay = false; surum++ }
}
