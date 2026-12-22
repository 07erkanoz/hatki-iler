package com.erkan.hat.ui

import androidx.compose.runtime.collectAsState
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.clickable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kisi
import com.erkan.hat.TusSesi
import com.erkan.hat.arananNumarayiHazirla
import com.erkan.hat.R

private val harfler = mapOf('2' to "ABC", '3' to "DEF", '4' to "GHI", '5' to "JKL", '6' to "MNO",
    '7' to "PQRS", '8' to "TUV", '9' to "WXYZ", '0' to "+")

private val t9Harf: Map<Char, Char> = buildMap { harfler.forEach { (d, l) -> if (d != '0') l.lowercase().forEach { put(it, d) } } }

/** Adın her sözcüğünün (ve bütününün) tuş karşılığı; Türkçe harfler sade() ile Latin'e iner. */
private fun t9(ad: String): List<String> {
    val kelimeler = com.erkan.hat.AkilliArama.hazirla(ad).kelimeler.map { w -> w.mapNotNull { t9Harf[it] ?: it.takeIf { c -> c.isDigit() } }.joinToString("") }
    return kelimeler + kelimeler.joinToString("")
}

/** 0500 000 00 00 biçimi. */
fun numaraBicimi(ham: String): String {
    val d = ham.filter { !it.isWhitespace() }
    if (d.startsWith("+") || d.any { it == '*' || it == '#' }) return d
    return listOf(d.take(4), d.drop(4).take(3), d.drop(7).take(2), d.drop(9).take(2), d.drop(11))
        .filter { it.isNotEmpty() }.joinToString(" ")
}

