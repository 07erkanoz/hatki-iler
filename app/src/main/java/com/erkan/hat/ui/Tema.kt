package com.erkan.hat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erkan.hat.R

/** Tasarımdaki renkler (tasarim klasöründeki .dc.html dosyaları). */
object Renk {
    val Zemin = Color(0xFF000000)
    val Yuzey = Color(0xFF0E0E10)
    val Yuzey2 = Color(0xFF121215)
    val Kart = Color(0xFF0C0C0E)
    val Cizgi = Color(0xFF26262B)
    val Cizgi2 = Color(0xFF1F1F23)
    val Cizgi3 = Color(0xFF1C1C20)
    val Basili = Color(0xFF26262B)
    val Metin = Color(0xFFF4F4F5)
    val Metin2 = Color(0xFFD4D4D8)
    val Soluk = Color(0xFFA1A1AA)
    val Soluk2 = Color(0xFF8B8B94)
    val Nane = Color(0xFF7CF5C9)
    val NaneKoyu = Color(0xFF04130D)
    val Kirmizi = Color(0xFFFF5A5A)
    val KirmiziAcik = Color(0xFFFF8A8A)
    val KirmiziKoyu = Color(0xFF1A0505)
    val Rozet = Color(0xFFFF6B6B)
    val Mavi = Color(0xFF9DB4FF)
    val Sari = Color(0xFFF5D76E)
    val Bebek = Color(0xFFA8D8F5)
    val Siyah10 = Color(0xFF0A0A0A)

    /** Kişi kartlarının renkleri; ada göre sabit seçilir. */
    val kisiler = listOf(
        Color(0xFFF5C2A8), Color(0xFFA8D8F5), Color(0xFFD7C2F5), Color(0xFFC9F5A8),
        Color(0xFFF5E1A8), Color(0xFFF5A8C4), Color(0xFFA8F5E0)
    )

    fun kisi(ad: String): Color =
        if (ad.isBlank() || ad.first().isDigit() || ad.first() == '+') Color(0xFF3A3A40)
        else kisiler[(ad.hashCode() and 0x7fffffff) % kisiler.size]
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun inter(w: Int) = Font(R.font.inter, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700), inter(800), inter(900))

fun yazi(boyut: TextUnit, kalinlik: Int = 600, renk: Color = Renk.Metin, aralik: TextUnit = TextUnit.Unspecified) =
    TextStyle(fontFamily = Inter, fontSize = boyut, fontWeight = FontWeight(kalinlik), color = renk, letterSpacing = aralik)

/** Bölüm başlığı: 13 px, kalın, büyük harf, aralıklı. */
val BolumBasligi = TextStyle(fontFamily = Inter, fontSize = 13.sp, fontWeight = FontWeight(700), color = Renk.Soluk,
    letterSpacing = 1.04.sp)

fun bashHarfler(ad: String): String {
    if (ad.isBlank() || ad.first().isDigit() || ad.first() == '+') return "#"
    val p = ad.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return if (p.size == 1) p[0].take(1).uppercase() else (p[0].take(1) + p.last().take(1)).uppercase()
}

