package com.erkan.hat

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Sık arananlar: son günlerin en çok görüşülen numaraları. Kullanıcı bir kişiyi listeden kaldırabilir; arama geçmişi
 * silinmez, yalnız o ana kadarki görüşmeler sayılmaz. Kişiyle sonra yine sık görüşülürse listeye kendiliğinden döner.
 */
object SikArananlar {
    private var sp: android.content.SharedPreferences? = null
    private val _gizlenen = MutableStateFlow<Map<String, Long>>(emptyMap())
    /** Numara anahtarı → listeden kaldırıldığı an. */
    val gizlenen: StateFlow<Map<String, Long>> = _gizlenen

    fun baslat(c: Context) {
        sp = c.applicationContext.getSharedPreferences("sik_gizli", Context.MODE_PRIVATE)
        _gizlenen.value = sp?.all?.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }?.toMap().orEmpty()
    }

    fun kaldir(numara: String, simdi: Long = System.currentTimeMillis()) {
        val a = numaraAnahtari(numara).ifBlank { return }
        _gizlenen.value = _gizlenen.value + (a to simdi)
        sp?.edit()?.putLong(a, simdi)?.apply()
    }

    /** Kaldırılanların hepsini geri getirir. */
    fun sifirla() {
        _gizlenen.value = emptyMap()
        sp?.edit()?.clear()?.apply()
    }
}

/**
 * Son [gun] günün en sık görüşülen numaraları (en çok önce): her numaranın ilk (en yeni) kaydı ve sayısı. Listeden
 * kaldırılan numarada yalnız kaldırıldıktan sonraki görüşmeler sayılır. [haric] (ör. favoriler) listeye girmez.
 */
internal fun sikArananlar(gecmis: List<Kayit>, gizlenen: Map<String, Long>, gun: Int, sinir: Int,
                          simdi: Long = System.currentTimeMillis(), haric: (Kayit) -> Boolean = { false }): List<Pair<Kayit, Int>> {
    val baslangic = simdi - gun * 24L * 3600 * 1000
    return gecmis.asSequence()
        .filter { it.numara.isNotBlank() && it.zaman >= baslangic && !haric(it) }
        .filter { k -> gizlenen[numaraAnahtari(k.numara)]?.let { k.zaman > it } ?: true }
        .groupBy { numaraAnahtari(it.numara) }
        .map { (_, l) -> l.first() to l.size }
        .sortedByDescending { it.second }
        .take(sinir)
}
