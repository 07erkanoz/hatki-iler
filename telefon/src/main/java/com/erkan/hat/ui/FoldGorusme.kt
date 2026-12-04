package com.erkan.hat.ui

import android.content.ClipDescription
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.mimeTypes
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Arama
import com.erkan.hat.Ek
import com.erkan.hat.R
import com.erkan.hat.SesCikisiDurumu
import com.erkan.hat.SesTuru
import com.erkan.hat.arananNumarayiHazirla
import kotlin.math.roundToInt

/*
 * Fold'a özel görüşme düzenleri: iç ekranda iki arama yan yana ve bölünmüş ekranda (çoklu pencere) dar düzen.
 * Bir de başka uygulamadan sürüklenen numarayı Hat'a bırakma. Tek aramalı iç ekran ve kapak düzenine dokunmaz.
 */

/** Sürüklenip bırakılan metinden aranabilir numara; numara yoksa null. */
internal fun birakilanNumara(metin: String?): String? {
    if (metin.isNullOrBlank()) return null
    val m = Regex("""\+?\d[\d \-().]{5,}\d""").find(metin.replace(' ', ' ')) ?: return null
    val n = arananNumarayiHazirla(m.value)
    return n.takeIf { it.count(Char::isDigit) in 6..15 }
}

/** Etkinlik çoklu pencerede (bölünmüş ekran, açılır pencere) mi? */
@Composable
internal fun cokluPencerede(): Boolean {
    var c = LocalContext.current
    while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
    // Bölünme değişince yapılandırma da değişir; okuma her yeniden çizimde tazelenir.
    androidx.compose.ui.platform.LocalConfiguration.current
    return (c as? android.app.Activity)?.isInMultiWindowMode == true
}

/** Başka uygulamadan sürüklenen numarayı kabul eden alan. [birak] null ise alan kapalıdır. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.numaraBirakmaAlani(birak: ((String) -> Unit)?, uzerinde: (Boolean) -> Unit): Modifier {
    if (birak == null) return this
    return this.then(Modifier.dragAndDropTarget(
        shouldStartDragAndDrop = { e -> e.mimeTypes().any { it.startsWith("text/") || it == ClipDescription.MIMETYPE_TEXT_URILIST } },
        target = object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) = uzerinde(true)
            override fun onExited(event: DragAndDropEvent) = uzerinde(false)
            override fun onEnded(event: DragAndDropEvent) = uzerinde(false)
            override fun onDrop(event: DragAndDropEvent): Boolean {
                uzerinde(false)
                val klip = event.toAndroidDragEvent().clipData ?: return false
                val metin = (0 until klip.itemCount).firstNotNullOfOrNull { i ->
                    val o = klip.getItemAt(i)
                    o.uri?.takeIf { it.scheme == "tel" }?.schemeSpecificPart ?: o.text?.toString()
                }
                val n = birakilanNumara(metin) ?: return false
                birak(n)
                return true
            }
        },
    ))
}

/** Numara sürüklenip alanın üstüne gelince çıkan kesik çerçeveli katman. */
@Composable
internal fun BoxScope.BirakmaKatmani(gorunur: Boolean, metin: String) {
    AnimatedVisibility(gorunur, Modifier.matchParentSize(), enter = fadeIn(tween(150)), exit = fadeOut(tween(150))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).padding(14.dp)
            .border(2.dp, Renk.Nane.copy(alpha = 0.8f), RoundedCornerShape(22.dp))
            .background(Renk.Nane.copy(alpha = 0.08f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Ikon(Simge.ARTI, Renk.Nane, 30.dp, kalinlik = 2.4f)
                Text(metin, style = yazi(15.sp, 800, Renk.Nane), textAlign = TextAlign.Center)
            }
        }
    }
}

private fun hoparlorDegistir(ses: SesCikisiDurumu, sec: ((String) -> Unit)?) {
    sec ?: return
    val hoparlorde = ses.etkin?.tur == SesTuru.HOPARLOR
    val hedef = if (hoparlorde) ses.secenekler.firstOrNull { it.tur != SesTuru.HOPARLOR } else ses.secenekler.firstOrNull { it.tur == SesTuru.HOPARLOR }
    hedef?.let { sec(it.kimlik) }
}

