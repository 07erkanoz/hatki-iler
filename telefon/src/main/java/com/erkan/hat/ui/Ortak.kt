package com.erkan.hat.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tasarımın cubic-bezier(.2,.8,.2,1) eğrisi. */
val Yay = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/** Tasarımdaki "rise": saydamdan açılıp 14 px aşağıdan yerine gelir. */
/**
 * Ekranın açıldığı an (SystemClock.uptimeMillis). Ekranlar bunu verir; yükselme yalnız açılıştan sonraki
 * kısa sürede oynar. Böylece listeyi kaydırınca ekrana yeniden giren satırlar tekrar canlanmaz.
 * 0: her zaman oynat (tek seferlik ekranlar).
 */
val LocalAcilis = androidx.compose.runtime.compositionLocalOf { 0L }

fun Modifier.yuksel(gecikmeMs: Int = 0, mesafe: Dp = 14.dp, sureMs: Int = 500): Modifier = composed {
    val cagri = LocalCagriHareketi.current
    if (cagri == false) return@composed Modifier
    val acilis = LocalAcilis.current
    val canli = remember { acilis == 0L || android.os.SystemClock.uptimeMillis() - acilis < 700 }
    // Kaydırırken ekrana giren satırlar canlanmaz: animasyon nesnesi ve katman hiç kurulmaz.
    if (!canli) return@composed Modifier
    val a = remember { Animatable(0f) }
    val sure = if (cagri == true) GECIS_MS else sureMs
    val gecikme = if (cagri == true) gecikmeMs / 4 else gecikmeMs
    LaunchedEffect(Unit) { a.animateTo(1f, tween(sure, gecikme, Yay)) }
    graphicsLayer {
        alpha = a.value
        translationY = (1f - a.value) * mesafe.toPx()
    }
}

/** Basınca hafifçe küçülür (tasarımdaki :active scale). */
fun Modifier.basinca(olcek: Float = 0.94f, onClick: () -> Unit, etiket: String? = null): Modifier = composed {
    val k = remember { MutableInteractionSource() }
    val basili by k.collectIsPressedAsState()
    val s by animateFloatAsState(if (basili) olcek else 1f, tween(150), label = "bas")
    this
        .graphicsLayer { scaleX = s; scaleY = s }
        .then(if (etiket != null) Modifier.semantics { contentDescription = etiket } else Modifier)
        .clickable(interactionSource = k, indication = null, role = Role.Button, onClick = onClick)
}

/** Yanıp sönen canlı nokta (livedot): yeşil, çevresine 8 px halka yayar. */
@Composable
fun CanliNokta(renk: Color = Renk.Nane, boyut: Dp = 7.dp) {
    val t = rememberInfiniteTransition(label = "nokta")
    val f by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "f")
    Box(Modifier.size(boyut).drawBehind {
        val p = (f / 0.7f).coerceAtMost(1f)
        val r = size.minDimension / 2
        drawCircle(renk.copy(alpha = 0.55f * (1f - p)), radius = r + 8.dp.toPx() * p)
        drawCircle(renk, radius = r)
    })
}

/** Durağan nokta ve hafif halesi: sürekli açık ekranlarda sonsuz animasyon yerine (kare harcamaz). */
@Composable
fun SabitNokta(renk: Color = Renk.Nane, boyut: Dp = 7.dp) {
    Box(Modifier.size(boyut).drawBehind {
        val r = size.minDimension / 2
        drawCircle(renk.copy(alpha = 0.22f), radius = r + 3.dp.toPx())
        drawCircle(renk, radius = r)
    })
}

/** Yanıp sönen kırmızı nokta (blink). */
@Composable
fun YanipSonen(renk: Color = Renk.Kirmizi, boyut: Dp = 7.dp) {
    val t = rememberInfiniteTransition(label = "yanip")
    val a by t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(boyut).clip(CircleShape).background(renk.copy(alpha = a)))
}

/** Altta görüşme kartı gibi bir katman varken yüzen düğmelerin ek alt boşluğu. */
val LocalAltEk = androidx.compose.runtime.compositionLocalOf { 0.dp }

enum class Sekme { FAVORILER, ARAMALAR, TUSLAR, REHBER, AYARLAR }

/**
 * "Ada" gezinme çubuğu: yüzen hap. Seçili sekme nane kapsül içinde adıyla genişler, diğerleri yalnız simge.
 * Tuş takımı ayrı bir düğmedir ([TusTakimiDugmesi]).
 */
