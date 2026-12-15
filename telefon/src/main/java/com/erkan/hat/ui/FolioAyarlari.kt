package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.FolioAyrinti
import com.erkan.hat.FolioKarti
import com.erkan.hat.R
import kotlin.math.roundToInt

private val FolioAdetleri = listOf(0, 1, 3, 5, -1)
private val FolioGunleri = listOf(0, 7, 15, 30)

@Composable
private fun adetAdi(n: Int) = when (n) { 0 -> stringResource(R.string.folio_yok); -1 -> stringResource(R.string.folio_hepsi); else -> n.toString() }

@Composable
private fun gunAdi(n: Int) = if (n == 0) stringResource(R.string.folio_yok) else stringResource(R.string.folio_n_gun, n)

@Composable
private fun sekmeAdi(s: FolioSekme) = stringResource(when (s) {
    FolioSekme.DOSYALAR -> R.string.folio_dosyalar
    FolioSekme.TAKVIM -> R.string.folio_takvim
    FolioSekme.HESAP -> R.string.folio_hesap
    FolioSekme.NOTLAR -> R.string.folio_notlar
})

@Composable
private fun FBaslik(t: String) = Text(t.uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
    style = yazi(11.5.sp, 800, Renk.Nane, 1.3.sp), modifier = Modifier.padding(top = 20.dp, bottom = 8.dp, start = 6.dp))

@Composable
private fun FGrup(icerik: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, Renk.Cizgi3, Yuvarlak22)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { icerik() }
    }
}