@Composable
private fun YuvarlakDugme(simge: String, etiket: String, tikla: (() -> Unit)?, secili: Boolean = false,
                          zemin: Color = Renk.Kart, renk: Color = Renk.Metin, boyut: androidx.compose.ui.unit.Dp = 52.dp,
                          dondur: Boolean = false) {
    Box(Modifier.size(boyut).clip(CircleShape).background(if (secili) Renk.Nane else zemin)
        .graphicsLayer { alpha = if (tikla == null) 0.4f else 1f }
        .then(if (tikla != null) Modifier.basinca(0.92f, tikla, etiket) else Modifier),
        contentAlignment = Alignment.Center) {
        Ikon(simge, if (secili) Renk.NaneKoyu else renk, boyut * 0.4f, dolu = simge == Simge.TELEFON,
            modifier = Modifier.graphicsLayer { if (dondur) rotationZ = 135f })
    }
}

@Composable
private fun KucukTuslar(tusGonder: ((Char) -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("123", "456", "789", "*0#").forEach { satir ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                satir.forEach { c ->
                    Box(Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp)).background(Renk.Kart)
                        .then(if (tusGonder != null) Modifier.basinca(0.94f, { tusGonder(c) }, c.toString()) else Modifier),
                        contentAlignment = Alignment.Center) {
                        Text(c.toString(), style = yazi(18.sp, 600, Renk.Metin))
                    }
                }
            }
        }
    }
}

/** Bir tarafın kişi bilgisi: fotoğraf, ad, numara ve durum. */
@Composable
private fun TarafBasi(ad: String, numara: String, durum: String, durumRengi: Color, soluk: Boolean, avatarBoyu: androidx.compose.ui.unit.Dp,
                      avatarModifier: Modifier = Modifier, ust: (@Composable () -> Unit)? = null) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        ust?.invoke()
        Avatar(ad, avatarBoyu, numara = numara, modifier = avatarModifier.graphicsLayer { alpha = if (soluk) 0.55f else 1f })
        Text(ad, style = yazi(22.sp, 800, Renk.Metin.copy(alpha = if (soluk) 0.6f else 1f)), maxLines = 2,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
        val bicim = numaraBicimi(numara)
        if (bicim.isNotBlank() && bicim != ad) Text(bicim, style = yazi(12.sp, 500, Renk.Soluk), maxLines = 1,
            modifier = Modifier.padding(top = 2.dp))
        Text(durum, style = yazi(13.sp, 700, durumRengi).copy(fontFeatureSettings = "tnum"), maxLines = 1,
            modifier = Modifier.padding(top = 8.dp))
    }
}

/**
 * Fold iç ekranı, iki arama: sol yarı bu görüşme, sağ yarı ya bekleyen gelen arama ya da öteki görüşme.
 * Konuşulan taraf çerçeveli, bekleyen soluk. Sağdaki kişinin fotoğrafı sola sürüklenip bırakılınca birleşir.
 */
