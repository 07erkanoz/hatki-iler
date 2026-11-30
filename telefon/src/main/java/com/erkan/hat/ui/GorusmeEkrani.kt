package com.erkan.hat.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.erkan.hat.R
import com.erkan.hat.SesCikisi
import com.erkan.hat.SesCikisiDurumu
import com.erkan.hat.SesTuru
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Süren görüşme: kişi, süre, akan dalga, mikrofon / hoparlör / tuşlar ve bitir. Gelen ekranındaki halka ve renklerle
 * aynı dil. Işıma, düğme biçimi ve avatar boyu Ayarlar'dan seçilir ([Gorunum]).
 */
@Composable
internal fun GorusmeEkrani(
    ad: String, numara: String, baglandi: Boolean, baglanma: Long, sessiz: Boolean,
    sessizDegistir: () -> Unit, tusGonder: ((Char) -> Unit)?, bitir: () -> Unit,
    sesCikisi: SesCikisiDurumu = SesCikisiDurumu(), sesCikisiSec: ((String) -> Unit)? = null,
    ek: com.erkan.hat.Ek = com.erkan.hat.Ek(), beklet: (() -> Unit)? = null, aramaEkle: (() -> Unit)? = null,
    degistir: (() -> Unit)? = null, birlestir: (() -> Unit)? = null,
    tusIstegi: Int = 0, tusIstegiTamamlandi: () -> Unit = {},
    hd: Boolean = false, wifi: Boolean = false,
) {
    val renk = Renk.kisi(ad)
    val isik = when (Gorunum.isima) { Isima.KISI -> renk; Isima.TEMA -> Renk.Nane; Isima.YOK -> null }
    val sekil = if (Gorunum.yuvarlak) CircleShape else RoundedCornerShape(24.dp)
    val avatar = if (Gorunum.buyukAvatar) 148.dp else 96.dp
    var gecen by remember { mutableLongStateOf(0L) }
    LaunchedEffect(baglandi, baglanma) {
        if (baglandi) while (true) {
            gecen = if (baglanma > 0) ((System.currentTimeMillis() - baglanma) / 1000).coerceAtLeast(0) else gecen + 1
            delay(1000)
        }
    }
    var tuslar by remember { mutableStateOf(false) }
    var basilan by remember { mutableStateOf("") }
    LaunchedEffect(tusIstegi) {
        if (tusIstegi != 0) {
            tuslar = true
            tusIstegiTamamlandi()
        }
    }
    BackHandler(tuslar) { tuslar = false }

    var gorunur by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        gorunur = true
        onPauseOrDispose { gorunur = false }
    }
    val nefes = if (gorunur && !tuslar) rememberInfiniteTransition(label = "gorusme")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "n")
    else null
    // Görüşme sürerken avatar ve ışıma yavaşça nefes alır; mikrofon kapalıyken durgunlaşır.
    fun seviye() = if (!baglandi) 0f else (if (sessiz) 0.06f else 0.18f) *
        (1f + sin((nefes?.value ?: 0f) * 2 * PI.toFloat()))

    // Son 48 değer; dalga sağdan akar.
    val dalga = remember { mutableStateListOf<Float>().apply { repeat(48) { add(0f) } } }
    LaunchedEffect(baglandi, sessiz, gorunur, tuslar) {
        if (!gorunur || tuslar || !baglandi) return@LaunchedEffect
        if (sessiz) {
            for (i in dalga.indices) dalga[i] = 0.04f
            return@LaunchedEffect
        }
        var t = 0f
        while (true) {
            delay(70); t += 0.07f
            val v = (0.18f + 0.22f * sin(t * 3.1f) * sin(t * 1.7f + 1f) + 0.12f * sin(t * 7.3f)).coerceIn(0.02f, 0.7f)
            dalga.removeAt(0); dalga.add(v)
        }
    }

    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        if (isik != null) Canvas(Modifier.fillMaxWidth().height(520.dp)) {
            val seviye = seviye()
            val c = Offset(size.width / 2, 250.dp.toPx())
            val r = 230.dp.toPx() * (1f + 0.25f * seviye)
            drawCircle(Brush.radialGradient(listOf(isik.copy(alpha = 0.22f + 0.2f * seviye), Color.Transparent), c, r), r, c)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.padding(top = 14.dp, start = 20.dp, end = 20.dp).fillMaxWidth().yuksel(),
                verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(Renk.Yuzey.copy(alpha = 0.8f))
                        .border(1.dp, Renk.Cizgi, RoundedCornerShape(16.dp)).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CanliNokta(if (baglandi) Renk.Nane else Renk.Sari)
                    Text(hatEtiketi(), style = yazi(12.sp, 700, Renk.Metin2))
                }
            }
            val ustBosluk by animateDpAsState(if (tuslar) 18.dp else 54.dp, label = "ub")
            Column(Modifier.fillMaxWidth().padding(top = ustBosluk), horizontalAlignment = Alignment.CenterHorizontally) {
                // Tuş takımı açıkken avatar ve dalga gizlenir; tuşlar ve düğmeler ekrana sığar.
                AnimatedVisibility(!tuslar, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(avatar + 48.dp)) {
                        val hareket = nefes?.value ?: 0f
                        val a = 0.5f * (1f - hareket)
                        drawCircle((isik ?: renk).copy(alpha = a * (0.4f + seviye())), radius = size.minDimension / 2 * (0.8f + 0.2f * hareket),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                    }
                    Box(Modifier.size(avatar).graphicsLayer { val s = 1f + 0.05f * seviye(); scaleX = s; scaleY = s }
                        .shadow(30.dp, CircleShape, ambientColor = isik ?: renk, spotColor = isik ?: renk).clip(CircleShape)) {
                        Avatar(ad, avatar, yaziBoyutu = (avatar.value * 0.31f).sp, yaziRengi = Color(0xFF0A1A24), kalinlik = 900, numara = numara)
                    }
                }
                Spacer(Modifier.height(26.dp))
                }
                }
                Text(ad, style = yazi(32.sp, 900, Renk.Metin, (-0.7).sp), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp).yuksel(80, 22.dp, 550))
                Text(numaraBicimi(numara), style = yazi(15.sp, 600, Renk.Soluk), modifier = Modifier.padding(top = 8.dp).yuksel(120))
                Spacer(Modifier.height(18.dp))
                val durum = when {
                    !baglandi -> stringResource(R.string.araniyor)
                    ek.beklemede -> stringResource(R.string.beklemede)
                    else -> sure(gecen)
                }
                val durumRengi by animateColorAsState(if (baglandi) Renk.Nane else Renk.Soluk, label = "dr")
                Text(durum, style = yazi(if (baglandi) 22.sp else 15.sp, 800, durumRengi, 0.5.sp),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
                if (baglandi && (hd || wifi)) {
                    Row(Modifier.padding(top = 10.dp, start = 16.dp, end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (hd) GorusmeRozeti(stringResource(R.string.gorusme_hd))
                        if (wifi) GorusmeRozeti(stringResource(R.string.gorusme_wifi))
                    }
                }
            }

            AnimatedVisibility(!tuslar, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Canvas(Modifier.padding(top = 30.dp, start = 28.dp, end = 28.dp).fillMaxWidth().height(64.dp)) {
                val n = dalga.size
                val adim = size.width / n
                val orta = size.height / 2
                for (i in 0 until n) {
                    val v = dalga[i]
                    val h = (4.dp.toPx() + v * size.height * 0.9f) / 2
                    val a = 0.25f + 0.75f * (i.toFloat() / n)
                    drawLine(Renk.Nane.copy(alpha = a), Offset(i * adim + adim / 2, orta - h), Offset(i * adim + adim / 2, orta + h),
                        3.dp.toPx(), StrokeCap.Round)
                }
            }
            }

            // İkinci arama: bekleyen (ya da süren) öteki arama; dokununca ona geçilir.
            if (ek.diger != null && !tuslar) {
                val digerAd = com.erkan.hat.Telefon.kisiAdi(ek.diger) ?: numaraBicimi(ek.diger)
                Row(
                    Modifier.padding(top = 18.dp, start = 28.dp, end = 28.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, RoundedCornerShape(20.dp))
                        .then(if (degistir != null) Modifier.basinca(0.97f, degistir, stringResource(R.string.degistir)) else Modifier)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Ikon(Simge.BEKLET, Renk.Sari, 18.dp, kalinlik = 2.6f)
                    Column(Modifier.weight(1f)) {
                        Text(digerAd, style = yazi(15.sp, 700), maxLines = 1)
                        Text(stringResource(R.string.beklemede), style = yazi(12.sp, 600, Renk.Soluk))
                    }
                    if (degistir != null) Text(stringResource(R.string.degistir), style = yazi(13.sp, 800, Renk.Nane))
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(tuslar, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut() + slideOutVertically { it / 3 }) {
                Column(Modifier.padding(horizontal = 46.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(basilan.takeLast(18), style = yazi(24.sp, 700, Renk.Metin), modifier = Modifier.height(32.dp))
                    listOf("123", "456", "789", "*0#").forEach { s ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            s.forEach { d ->
                                Box(Modifier.weight(1f).height(56.dp).clip(if (Gorunum.yuvarlak) RoundedCornerShape(28.dp) else RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                                    .basinca(0.92f, { basilan += d; tusGonder?.invoke(d) }, d.toString()),
                                    contentAlignment = Alignment.Center) { Text(d.toString(), style = yazi(24.sp, 600)) }
                            }
                        }
                    }
                }
            }

            // Bekletme, arama ekleme ve birleştirme (tuş takımı açıkken gizli).
            if (!tuslar && baglandi && (beklet != null || aramaEkle != null)) Row(
                Modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 8.dp).yuksel(180),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                if (beklet != null && (ek.bekletilebilir || ek.beklemede))
                    Kontrol(Simge.BEKLET, stringResource(if (ek.beklemede) R.string.devam else R.string.beklet), ek.beklemede, sekil, beklet)
                if (birlestir != null && ek.birlesebilir) Kontrol(Simge.BIRLESTIR, stringResource(R.string.birlestir), false, sekil, birlestir)
                else if (aramaEkle != null && ek.diger == null) Kontrol(Simge.ARTI, stringResource(R.string.arama_ekle), false, sekil, aramaEkle)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 18.dp).yuksel(200),
                horizontalArrangement = Arrangement.SpaceEvenly) {
                Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON, stringResource(R.string.mikrofon), sessiz, sekil, sessizDegistir)
                SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec)
                if (tusGonder != null) Kontrol(Simge.AYAR, stringResource(R.string.tuslar), tuslar, sekil, tikla = { tuslar = !tuslar })
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 30.dp, top = 6.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(80.dp).shadow(26.dp, sekil, ambientColor = Renk.Kirmizi, spotColor = Renk.Kirmizi)
                        .clip(sekil).background(Renk.Kirmizi).basinca(0.92f, bitir, stringResource(R.string.bitir)),
                    contentAlignment = Alignment.Center
                ) { Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 32.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f }) }
            }
        }
    }
}

