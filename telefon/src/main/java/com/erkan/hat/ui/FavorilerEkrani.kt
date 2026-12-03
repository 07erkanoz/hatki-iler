package com.erkan.hat.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.positionChange

import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.navigationBarsPadding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Kayit
import com.erkan.hat.R
import com.erkan.hat.numaraAnahtari
import androidx.compose.runtime.collectAsState

private const val UZUN_BASMA_MS = 600L
/** Sık arananlar: son 90 gün, en çok 20 kişi. */
private const val SIK_GUN = 90L
private const val SIK_SINIRI = 20

data class Favori(val ad: String, val numara: String, val sonArama: Kayit?)

@Composable
fun FavorilerEkrani(
    favoriler: List<Favori>, gecmis: List<Kayit>, adBul: (String) -> String,
    kisiAc: (String) -> Unit, ara: (String) -> Unit, cikar: (String) -> Unit, tasi: (String, Int) -> Unit,
    tasiya: (String, String) -> Unit,
) {
    var duzenle by rememberSaveable { mutableStateOf(false) }
    // Basılı tutup sürükleme: bırakılan yere en yakın karonun yerine geçer.
    val merkezler = remember { androidx.compose.runtime.snapshots.SnapshotStateMap<String, androidx.compose.ui.geometry.Offset>() }
    var surukle by remember { mutableStateOf<String?>(null) }
    var kayma by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val titresim = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun Modifier.surukleme(n: String): Modifier = this
        .onGloballyPositioned { merkezler[n] = it.boundsInRoot().center }
        .graphicsLayer {
            if (surukle == n) { translationX = kayma.x; translationY = kayma.y; scaleX = 1.06f; scaleY = 1.06f; shadowElevation = 24f }
        }
        .pointerInput(n, duzenle) {
            val bitti = {
                val c = (merkezler[n] ?: androidx.compose.ui.geometry.Offset.Zero) + kayma
                val hedef = merkezler.entries.minByOrNull { (it.value - c).getDistance() }?.key
                surukle = null; kayma = androidx.compose.ui.geometry.Offset.Zero; duzenle = true
                if (hedef != null && hedef != n) tasiya(n, hedef)
            }
            // Sürükleme kesilirse (ör. sayfa kaydırması) düzenleme açılmaz.
            val iptal = { surukle = null; kayma = androidx.compose.ui.geometry.Offset.Zero }
            val basla = { _: androidx.compose.ui.geometry.Offset ->
                // Düzenleme sürükleme bitince açılır (şimdi açılırsa dokunma algılayıcı yeniden kurulur, sürükleme kesilir).
                surukle = n; kayma = androidx.compose.ui.geometry.Offset.Zero
                titresim.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
            }
            val surukleniyor = { d: androidx.compose.ui.input.pointer.PointerInputChange, f: androidx.compose.ui.geometry.Offset -> d.consume(); kayma += f }
            // Düzenlemedeyken karo doğrudan sürüklenir. Değilken parmak ~0,6 sn kımıldamadan basılı kalmalı:
            // kısa dokunuş kişiyi açar, kaydırma sayfayı kaydırır; ikisi de düzenlemeye geçirmez.
            if (duzenle) detectDragGestures(onDragStart = basla, onDragEnd = bitti, onDragCancel = iptal, onDrag = surukleniyor)
            else awaitEachGesture {
                val ilk = awaitFirstDown(requireUnconsumed = false)
                val erken = withTimeoutOrNull(UZUN_BASMA_MS) {
                    while (true) {
                        val olay = awaitPointerEvent()
                        val c = olay.changes.firstOrNull { it.id == ilk.id } ?: return@withTimeoutOrNull true
                        if (!c.pressed || c.isConsumed ||
                            (c.position - ilk.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull true
                    }
                    @Suppress("UNREACHABLE_CODE") true
                }
                if (erken != null) return@awaitEachGesture
                basla(ilk.position)
                val tamam = drag(ilk.id) { c -> surukleniyor(c, c.positionChange()) }
                if (tamam) bitti() else iptal()
            }
        }
    // Uzun basılı tutulup bırakılan karo kişiyi açmasın: basılıyken (surukle dolu) dokunuş yok sayılır.
    val karoAc: (String) -> Unit = { if (surukle == null) kisiAc(it) }
    LaunchedEffect(favoriler.map { it.numara }) { merkezler.keys.retainAll(favoriler.map { it.numara }.toSet()) }
    fun ust(l: List<Favori>) = Modifier.zIndex(if (l.any { it.numara == surukle }) 1f else 0f)
    val gizlenen by com.erkan.hat.SikArananlar.gizlenen.collectAsState()
    val sik = remember(gecmis, favoriler, gizlenen) {
        // Favorideki kişiler zaten yukarıda; sık arananlarda yinelenmez. Listeden kaldırılanlar sayılmaz.
        com.erkan.hat.sikArananlar(gecmis, gizlenen, SIK_GUN.toInt(), SIK_SINIRI) { k ->
            favoriler.any { com.erkan.hat.ayniNumara(it.numara, k.numara) }
        }
    }
    val kaydirma = rememberScrollState()
    val (baslikSolma, kucukBaslik) = kaydirma.baslikDurumu()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Renk.Sayfa).verticalScroll(kaydirma)) {
        BuyukBaslik(stringResource(R.string.sekme_favoriler), solma = baslikSolma, ozet = {
            Text(stringResource(R.string.favori_sayisi, favoriler.size), style = yazi(14.sp, 600, Renk.Soluk))
        })

        if (favoriler.isEmpty()) {
            Text(stringResource(R.string.favori_bos), style = yazi(14.sp, 600, Renk.Soluk2),
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp))
        } else {
            BoxWithConstraints(Modifier.padding(top = 20.dp, start = 22.dp, end = 22.dp).fillMaxWidth()) {
                val bosluk = 10.dp
                val sutun = (maxWidth - bosluk * 2) / 3
                val satir = 104.dp
                Column(verticalArrangement = Arrangement.spacedBy(bosluk)) {
                    val ilk = favoriler.first()
                    val yan = favoriler.drop(1).take(2)
                    Row(ust(favoriler.take(3)), horizontalArrangement = Arrangement.spacedBy(bosluk)) {
                        Karo(ilk, true, sutun * 2 + bosluk, satir * 2 + bosluk, 80, duzenle, karoAc, ara, cikar, tasi,
                            Modifier.zIndex(if (ilk.numara == surukle) 1f else 0f).surukleme(ilk.numara))
                        Column(ust(yan), verticalArrangement = Arrangement.spacedBy(bosluk)) {
                            yan.forEachIndexed { i, f -> Karo(f, false, sutun, satir, 140 + 60 * i, duzenle, karoAc, ara, cikar, tasi,
                                Modifier.zIndex(if (f.numara == surukle) 1f else 0f).surukleme(f.numara)) }
                        }
                    }
                    favoriler.drop(3).chunked(3).forEachIndexed { r, grup ->
                        Row(ust(grup), horizontalArrangement = Arrangement.spacedBy(bosluk)) {
                            grup.forEachIndexed { i, f ->
                                Karo(f, false, sutun, satir, 260 + 60 * (r * 3 + i), duzenle, karoAc, ara, cikar, tasi,
                                    Modifier.zIndex(if (f.numara == surukle) 1f else 0f).surukleme(f.numara))
                            }
                        }
                    }
                }
            }
        }

        if (sik.isNotEmpty()) {
            Row(
                Modifier.padding(top = 32.dp, start = 22.dp, end = 22.dp, bottom = 4.dp).fillMaxWidth().yuksel(450),
                verticalAlignment = Alignment.Bottom
            ) {
                Text(stringResource(R.string.sik_arananlar).uppercase(), style = BolumBasligi, modifier = Modifier.weight(1f))
                if (gizlenen.isNotEmpty()) Text(stringResource(R.string.sik_geri_getir), style = yazi(12.sp, 700, Renk.Nane),
                    modifier = Modifier.padding(end = 10.dp).clip(RoundedCornerShape(10.dp))
                        .basinca(0.95f, { com.erkan.hat.SikArananlar.sifirla() }).padding(horizontal = 6.dp, vertical = 2.dp))
                Text(stringResource(R.string.son_90_gun), style = yazi(12.sp, 600, Renk.Soluk2))
            }
            val enCok = sik.first().second.toFloat()
            sik.forEachIndexed { i, (k, adet) ->
                // Sola kaydırınca listeden kaldırılır (arama geçmişi silinmez).
                androidx.compose.runtime.key(numaraAnahtari(k.numara)) {
                    KaydirSil({ com.erkan.hat.SikArananlar.kaldir(k.numara) }, zemin = Renk.Sayfa) {
                        SikSatir(i + 1, k.ad.ifBlank { adBul(k.numara) }.ifBlank { k.numara }, adet, adet / enCok, 500 + 60 * i,
                            { kisiAc(k.numara) }, { ara(k.numara) })
                    }
                }
            }
        }
        Spacer(Modifier.height(AltBosluk + 60.dp))
    }
    // Uzun basınca düzenleme açılır (sil, sürükleyerek sırala); "Bitti" yalnız o sırada, altta görünür.
    androidx.activity.compose.BackHandler(duzenle) { duzenle = false }
    if (duzenle && favoriler.isNotEmpty()) Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 92.dp + LocalAltEk.current), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier.height(42.dp).clip(RoundedCornerShape(21.dp)).background(Renk.Nane)
                .border(1.dp, Renk.Cizgi, RoundedCornerShape(21.dp)).basinca(0.94f, { duzenle = !duzenle })
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(stringResource(R.string.bitti), style = yazi(14.sp, 800, Renk.NaneKoyu))
        }
    }
    KucukBaslik(kucukBaslik, stringResource(R.string.sekme_favoriler), Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Karo(
    f: Favori, buyuk: Boolean, en: Dp, boy: Dp, gecikme: Int, duzenle: Boolean,
    kisiAc: (String) -> Unit, ara: (String) -> Unit, cikar: (String) -> Unit, tasi: (String, Int) -> Unit,
    ek: Modifier = Modifier,
) {
    val renk = Renk.kisi(f.ad)
    val giris = remember { Animatable(0f) }
    LaunchedEffect(Unit) { giris.animateTo(1f, tween(600, gecikme, Yay)) }
    val sekil = RoundedCornerShape(26.dp)
    Box(
        ek.size(en, boy)
            .graphicsLayer {
                alpha = giris.value
                translationY = (1f - giris.value) * 20.dp.toPx()
                val s = 0.92f + 0.08f * giris.value
                scaleX = s; scaleY = s
            }
            .clip(sekil).background(renk)
            .basinca(0.97f, { if (!duzenle) kisiAc(f.numara) }, f.ad)
    ) {
        val foto = kisiFotosu(f.ad, f.numara)
        if (foto != null) {
            // Fotoğraflı kişide karo yalnız fotoğraftır.
            androidx.compose.foundation.Image(foto, null, Modifier.matchParentSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        } else {
            // Köşeden taşan büyük, soluk baş harfler.
            Text(bashHarfler(f.ad), style = yazi(if (buyuk) 150.sp else 64.sp, 900, Color(0x470A0A0A), (-4).sp),
                maxLines = 1, softWrap = false,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = if (buyuk) (-34).dp else (-14).dp))
        }
        // Ad karoda yazılmaz (fotoğraf ya da baş harfler yeter); erişilebilirlik için dokunma etiketinde durur.
        // Karonun üstünde ayrı arama düğmesi yok: dokununca kişi kartı açılır, oradan aranır.
        if (duzenle) {
            Box(
                Modifier.align(Alignment.TopStart).padding(10.dp).size(30.dp).clip(CircleShape).background(Renk.Siyah10)
                    .clickable { cikar(f.numara) },
                contentAlignment = Alignment.Center
            ) { Ikon(Simge.EKSI, Renk.KirmiziAcik, 14.dp, kalinlik = 3f) }
        }
    }
}

@Composable
private fun SikSatir(sira: Int, ad: String, adet: Int, oran: Float, gecikme: Int, ac: () -> Unit, ara: () -> Unit) {
    val dolum = remember { Animatable(0f) }
    LaunchedEffect(Unit) { dolum.animateTo(1f, tween(800, gecikme, Yay)) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = ac).padding(horizontal = 22.dp, vertical = 12.dp)
            .yuksel(gecikme, sureMs = 450),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("$sira", style = yazi(13.sp, 900, Renk.Soluk2), modifier = Modifier.width(18.dp))
        Avatar(ad, 44.dp, yaziBoyutu = 15.sp, kalinlik = 800)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row {
                Text(ad, style = yazi(15.sp, 700), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.arama_sayisi, adet), style = yazi(12.sp, 700, Renk.Soluk))
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Renk.Yuzey2)) {
                Box(Modifier.fillMaxWidth(oran).fillMaxHeight().graphicsLayer {
                    scaleX = dolum.value; transformOrigin = TransformOrigin(0f, 0.5f)
                }.clip(RoundedCornerShape(2.dp)).background(Renk.kisi(ad)))
            }
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi2, CircleShape)
                .basinca(0.88f, ara, stringResource(R.string.ara) + " " + ad),
            contentAlignment = Alignment.Center
        ) { Ikon(Simge.TELEFON, Renk.Nane, 18.dp, dolu = true) }
    }
}
