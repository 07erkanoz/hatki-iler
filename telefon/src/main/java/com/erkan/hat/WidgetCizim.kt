package com.erkan.hat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.erkan.hat.ui.Gorunum
import com.erkan.hat.ui.Renk
import com.erkan.hat.ui.bashHarfler
import kotlin.math.ceil
import kotlin.math.sqrt

/** Çizilmiş resim ve ekrandaki boyu (dp). */
internal class WResim(val bmp: Bitmap, val en: Float, val boy: Float)

private val avatarRenkleri = listOf(0xFFF5C2A8, 0xFFA8D8F5, 0xFFD7C2F5, 0xFFC9F5A8, 0xFFF5E1A8, 0xFFF5A8C4, 0xFFA8F5E0)

/**
 * Widget'ın yazı, avatar ve zemin resimleri. Widget'ı ana ekran uygulaması çizer ve başka uygulamanın yazı tipini
 * yüklemez; Hat'ın yazı tipi, iki satırlı adlar ve kenarı düzgün yuvarlak fotoğraflar için bunlar burada resme çizilir.
 *
 * Sistem bir widget'ın bütün boyutlarındaki resimlerin toplamını sınırlar (ekranın yaklaşık 1,5 katı): her resim türünün
 * piksel bütçesi vardır.
 */
internal class WidgetCizim(private val c: Context, val a: WidgetAyari, duvarAcik: Boolean) {
    private val yogunluk = c.resources.displayMetrics.density
    /** Telefonun yazı boyutu ayarı da sayılır. */
    val yaziOlcegi = c.resources.configuration.fontScale * a.yaziOlcegi / 100f
    /** Kendi zemini olmayan biçimler (portre karoları, ayrı kartlar) her zaman koyu yüzey üstündedir. */
    val koyuYazi = a.arka == WArka.ACIK || (a.arka == WArka.SAYDAM && duvarAcik)
    val metin = if (koyuYazi) Color(0xFF111317) else Color(0xFFF4F6F8)
    val soluk = if (koyuYazi) Color(0xFF4C535C) else Color(0xFFB9C2CB)
    val kirmizi = if (koyuYazi) Color(0xFFC4272B) else Color(0xFFFF8A8C)
    val vurgu = a.vurguRengi().let { if (koyuYazi) lerp(it, Color.Black, 0.45f) else it }
    val yesil = if (koyuYazi) Color(0xFF167A41) else Color(0xFF6FD39A)

    private data class YaziAnahtari(val metin: String, val boy: Float, val agirlik: Int, val renk: Int, val en: Int,
        val satir: Int, val hat: Boolean, val golge: Boolean, val yogunluk: Float)

    private fun boya(sp: Float, agirlik: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = sp * yaziOlcegi * yogunluk
        typeface = if (a.hatYazisi) runCatching { ResourcesCompat.getFont(c, when {
            agirlik >= 800 -> R.font.manrope_800; agirlik >= 700 -> R.font.manrope_700
            agirlik >= 600 -> R.font.manrope_600; else -> R.font.manrope_500
        }) }.getOrNull() ?: Typeface.DEFAULT else if (android.os.Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, agirlik, false)
            else Typeface.DEFAULT
    }

    /** Kişi adının ağırlığı; [ek] yardımcı yazılar için. */
    fun agirlik(ek: Boolean = false) = if (ek) intArrayOf(500, 500, 600)[a.kalinlik] else intArrayOf(500, 600, 800)[a.kalinlik]

    /** [sp] boyundaki bir satırın yüksekliği (dp). */
    fun satirBoyu(sp: Float) = sp * yaziOlcegi * 1.37f
    fun yaziEni(metin: String, sp: Float, agirlik: Int) = boya(sp, agirlik).measureText(metin) / yogunluk

    /** Adların en uzun sözcüğü [en] dp'ye sığacak boy; hepsi aynı boyda kalsın diye ortaktır, %72'nin altına inmez. */
    fun sigacakSp(adlar: List<String>, sp: Float, en: Float): Float {
        val uzun = adlar.flatMap { it.split(' ') }.maxOfOrNull { yaziEni(it, sp, agirlik()) } ?: return sp
        return if (uzun <= en) sp else sp * (en / uzun * 0.99f).coerceAtLeast(0.72f)
    }