@Composable
private fun GorusmeRozeti(ad: String) {
    Text(ad, style = yazi(12.sp, 700, Renk.Metin2), textAlign = TextAlign.Center,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Renk.Yuzey2)
            .padding(horizontal = 10.dp, vertical = 5.dp))
}

@Composable
private fun SesCikisiKontrolu(
    durum: SesCikisiDurumu, sekil: androidx.compose.ui.graphics.Shape, sec: ((String) -> Unit)?,
) {
    var menuAcik by remember { mutableStateOf(false) }
    val etkin = durum.etkin
    val etkinAd = etkin?.let { sesCikisiAdi(it, aygitAdi = false) } ?: stringResource(R.string.ses_cikisi)
    val menuEtkin = durum.secenekler.isNotEmpty() && sec != null
    val ctx = LocalContext.current
    val hata = stringResource(R.string.ses_cikisi_degismedi)
    LaunchedEffect(durum.hata) {
        if (durum.hata) Toast.makeText(ctx, hata, Toast.LENGTH_SHORT).show()
    }
    LaunchedEffect(menuEtkin) { if (!menuEtkin) menuAcik = false }

    Box {
        Kontrol(
            if (etkin?.tur == SesTuru.AHIZE) Simge.TELEFON else Simge.HOPARLOR,
            etkinAd,
            etkin?.tur == SesTuru.HOPARLOR,
            sekil,
            erisilebilirAd = if (etkin == null) etkinAd else stringResource(R.string.ses_cikisi_etkin, sesCikisiAdi(etkin)),
            tikla = if (menuEtkin) ({ menuAcik = true }) else null,
        )
        DropdownMenu(expanded = menuAcik && menuEtkin, onDismissRequest = { menuAcik = false }, containerColor = Renk.Yuzey2) {
            for (cikis in durum.secenekler) {
                val secili = cikis.kimlik == etkin?.kimlik
                val bekliyor = cikis.kimlik == durum.bekleyen?.kimlik
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(sesCikisiAdi(cikis), style = yazi(15.sp, 600), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (bekliyor) Text(stringResource(R.string.baglaniyor), style = yazi(12.sp, 500, Renk.Soluk))
                        }
                    },
                    modifier = Modifier.semantics { selected = secili },
                    trailingIcon = if (secili) ({ Ikon(Simge.TAMAM, Renk.Nane, 18.dp, kalinlik = 2.6f) }) else null,
                    onClick = {
                        sec?.invoke(cikis.kimlik)
                        menuAcik = false
                    },
                )
            }
        }
    }
}

