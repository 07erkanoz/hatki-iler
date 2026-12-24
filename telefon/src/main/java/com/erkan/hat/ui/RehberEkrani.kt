package com.erkan.hat.ui

import androidx.compose.foundation.combinedClickable

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.preferredFrameRate
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.erkan.hat.Kisi
import com.erkan.hat.R
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale

private val TR = Locale.forLanguageTag("tr")

/** Rehberde baş harf: Türkçe büyük harf; harf değilse "#". */
fun basHarf(ad: String): String {
    val c = ad.trimStart().firstOrNull() ?: return "#"
    return if (c.isLetter()) c.toString().uppercase(TR) else "#"
}

/** Samsung rehberi: Türkçe sıralı, baş harfe göre bölümlü, yan harf diziniyle hızlı kayan liste. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RehberEkrani(rehber: List<Kisi>, kisiAc: (String) -> Unit, ara: (String) -> Unit,
    /** Fold iç ekranda sağda açık olan kişi; listede vurgulanır. */
    seciliNumara: String? = null) {
    val gorunum = Gorunum.liste(ListeTuru.REHBER)
    var sorgu by rememberSaveable { mutableStateOf("") }
    val tumSirali = remember(rehber) {
        val k = Collator.getInstance(TR).apply { strength = Collator.PRIMARY }
        rehber.sortedWith { a, b -> k.compare(a.ad, b.ad) }
    }
    // Aynı kişinin birden çok numarası tek satır; ilk numara açılır. Aramada bütün numaralarına bakılır.
    val siralı = remember(tumSirali) { tumSirali.distinctBy { com.erkan.hat.AkilliArama.satirAnahtari(it) } }
    val ekler by com.erkan.hat.Telefon.kisiEkleri.collectAsStateWithLifecycle()
    val araniyor = sorgu.isNotBlank()
    // Akıllı arama: en iyi eşleşen ve en çok aranan kişi öne, harf başlıkları olmadan tek liste.
    val sikliklar = remember(rehber) { com.erkan.hat.AkilliArama.sikliklar(rehber, com.erkan.hat.Telefon.gecmis.value) }
    val suzulmus = remember(siralı, sorgu, sikliklar, ekler) {
        if (!araniyor) siralı else com.erkan.hat.AkilliArama.kisileriSirala(sorgu, tumSirali, sikliklar, ekler) }
    val gruplar = remember(suzulmus) {
        if (araniyor) (if (suzulmus.isEmpty()) emptyMap() else mapOf("" to suzulmus)) else suzulmus.groupBy { basHarf(it.ad) } }
    // Her harfin listedeki satır sırası (harf dizininden atlamak için).
    val baslar = remember(gruplar) {
        var i = 1 // 0: üst bilgi
        gruplar.map { (h, l) -> (h to i).also { i += l.size + 1 } }
    }
    val liste = rememberLazyListState()
    val kapsam = rememberCoroutineScope()

    val (baslikSolma, kucukBaslik) = liste.baslikDurumu()
    val aktifHarf by remember(baslar) { androidx.compose.runtime.derivedStateOf {
        baslar.lastOrNull { it.second <= liste.firstVisibleItemIndex }?.first
    } }
    val cubukBoyu = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 54.dp
    Box(Modifier.fillMaxSize().background(Renk.Sayfa)) {
        LazyColumn(state = liste, modifier = Modifier.fillMaxSize().then(
            if (liste.isScrollInProgress) Modifier.preferredFrameRate(FrameRateCategory.High) else Modifier
        ), contentPadding = PaddingValues(bottom = AltBosluk + 70.dp)) {
            item {
                Column {
                    BuyukBaslik(stringResource(R.string.rehber), solma = baslikSolma, ozet = {
                        Text(stringResource(R.string.kisi_sayisi, siralı.size), style = yazi(14.sp, 600, Renk.Soluk))
                    })
                    Column(Modifier.padding(start = 16.dp, end = 22.dp)) {
                        AramaKutusu(sorgu, { sorgu = it }, Modifier.padding(top = 4.dp, start = 6.dp, end = 0.dp).yuksel(60))
                        if (rehber.isEmpty()) Text(stringResource(R.string.rehber_bos), style = yazi(14.sp, 500, Renk.Soluk),
                            modifier = Modifier.padding(top = 30.dp, start = 6.dp))
                        else if (araniyor && suzulmus.isEmpty()) Text(stringResource(R.string.rehber_sonuc_yok),
                            style = yazi(14.sp, 600, Renk.Soluk2), modifier = Modifier.padding(top = 30.dp, start = 6.dp))
                    }
                }
            }
            gruplar.forEach { (harf, kisiler) ->
                if (harf.isNotEmpty()) stickyHeader(key = "h$harf") {
                    // Üste yapışan harf, küçük başlık çubuğunun altında kalmasın diye çubuk kadar aşağıdan başlar.
                    val yapisik = kucukBaslik && harf == aktifHarf
                    Text(harf, style = yazi(13.sp, 800, Renk.Nane, 1.sp),
                        // Listede yerindeyken zemini yok (koyu şerit görünmesin); yalnız üste yapışınca çubuğun zeminini alır.
                        modifier = Modifier.fillMaxWidth().then(if (yapisik) Modifier.cubukZemini() else Modifier)
                            .padding(start = 26.dp, top = if (yapisik) cubukBoyu + 10.dp else 14.dp, bottom = 6.dp))
                }
                items(kisiler, key = { "k${it.kisiId}-${it.numara}" }) { k ->
                    RehberSatiri(k, gorunum, { kisiAc(k.numara) }, { ara(k.numara) },
                        secili = seciliNumara != null && com.erkan.hat.ayniNumara(k.numara, seciliNumara),
                        ek = if (araniyor) ekler[k.kisiId] else null)
                }
            }
        }

        // Sağdaki harf dizini: dokununca ya da sürükleyince o harfe atlar.
        KucukBaslik(kucukBaslik, stringResource(R.string.rehber), Modifier.align(Alignment.TopCenter))
        if (sorgu.isBlank() && baslar.size > 4) {
            val dokunma = LocalHapticFeedback.current
            var yukseklik by remember { mutableStateOf(1) }
            var son by remember { mutableStateOf("") }
            fun git(y: Float) {
                val i = (y / yukseklik * baslar.size).toInt().coerceIn(0, baslar.size - 1)
                val (h, sira) = baslar[i]
                if (h != son) {
                    son = h
                    dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    kapsam.launch { liste.scrollToItem(sira) }
                }
            }
            Column(
                Modifier.align(Alignment.CenterEnd).padding(end = 4.dp, bottom = 90.dp).width(24.dp).fillMaxHeight(0.6f)
                    .onSizeChanged { yukseklik = it.height.coerceAtLeast(1) }
                    .pointerInput(baslar) { detectTapGestures { git(it.y) } }
                    .pointerInput(baslar) { detectVerticalDragGestures(onDragEnd = { son = "" }) { c, _ -> git(c.position.y) } },
                verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                baslar.forEach { (h, _) -> Text(h, style = yazi(10.sp, 800, Renk.Soluk)) }
            }
        }


        // Yeni kişi: altta, başparmakla erişilir. Google Kişiler açılır, hesap orada seçilir.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        Row(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 92.dp + LocalAltEk.current).height(46.dp)
                .clip(RoundedCornerShape(25.dp)).background(Renk.Nane)
                .basinca(0.94f, { com.erkan.hat.Kisiler.yeni(ctx, if (sorgu.any { it.isDigit() } && sorgu.none { it.isLetter() }) sorgu else "") })
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Ikon(Simge.KISI_EKLE, Renk.NaneKoyu, 20.dp, kalinlik = 2.4f)
            Text(stringResource(R.string.yeni_kisi), style = yazi(15.sp, 800, Renk.NaneKoyu))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RehberSatiri(k: Kisi, gorunum: ListeGorunumu, ac: () -> Unit, ara: () -> Unit, secili: Boolean = false, ek: String? = null) {
    // Uzun basınca: Ara, WhatsApp'tan mesaj, numarayı kopyala, paylaş.
    var menu by remember { mutableStateOf(false) }
    val dokunma = LocalHapticFeedback.current
    Box {
    Row(
        Modifier.fillMaxWidth().then(if (secili) Modifier.background(Renk.Nane.copy(alpha = 0.10f)) else Modifier)
            .combinedClickable(onClick = ac, onLongClick = { dokunma.performHapticFeedback(HapticFeedbackType.LongPress); menu = true })
            .heightIn(min = 48.dp)
            .padding(start = 22.dp, end = 34.dp, top = gorunum.dikeyBosluk, bottom = gorunum.dikeyBosluk),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Avatar(k.ad, gorunum.avatarBoyutu, numara = k.numara)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(k.ad, style = gorunum.adStili(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOfNotNull(numaraBicimi(k.numara), ek).joinToString(" · "), style = gorunum.ayrintiStili(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.size(48.dp).basinca(0.9f, ara, stringResource(R.string.ara)),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Renk.Yuzey2), contentAlignment = Alignment.Center) {
                Ikon(Simge.TELEFON, Renk.Nane, 17.dp, dolu = true)
            }
        }
    }
    androidx.compose.material3.DropdownMenu(menu, { menu = false }, containerColor = Renk.Yuzey2,
        offset = androidx.compose.ui.unit.DpOffset(72.dp, 0.dp)) {
        androidx.compose.material3.DropdownMenuItem(
            text = { Text(stringResource(R.string.ara), style = yazi(15.sp, 600)) },
            leadingIcon = { Ikon(Simge.TELEFON, Renk.Nane, 18.dp, dolu = true) },
            onClick = { menu = false; ara() })
        NumaraMenuOgeleri(k.numara) { menu = false }
        androidx.compose.material3.DropdownMenuItem(
            text = { Text(stringResource(R.string.kisiyi_ac), style = yazi(15.sp, 600)) },
            leadingIcon = { Ikon(Simge.KISI, Renk.Metin, 18.dp, kalinlik = 2.2f) },
            onClick = { menu = false; ac() })
    }
    }
}
