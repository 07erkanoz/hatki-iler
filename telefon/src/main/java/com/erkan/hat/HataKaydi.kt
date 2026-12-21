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
    private const val EN_COK_SATIR = 200
    /** Satırlar bellekte durur, dosyaya arka planda yazılır: [olay] ana iş parçacığından da çağrılıyor. */
    private var satirlar: ArrayDeque<String>? = null
    private val yazici = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "hata-kaydi").apply { isDaemon = true } }

    private fun satirlar(): ArrayDeque<String> = satirlar ?: ArrayDeque(
        runCatching { File(dizin, "olaylar.txt").takeIf { it.exists() }?.readLines() }.getOrNull().orEmpty()).also { satirlar = it }

    @Synchronized private fun dosyayaYaz() { runCatching { File(dizin, "olaylar.txt").writeText(satirlar().joinToString("\n")) } }

    @Synchronized fun baslat(c: Context) {
        if (!::dizin.isInitialized || dizin != c.filesDir) satirlar = null
        dizin = c.filesDir
        val onceki = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { is_, hata ->
            runCatching {
                File(dizin, "son_hata.txt").writeText(synchronized(this) { bicim.format(Date()) } + " · " + is_.name + "\n" + hata.stackTraceToString().take(12_000))
            }
            dosyayaYaz()
            onceki?.uncaughtException(is_, hata)
        }
    }

    /** Kısa olay satırı (son [EN_COK_SATIR] satır tutulur). */
    @Synchronized fun olay(mesaj: String) {
        if (!::dizin.isInitialized) return
        val l = satirlar()
        l.addLast(bicim.format(Date()) + "  " + mesaj)
        while (l.size > EN_COK_SATIR) l.removeFirst()
        runCatching { yazici.execute(::dosyayaYaz) }
    }

    @Synchronized fun metin(): String {
        if (!::dizin.isInitialized) return ""
        val hata = File(dizin, "son_hata.txt").takeIf { it.exists() }?.readText().orEmpty()
        val olaylar = satirlar().joinToString("\n")
        return buildString {
            if (hata.isNotBlank()) append("SON ÇÖKME\n").append(hata).append("\n\n")
            if (olaylar.isNotBlank()) append("OLAYLAR\n").append(olaylar)
        }
    }

    @Synchronized fun temizle() {
        if (!::dizin.isInitialized) return
        File(dizin, "son_hata.txt").delete()
        satirlar().clear()
        File(dizin, "olaylar.txt").delete()
    }
}