    /** Yazıyı en çok [en] dp genişlikte, en çok [satir] satırda çizer; sığmayan "…" ile biter. */
    fun yazi(metin: String, sp: Float, agirlik: Int, renk: Color, en: Float, satir: Int = 1): WResim {
        val sinir = (en * yogunluk).toInt().coerceAtLeast(8)
        val golge = a.arka == WArka.SAYDAM && !koyuYazi
        val anahtar = YaziAnahtari(metin, sp * yaziOlcegi, agirlik, renk.toArgb(), sinir, satir, a.hatYazisi, golge, yogunluk)
        yazilar.get(anahtar)?.let { return it }
        val p = boya(sp, agirlik).apply {
            color = renk.toArgb()
            // Saydam widget'ta yazı duvar kâğıdının açık yerinde de okunsun.
            if (golge) setShadowLayer(2.5f * yogunluk, 0f, 0.5f * yogunluk, 0xA0000000.toInt())
        }
        val pay = if (golge) ceil(3f * yogunluk).toInt() else 1
        val tek = if (satir == 1) TextUtils.ellipsize(metin, p, sinir.toFloat(), TextUtils.TruncateAt.END).toString()
            // Sığmayan sözcük ortadan bölünmesin, "…" ile bitsin.
            else metin.split(' ').joinToString(" ") { TextUtils.ellipsize(it, p, sinir.toFloat(), TextUtils.TruncateAt.END) }
        val d = StaticLayout.Builder.obtain(tek, 0, tek.length, p, if (satir == 1) sinir + 4 else sinir)
            .setAlignment(if (satir == 1) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(satir).setEllipsize(TextUtils.TruncateAt.END).setIncludePad(false).setLineSpacing(0f, if (satir > 1) 0.9f else 1f).build()
        val sol = (0 until d.lineCount).minOfOrNull { d.getLineLeft(it) } ?: 0f
        val sag = (0 until d.lineCount).maxOfOrNull { d.getLineRight(it) } ?: 1f
        val b = Bitmap.createBitmap(ceil(sag - sol).toInt().coerceIn(1, sinir + 4) + 2 * pay, d.height.coerceAtLeast(1) + 2 * pay, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { translate(pay - sol, pay.toFloat()); d.draw(this) }
        return WResim(b, b.width / yogunluk, b.height / yogunluk).also { yazilar.put(anahtar, it) }
    }

    /** Bir türdeki [adet] resmin toplamı [butce] pikseli aşmayacak ölçek (piksel/dp). */
    private fun olcek(en: Float, boy: Float, adet: Int, butce: Float) = minOf(yogunluk, sqrt(butce / (en * boy * adet).coerceAtLeast(1f)))

    private fun sekil(r: RectF, kose: Float) = Path().apply { addRoundRect(r, kose, kose, Path.Direction.CW) }

    /** Fotoğraf (kırpılıp doldurulur) ya da renkli zeminde baş harfler. */
    private fun kisiCiz(cv: Canvas, k: WKisi, r: RectF, harfOrani: Float, harfAlti: Float = r.bottom) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val f = k.foto
        if (f != null) {
            val o = maxOf(r.width() / f.width, r.height() / f.height)
            val en = r.width() / o; val boy = r.height() / o
            // Dikey fazlalık üstten az kesilir: portrede yüz üst yarıdadır.
            val x = (f.width - en) / 2f; val y = (f.height - boy) * 0.3f
            cv.drawBitmap(f, Rect(x.toInt(), y.toInt(), ceil(x + en).toInt().coerceAtMost(f.width), ceil(y + boy).toInt().coerceAtMost(f.height)), r, p)
            return
        }
        val renk = Color(avatarRenkleri[(k.ad.hashCode() and 0x7fffffff) % avatarRenkleri.size])
        p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, lerp(renk, Color.White, 0.12f).toArgb(),
            lerp(renk, Color.Black, 0.22f).toArgb(), Shader.TileMode.CLAMP)
        cv.drawRect(r, p)
        val y = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = lerp(renk, Color.Black, 0.72f).toArgb(); textAlign = Paint.Align.CENTER; textSize = minOf(r.width(), r.height()) * harfOrani
            typeface = runCatching { ResourcesCompat.getFont(c, R.font.manrope_800) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        }
        cv.drawText(bashHarfler(k.ad), r.centerX(), (r.top + harfAlti) / 2f - (y.ascent() + y.descent()) / 2f, y)
    }

    private fun noktaCiz(cv: Canvas, x: Float, y: Float, r: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = if (koyuYazi) 0xFFFFFFFF.toInt() else 0xFF10141A.toInt(); cv.drawCircle(x, y, r, p)
        p.color = 0xFFFF5D5F.toInt(); cv.drawCircle(x, y, r * 0.76f, p)
    }

    /** Kişi resmi: [koseOrani] 0,5 yuvarlak. [nokta]: bugün cevapsız araması var. */
    fun avatar(k: WKisi, boy: Float, koseOrani: Float, nokta: Boolean, adet: Int): Bitmap {
        val px = (boy * olcek(boy, boy, adet, 400_000f)).toInt().coerceAtLeast(24)
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val r = RectF(0f, 0f, px.toFloat(), px.toFloat())
        yuvarlakCiz(b, cv, r, px * koseOrani) { kisiCiz(it, k, r, 0.36f) }
        if (nokta) { val n = (px * 0.13f).coerceAtLeast(8f); noktaCiz(cv, px - n, n, n) }
        return b
    }