/** Başlık, açıklama ve yan yana seçenekler (52c'deki gibi). */
@Composable
private fun FSecim(baslik: String, aciklama: String?, secenekler: List<String>, secili: Int, sec: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(baslik, style = yazi(14.sp, 700, Renk.Metin))
        if (aciklama != null) Text(aciklama, style = yazi(12.sp, 500, Renk.Soluk))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Renk.Yuzey)
            .border(1.dp, Renk.Cizgi2, RoundedCornerShape(13.dp)).padding(3.dp)) {
            secenekler.forEachIndexed { i, ad ->
                val on = i == secili
                Box(Modifier.weight(1f).heightIn(min = 36.dp).clip(RoundedCornerShape(10.dp))
                    .background(if (on) Renk.Nane.copy(alpha = 0.16f) else Color.Transparent)
                    .basinca(0.97f, { sec(i) }, ad).padding(horizontal = 2.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center) {
                    Text(ad, style = yazi(12.sp, 800, if (on) Renk.Nane else Renk.Metin2), textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

/** Sekmelerin sırası (tutamaçtan sürükleyerek) ve gizlenmesi. */
@Composable
private fun SekmeSiralama() {
    var sira by remember { mutableStateOf(FolioAyar.sekmeSirasi) }
    val gizli = FolioAyar.gizliSekmeler
    val satirBoyu = with(LocalDensity.current) { 48.dp.toPx() }
    var surukle by remember { mutableStateOf<FolioSekme?>(null) }
    var kayma by remember { mutableFloatStateOf(0f) }
    Column {
        sira.forEach { s ->
            val buSatir = surukle == s
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .offset { IntOffset(0, if (buSatir) kayma.roundToInt() else 0) }
                .background(if (buSatir) Renk.Yuzey2 else Color.Transparent),
                verticalAlignment = Alignment.CenterVertically) {
                Text("⋮⋮", style = yazi(16.sp, 800, Renk.Soluk), modifier = Modifier.padding(end = 12.dp)
                    .pointerInput(s) {
                        detectVerticalDragGestures(
                            onDragStart = { surukle = s; kayma = 0f },
                            onDragEnd = { surukle = null; kayma = 0f; FolioAyar.sekmeSirasi = sira },
                            onDragCancel = { surukle = null; kayma = 0f },
                        ) { _, dy ->
                            kayma += dy
                            val i = sira.indexOf(s)
                            if (kayma > satirBoyu / 2 && i < sira.lastIndex) {
                                sira = sira.toMutableList().also { it.add(i + 1, it.removeAt(i)) }; kayma -= satirBoyu
                            } else if (kayma < -satirBoyu / 2 && i > 0) {
                                sira = sira.toMutableList().also { it.add(i - 1, it.removeAt(i)) }; kayma += satirBoyu
                            }
                        }
                    })
                Box(Modifier.weight(1f)) {
                    Anahtar(sekmeAdi(s), null, s !in gizli) { acik ->
                        FolioAyar.gizliSekmeler = if (acik) gizli - s else gizli + s
                    }
                }
            }
        }
    }
}

/** Ayarlar › Folio (genel, 52c sol alt). */
@Composable
internal fun folioAyarBloklari(): List<@Composable () -> Unit> = listOf(
    {
        Text(stringResource(R.string.folio_ayar_aciklama), style = yazi(12.5.sp, 500, Renk.Soluk),
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 12.dp))
        val ctx = LocalContext.current
        val var_ = remember { com.erkan.hat.FolioBaglantisi.yuklu(ctx) }
        if (!var_) Text(stringResource(R.string.folio_ayar_yok), style = yazi(12.5.sp, 600, Renk.Sari),
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp))
        if (var_) {
            FBaslik(stringResource(R.string.folio_eslestir_baslik))
            Row(Modifier.fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart).border(1.dp, FolioRenk.copy(alpha = 0.3f), Yuvarlak22)
                .basinca(0.98f, { com.erkan.hat.MainActivity.folioEslestirme.value = true }, stringResource(R.string.folio_eslestir_satir))
                .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(FolioRenk.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    Text("⚖", style = yazi(15.sp, 700, FolioRenk))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.folio_eslestir_satir), style = yazi(14.5.sp, 700, Renk.Metin))
                    Text(stringResource(R.string.folio_eslestir_satir_alt), style = yazi(12.sp, 500, Renk.Soluk))
                }
                Ikon(Simge.SAG_OK, Renk.Soluk, 16.dp)
            }
        }
        FBaslik(stringResource(R.string.folio_gelen_aramada))
        FGrup {
            Anahtar(stringResource(R.string.folio_kart_goster), stringResource(R.string.folio_kart_goster_alt), FolioAyar.kartGoster) { FolioAyar.kartGoster = it }
            Anahtar(stringResource(R.string.folio_dosya_sayilari), stringResource(R.string.folio_dosya_sayilari_alt), FolioAyar.sayilar) { FolioAyar.sayilar = it }
            FSecim(stringResource(R.string.folio_durusmalar), stringResource(R.string.folio_ayar_durusma_alt),
                FolioAdetleri.map { adetAdi(it) }, FolioAdetleri.indexOf(FolioAyar.durusmaAdet).coerceAtLeast(0)) { FolioAyar.durusmaAdet = FolioAdetleri[it] }
            FSecim(stringResource(R.string.folio_isler), stringResource(R.string.folio_ayar_is_alt),
                FolioAdetleri.map { adetAdi(it) }, FolioAdetleri.indexOf(FolioAyar.isAdet).coerceAtLeast(0)) { FolioAyar.isAdet = FolioAdetleri[it] }
            FSecim(stringResource(R.string.folio_sureler), stringResource(R.string.folio_ayar_sure_alt),
                FolioGunleri.map { gunAdi(it) }, FolioGunleri.indexOf(FolioAyar.sureGun).coerceAtLeast(0)) { FolioAyar.sureGun = FolioGunleri[it] }
            Anahtar(stringResource(R.string.folio_ayar_ucret), stringResource(R.string.folio_ayar_ucret_alt), FolioAyar.ucret) { FolioAyar.ucret = it }
            Anahtar(stringResource(R.string.folio_ayar_son_not), stringResource(R.string.folio_ayar_son_not_alt), FolioAyar.sonNot) { FolioAyar.sonNot = it }
        }
    },
    {
        FBaslik(stringResource(R.string.folio_gorusmede))
        FGrup {
            FSecim(stringResource(R.string.folio_acilis_sekme), null, FolioSekme.entries.map { sekmeAdi(it) }, FolioAyar.acilisSekme) { FolioAyar.acilisSekme = it }
            FSecim(stringResource(R.string.folio_dosya_listesi), stringResource(R.string.folio_dosya_listesi_alt),
                listOf(stringResource(R.string.folio_suz_acik), stringResource(R.string.folio_suz_tumu), stringResource(R.string.folio_sira_yakin)),
                FolioAyar.dosyaSirasi) { FolioAyar.dosyaSirasi = it }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.folio_sekmeler), style = yazi(14.sp, 700, Renk.Metin))
                Text(stringResource(R.string.folio_sekmeler_alt), style = yazi(12.sp, 500, Renk.Soluk))
                SekmeSiralama()
            }
        }
        FBaslik(stringResource(R.string.folio_kilit_ekrani))
        FGrup {
            FSecim(stringResource(R.string.folio_kilitliyken), null, listOf(stringResource(R.string.folio_k_hic),
                stringResource(R.string.folio_k_muvekkil), stringResource(R.string.folio_k_durusma)), FolioAyar.kilit) { FolioAyar.kilit = it }
        }
    },
)