@Composable
internal fun IkiAramaYanYana(
    ad: String, numara: String, baglandi: Boolean, gecen: Long, beklemede: Boolean,
    sessiz: Boolean, sessizDegistir: () -> Unit, sesCikisi: SesCikisiDurumu, sesCikisiSec: ((String) -> Unit)?,
    tusGonder: ((Char) -> Unit)?, bitir: () -> Unit, ek: Ek,
    bekleyenGelen: Arama?, bekletVeCevapla: (() -> Unit)?, kapatVeCevapla: (() -> Unit)?,
    bekleyenReddet: (() -> Unit)?, bekleyenMesajla: ((String) -> Unit)?,
    digerKapat: (() -> Unit)?, degistir: (() -> Unit)?, birlestir: (() -> Unit)?,
) {
    var tuslar by rememberSaveable { mutableStateOf(false) }
    var yariEn by remember { mutableStateOf(0f) }
    var kayma by remember { mutableStateOf(Offset.Zero) }
    var suruklenen by remember { mutableStateOf(false) }
    val esik = yariEn * 0.45f
    val hedefte = suruklenen && kayma.x < -esik
    val birlestirGuncel by rememberUpdatedState(birlestir)
    val aktifSol = !beklemede
    val cerceve = RoundedCornerShape(24.dp)

    Box(Modifier.fillMaxSize().background(Renk.Sayfa).safeDrawingPadding().onSizeChanged { yariEn = it.width / 2f }) {
        Row(Modifier.fillMaxSize()) {
            // Sol: bu görüşme.
            val solVurgu by animateFloatAsState(if (hedefte) 1f else if (suruklenen) 0.5f else 0f, label = "hedef")
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(10.dp).clip(cerceve)
                    .background(Renk.Nane.copy(alpha = 0.04f + 0.08f * solVurgu))
                    .border(if (aktifSol || solVurgu > 0f) 2.dp else 1.dp,
                        if (solVurgu > 0f) Renk.Nane.copy(alpha = 0.5f + 0.4f * solVurgu)
                        else if (aktifSol) Renk.Nane.copy(alpha = 0.45f) else Renk.Cizgi, cerceve)
                    .then(if (beklemede && degistir != null) Modifier.basinca(0.99f, degistir, stringResource(R.string.degistir)) else Modifier)
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val durum = when {
                    !baglandi -> stringResource(R.string.araniyor)
                    beklemede -> stringResource(R.string.beklemede) + " · " + sure(gecen)
                    else -> stringResource(R.string.konusuluyor) + " · " + sure(gecen)
                }
                if (!tuslar) Spacer(Modifier.weight(0.5f))
                TarafBasi(ad, numara, durum, if (beklemede) Renk.Sari else Renk.Nane, beklemede, if (tuslar) 56.dp else 108.dp)
                if (suruklenen) {
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.birak_konferans), style = yazi(14.sp, 800, Renk.Nane))
                    Spacer(Modifier.weight(1f))
                } else if (tuslar) {
                    KucukTuslar(tusGonder, Modifier.weight(1f).padding(top = 14.dp).fillMaxWidth())
                } else Spacer(Modifier.weight(1f))
                if (beklemede && degistir != null) DegistirDugmesi(degistir)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 12.dp)) {
                    YuvarlakDugme(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON, stringResource(R.string.mikrofon),
                        sessizDegistir, secili = sessiz)
                    YuvarlakDugme(Simge.HOPARLOR, stringResource(R.string.hoparlor),
                        sesCikisiSec?.let { { hoparlorDegistir(sesCikisi, it) } }, secili = sesCikisi.etkin?.tur == SesTuru.HOPARLOR)
                    YuvarlakDugme(Simge.TUS_TAKIMI, stringResource(R.string.tuslar),
                        tusGonder?.let { { tuslar = !tuslar } }, secili = tuslar)
                    YuvarlakDugme(Simge.TELEFON, stringResource(R.string.bitir), bitir, zemin = Renk.Kirmizi, renk = Color.White, dondur = true)
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().padding(vertical = 30.dp).background(Renk.Cizgi))
            // Sağ: bekleyen gelen arama ya da öteki görüşme.
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(10.dp).clip(cerceve)
                    .then(if (bekleyenGelen == null && !ek.digerBeklemede) Modifier.border(2.dp, Renk.Nane.copy(alpha = 0.45f), cerceve)
                        else Modifier)
                    .then(if (bekleyenGelen == null && ek.digerBeklemede && degistir != null)
                        Modifier.basinca(0.99f, degistir, stringResource(R.string.degistir)) else Modifier)
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (bekleyenGelen != null) {
                    val gad = com.erkan.hat.Telefon.kisiAdi(bekleyenGelen.numara)
                        ?: numaraBicimi(bekleyenGelen.numara).ifBlank { stringResource(R.string.bilinmeyen) }
                    Spacer(Modifier.weight(0.5f))
                    TarafBasi(gad, bekleyenGelen.numara, "", Renk.Nane, false, 108.dp, ust = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 12.dp)) {
                            YanipSonen(Renk.Sari)
                            Text(stringResource(R.string.gelen_arama_kisa), style = yazi(11.sp, 800, Renk.Sari, 1.sp))
                        }
                    })
                    Spacer(Modifier.weight(1f))
                    GelenDugmeleri(bekletVeCevapla, kapatVeCevapla, bekleyenReddet, bekleyenMesajla)
                } else if (ek.diger != null) {
                    val diger = ek.diger
                    val dad = com.erkan.hat.Telefon.kisiAdi(diger) ?: numaraBicimi(diger).ifBlank { stringResource(R.string.bilinmeyen) }
                    val dgecen = gecenSure(ek.digerBaglanma)
                    val durum = (if (ek.digerBeklemede) stringResource(R.string.beklemede) else stringResource(R.string.konusuluyor)) +
                        (if (ek.digerBaglanma > 0) " · " + sure(dgecen) else "")
                    // Fotoğraf sürüklenebilir: sola bırakılınca birleşir (yalnız Android izin veriyorsa).
                    val suruklenebilir = birlestir != null
                    Spacer(Modifier.weight(0.5f))
                    TarafBasi(dad, diger, durum, if (ek.digerBeklemede) Renk.Sari else Renk.Nane, ek.digerBeklemede && !suruklenen, 108.dp,
                        avatarModifier = Modifier
                            .offset { IntOffset(kayma.x.roundToInt(), kayma.y.roundToInt()) }
                            .graphicsLayer { if (suruklenen) { scaleX = 1.08f; scaleY = 1.08f; rotationZ = -5f } }
                            .then(if (suruklenebilir) Modifier.pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { suruklenen = true },
                                    onDragEnd = {
                                        if (kayma.x < -esik) birlestirGuncel?.invoke()
                                        suruklenen = false; kayma = Offset.Zero
                                    },
                                    onDragCancel = { suruklenen = false; kayma = Offset.Zero },
                                    onDrag = { c, d -> c.consume(); kayma += d },
                                )
                            } else Modifier))
                    Spacer(Modifier.weight(1f))
                    if (ek.digerBeklemede && degistir != null) DegistirDugmesi(degistir)
                    if (digerKapat != null) Box(Modifier.padding(top = 12.dp)) {
                        YuvarlakDugme(Simge.TELEFON, stringResource(R.string.kapat), digerKapat, zemin = Renk.Kirmizi, renk = Color.White, dondur = true)
                    }
                }
            }
        }
        // Menteşe üstünde Birleştir hapı.
        if (birlestir != null && ek.diger != null && bekleyenGelen == null && !suruklenen) Row(
            Modifier.align(Alignment.Center).clip(RoundedCornerShape(18.dp)).background(Renk.Yuzey2)
                .border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp)).basinca(0.95f, birlestir, stringResource(R.string.birlestir))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Ikon(Simge.BIRLESTIR, Renk.Mavi, 15.dp, kalinlik = 2.4f)
            Text(stringResource(R.string.birlestir), style = yazi(12.sp, 800, Renk.Metin))
        }
    }
}