/** Tasarımdaki satır içi SVG simgeleri (24×24 bakış kutusu). */
object Simge {
    const val TELEFON = "M22 16.9v3a2 2 0 0 1-2.2 2 19.8 19.8 0 0 1-8.6-3.1 19.5 19.5 0 0 1-6-6A19.8 19.8 0 0 1 2.1 4.2 2 2 0 0 1 4.1 2h3a2 2 0 0 1 2 1.7c.1.9.4 1.8.7 2.7a2 2 0 0 1-.5 2.1L8 9.8a16 16 0 0 0 6 6l1.3-1.3a2 2 0 0 1 2.1-.4c.9.3 1.8.6 2.7.7a2 2 0 0 1 1.7 2z"
    const val MESAJ = "M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"
    const val YILDIZ = "m12 2 3.1 6.3 6.9 1-5 4.9 1.2 6.8L12 17.8 5.8 21l1.2-6.8-5-4.9 6.9-1z"
    const val ARA = "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14 M20 20l-3.5-3.5"
    const val GERI = "m15 18-6-6 6-6"
    const val GELEN_OK = "M17 7 7 17 M16 17H7V8"
    const val GIDEN_OK = "M7 17 17 7 M8 7h9v9"
    const val CEVAPSIZ_OK = "M3 7l6 6 4-4 8 8 M3 12V7h5"
    const val KOPYALA = "M11 9h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-8a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2z M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"
    const val KISI = "M12 4a4 4 0 1 0 0 8a4 4 0 1 0 0-8 M4 21a8 8 0 0 1 16 0"
    const val SIL = "M21 4H8l-7 8 7 8h13a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2z M18 9l-6 6 M12 9l6 6"
    const val AYAR = "M4 6h10 M18 6h2 M16 4a2 2 0 1 0 0 4a2 2 0 1 0 0-4 M4 12h4 M12 12h8 M10 10a2 2 0 1 0 0 4a2 2 0 1 0 0-4 M4 18h12 M18 16a2 2 0 1 0 0 4a2 2 0 1 0 0-4"
    const val SESSIZ = "M11 5 6 9H2v6h4l5 4V5z M23 9l-6 6 M17 9l6 6"
    const val SAAT = "M12 5a8 8 0 1 0 0 16a8 8 0 1 0 0-16 M12 9v4l2 2 M5 3 2 6 M22 6l-3-3"
    const val MIKROFON = "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3z M19 10v2a7 7 0 0 1-14 0v-2 M12 19v3"
    const val MIKROFON_KAPALI = "M2 2l20 20 M9 9v3a3 3 0 0 0 5.1 2.1 M15 9.3V5a3 3 0 0 0-5.9-.6 M17 16.9A7 7 0 0 1 5 12v-2 M19 10v2a7 7 0 0 1-.1 1.2 M12 19v3"
    const val HOPARLOR = "M11 5 6 9H2v6h4l5 4V5z M15.5 8.5a5 5 0 0 1 0 7 M19 5a10 10 0 0 1 0 14"
    const val EKSI = "M5 12h14"
    const val TELEFON_KUCUK = "M9.5 2h5A2.5 2.5 0 0 1 17 4.5v15a2.5 2.5 0 0 1-2.5 2.5h-5A2.5 2.5 0 0 1 7 19.5v-15A2.5 2.5 0 0 1 9.5 2z M11 18h2"
    const val UYARI = "M12 9v4 M12 17h.01 M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z"
    const val TAMAM = "M20 6 9 17l-5-5"
    const val WIFI = "M5 12.6a10 10 0 0 1 14 0 M8.5 16.1a5 5 0 0 1 7 0 M2 8.8a15 15 0 0 1 20 0 M12 20h.01"
}

@Composable
fun ikon(yol: String, dolu: Boolean = false, kalinlik: Float = 2f): ImageVector = remember(yol, dolu, kalinlik) {
    ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        addPath(
            pathData = addPathNodes(yol),
            pathFillType = PathFillType.NonZero,
            fill = if (dolu) SolidColor(Color.White) else null,
            stroke = if (dolu) null else SolidColor(Color.White),
            strokeLineWidth = if (dolu) 0f else kalinlik,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

@Composable
fun Ikon(yol: String, renk: Color, boyut: Dp = 22.dp, dolu: Boolean = false, kalinlik: Float = 2f, modifier: Modifier = Modifier) {
    Icon(ikon(yol, dolu, kalinlik), contentDescription = null, tint = renk, modifier = modifier.size(boyut))
}

/**
 * Kişi görseli: Samsung rehberinde fotoğrafı varsa o, yoksa renkli zemin ve baş harfler (tasarımdaki gibi).
 * [numara] verilirse kişi numaradan, verilmezse addan bulunur.
 */
@Composable
fun Avatar(ad: String, boyut: Dp, sekil: Shape = CircleShape, yaziBoyutu: TextUnit = (boyut.value * 0.35f).sp,
           yaziRengi: Color = Renk.Siyah10, kalinlik: Int = 700, modifier: Modifier = Modifier, numara: String? = null) {
    val zemin = Renk.kisi(ad)
    val foto = kisiFotosu(ad, numara)
    Box(
        modifier
            .size(boyut)
            .clip(sekil)
            .background(zemin)
            .background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.18f))),
        contentAlignment = Alignment.Center
    ) {
        if (foto != null) {
            androidx.compose.foundation.Image(foto, null, Modifier.matchParentSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
        } else {
            androidx.compose.material3.Text(bashHarfler(ad), style = yazi(yaziBoyutu, kalinlik, yaziRengi))
        }
        Box(Modifier.matchParentSize().border(1.dp, Color.White.copy(alpha = 0.18f), sekil))
    }
}

@Composable
private fun kisiFotosu(ad: String, numara: String?): androidx.compose.ui.graphics.ImageBitmap? {
    val rehber by com.erkan.hat.Kopru.rehber.collectAsState()
    val surum by com.erkan.hat.Foto.surum.collectAsState()
    val kisi = remember(ad, numara, rehber) {
        (numara?.let { com.erkan.hat.Kopru.kisiBul(it) } ?: com.erkan.hat.Kopru.kisiAdla(ad))?.takeIf { it.foto && it.kisiId > 0 }
    } ?: return null
    val hazir = com.erkan.hat.Foto.bellekte(kisi.kisiId)
    val b by produceState(hazir, kisi.kisiId, surum) {
        if (value == null) value = withContext(Dispatchers.IO) { com.erkan.hat.Foto.yukle(kisi.kisiId) }
    }
    return b
}

val Yuvarlak16 = RoundedCornerShape(16.dp)
val Yuvarlak22 = RoundedCornerShape(22.dp)
val Yuvarlak26 = RoundedCornerShape(26.dp)
