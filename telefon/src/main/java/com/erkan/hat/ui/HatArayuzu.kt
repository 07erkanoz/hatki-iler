package com.erkan.hat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.Hatlar
import com.erkan.hat.R
import com.erkan.hat.SimHat

/** Hattın yuva numarası, hattın renginde küçük rozet. Tek hat varsa hiçbir şey çizmez. */
@Composable
fun HatRozeti(hatKimligi: String?, modifier: Modifier = Modifier, boyut: Dp = 17.dp) {
    val liste by Hatlar.liste.collectAsState()
    if (liste.size < 2) return
    val hat = liste.firstOrNull { it.kimlik == hatKimligi } ?: return
    HatNumarasi(hat, modifier, boyut)
}

@Composable
fun HatNumarasi(hat: SimHat, modifier: Modifier = Modifier, boyut: Dp = 17.dp) {
    val renk = Color(hat.renk)
    Box(modifier.height(boyut).widthIn(min = boyut).clip(RoundedCornerShape(boyut * 0.35f)).background(renk.copy(alpha = 0.2f))
        .padding(horizontal = boyut * 0.28f), contentAlignment = Alignment.Center) {
        Text("${hat.sira}", style = yazi((boyut.value * 0.6f).sp, 800, renk), maxLines = 1)
    }
}

/**
 * "Hangi hatla?" sayfası: alttan açılır, hatlar renk ve numaralarıyla listelenir. "Bu kişi için hep bu hattı kullan"
 * işaretliyse seçim kişiye kaydedilir. Hem Hat'ın kendi sorusu hem Android'in hat seçimi beklediği aramalar için.
 */
@Composable
fun HatSecimSayfasi(numara: String, secenekler: List<SimHat>, sec: (SimHat, Boolean) -> Unit, vazgec: () -> Unit) {
    val ad = com.erkan.hat.Telefon.kisiAdi(numara) ?: numaraBicimi(numara)
    var hatirla by remember(numara) { mutableStateOf(Hatlar.kisiyeOzel) }
    val giris = remember { Animatable(0f) }
    LaunchedEffect(Unit) { giris.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 380f)) }
    BackHandler(onBack = vazgec)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f * giris.value))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = vazgec)) {
        Column(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(8.dp).widthIn(max = 520.dp).fillMaxWidth()
                .graphicsLayer { translationY = (1f - giris.value) * size.height }
                .clip(RoundedCornerShape(32.dp)).background(Renk.KartOpak).border(1.dp, Renk.Cizgi, RoundedCornerShape(32.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(38.dp, 4.5.dp).clip(RoundedCornerShape(3.dp))
                .background(Renk.Soluk.copy(alpha = 0.4f)))
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Avatar(ad, 46.dp, numara = numara)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hat_secim_baslik, ad), style = yazi(16.sp, 700, Renk.Metin), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text(numaraBicimi(numara), style = yazi(12.5.sp, 500, Renk.Soluk))
                }
            }
            Text(stringResource(R.string.hangi_hatla).uppercase(), style = BolumBasligi,
                modifier = Modifier.padding(top = 18.dp, bottom = 8.dp, start = 2.dp))
            val onerilen = Hatlar.kisiHatti(numara)?.kimlik ?: Hatlar.sonKullanilan
            val dokunma = androidx.compose.ui.platform.LocalHapticFeedback.current
            secenekler.forEachIndexed { i, hat ->
                val renk = Color(hat.renk)
                val vurgulu = hat.kimlik == onerilen
                // Satırlar sırayla alttan kayarak gelir.
                val satirGiris = remember { Animatable(0f) }
                LaunchedEffect(Unit) { kotlinx.coroutines.delay(60L + i * 60L); satirGiris.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f)) }
                val sekil = RoundedCornerShape(20.dp)
                Row(
                    Modifier.padding(bottom = 8.dp).fillMaxWidth()
                        .graphicsLayer { alpha = satirGiris.value; translationY = (1f - satirGiris.value) * 24.dp.toPx() }
                        .clip(sekil).background(if (vurgulu) renk.copy(alpha = 0.10f) else Renk.Yuzey2)
                        .border(1.dp, if (vurgulu) renk.copy(alpha = 0.5f) else Color.Transparent, sekil)
                        .basinca(0.97f, {
                            dokunma.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            sec(hat, hatirla)
                        }, hat.ad).padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HatNumarasi(hat, boyut = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(hat.ad, style = yazi(15.5.sp, 700, Renk.Metin), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false))
                            if (hat.esim) Text("eSIM", style = yazi(10.sp, 800, renk), modifier = Modifier.clip(RoundedCornerShape(6.dp))
                                .background(renk.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                        val alt = listOfNotNull(numaraBicimi(hat.numara).takeIf { hat.numara.isNotBlank() },
                            if (vurgulu) stringResource(R.string.giden_son) else null).joinToString(" · ")
                        if (alt.isNotBlank()) Text(alt, style = yazi(12.5.sp, 500, if (vurgulu) renk else Renk.Soluk), maxLines = 1)
                    }
                    Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(renk),
                        contentAlignment = Alignment.Center) { Ikon(Simge.TELEFON, Renk.Siyah10, 16.dp, dolu = true) }
                }
            }
            Row(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { hatirla = !hatirla }
                .padding(vertical = 8.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(if (hatirla) Renk.Nane else Renk.Yuzey2),
                    contentAlignment = Alignment.Center) { if (hatirla) Ikon(Simge.TAMAM, Renk.NaneKoyu, 15.dp, kalinlik = 3f) }
                Text(stringResource(R.string.hat_hatirla), style = yazi(13.5.sp, 600, Renk.Metin))
            }
        }
    }
}
