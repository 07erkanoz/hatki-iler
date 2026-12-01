package com.erkan.hat

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Uzaktan test için küçük kayıt: uygulama çökerse son hatanın yığın izi, ayrıca yüzer pencere gibi telefonda
 * doğrulanması zor davranışların kısa olay satırları. Ayarlar > Hakkında'da gösterilir ve kopyalanabilir.
 * Kişisel veri yazılmaz (numara, ad yok).
 */
object HataKaydi {
    private lateinit var dizin: File
    private val bicim = SimpleDateFormat("dd.MM HH:mm:ss", Locale.ROOT)
    private const val EN_COK_SATIR = 60

    fun baslat(c: Context) {
        dizin = c.filesDir
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { is_, hata ->
            runCatching {
                File(dizin, "son_hata.txt").writeText(bicim.format(Date()) + " · " + is_.name + "\n" + hata.stackTraceToString().take(12_000))
            }
            onceki?.uncaughtException(is_, hata)
        }
    }

    /** Kısa olay satırı (son [EN_COK_SATIR] satır tutulur). */
    fun olay(mesaj: String) {
        if (!::dizin.isInitialized) return
        runCatching {
            val f = File(dizin, "olaylar.txt")
            val satirlar = (if (f.exists()) f.readLines() else emptyList()) + (bicim.format(Date()) + "  " + mesaj)
            f.writeText(satirlar.takeLast(EN_COK_SATIR).joinToString("\n"))
        }
    }

    fun metin(): String {
        if (!::dizin.isInitialized) return ""
        val hata = File(dizin, "son_hata.txt").takeIf { it.exists() }?.readText().orEmpty()
        val olaylar = File(dizin, "olaylar.txt").takeIf { it.exists() }?.readText().orEmpty()
        return buildString {
            if (hata.isNotBlank()) append("SON ÇÖKME\n").append(hata).append("\n\n")
            if (olaylar.isNotBlank()) append("OLAYLAR\n").append(olaylar)
        }
    }

    fun temizle() {
        if (!::dizin.isInitialized) return
        File(dizin, "son_hata.txt").delete()
        File(dizin, "olaylar.txt").delete()
    }
}