    /** Portre karosu: fotoğraf karoyu doldurur, ad altta koyulaşan zeminin üstünde. */
    fun portre(k: WKisi, en: Float, boy: Float, ad: String?, sp: Float, nokta: Boolean, adet: Int): Bitmap {
        val o = olcek(en, boy, adet, 700_000f)
        val b = Bitmap.createBitmap((en * o).toInt().coerceAtLeast(8), (boy * o).toInt().coerceAtLeast(8), Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); val r = RectF(0f, 0f, b.width.toFloat(), b.height.toFloat())
        yuvarlakCiz(b, cv, r, minOf(a.kose * 0.8f * o, minOf(r.width(), r.height()) / 2f)) { t ->
            val y = ad?.let { yazi(it, sp, agirlik(), Color.White, en - 18f, if (satirBoyu(sp) * 1.9f > boy * 0.5f) 1 else 2) }
            val yb = (y?.boy ?: 0f) * o
            // Baş harfler adın üstünde kalan yere ortalanır.
            kisiCiz(t, k, r, 0.3f, r.bottom - yb)
            if (y != null) {
                t.drawRect(r, Paint().apply { shader = LinearGradient(0f, r.bottom - yb - 34f * o, 0f, r.bottom, 0, 0xD9000000.toInt(), Shader.TileMode.CLAMP) })
                val sol = (r.width() - y.en * o) / 2f
                t.drawBitmap(y.bmp, null, RectF(sol, r.bottom - yb - 8f * o, sol + y.en * o, r.bottom - 8f * o),
                    Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            }
        }
        if (nokta) noktaCiz(cv, r.right - 14f * o, 14f * o, 7.5f * o)
        return b
    }

    /** İçeriği kenarı yumuşak (dişsiz) yuvarlak köşeyle çizer. */
    private fun yuvarlakCiz(b: Bitmap, cv: Canvas, r: RectF, kose: Float, ciz: (Canvas) -> Unit) {
        val ham = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        ciz(Canvas(ham))
        cv.drawPath(sekil(r, kose), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.BitmapShader(ham, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) })
    }

    /** Widget'ın zemini: yuvarlak köşe, tema geçişi ve isteğe bağlı ince çerçeve. */
    fun zemin(en: Float, boy: Float): Bitmap {
        val o = olcek(en, boy, 1, 400_000f)
        val b = Bitmap.createBitmap((en * o).toInt().coerceAtLeast(8), (boy * o).toInt().coerceAtLeast(8), Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val kalem = if (a.cerceve) o else 0f
        val r = RectF(kalem / 2, kalem / 2, b.width - kalem / 2, b.height - kalem / 2)
        val kose = minOf(a.kose * o, minOf(r.width(), r.height()) / 2f)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val renk = a.zemin()
        if (a.arka == WArka.HAT) {
            // Hat'ın Mica havası: köşeden yayılan tema (ya da duvar kâğıdı) rengi, temanın zeminine iner.
            val hava = lerp((if (Gorunum.arkaPlan == com.erkan.hat.ui.ArkaPlan.DUZ) null else Gorunum.duvarRenkleri.firstOrNull()) ?: a.vurguRengi(),
                renk.copy(alpha = 1f), 0.68f).copy(alpha = renk.alpha)
            p.shader = RadialGradient(0f, 0f, maxOf(b.width, b.height) * 1.05f, hava.toArgb(), renk.toArgb(), Shader.TileMode.CLAMP)
        } else p.color = renk.toArgb()
        cv.drawPath(sekil(r, kose), p)
        if (a.cerceve) cv.drawPath(sekil(r, kose), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = kalem; color = if (koyuYazi) 0x1F000000 else 0x24FFFFFF })
        return b
    }

    companion object {
        /** Aynı yazı widget'ın farklı boyutlarında tek resimdir (sistem yinelenen resmi bir kez sayar). */
        private val yazilar = object : LruCache<YaziAnahtari, WResim>(3 * 1024 * 1024) {
            override fun sizeOf(key: YaziAnahtari, value: WResim) = value.bmp.byteCount
        }

        /** Duvar kâğıdı açık renkli mi (saydam widget'ta koyu yazı gerekir). */
        fun duvarAcik(c: Context): Boolean = android.os.Build.VERSION.SDK_INT >= 31 && runCatching {
            val r = android.app.WallpaperManager.getInstance(c).getWallpaperColors(android.app.WallpaperManager.FLAG_SYSTEM)
            r != null && r.colorHints and android.app.WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
        }.getOrDefault(false)
    }
}

/** "2 Asliye Hukuk Ali" → "2 Asliye": sayıyla başlayan adlarda ilk sözcük tek başına bir şey anlatmaz. Numara kısaltılmaz. */
internal fun kisaAd(ad: String): String {
    if (ad.none { it.isLetter() }) return ad
    val p = ad.trim().split(Regex("\\s+"))
    return if (p.size > 1 && p[0].none { it.isLetter() }) p.take(2).joinToString(" ") else p[0]
}