/**
 * Alttan açılan küçük tuş takımı: arkadaki sayfa görünür kalır. Boşluğa dokununca, geri tuşuyla ya da
 * tutamaktan aşağı kaydırınca kapanır. Yazdıkça eşleşen kişiler numaranın üstünde çıkar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnimatedVisibilityScope.TuslarEkrani(rehber: List<Kisi>, ilk: String, geri: () -> Unit, kisiAc: (String) -> Unit, ara: (String) -> Unit, rehberAc: () -> Unit,
    /** Çift hatta her hat için ayrı ara düğmesi; verilmezse tek düğme. */
    araHat: ((String, com.erkan.hat.SimHat) -> Unit)? = null,
    /** Fold yarı katlı masa duruşu: üst yarıda numara ve öneriler, menteşenin altında tuşlar. */
    masaustu: Boolean = false) {
    // Fold açılıp kapanınca tuş takımı dar ve geniş düzende ayrı yerlerde çizilir; az önce kapanan tuş takımındaki
    // numara yeni yerde kaldığı yerden sürer. Kullanıcı kendisi kapatıp sonra açarsa boş başlar.
    var numara by rememberSaveable(ilk) {
        val devam = TusTakimiHafizasi.al().takeIf { ilk.isBlank() }
        mutableStateOf(devam ?: arananNumarayiHazirla(ilk))
    }
    val guncelNumara = androidx.compose.runtime.rememberUpdatedState(numara)
    DisposableEffect(Unit) { onDispose { TusTakimiHafizasi.birak(guncelNumara.value) } }
    val baglam = androidx.compose.ui.platform.LocalContext.current
    val tusSesi = remember(baglam) { TusSesi(baglam.applicationContext) }
    DisposableEffect(tusSesi) { onDispose { tusSesi.birak() } }
    val dokunma = LocalHapticFeedback.current
    // Tuş karşılıkları rehber değişince bir kez hesaplanır; her tuşta yeniden değil.
    val t9ler = remember(rehber) { rehber.associateWith { t9(it.ad) } }
    // Rehber ve arama geçmişi tek listede (kayıtsız son numaralar da); favori, sık ve son görüşülen önde.
    val gecmis by com.erkan.hat.Telefon.gecmis.collectAsState()
    val eslesenler = remember(numara, rehber, gecmis) { com.erkan.hat.birlesikAra(numara, rehber, t9ler, gecmis) }
    val yogunluk = LocalDensity.current
    val kapsam = rememberCoroutineScope()
    val asagi = remember { Animatable(0f) }
    val kapatEsik = with(yogunluk) { 110.dp.toPx() }
    val surukle = rememberDraggableState { d -> kapsam.launch { asagi.snapTo((asagi.value + d).coerceAtLeast(0f)) } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f * (1f - (asagi.value / (kapatEsik * 3)).coerceIn(0f, 1f))))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = geri))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .then(if (masaustu) Modifier.fillMaxSize() else Modifier)
                .animateEnterExit(enter = slideInVertically(tween(320)) { it }, exit = slideOutVertically(tween(240)) { it })
                .graphicsLayer { translationY = asagi.value }
                .then(if (masaustu) Modifier.opakTemaZemini() else Modifier
                    .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(Renk.KartOpak)
                    .border(1.dp, Renk.Cizgi2, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .then(if (masaustu) Modifier.statusBarsPadding() else Modifier)
                .navigationBarsPadding().padding(bottom = 18.dp)
        ) {
            // Tutamak ve numara: aşağı sürükleyince kapanır. Masa duruşunda üst yarının tamamı, dikeyde ortalı.
            Column(
                Modifier.fillMaxWidth().then(if (masaustu) Modifier.weight(1f) else Modifier)
                    .draggable(surukle, Orientation.Vertical, onDragStopped = {
                    if (asagi.value > kapatEsik) geri() else kapsam.launch { asagi.animateTo(0f, spring(dampingRatio = 0.7f)) }
                }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (masaustu) Arrangement.Center else Arrangement.Top,
            ) {
                Box(Modifier.padding(top = 10.dp).size(40.dp, 5.dp).clip(RoundedCornerShape(3.dp)).background(Renk.Cizgi))
                // Dört satır görünür; fazlası varsa beşincinin ucu görünür ve liste kayar.
                val oneriKaydirma = androidx.compose.runtime.key(numara) { androidx.compose.foundation.rememberScrollState() }
                Column(Modifier.fillMaxWidth().then(if (eslesenler.size > 4) Modifier.heightIn(max = 226.dp).verticalScroll(oneriKaydirma) else Modifier)) {
                    eslesenler.forEach { k ->
                        Row(
                            Modifier.padding(horizontal = 18.dp, vertical = 2.dp).fillMaxWidth().clip(Yuvarlak16)
                                .basinca(0.98f, { kisiAc(k.numara) }, k.ad).padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Avatar(if (k.kayitsiz) "#" else k.ad, 36.dp, yaziBoyutu = 13.sp, kalinlik = 800, numara = k.numara)
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (k.kayitsiz) numaraBicimi(k.numara) else k.ad, style = yazi(15.sp, 700), maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                    val rozet = when {
                                        k.favori -> stringResource(R.string.rozet_favori)
                                        k.kayitsiz -> stringResource(R.string.rozet_kayitsiz)
                                        k.sik -> stringResource(R.string.rozet_sik)
                                        else -> null
                                    }
                                    if (rozet != null) Text(rozet, style = yazi(9.sp, 800, Renk.Soluk, 0.5.sp), maxLines = 1,
                                        modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(Renk.Yuzey2).padding(horizontal = 5.dp, vertical = 1.dp))
                                }
                                val etiket = k.kisi?.tur?.takeIf { it != 0 }?.let {
                                    android.provider.ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                                        androidx.compose.ui.platform.LocalContext.current.resources, it, "").toString()
                                }
                                Text(when {
                                    k.kayitsiz -> stringResource(R.string.gecmisten_kez, k.sayi)
                                    etiket != null && etiket.isNotBlank() -> etiket + " · " + numaraBicimi(k.numara)
                                    else -> numaraBicimi(k.numara)
                                }, style = yazi(12.sp, 600, Renk.Soluk), maxLines = 1)
                            }
                            Box(Modifier.size(36.dp).clip(CircleShape).background(Renk.Yuzey2)
                                .basinca(0.9f, { ara(k.numara) }, stringResource(R.string.ara)), contentAlignment = Alignment.Center) {
                                Ikon(Simge.TELEFON, Renk.Nane, 16.dp, dolu = true)
                            }
                        }
                    }
                }
                // Yabancı numara: aramadan önce ülkesi görünür; 00 ile yazıldıysa tek dokunuşla + biçimine çevrilir.
                val ulke = remember(numara) { com.erkan.hat.UlkeKodu.bul(numara)?.takeIf { it.kod != "90" } }
                if (ulke != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(ulke.bayrak + " " + ulke.ad() + " · +" + ulke.kod, style = yazi(12.sp, 750, Renk.Nane), maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Nane.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 5.dp))
                    com.erkan.hat.UlkeKodu.artiyla(numara)?.let { arti ->
                        Text(stringResource(R.string.arti_ile_yaz, ulke.kod), style = yazi(12.sp, 750, Renk.Metin), maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2)
                                .basinca(0.95f, { numara = arti }).padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
                Row(Modifier.padding(start = 24.dp, end = 12.dp, top = 8.dp).fillMaxWidth().heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    // Numaraya uzun basınca Yapıştır / Kopyala menüsü.
                    var pano by remember { mutableStateOf(false) }
                    val panoBos = stringResource(R.string.panoda_numara_yok)
                    Box(Modifier.weight(1f).padding(start = 44.dp)) {
                        Text(
                            if (numara.isEmpty()) stringResource(R.string.numara_gir) else numaraBicimi(numara),
                            style = yazi(if (numara.length > 13) 26.sp else 32.sp, 700, if (numara.isEmpty()) Renk.Soluk2 else Renk.Metin, (-0.4).sp),
                            textAlign = TextAlign.Center, maxLines = 1,
                            modifier = Modifier.fillMaxWidth().combinedClickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                                onClick = {}, onLongClick = {
                                    dokunma.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                    pano = true
                                })
                        )
                        androidx.compose.material3.DropdownMenu(pano, { pano = false }, containerColor = Renk.Yuzey2) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.yapistir), style = yazi(15.sp, 600)) },
                                onClick = {
                                    pano = false
                                    val pk = baglam.getSystemService(android.content.ClipboardManager::class.java)
                                    val metin = pk.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(baglam)?.toString().orEmpty()
                                    val yeni = arananNumarayiHazirla(metin)
                                    if (yeni.any { it.isDigit() }) numara = yeni
                                    else android.widget.Toast.makeText(baglam, panoBos, android.widget.Toast.LENGTH_SHORT).show()
                                })
                            if (numara.isNotEmpty()) androidx.compose.material3.DropdownMenuItem(
                                text = { Text(stringResource(R.string.kopyala), style = yazi(15.sp, 600)) },
                                onClick = {
                                    pano = false
                                    baglam.getSystemService(android.content.ClipboardManager::class.java)
                                        .setPrimaryClip(android.content.ClipData.newPlainText("numara", numara))
                                })
                        }
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .combinedClickable(onClick = { numara = numara.dropLast(1) }, onLongClick = { numara = "" })
                            .semantics { contentDescription = "Sil" },
                        contentAlignment = Alignment.Center
                    ) { if (numara.isNotEmpty()) Ikon(Simge.SIL, Renk.Soluk, 24.dp) }
                }
                // Panoda metin varsa ve numara boşsa görünür "Yapıştır" düğmesi. Pano içeriği yalnız dokununca okunur
                // (Android'in "panodan yapıştırıldı" uyarısı boşuna çıkmasın).
                val panoMetinVar = remember(numara.isEmpty()) {
                    runCatching {
                        baglam.getSystemService(android.content.ClipboardManager::class.java).primaryClipDescription
                            ?.let { it.hasMimeType("text/*") } == true
                    }.getOrDefault(false)
                }
                if (numara.isEmpty() && panoMetinVar) {
                    val panoBos2 = stringResource(R.string.panoda_numara_yok)
                    Row(
                        Modifier.padding(top = 2.dp, bottom = 2.dp).height(36.dp).clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2)
                            .basinca(0.95f, {
                                val pk = baglam.getSystemService(android.content.ClipboardManager::class.java)
                                val metin = pk.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(baglam)?.toString().orEmpty()
                                val yeni = arananNumarayiHazirla(metin)
                                if (yeni.any { it.isDigit() }) numara = yeni.take(16)
                                else android.widget.Toast.makeText(baglam, panoBos2, android.widget.Toast.LENGTH_SHORT).show()
                            }, stringResource(R.string.yapistir)).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Ikon(Simge.YAPISTIR, Renk.Nane, 16.dp)
                        Text(stringResource(R.string.yapistir), style = yazi(13.5.sp, 700, Renk.Nane))
                    }
                }
            }

            // Masa duruşunda menteşe çizgisi; altındaki yarı tuşlara ayrılır.
            if (masaustu) Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
            Column(Modifier.fillMaxWidth().then(if (masaustu) Modifier.weight(1f) else Modifier),
                verticalArrangement = if (masaustu) Arrangement.Center else Arrangement.Top) {
            val tuslar = listOf('1', '2', '3', '4', '5', '6', '7', '8', '9', '*', '0', '#')
            Column(Modifier.padding(horizontal = 34.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tuslar.chunked(3).forEach { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        s.forEach { d ->
                            Tus(d, harfler[d].orEmpty(), Modifier.weight(1f),
                                bas = {
                                    dokunma.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (numara.length < 16) {
                                        numara += d
                                        tusSesi.cal(d)
                                    }
                                },
                                uzun = {
                                    // Boşken: 1 sesli mesaj, 2–9 sıradaki favoriyi arar (hızlı arama). 0'a uzun basış "+".
                                    val fav = if (numara.isEmpty() && d in '2'..'9') com.erkan.hat.Telefon.favoriler().getOrNull(d - '2') else null
                                    when {
                                        d == '0' -> numara += '+'
                                        d == '1' && numara.isEmpty() -> { geri(); com.erkan.hat.Telefon.sesliMesaj() }
                                        fav != null -> ara(fav)
                                        else -> {
                                            numara += d
                                            tusSesi.cal(d)
                                        }
                                    }
                                })
                        }
                    }
                }
            }

            Row(Modifier.padding(start = 34.dp, end = 34.dp, top = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    // Yazılan numara rehberde yoksa bu düğme "Kişi ekle" olur.
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val yeni = remember(numara, rehber) { numara.length >= 3 && rehber.none { com.erkan.hat.ayniNumara(it.numara, numara) } }
                    Box(Modifier.size(52.dp).clip(CircleShape).basinca(0.9f,
                        { if (yeni) com.erkan.hat.Kisiler.yeni(ctx, numara) else rehberAc() },
                        stringResource(if (yeni) R.string.kisi_ekle else R.string.rehber)),
                        contentAlignment = Alignment.Center) { Ikon(if (yeni) Simge.KISI_EKLE else Simge.KISI, if (yeni) Renk.Nane else Renk.Soluk, 22.dp) }
                }
                val hatlar by com.erkan.hat.Hatlar.liste.collectAsState()
                if (araHat != null && hatlar.size >= 2) {
                    // İki hat: her biri kendi adı, numarası ve rengiyle ayrı ara düğmesi.
                    Row(Modifier.weight(2.4f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        hatlar.take(2).forEach { h ->
                            val renk = Color(h.renk)
                            Row(
                                Modifier.weight(1f).height(58.dp).shadow(14.dp, RoundedCornerShape(29.dp), ambientColor = renk, spotColor = renk)
                                    .clip(RoundedCornerShape(29.dp)).background(renk)
                                    .basinca(0.95f, { if (numara.isNotEmpty()) araHat(numara, h) }, stringResource(R.string.ara) + " " + h.ad),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            ) {
                                Ikon(Simge.TELEFON, Renk.Siyah10, 18.dp, dolu = true)
                                Text(h.ad, style = yazi(13.sp, 800, Renk.Siyah10), maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                Text("${h.sira}", style = yazi(10.sp, 800, Renk.Siyah10), modifier = Modifier
                                    .border(1.5.dp, Renk.Siyah10.copy(alpha = 0.6f), RoundedCornerShape(5.dp)).padding(horizontal = 4.dp))
                            }
                        }
                    }
                } else Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(66.dp).shadow(20.dp, CircleShape, ambientColor = Renk.Nane, spotColor = Renk.Nane)
                            .clip(CircleShape).background(Renk.Nane)
                            .basinca(0.94f, { if (numara.isNotEmpty()) ara(numara) }, stringResource(R.string.ara)),
                        contentAlignment = Alignment.Center
                    ) { Ikon(Simge.TELEFON, Renk.NaneKoyu, 26.dp, dolu = true) }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(52.dp).clip(CircleShape).basinca(0.9f, geri, stringResource(R.string.kapat)),
                        contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Soluk, 22.dp, modifier = Modifier.graphicsLayer { rotationZ = -90f }) }
                }
            }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tus(d: Char, l: String, modifier: Modifier, bas: () -> Unit, uzun: () -> Unit) {
    val k = remember { MutableInteractionSource() }
    val basili by k.collectIsPressedAsState()
    Column(
        modifier.height(58.dp).graphicsLayer { val s = if (basili) 0.92f else 1f; scaleX = s; scaleY = s }
            .clip(if (Gorunum.yuvarlak) RoundedCornerShape(29.dp) else RoundedCornerShape(16.dp)).background(if (basili) Renk.Basili else Renk.Yuzey)
            .combinedClickable(interactionSource = k, indication = null, onClick = bas, onLongClick = uzun)
            .semantics { contentDescription = d.toString() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(d.toString(), style = yazi(25.sp, 600))
        Text(l, style = yazi(9.sp, 700, Renk.Soluk2, 1.6.sp), modifier = Modifier.heightIn(min = 10.dp))
    }
}

/** Düzen değişirken (Fold aç/kapa) tuş takımı yeniden kurulurken yazılan numarayı kısa süre tutar. */
private object TusTakimiHafizasi {
    private var numara = ""
    private var zaman = 0L
    fun birak(n: String) { numara = n; zaman = android.os.SystemClock.elapsedRealtime() }
    fun al(): String? {
        val n = numara.takeIf { it.isNotEmpty() && android.os.SystemClock.elapsedRealtime() - zaman < 1500 }
        numara = ""
        return n
    }
}
