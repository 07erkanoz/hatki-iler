package com.erkan.hat.ui

import android.content.ContentValues
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.erkan.hat.Foto
import com.erkan.hat.KisiKaydi
import com.erkan.hat.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Kişi fotoğrafı tam ekran (mockup 80): iki parmakla yakınlaştırma, çift dokunuşla büyütme, aşağı kaydırınca kapanma.
 * Altta cam çubukta İndir (Resimler/Hat), Değiştir (galeri, kamera, kaldır; yalnız yazılabilir hesaplarda) ve Paylaş.
 */
@Composable
internal fun FotoGoruntuleyici(ad: String, numara: String, kisiId: Long, kapat: () -> Unit) {
    val ctx = LocalContext.current
    val kapsam = rememberCoroutineScope()
    val surum by Foto.surum.collectAsState()
    // Tam boy veri: indirme ve paylaşma küçültülmeden yapılır; ekranda en çok 2048 piksel çizilir.
    val veri by produceState<ByteArray?>(null, kisiId, surum) { value = withContext(Dispatchers.IO) { Foto.tamVeri(kisiId) } }
    val resim by produceState<ImageBitmap?>(null, veri) {
        val v = veri
        value = if (v == null) null else withContext(Dispatchers.Default) {
            runCatching {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                android.graphics.BitmapFactory.decodeByteArray(v, 0, v.size, o)
                var oran = 1
                while (maxOf(o.outWidth, o.outHeight) / (oran * 2) >= 2048) oran *= 2
                android.graphics.BitmapFactory.decodeByteArray(v, 0, v.size,
                    android.graphics.BitmapFactory.Options().apply { inSampleSize = oran })?.asImageBitmap()
            }.getOrNull()
        }
    }
    val degistirilebilir by produceState(false, kisiId) {
        value = withContext(Dispatchers.IO) { KisiKaydi.fotoDegistirilebilir(ctx, kisiId) }
    }
    val fotoSiniri by produceState(720) { value = withContext(Dispatchers.IO) { KisiKaydi.fotoSiniri(ctx) } }
    var menu by remember { mutableStateOf(false) }
    var kirpilacak by remember { mutableStateOf<android.net.Uri?>(null) }
    var cekimDosyasi by remember { mutableStateOf<android.net.Uri?>(null) }

    val bildir: (Int) -> Unit = { Toast.makeText(ctx, ctx.getString(it), Toast.LENGTH_SHORT).show() }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) kirpilacak = u }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { tamam -> if (tamam) kirpilacak = cekimDosyasi }
    fun galeridenSec() = galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    fun fotoCek() = runCatching {
        val d = java.io.File(ctx.cacheDir, "foto").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".dosya",
            java.io.File(d, "cekim-${System.currentTimeMillis()}.jpg"))
        cekimDosyasi = u
        kamera.launch(u)
    }.onFailure { bildir(R.string.kamera_yok) }

    fun indir() {
        val v = veri ?: return
        kapsam.launch {
            val tamam = withContext(Dispatchers.IO) {
                runCatching {
                    val ad2 = (ad.ifBlank { numara }).replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "kisi" }
                    val d = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, "$ad2-${System.currentTimeMillis()}.jpg")
                        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/Hat")
                    }
                    val u = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, d) ?: return@runCatching false
                    val yazildi = runCatching { ctx.contentResolver.openOutputStream(u)?.use { it.write(v) } != null }.getOrDefault(false)
                    // Yazılamadıysa galeride boş bir resim kalmasın.
                    if (!yazildi) runCatching { ctx.contentResolver.delete(u, null, null) }
                    yazildi
                }.getOrDefault(false)
            }
            bildir(if (tamam) R.string.foto_indirildi else R.string.foto_indirilemedi)
        }
    }

    fun paylas() {
        val v = veri ?: return
        runCatching {
            val d = java.io.File(ctx.cacheDir, "foto").apply { mkdirs() }
            val f = java.io.File(d, "paylas-$kisiId.jpg").apply { writeBytes(v) }
            val u = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".dosya", f)
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/jpeg")
                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun kaydet(foto: ByteArray) {
        kirpilacak = null
        kapsam.launch {
            val tamam = withContext(Dispatchers.IO) { KisiKaydi.fotoDegistir(ctx, kisiId, foto) }
            bildir(if (tamam) R.string.foto_degisti else R.string.foto_degismedi)
        }
    }

    fun kaldir() {
        menu = false
        kapsam.launch {
            val tamam = withContext(Dispatchers.IO) { KisiKaydi.fotoKaldir(ctx, kisiId) }
            if (tamam) kapat() else bildir(R.string.foto_degismedi)
        }
    }

    Dialog(onDismissRequest = { if (kirpilacak != null) kirpilacak = null else kapat() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val k = kirpilacak
        if (k != null) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0F15))) {
                FotoKirpma(k, fotoSiniri, Modifier.fillMaxSize().statusBarsPadding()
                    .navigationBarsPadding().padding(horizontal = 16.dp),
                    geri = { kirpilacak = null }, yenidenCek = { fotoCek() }, galeri = { galeridenSec() }, ad = ad) { kaydet(it) }
            }
            return@Dialog
        }
        val olcek = remember { Animatable(1f) }
        val kayma = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
        val asagi = remember { Animatable(0f) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            // Arkada aynı fotoğraf bulanık ve karartılmış: tema ne olursa olsun cam çubuklar okunur.
            resim?.let {
                Image(it, null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.2f; scaleY = 1.2f }
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(36.dp) else Modifier), contentScale = ContentScale.Crop)
            }
            val karartma = if (Build.VERSION.SDK_INT >= 31) 0.5f else 0.8f
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (asagi.value / 900f).coerceIn(0f, 0.5f) }
                .background(Color.Black.copy(alpha = karartma)))
            Box(Modifier.fillMaxSize()
                .fotoHareketleri(kapsam, olcek, kayma, asagi, { resim?.let { IntSize(it.width, it.height) } }, kapat),
                contentAlignment = Alignment.Center) {
                val r = resim
                val donusum = Modifier.graphicsLayer {
                    scaleX = olcek.value; scaleY = olcek.value
                    translationX = kayma.value.x; translationY = kayma.value.y + asagi.value
                    alpha = 1f - (asagi.value / 1200f).coerceIn(0f, 0.6f)
                }
                if (r != null) Image(r, ad, Modifier.fillMaxWidth().then(donusum), contentScale = ContentScale.Fit)
                else Box(donusum) { Avatar(ad, 220.dp, CircleShape, 76.sp, Color(0xFF0A1A24), 800, numara = numara) }
            }
            // Üst: ad, numara ve kapat.
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ad, style = yazi(19.sp, 800, Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (numara.isNotBlank()) Text(numaraBicimi(numara), style = yazi(12.5.sp, 600, Color(0xFFB8C2CC)))
                }
                Box(Modifier.size(44.dp).fotoCami(CircleShape).basinca(0.92f, kapat, stringResource(R.string.kapat)),
                    contentAlignment = Alignment.Center) { Ikon(Simge.KAPAT, Color.White, 18.dp) }
            }
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(start = 18.dp, end = 18.dp, bottom = 18.dp).widthIn(max = 520.dp)) {
                if (menu) Column(Modifier.padding(bottom = 12.dp).fillMaxWidth().fotoCami(RoundedCornerShape(22.dp)).padding(vertical = 6.dp)) {
                    MenuSatiri("🖼️", stringResource(R.string.foto_galeri), Color.White) { menu = false; galeridenSec() }
                    MenuSatiri("📷", stringResource(R.string.foto_kamera), Color.White) { menu = false; fotoCek() }
                    if (resim != null) MenuSatiri("🗑️", stringResource(R.string.foto_kaldir), Color(0xFFFF9B9B)) { kaldir() }
                }
                Row(Modifier.fillMaxWidth().fotoCami(RoundedCornerShape(28.dp)).padding(vertical = 12.dp, horizontal = 6.dp)) {
                    if (veri != null) CamEylem(Modifier.weight(1f), "⬇️", stringResource(R.string.foto_indir), Color.White) { indir() }
                    if (degistirilebilir) CamEylem(Modifier.weight(1f), "✏️",
                        stringResource(if (resim != null) R.string.foto_degistir else R.string.foto_ekle), Renk.Nane) { menu = !menu }
                    if (veri != null) CamEylem(Modifier.weight(1f), "↗️", stringResource(R.string.paylas), Color.White) { paylas() }
                }
            }
        }
    }
}

