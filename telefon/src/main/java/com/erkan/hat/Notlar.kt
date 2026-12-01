package com.erkan.hat

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Görüşme sonrası eklenen not: numaranın son 10 rakamına bağlı, [zaman] milisaniye. */
data class Not(val zaman: Long, val metin: String)

/**
 * Kişi notları. Android rehberinde görüşmeye bağlı not alanı olmadığından Hat'ın kendi tercihlerinde tutulur
 * (uygulama silinince ya da telefon değişince gider).
 */
object Notlar {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("notlar", Context.MODE_PRIVATE) }
    private val _surum = MutableStateFlow(0)
    /** Her eklemede/silmede artar; ekranlar notları yeniden okur. */
    val surum: StateFlow<Int> = _surum

    fun baslat(c: Context) { ctx = c.applicationContext }

    fun oku(numara: String): List<Not> {
        if (!::ctx.isInitialized) return emptyList()
        val k = numaraAnahtari(numara).ifBlank { return emptyList() }
        return (sp.getString(k, "") ?: "").split('\n').filter { it.isNotBlank() }.mapNotNull { satir ->
            val ayrac = satir.indexOf('\t')
            if (ayrac <= 0) null else Not(satir.substring(0, ayrac).toLongOrNull() ?: return@mapNotNull null,
                satir.substring(ayrac + 1).replace("\\n", "\n"))
        }.sortedByDescending { it.zaman }
    }

    fun ekle(numara: String, metin: String) {
        val k = numaraAnahtari(numara).ifBlank { return }
        val temiz = metin.trim().ifBlank { return }.replace("\t", " ").replace("\n", "\\n")
        val eski = sp.getString(k, "").orEmpty()
        sp.edit().putString(k, (eski.lines().filter { it.isNotBlank() } + "${System.currentTimeMillis()}\t$temiz").joinToString("\n")).apply()
        _surum.value++
    }

    fun sil(numara: String, zaman: Long) {
        val k = numaraAnahtari(numara).ifBlank { return }
        val kalan = sp.getString(k, "").orEmpty().lines().filter { it.isNotBlank() && !it.startsWith("$zaman\t") }
        sp.edit().apply { if (kalan.isEmpty()) remove(k) else putString(k, kalan.joinToString("\n")) }.apply()
        _surum.value++
    }
}
