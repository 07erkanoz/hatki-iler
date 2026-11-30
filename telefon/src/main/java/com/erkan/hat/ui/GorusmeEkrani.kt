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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
    // Ayarlar: düğme biçimi (yuvarlak / köşeli), avatar boyu ve ışıma.
    val sekil = if (Gorunum.yuvarlak) CircleShape else RoundedCornerShape(16.dp)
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

    // Hat: ekranı boydan boya kesen titreşen çizgi. Konuşma gibi patlamalarla genliği değişir; mikrofon kapalıyken
    // ve beklemede düzleşir. Zaman yalnız çizim aşamasında okunur, ekran yeniden oluşturulmaz.
    val beklemede = ek.beklemede
    val cizgiRengi by animateColorAsState(when {
        beklemede -> Renk.Sari
        !baglandi || sessiz -> Renk.Soluk
        else -> Renk.Nane
    }, tween(500), label = "cizgi")
    val genlik = remember { Animatable(0f) }
    val zaman = remember { mutableFloatStateOf(0f) }
    val akiyor = gorunur && !tuslar
    LaunchedEffect(akiyor, baglandi, sessiz, beklemede) {
        if (!akiyor) return@LaunchedEffect
        when {
            beklemede -> { genlik.animateTo(0.02f, tween(600)); return@LaunchedEffect }
            !baglandi -> genlik.animateTo(0.18f, tween(600))
            sessiz -> genlik.animateTo(0.05f, tween(400))
        }
        if (baglandi && !sessiz) while (true) {
            val hedef = if (kotlin.random.Random.nextFloat() < 0.22f) 0.08f else 0.3f + kotlin.random.Random.nextFloat() * 0.7f
            genlik.animateTo(hedef, tween(260 + kotlin.random.Random.nextInt(420)))
            delay(80L + kotlin.random.Random.nextInt(260))
        }
    }
    LaunchedEffect(akiyor, beklemede) {
        if (!akiyor || beklemede) return@LaunchedEffect
        val bas = withFrameMillis { it }
        while (true) withFrameMillis { zaman.floatValue = (it - bas) / 1000f }
    }

    Box(Modifier.fillMaxSize().background(Renk.Zemin)) {
        // Fotoğraflı kişi: ekranın üst yarısında bulanık fotoğraf, aşağı doğru zemine karışır.
        val foto = kisiFotosu(ad, numara)
        if (foto != null) {
            androidx.compose.foundation.Image(foto, null,
                Modifier.fillMaxWidth().fillMaxHeight(0.62f).blur(36.dp).graphicsLayer { alpha = 0.55f },
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.62f).background(Brush.verticalGradient(
                0f to Renk.Zemin.copy(alpha = 0.35f), 0.55f to Renk.Zemin.copy(alpha = 0.55f), 1f to Renk.Zemin)))
        }
        // Fotoğraf yoksa kişinin renginden sağ üst köşeye düşen yumuşak ışık.
        else if (isik != null) Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.86f, 150.dp.toPx())
            val r = 260.dp.toPx()
            drawCircle(Brush.radialGradient(listOf(isik.copy(alpha = 0.16f), Color.Transparent), c, r), r, c)
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Hat etiketi: nokta, operatör ve HD / Wi-Fi tek satırda.
            Row(Modifier.padding(top = 18.dp, start = 24.dp, end = 24.dp).yuksel(),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SabitNokta(if (beklemede) Renk.Sari else if (baglandi) Renk.Nane else Renk.Soluk)
                val etiket = buildList {
                    add(hatEtiketi())
                    if (baglandi && hd) add(stringResource(R.string.gorusme_hd))
                    if (baglandi && wifi) add(stringResource(R.string.gorusme_wifi))
                }.joinToString("  ·  ").uppercase(java.util.Locale.forLanguageTag("tr"))
                Text(etiket, style = yazi(11.sp, 700, if (beklemede) Renk.Sari else Renk.Nane, 1.6.sp), maxLines = 1)
            }

            // Kişi: büyük, sola yaslı ad; sağda fotoğraf ya da harf avatarı.
            Row(Modifier.padding(top = 20.dp, start = 24.dp, end = 24.dp).fillMaxWidth(),
                verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(ad, style = yazi(if (tuslar) 26.sp else 40.sp, 800, Renk.Metin, (-1.2).sp)
                        .copy(lineHeight = if (tuslar) 30.sp else 43.sp),
                        maxLines = if (tuslar) 1 else 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.yuksel(60, 18.dp, 550))
                    if (numaraBicimi(numara) != ad) Text(numaraBicimi(numara), style = yazi(14.sp, 500, Renk.Soluk, 0.3.sp),
                        modifier = Modifier.padding(top = 8.dp).yuksel(110))
                }
                val avatarBoyu by animateDpAsState(if (tuslar) 52.dp else if (Gorunum.buyukAvatar) 84.dp else 60.dp, label = "ab")
                Avatar(ad, avatarBoyu, sekil = RoundedCornerShape(avatarBoyu * 0.3f), numara = numara,
                    modifier = Modifier.yuksel(140))
            }

            Column(Modifier.weight(1f).fillMaxWidth()) {
                if (!tuslar) {
                    Spacer(Modifier.weight(0.8f))
                    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                        val orta = size.height / 2
                        val g = genlik.value
                        val t = zaman.floatValue
                        drawLine(cizgiRengi.copy(alpha = 0.14f), Offset(0f, orta), Offset(size.width, orta), 1.dp.toPx())
                        val yol = Path()
                        val adim = 240
                        for (i in 0..adim) {
                            val x = size.width * i / adim
                            val u = i / adim.toFloat()
                            // Kenarlara doğru sönen zarf; ortada en geniş.
                            val zarf = sin(PI.toFloat() * u)
                            val dalga = sin(u * 42f + t * 6.2f) * sin(u * 9.4f - t * 1.7f + 1f) + 0.39f * sin(u * 126f + t * 11f)
                            val y = orta + zarf * g * dalga * orta * 0.62f
                            if (i == 0) yol.moveTo(x, y) else yol.lineTo(x, y)
                        }
                        drawPath(yol, cizgiRengi.copy(alpha = 0.18f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(yol, cizgiRengi, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
                    }
                    // Süre: iri, ince, sabit genişlikli rakamlar (her saniye kıpırdamaz).
                    Column(Modifier.padding(start = 22.dp, end = 24.dp, top = 2.dp)) {
                        if (beklemede) Text(stringResource(R.string.beklemede).uppercase(java.util.Locale.forLanguageTag("tr")),
                            style = yazi(12.sp, 700, Renk.Sari, 1.6.sp), modifier = Modifier.padding(start = 2.dp))
                        Text(if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                            style = yazi(if (baglandi) 64.sp else 30.sp, 300, if (beklemede) Renk.Sari else if (baglandi) Renk.Metin else Renk.Soluk,
                                (-1.5).sp).copy(fontFeatureSettings = "tnum"),
                            maxLines = 1)
                    }
                    Spacer(Modifier.weight(1f))
                } else {
                    Text(if (baglandi) sure(gecen) else stringResource(R.string.araniyor),
                        style = yazi(15.sp, 600, Renk.Nane, 0.5.sp).copy(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(start = 24.dp, top = 6.dp))
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = 40.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(basilan.takeLast(18), style = yazi(26.sp, 400, Renk.Metin, 1.sp), modifier = Modifier.height(34.dp))
                        listOf("123", "456", "789", "*0#").forEach { s ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                s.forEach { d ->
                                    Box(Modifier.weight(1f).height(56.dp).clip(if (Gorunum.yuvarlak) RoundedCornerShape(28.dp) else RoundedCornerShape(16.dp)).background(Renk.Yuzey2)
                                        .basinca(0.92f, { basilan += d; tusGonder?.invoke(d) }, d.toString()),
                                        contentAlignment = Alignment.Center) { Text(d.toString(), style = yazi(24.sp, 500)) }
                                }
                            }
                        }
                    }
                }

                // İkinci arama: bekleyen (ya da süren) öteki arama; dokununca ona geçilir.
                if (ek.diger != null && !tuslar) {
                    val digerAd = com.erkan.hat.Telefon.kisiAdi(ek.diger) ?: numaraBicimi(ek.diger)
                    Row(
                        Modifier.padding(bottom = 8.dp, start = 20.dp, end = 20.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, RoundedCornerShape(18.dp))
                            .then(if (degistir != null) Modifier.basinca(0.97f, degistir, stringResource(R.string.degistir)) else Modifier)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Ikon(Simge.BEKLET, Renk.Sari, 18.dp, kalinlik = 2.6f)
                        Column(Modifier.weight(1f)) {
                            Text(digerAd, style = yazi(15.sp, 600), maxLines = 1)
                            Text(stringResource(R.string.beklemede), style = yazi(12.sp, 500, Renk.Soluk))
                        }
                        if (degistir != null) Text(stringResource(R.string.degistir), style = yazi(13.sp, 700, Renk.Nane))
                    }
                }
            }

            // Kontroller: beşi de açıkta, sıkı tek bir panelde; açık olan beyaz dolgulu, kullanılamayan soluk.
            Row(
                Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(28.dp))
                    .background(Renk.Yuzey.copy(alpha = 0.7f)).border(1.dp, Renk.Cizgi, RoundedCornerShape(28.dp))
                    .padding(vertical = 12.dp, horizontal = 10.dp).yuksel(200),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Kontrol(if (sessiz) Simge.MIKROFON_KAPALI else Simge.MIKROFON,
                    stringResource(if (sessiz) R.string.sesi_ac else R.string.sessiz_kisa), sessiz, sekil, sessizDegistir)
                SesCikisiKontrolu(sesCikisi, sekil, sesCikisiSec)
                Kontrol(Simge.TUS_TAKIMI, stringResource(R.string.tuslar), tuslar, sekil,
                    kalinlik = 3.2f, tikla = tusGonder?.let { { tuslar = !tuslar } })
                Kontrol(Simge.BEKLET, stringResource(if (beklemede) R.string.devam else R.string.beklet), beklemede, sekil,
                    tikla = beklet?.takeIf { baglandi && (ek.bekletilebilir || beklemede) })
                if (birlestir != null && ek.birlesebilir) Kontrol(Simge.BIRLESTIR, stringResource(R.string.birlestir), false, sekil,
                    tikla = birlestir.takeIf { baglandi })
                else Kontrol(Simge.ARTI, stringResource(R.string.ekle_kisa), false, sekil,
                    tikla = aramaEkle?.takeIf { baglandi && ek.diger == null })
            }
            // Bitir: ortada, kontrol paneliyle aynı hizada kısa kırmızı hap.
            Row(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 14.dp, bottom = 22.dp).width(196.dp).height(58.dp)
                    .clip(RoundedCornerShape(29.dp)).background(Renk.Kirmizi)
                    .basinca(0.95f, bitir, stringResource(R.string.bitir)).padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                Ikon(Simge.TELEFON, Renk.KirmiziKoyu, 24.dp, dolu = true, modifier = Modifier.graphicsLayer { rotationZ = 135f })
                Text(stringResource(R.string.bitir), style = yazi(17.sp, 700, Renk.KirmiziKoyu, 0.2.sp))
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
    val etkinAd = etkin?.let { sesCikisiAdi(it, aygitAdi = false) } ?: stringResource(R.string.ses_kisa)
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
    erisilebilirAd: String = ad, kalinlik: Float = 2.2f,
) {
    val zemin by animateColorAsState(if (acik) Renk.Metin else Renk.Yuzey2, label = "kz")
    val on by animateColorAsState(if (acik) Renk.Siyah10 else Renk.Metin, label = "ko")
    Column(Modifier.width(60.dp).graphicsLayer { alpha = if (tikla == null) 0.35f else 1f },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(50.dp).clip(sekil).background(zemin)
            .then(if (tikla != null) Modifier.basinca(0.92f, tikla, erisilebilirAd) else Modifier.semantics { contentDescription = erisilebilirAd }),
            contentAlignment = Alignment.Center) { Ikon(simge, on, 23.dp, kalinlik = kalinlik) }
        Text(ad, style = yazi(11.sp, 600, Renk.Metin2), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