@Composable
private fun sesCikisiAdi(cikis: SesCikisi, aygitAdi: Boolean = true): String =
    if (aygitAdi && cikis.ad != null) cikis.ad else stringResource(when (cikis.tur) {
        SesTuru.AHIZE -> R.string.ses_ahize
        SesTuru.HOPARLOR -> R.string.hoparlor
        SesTuru.KABLOLU -> R.string.ses_kablolu
        SesTuru.BLUETOOTH -> R.string.ses_bluetooth
        SesTuru.DIGER -> R.string.ses_cikisi
    })

@Composable
private fun Kontrol(
    simge: String, ad: String, acik: Boolean, sekil: androidx.compose.ui.graphics.Shape, tikla: (() -> Unit)?,
    erisilebilirAd: String = ad,
) {
    val zemin by animateColorAsState(if (acik) Renk.Metin else Renk.Yuzey2, label = "kz")
    val on by animateColorAsState(if (acik) Renk.Siyah10 else Renk.Metin, label = "ko")
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(68.dp).clip(sekil).background(zemin).border(1.dp, Renk.Cizgi, sekil)
            .then(if (tikla != null) Modifier.basinca(0.92f, tikla, erisilebilirAd) else Modifier),
            contentAlignment = Alignment.Center) { Ikon(simge, on, 26.dp, kalinlik = 2.2f) }
        Text(ad, style = yazi(12.sp, 700, Renk.Soluk))
    }
}