@Composable
private fun DegistirDugmesi(degistir: () -> Unit) {
    Row(Modifier.padding(top = 10.dp).height(42.dp).clip(RoundedCornerShape(21.dp)).background(Renk.Kart)
        .basinca(0.96f, degistir, stringResource(R.string.degistir)).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Ikon(Simge.DEGISTIR, Renk.Nane, 16.dp, kalinlik = 2.4f)
        Text(stringResource(R.string.degistir), style = yazi(13.sp, 800, Renk.Metin))
    }
}

@Composable
private fun GelenDugmeleri(bekletVeCevapla: (() -> Unit)?, kapatVeCevapla: (() -> Unit)?, reddet: (() -> Unit)?,
                           mesajla: ((String) -> Unit)?) {
    val sekil = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (bekletVeCevapla != null) Row(Modifier.fillMaxWidth().height(48.dp).clip(sekil).background(Renk.Nane)
            .basinca(0.97f, bekletVeCevapla), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            Ikon(Simge.TELEFON, Renk.NaneKoyu, 16.dp, dolu = true)
            Text(stringResource(R.string.beklet_ve_cevapla), style = yazi(13.sp, 800, Renk.NaneKoyu), maxLines = 1)
        }
        if (kapatVeCevapla != null) Box(Modifier.fillMaxWidth().height(44.dp).clip(sekil).background(Renk.Kart)
            .border(1.dp, Renk.Cizgi, sekil).basinca(0.97f, kapatVeCevapla), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.kapat_ve_cevapla), style = yazi(13.sp, 700, Renk.Metin), maxLines = 1)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (reddet != null) Box(Modifier.weight(1f).height(44.dp).clip(sekil).background(Renk.Kirmizi)
                .basinca(0.97f, reddet), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.reddet), style = yazi(13.sp, 800, Color.White), maxLines = 1)
            }
            if (mesajla != null) Box(Modifier.weight(1f)) {
                var menu by remember { mutableStateOf(false) }
                Row(Modifier.fillMaxWidth().height(44.dp).clip(sekil).background(Renk.Kart).basinca(0.97f, { menu = true }),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    Ikon(Simge.MESAJ, Renk.Metin, 15.dp)
                    Text(stringResource(R.string.mesaj), style = yazi(13.sp, 700, Renk.Metin), maxLines = 1)
                }
                DropdownMenu(menu, { menu = false }, containerColor = Renk.KartOpak) {
                    gelenHizliYanitlari().forEach { m ->
                        DropdownMenuItem(text = { Text(m, style = yazi(14.sp, 600, Renk.Metin)) }, onClick = { menu = false; mesajla(m) })
                    }
                }
            }
        }
    }
}

/**
 * Bölünmüş ekranda (çoklu pencere) dar görüşme düzeni: kişi, süre ve düğmeler alt alta; yanda öteki uygulama açık kalır.
 * Görüşmedeyken ikinci arama ya da öteki görüşme üstte küçük olarak durur.
 */