/** Kaymanın sınırı: fotoğraf [olcek] ile büyüyünce kutunun dışına taşan kadarı; sığan yönde kaymaz, ortada durur. */
internal fun fotoKaymasi(kayma: Offset, olcek: Float, kutu: IntSize, resim: IntSize?): Offset {
    val oran = if (resim == null || resim.width <= 0 || resim.height <= 0) null
        else minOf(kutu.width / resim.width.toFloat(), kutu.height / resim.height.toFloat())
    val en = (if (oran != null) resim!!.width * oran else kutu.width.toFloat()) * olcek
    val boy = (if (oran != null) resim!!.height * oran else kutu.height.toFloat()) * olcek
    val x = ((en - kutu.width) / 2f).coerceAtLeast(0f)
    val y = ((boy - kutu.height) / 2f).coerceAtLeast(0f)
    return Offset(kayma.x.coerceIn(-x, x), kayma.y.coerceIn(-y, y))
}

/**
 * Fotoğrafın bütün hareketleri tek yerde (ayrı algılayıcılar birbirinin parmağını kesiyordu): iki parmakla
 * yakınlaştırma, büyükken tek parmakla gezdirme, normal boydayken aşağı çekip kapatma, çift dokunuşla büyütme.
 */
internal fun Modifier.fotoHareketleri(
    kapsam: CoroutineScope, olcek: Animatable<Float, *>, kayma: Animatable<Offset, *>, asagi: Animatable<Float, *>,
    resim: () -> IntSize?, kapat: () -> Unit,
): Modifier = this
    .pointerInput(Unit) {
        detectTapGestures(onDoubleTap = { yer ->
            val hedef = if (olcek.value > 1.05f) 1f else 2.5f
            val fark = yer - Offset(size.width / 2f, size.height / 2f)
            val yeni = if (hedef == 1f) Offset.Zero else fotoKaymasi(fark * (1f - hedef), hedef, size, resim())
            kapsam.launch { olcek.animateTo(hedef) }
            kapsam.launch { kayma.animateTo(yeni) }
        })
    }
    .pointerInput(Unit) {
        val kapanma = 90.dp.toPx()
        fun hemen(is_: suspend () -> Unit) { kapsam.launch(start = CoroutineStart.UNDISPATCHED) { is_() } }
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var tur = 0 // 0 belli değil, 1 yakınlaştırma / gezdirme, 2 aşağı çekip kapatma
            var toplam = Offset.Zero
            var toplamOlcek = 1f
            var iptal = false
            do {
                val e = awaitPointerEvent()
                if (e.changes.any { it.isConsumed }) { iptal = true; break }
                val parmak = e.changes.count { it.pressed }
                val pan = e.calculatePan()
                val buyume = e.calculateZoom()
                toplam += pan
                toplamOlcek *= buyume
                if (tur == 0) {
                    val acilma = abs(1 - toplamOlcek) * e.calculateCentroidSize(useCurrent = false)
                    val kaydi = toplam.getDistance() > viewConfiguration.touchSlop
                    if (acilma > viewConfiguration.touchSlop || (kaydi && (parmak >= 2 || olcek.value > 1.02f))) tur = 1
                    else if (kaydi && parmak == 1 && abs(toplam.y) > abs(toplam.x)) tur = 2
                }
                // Aşağı çekerken ikinci parmak gelirse yakınlaştırmaya geçer.
                if (tur == 2 && parmak >= 2) { tur = 1; kapsam.launch { asagi.animateTo(0f) } }
                if (tur == 1) {
                    val eski = olcek.value
                    val yeni = (eski * buyume).coerceIn(1f, 5f)
                    val odak = e.calculateCentroid(useCurrent = false)
                    val merkez = if (odak == Offset.Unspecified) Offset.Zero else odak - Offset(size.width / 2f, size.height / 2f)
                    // Parmakların altındaki nokta yerinde kalır.
                    val yer = fotoKaymasi((kayma.value - merkez) * (yeni / eski) + merkez + pan, yeni, size, resim())
                    hemen { olcek.snapTo(yeni) }
                    hemen { kayma.snapTo(yer) }
                } else if (tur == 2) {
                    val yeni = (asagi.value + pan.y).coerceAtLeast(0f)
                    hemen { asagi.snapTo(yeni) }
                }
                if (tur != 0) e.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (e.changes.any { it.pressed })
            if (tur == 2) { if (!iptal && asagi.value > kapanma) kapat() else kapsam.launch { asagi.animateTo(0f) } }
        }
    }

/** Görüntüleyicinin cam zemini: yarı saydam beyaz, ince açık kenar (arkadaki bulanık fotoğraf görünür). */
private fun Modifier.fotoCami(sekil: androidx.compose.ui.graphics.Shape): Modifier =
    this.clip(sekil).background(Color.White.copy(alpha = 0.12f)).border(1.dp, Color.White.copy(alpha = 0.2f), sekil)

@Composable
private fun CamEylem(modifier: Modifier, simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).basinca(0.94f, tikla, ad).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(renk.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text(simge, style = yazi(20.sp, 600, renk))
        }
        Text(ad, style = yazi(12.5.sp, 700, renk), modifier = Modifier.padding(top = 6.dp), maxLines = 1)
    }
}

@Composable
private fun MenuSatiri(simge: String, ad: String, renk: Color, tikla: () -> Unit) {
    Row(Modifier.fillMaxWidth().basinca(0.98f, tikla, ad).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(simge, style = yazi(16.sp, 600, renk), modifier = Modifier.width(30.dp))
        Text(ad, style = yazi(14.5.sp, 650, renk))
    }
}