@Composable
fun GezinmeCubugu(secili: Sekme, sec: (Sekme) -> Unit, modifier: Modifier = Modifier) {
    val sekil = RoundedCornerShape(30.dp)
    Row(
        modifier
            .height(60.dp)
            .shadow(18.dp, sekil, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(sekil)
            .background(Renk.Yuzey2.copy(alpha = 0.94f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), sekil)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val r = com.erkan.hat.R.string.sekme_favoriler
        GezinmeOgesi(Simge.YILDIZ, androidx.compose.ui.res.stringResource(r), secili == Sekme.FAVORILER) { sec(Sekme.FAVORILER) }
        GezinmeOgesi(Simge.TELEFON, androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.sekme_aramalar), secili == Sekme.ARAMALAR) { sec(Sekme.ARAMALAR) }
        GezinmeOgesi(Simge.KISI, androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.rehber), secili == Sekme.REHBER) { sec(Sekme.REHBER) }
        GezinmeOgesi(Simge.AYAR, androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.sekme_ayarlar), secili == Sekme.AYARLAR) { sec(Sekme.AYARLAR) }
    }
}

@Composable
private fun GezinmeOgesi(simge: String, ad: String, secili: Boolean, tikla: () -> Unit) {
    val zemin by androidx.compose.animation.animateColorAsState(if (secili) Renk.Nane else Color.Transparent,
        tween(320, easing = Yay), label = "gz")
    val renk by androidx.compose.animation.animateColorAsState(if (secili) Renk.NaneKoyu else Renk.Soluk,
        tween(320, easing = Yay), label = "gr")
    Row(
        Modifier.height(48.dp).widthIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(zemin)
            .basinca(0.92f, tikla, ad)
            .animateContentSize(tween(360, easing = Yay))
            .padding(horizontal = if (secili) 16.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
    ) {
        Ikon(simge, renk, 21.dp, kalinlik = if (secili) 2.4f else 2f)
        if (secili) Text(ad, style = yazi(13.sp, 800, renk), maxLines = 1)
    }
}

/** Ada çubuğunun sağındaki yuvarlak tuş takımı düğmesi: açık zemin, koyu noktalar. */
@Composable
fun TusTakimiDugmesi(tikla: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(54.dp)
            .shadow(18.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(CircleShape)
            .background(Renk.Metin)
            .basinca(0.92f, tikla, androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.tuslar)),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(22.dp).drawBehind {
            val u = size.width / 24f
            val c = Renk.Zemin
            for (y in listOf(5f, 11f, 17f)) for (x in listOf(6f, 12f, 18f)) drawCircle(c, 1.8f * u, Offset(x * u, y * u))
            drawCircle(c, 1.4f * u, Offset(12f * u, 22f * u))
        })
    }
}

/** Kenarlıklı yuvarlak geri / eylem düğmesi (44 px). */
@Composable
fun YuvarlakDugme(simge: String, etiket: String, zemin: Color = Renk.Yuzey, tikla: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(zemin).border(1.dp, Renk.Cizgi, CircleShape)
            .basinca(0.92f, tikla, etiket),
        contentAlignment = Alignment.Center
    ) { Ikon(simge, Renk.Metin, 20.dp, kalinlik = 2.2f) }
}

/**
 * Altta, sol köşede geri düğmesi. Samsung'un üst dokunmatiği bozuk olduğundan geri düğmeleri üstte değil
 * başparmağın eriştiği yerde durur.
 */
@Composable
fun AltGeri(geri: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.navigationBarsPadding().padding(start = 18.dp, bottom = 22.dp).size(54.dp)
            .shadow(14.dp, CircleShape).clip(CircleShape).background(Renk.Yuzey2).border(1.dp, Renk.Cizgi, CircleShape)
            .basinca(0.92f, geri, androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.geri)),
        contentAlignment = Alignment.Center
    ) { Ikon(Simge.GERI, Renk.Metin, 22.dp, kalinlik = 2.4f) }
}

/** Sayıyı mm:ss biçimine çevirir. */
fun sure(sn: Long): String = "%02d:%02d".format(sn / 60, sn % 60)

/** Saati yazılmış dakika: "12 dk", "1 sa 4 dk". */
fun sureMetni(sn: Int): String = when {
    sn <= 0 -> "—"
    sn < 60 -> "$sn sn"
    sn < 3600 -> "${sn / 60} dk"
    else -> "${sn / 3600} sa ${(sn % 3600) / 60} dk"
}

/** Kaydırılabilir alt boşluk için ortak değer: gezinme çubuğu + kenar. */
val AltBosluk = 120.dp

@Suppress("unused")
private val kullan = FastOutSlowInEasing

/** Arama ekranlarındaki hat etiketi: operatör adı, bilinmiyorsa "Hat". */
@Composable
fun hatEtiketi(): String {
    val ad = androidx.compose.runtime.remember { com.erkan.hat.Telefon.hatAdi() }
    return ad.ifBlank { androidx.compose.ui.res.stringResource(com.erkan.hat.R.string.hat) }
}