@Composable
internal fun DarGorusme(
    ad: String, numara: String, baglandi: Boolean, gecen: Long, beklemede: Boolean,
    sessiz: Boolean, sessizDegistir: () -> Unit, sesCikisi: SesCikisiDurumu, sesCikisiSec: ((String) -> Unit)?,
    tusGonder: ((Char) -> Unit)?, bitir: () -> Unit, beklet: (() -> Unit)?, ek: Ek,
    degistir: (() -> Unit)?,
    bekleyenGelen: Arama?, bekletVeCevapla: (() -> Unit)?, kapatVeCevapla: (() -> Unit)?, bekleyenReddet: (() -> Unit)?,
) {
    var tuslar by rememberSaveable { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Renk.Sayfa)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            val durum = when {
                !baglandi -> stringResource(R.string.araniyor)
                beklemede -> stringResource(R.string.beklemede) + " · " + sure(gecen)
                else -> sure(gecen)
            }
            Avatar(ad, if (tuslar) 40.dp else 56.dp, numara = numara)
            Text(ad, style = yazi(17.sp, 800, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp)) {
                SabitNokta(if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk)
                Text(durum, style = yazi(13.sp, 700, if (beklemede) Renk.Sari else Renk.Nane).copy(fontFeatureSettings = "tnum"), maxLines = 1)
            }
            if (ek.diger != null) {
                val dad = com.erkan.hat.Telefon.kisiAdi(ek.diger) ?: numaraBicimi(ek.diger)
                Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Renk.Kart)
                    .then(if (degistir != null) Modifier.basinca(0.97f, degistir, stringResource(R.string.degistir)) else Modifier)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Avatar(dad, 28.dp, numara = ek.diger)
                    Column(Modifier.weight(1f)) {
                        Text(dad, style = yazi(12.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (ek.digerBeklemede) stringResource(R.string.beklemede) else stringResource(R.string.konusuluyor),
                            style = yazi(11.sp, 700, if (ek.digerBeklemede) Renk.Sari else Renk.Nane), maxLines = 1)
                    }
                    if (degistir != null) Ikon(Simge.DEGISTIR, Renk.Nane, 16.dp, kalinlik = 2.4f)
                }
            }
            if (tuslar) KucukTuslar(tusGonder, Modifier.weight(1f).padding(top = 12.dp).fillMaxWidth())
            else Spacer(Modifier.weight(1f))
            val dugme: @Composable (String, String, (() -> Unit)?, Boolean, Modifier) -> Unit = { simge, etiket, tikla, secili, m ->
                Box(m.height(46.dp).clip(RoundedCornerShape(16.dp)).background(if (secili) Renk.Nane else Renk.Kart)
                    .graphicsLayer { alpha = if (tikla == null) 0.4f else 1f }
                    .then(if (tikla != null) Modifier.basinca(0.95f, tikla, etiket) else Modifier),
                    contentAlignment = Alignment.Center) {
                    Ikon(simge, if (secili) Renk.NaneKoyu else Renk.Metin, 19.dp)
                }
            }
            Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dugme(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON, stringResource(R.string.mikrofon), sessizDegistir, sessiz, Modifier.weight(1f))
                    dugme(Simge.HOPARLOR, stringResource(R.string.hoparlor), sesCikisiSec?.let { { hoparlorDegistir(sesCikisi, it) } },
                        sesCikisi.etkin?.tur == SesTuru.HOPARLOR, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dugme(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), tusGonder?.let { { tuslar = !tuslar } }, tuslar, Modifier.weight(1f))
                    dugme(Simge.BEKLET, stringResource(R.string.beklet), beklet?.takeIf { ek.bekletilebilir && baglandi }, beklemede, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(24.dp)).background(Renk.Kirmizi)
                    .basinca(0.97f, bitir, stringResource(R.string.bitir)),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
                    Ikon(Simge.TELEFON, Color.White, 17.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                    Text(stringResource(R.string.bitir), style = yazi(14.sp, 800, Color.White))
                }
            }
        }
        AnimatedVisibility(bekleyenGelen != null,
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp, start = 8.dp, end = 8.dp),
            enter = fadeIn(tween(220)) + slideInVertically(tween(300)) { -it },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(220)) { -it }) {
            bekleyenGelen?.let { BekleyenGelenKarti(it, bekletVeCevapla, kapatVeCevapla, bekleyenReddet) }
        }
    }
}