/**
 * Kişi sayfasında "Folio görünümü" satırı (52c sağ): yalnız kişi Folio'da müvekkilse çıkar. Dokununca alttan açılan
 * sayfada bu kişi için genel ayar / özel / gösterme, özel ayarlar ve gösterilecek dosyalar.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun FolioKisiBolumu(numaralar: List<String>, ornek: Pair<FolioKarti, FolioAyrinti>? = null, acikOrnek: Boolean = false) {
    val ctx = LocalContext.current
    val bulunan by produceState(ornek, numaralar) {
        if (ornek == null && FolioAyar.kartGoster && numaralar.isNotEmpty())
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { com.erkan.hat.FolioBaglantisi.kisidenBul(ctx, numaralar) }.getOrNull()
            }
    }
    val (kart, ayrinti) = bulunan ?: return
    var acik by remember { mutableStateOf(acikOrnek) }
    val kisi = FolioAyar.kisi(kart.mid)
    Row(Modifier.padding(top = 14.dp, start = 18.dp, end = 18.dp).fillMaxWidth().clip(Yuvarlak22).background(Renk.Kart)
        .border(1.dp, if (kisi.mod != FolioKisiModu.GENEL) FolioRenk.copy(alpha = 0.4f) else Renk.Cizgi3, Yuvarlak22)
        .basinca(0.98f, { acik = true }, stringResource(R.string.folio_gorunumu)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(FolioRenk.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text("⚖", style = yazi(15.sp, 700, FolioRenk))
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.folio_gorunumu), style = yazi(14.5.sp, 700, Renk.Metin))
            Text(listOf(stringResource(R.string.folio_dosya_sayisi, kart.dosya), stringResource(when (kisi.mod) {
                FolioKisiModu.GENEL -> R.string.folio_m_genel
                FolioKisiModu.OZEL -> R.string.folio_m_ozel
                FolioKisiModu.GOSTERME -> R.string.folio_m_gosterme
            })).joinToString(" · "), style = yazi(12.5.sp, 600, if (kisi.mod != FolioKisiModu.GENEL) FolioRenk else Renk.Soluk), maxLines = 1)
        }
        Ikon(Simge.SAG_OK, Renk.Soluk, 16.dp)
    }
    if (acik) androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = { acik = false },
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Renk.KartOpak, contentColor = Renk.Metin,
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            FolioKisiAyarlari(kart, ayrinti)
        }
    }
}

/** Kişiye özel Folio görünümünün içeriği. */
@Composable
internal fun FolioKisiAyarlari(kart: FolioKarti, ayrinti: FolioAyrinti) {
    var k by remember(kart.mid) { mutableStateOf(FolioAyar.kisi(kart.mid)) }
    fun yaz(y: FolioKisi) { k = y; FolioAyar.kisiYaz(kart.mid, y) }
    LaunchedEffect(kart.mid) { k = FolioAyar.kisi(kart.mid) }
    Text(stringResource(R.string.folio_gorunumu), style = yazi(18.sp, 800, Renk.Metin))
    Text(kart.ad + " · " + stringResource(R.string.folio_gorunumu_alt), style = yazi(13.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 2.dp))
    FBaslik(stringResource(R.string.folio_bu_kiside))
    FGrup {
        FSecim(stringResource(R.string.folio_bu_kiside), stringResource(R.string.folio_gosterme_aciklama),
            listOf(stringResource(R.string.folio_m_genel), stringResource(R.string.folio_m_ozel), stringResource(R.string.folio_m_gosterme)),
            k.mod.ordinal) { yaz(k.copy(mod = FolioKisiModu.entries[it])) }
    }
    if (k.mod != FolioKisiModu.OZEL) return
    val genel = stringResource(R.string.folio_genel_deger, "%s")
    fun genelDe(s: String) = genel.replace("%s", s)
    val acikYazi = stringResource(R.string.folio_acik)
    val kapaliYazi = stringResource(R.string.folio_kapali)
    FBaslik(stringResource(R.string.folio_gelen_ozel))
    FGrup {
        FSecim(stringResource(R.string.folio_durusmalar), genelDe(adetAdi(FolioAyar.durusmaAdet)), FolioAdetleri.map { adetAdi(it) },
            FolioAdetleri.indexOf(k.durusmaAdet ?: FolioAyar.durusmaAdet).coerceAtLeast(0)) { yaz(k.copy(durusmaAdet = FolioAdetleri[it])) }
        FSecim(stringResource(R.string.folio_isler), genelDe(adetAdi(FolioAyar.isAdet)), FolioAdetleri.map { adetAdi(it) },
            FolioAdetleri.indexOf(k.isAdet ?: FolioAyar.isAdet).coerceAtLeast(0)) { yaz(k.copy(isAdet = FolioAdetleri[it])) }
        FSecim(stringResource(R.string.folio_sureler), genelDe(gunAdi(FolioAyar.sureGun)), FolioGunleri.map { gunAdi(it) },
            FolioGunleri.indexOf(k.sureGun ?: FolioAyar.sureGun).coerceAtLeast(0)) { yaz(k.copy(sureGun = FolioGunleri[it])) }
        Anahtar(stringResource(R.string.folio_ayar_ucret), genelDe(if (FolioAyar.ucret) acikYazi else kapaliYazi) + " · " +
            stringResource(R.string.folio_ayar_ucret_alt), k.ucret ?: FolioAyar.ucret) { yaz(k.copy(ucret = it)) }
        Anahtar(stringResource(R.string.folio_ayar_son_not), genelDe(if (FolioAyar.sonNot) acikYazi else kapaliYazi),
            k.sonNot ?: FolioAyar.sonNot) { yaz(k.copy(sonNot = it)) }
    }
    FBaslik(stringResource(R.string.folio_dosyalar))
    FGrup {
        FSecim(stringResource(R.string.folio_gosterilecek), null, listOf(stringResource(R.string.folio_hepsi), stringResource(R.string.folio_secilenler)),
            if (k.dosyalar == null) 0 else 1) { yaz(k.copy(dosyalar = if (it == 0) null else (k.dosyalar ?: ayrinti.dosyalar.map { d -> d.key }.toSet()))) }
        k.dosyalar?.let { secili ->
            ayrinti.dosyalar.forEach { d ->
                val on = d.key in secili
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .basinca(0.98f, { yaz(k.copy(dosyalar = if (on) secili - d.key else secili + d.key)) }).padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)).background(if (on) Renk.Nane else Color.Transparent)
                        .border(2.dp, if (on) Renk.Nane else Renk.Cizgi2, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                        if (on) Text("✓", style = yazi(13.sp, 900, Renk.NaneKoyu))
                    }
                    Text(d.no + (if (d.birim.isNotBlank()) " · " + d.birim else ""), style = yazi(13.5.sp, 650, if (on) Renk.Metin else Renk.Soluk),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    FBaslik(stringResource(R.string.folio_gorusmede))
    FGrup {
        FSecim(stringResource(R.string.folio_acilis_sekme), genelDe(sekmeAdi(FolioSekme.entries[FolioAyar.acilisSekme.coerceIn(0, 3)])),
            listOf(stringResource(R.string.folio_m_genel)) + FolioSekme.entries.map { sekmeAdi(it) },
            (k.acilisSekme?.plus(1)) ?: 0) { yaz(k.copy(acilisSekme = if (it == 0) null else it - 1)) }
    }
    Text(stringResource(R.string.folio_kisi_not), style = yazi(12.sp, 500, Renk.Soluk), modifier = Modifier.padding(top = 12.dp, start = 6.dp))
}
