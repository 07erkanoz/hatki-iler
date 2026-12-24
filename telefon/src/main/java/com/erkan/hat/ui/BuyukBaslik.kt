package com.erkan.hat.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.unit.toSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * One UI büyük başlık yüksekliği: üstte nefes alacak kadar boşluk, ama sayfa boş görünmeyecek kadar sığ. Okunacak içerik aşağı iner, başparmak
 * listeye kolay uzanır. Kısa pencerelerde (kapak ekranı yatay, bölünmüş ekran) küçülür.
 */
@Composable
fun buyukBaslikBoyu(): Dp {
    // Telefonda ekranın ~%17'si; Fold iç ekranında (geniş ve uzun) başlık daha sığ tutulur, liste hemen başlar.
    val y = LocalConfiguration.current
    val oran = if (y.screenWidthDp >= 600) 0.11f else 0.17f
    return (y.screenHeightDp * oran).dp.coerceIn(104.dp, 170.dp)
}

/**
 * Listenin ilk öğesi olarak konan büyük başlık: altta iri başlık, altında özet. Kaydırıldıkça hafifçe solar ve
 * yukarı kayar; yerini [KucukBaslik] alır.
 */
@Composable
fun BuyukBaslik(
    baslik: String, modifier: Modifier = Modifier, solma: () -> Float = { 0f },
    ust: (@Composable () -> Unit)? = null, ozet: (@Composable () -> Unit)? = null,
    sag: (@Composable () -> Unit)? = null,
) {
    Column(
        // En az bu kadar yüksek; içerik (hat satırı + başlık + özet) sığmazsa kutu uzar, yazı kesilmez.
        modifier.fillMaxWidth().statusBarsPadding().heightIn(min = buyukBaslikBoyu())
            .graphicsLayer { val s = solma(); alpha = 1f - s; translationY = s * 40f }
            .padding(start = 24.dp, end = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.Bottom,
    ) {
        ust?.let { Box(Modifier.padding(bottom = 8.dp)) { it() } }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(baslik, style = yazi(38.sp, 800, Renk.Metin, (-1.2).sp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).yuksel())
            sag?.invoke()
        }
        ozet?.let { Box(Modifier.padding(top = 4.dp).yuksel(60)) { it() } }
    }
}

/**
 * Üste yapışan çubukların zemini. Mica'da arkadaki Mica'nın kendi parçasını çizer: liste altında kaybolur, ayrı koyu
 * bir şerit görünmez.
 */
@Composable
internal fun Modifier.cubukZemini(): Modifier {
    var konum by remember { mutableStateOf(Offset.Zero) }
    var kok by remember { mutableStateOf(Size.Zero) }
    val mica = Gorunum.saydam && Gorunum.arkaPlan == ArkaPlan.MICA
    return if (mica) clipToBounds()
        .onGloballyPositioned { c -> konum = c.positionInRoot(); kok = c.findRootCoordinates().size.toSize() }
        .drawBehind { if (kok != Size.Zero) translate(-konum.x, -konum.y) { micaCiz(Gorunum.koyuluk / 100f, kok) } }
    else background(Renk.Cubuk)
}

/** Büyük başlık ekran dışına çıkınca üstte beliren ince çubuk (One UI daraltılmış başlık). */
@Composable
fun KucukBaslik(gorunur: Boolean, baslik: String, modifier: Modifier = Modifier, sag: (@Composable () -> Unit)? = null) {
    AnimatedVisibility(gorunur, modifier, enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 3 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 3 }) {
        Column(Modifier.fillMaxWidth().cubukZemini()) {
            Row(Modifier.statusBarsPadding().height(54.dp).fillMaxWidth().padding(start = 24.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(baslik, style = yazi(20.sp, 800, Renk.Metin, (-0.4).sp), maxLines = 1, modifier = Modifier.weight(1f))
                sag?.invoke()
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Renk.Cizgi))
        }
    }
}

/** Lazy listede büyük başlığın ne kadar kaydığı (0 tam görünür, 1 tamamen geçti) ve küçük başlığın görünürlüğü. */
@Composable
fun LazyListState.baslikDurumu(): Pair<() -> Float, Boolean> {
    val boy = with(LocalDensity.current) { buyukBaslikBoyu().toPx() }
    val solma = { if (firstVisibleItemIndex > 0) 1f else (firstVisibleItemScrollOffset / (boy * 0.8f)).coerceIn(0f, 1f) }
    val kucuk by remember(this, boy) { derivedStateOf { firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > boy * 0.72f } }
    return solma to kucuk
}

@Composable
fun ScrollState.baslikDurumu(): Pair<() -> Float, Boolean> {
    val boy = with(LocalDensity.current) { buyukBaslikBoyu().toPx() }
    val solma = { (value / (boy * 0.8f)).coerceIn(0f, 1f) }
    val kucuk by remember(this, boy) { derivedStateOf { value > boy * 0.72f } }
    return solma to kucuk
}

/** Gruplu kart satırı biçimi: grubun ilk ve son satırı yuvarlak köşeli, aradakiler düz; One UI listeleri gibi. */
fun kartSekli(ilk: Boolean, son: Boolean, r: Dp = 24.dp) = androidx.compose.foundation.shape.RoundedCornerShape(
    topStart = if (ilk) r else 0.dp, topEnd = if (ilk) r else 0.dp,
    bottomStart = if (son) r else 0.dp, bottomEnd = if (son) r else 0.dp,
)
