package com.erkan.hat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.KisiKaydi
import com.erkan.hat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Kişi fotoğrafını kare kırpma (54b): iki parmakla yakınlaştır, sürükleyerek ortala. Çıktı rehberin kabul ettiği en büyük
 * boyutta ([sinir]) JPEG'dir; listede yuvarlak görünecek alan kesikli çizgiyle gösterilir.
 */
@Composable
internal fun FotoKirpma(uri: android.net.Uri, sinir: Int, modifier: Modifier, geri: () -> Unit, yenidenCek: () -> Unit,
                        galeri: () -> Unit, tamam: (ByteArray) -> Unit) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var donus by remember(uri) { mutableStateOf(0) }
    // null: yükleniyor; içi null: açılamadı.
    val sonuc by produceState<Result<android.graphics.Bitmap?>?>(null, uri) {
        value = Result.success(withContext(Dispatchers.IO) { KisiKaydi.goruntuAc(ctx, uri) })
    }
    val acilamadi = sonuc != null && sonuc?.getOrNull() == null
    val bmp = remember(sonuc, donus) {
        val b = sonuc?.getOrNull() ?: return@remember null
        if (donus == 0) b else android.graphics.Bitmap.createBitmap(b, 0, 0, b.width, b.height,
            android.graphics.Matrix().apply { postRotate(donus.toFloat()) }, true)
    }
    val resim = remember(bmp) { bmp?.asImageBitmap() }
    var yakin by remember(bmp) { mutableFloatStateOf(1f) }
    var kayma by remember(bmp) { mutableStateOf(Offset.Zero) }
    var isleniyor by remember { mutableStateOf(false) }
    // Son çizimdeki ölçüler (çerçeve solu, üstü, kenarı, ölçek, resim solu, üstü): Tamam'da kırpılacak alan için.
    val olcu = remember { FloatArray(6) }

    Column(modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(bottom = 24.dp)) {
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Renk.Kart).basinca(0.9f, geri, stringResource(R.string.geri)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.GERI, Renk.Metin, 20.dp, kalinlik = 2.2f) }
                Text2(stringResource(R.string.kirp_baslik), Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (bmp == null || isleniyor) Renk.Yuzey2 else Renk.Nane)
                    .basinca(0.95f, {
                        val b = bmp ?: return@basinca
                        if (isleniyor || olcu[2] <= 0f) return@basinca
                        isleniyor = true
                        val x = ((olcu[0] - olcu[4]) / olcu[3]).toInt()
                        val y = ((olcu[1] - olcu[5]) / olcu[3]).toInt()
                        val kenar = (olcu[2] / olcu[3]).toInt()
                        kapsam.launch {
                            val v = withContext(Dispatchers.Default) { runCatching { KisiKaydi.kareKirp(b, x, y, kenar, sinir) }.getOrNull() }
                            isleniyor = false
                            if (v != null) tamam(v)
                        }
                    }).padding(horizontal = 18.dp, vertical = 10.dp)) {
                    androidx.compose.material3.Text(stringResource(R.string.tamam),
                        style = yazi(14.5.sp, 800, if (bmp == null || isleniyor) Renk.Soluk else Renk.NaneKoyu))
                }
            }
            BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.Black)) {
                val yogunluk = LocalDensity.current
                val en = with(yogunluk) { maxWidth.toPx() }
                val boyDp = if (maxWidth < 420.dp) maxWidth else 420.dp
                val boy = with(yogunluk) { boyDp.toPx() }
                val kenar = minOf(en, boy) * 0.86f
                val kare = Rect(Offset((en - kenar) / 2f, (boy - kenar) / 2f), Size(kenar, kenar))
                if (resim == null) Box(Modifier.fillMaxWidth().height(boyDp), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text(stringResource(if (acilamadi) R.string.kirp_hata else R.string.kirp_yukleniyor),
                        style = yazi(13.sp, 600, Renk.Soluk))
                } else {
                    val taban = maxOf(kenar / resim.width, kenar / resim.height)
                    fun sinirla(o: Offset, z: Float): Offset {
                        val s = taban * z
                        val mx = ((resim.width * s - kenar) / 2f).coerceAtLeast(0f)
                        val my = ((resim.height * s - kenar) / 2f).coerceAtLeast(0f)
                        return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
                    }
                    Canvas(Modifier.fillMaxWidth().height(boyDp).pointerInput(resim, kenar) {
                        detectTransformGestures { _, kay, z, _ ->
                            val yeni = (yakin * z).coerceIn(1f, 8f)
                            yakin = yeni
                            kayma = sinirla(kayma + kay, yeni)
                        }
                    }) {
                        val s = taban * yakin
                        val dw = resim.width * s; val dh = resim.height * s
                        val sol = Offset(kare.center.x + kayma.x - dw / 2f, kare.center.y + kayma.y - dh / 2f)
                        olcu[0] = kare.left; olcu[1] = kare.top; olcu[2] = kare.width; olcu[3] = s; olcu[4] = sol.x; olcu[5] = sol.y
                        drawImage(resim, srcOffset = IntOffset.Zero, srcSize = IntSize(resim.width, resim.height),
                            dstOffset = IntOffset(sol.x.toInt(), sol.y.toInt()), dstSize = IntSize(dw.toInt(), dh.toInt()),
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium)
                        // Çerçeve dışı karartılır.
                        val p = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(Offset.Zero, size)); addRect(kare)
                        }
                        drawPath(p, Color.Black.copy(alpha = 0.55f))
                        drawRect(Color.White.copy(alpha = 0.9f), kare.topLeft, kare.size, style = Stroke(2.dp.toPx()))
                        for (i in 1..2) {
                            val x = kare.left + kare.width * i / 3f; val y = kare.top + kare.height * i / 3f
                            drawLine(Color.White.copy(alpha = 0.25f), Offset(x, kare.top), Offset(x, kare.bottom), 1.dp.toPx())
                            drawLine(Color.White.copy(alpha = 0.25f), Offset(kare.left, y), Offset(kare.right, y), 1.dp.toPx())
                        }
                        drawCircle(Renk.Nane.copy(alpha = 0.9f), kare.width / 2f, kare.center,
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
                    }
                    val b = bmp
                    if (b != null) {
                        val cikti = minOf(sinir, (kenar / (taban * yakin)).toInt())
                        androidx.compose.material3.Text(stringResource(R.string.kirp_boyut, b.width, b.height, cikti),
                            style = yazi(11.sp, 800, Color.White), modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                                .clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
            Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KirpDugmesi("⟲ " + stringResource(R.string.kirp_dondur)) { donus = (donus + 270) % 360 }
                KirpDugmesi("⤢ " + stringResource(R.string.kirp_sigdir)) { yakin = 1f; kayma = Offset.Zero }
                Spacer(Modifier.weight(1f))
                KirpDugmesi("📷 " + stringResource(R.string.kirp_yeniden), yenidenCek)
                KirpDugmesi("🖼 " + stringResource(R.string.kirp_galeri), galeri)
            }
            androidx.compose.material3.Text(stringResource(R.string.kirp_aciklama), style = yazi(11.5.sp, 500, Renk.Soluk),
                modifier = Modifier.padding(top = 10.dp, start = 4.dp))
        }
    }
}

@Composable
private fun Text2(metin: String, modifier: Modifier) =
    androidx.compose.material3.Text(metin, style = yazi(20.sp, 800, Renk.Metin), modifier = modifier)

@Composable
private fun KirpDugmesi(ad: String, tikla: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Renk.YuzeyCam).border(1.dp, Renk.Cizgi2, RoundedCornerShape(10.dp))
        .basinca(0.95f, tikla).padding(horizontal = 11.dp, vertical = 8.dp)) {
        androidx.compose.material3.Text(ad, style = yazi(12.sp, 800, Renk.Metin))
    }
}
