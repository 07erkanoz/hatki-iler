package com.erkan.hat

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent

/**
 * Arama kutusundaki mikrofon: telefonun kendi ses tanıma penceresi açılır (Hat mikrofonu kullanmaz, izin istemez).
 * Tanıma birkaç yazılış önerir; rehberde en iyi eşleşen seçilir ("Aşkın" / "Aşkım" gibi).
 */
internal object SesliArama {
    fun niyet(dil: String, istek: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, dil)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, istek)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)

    /** Telefonda ses tanıma yoksa mikrofon hiç görünmez. */
    fun varMi(c: Context): Boolean =
        runCatching { Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(c.packageManager) != null }.getOrDefault(false)

    fun sonuclar(veri: Intent?): List<String> =
        veri?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty().filter { it.isNotBlank() }

    private val KOMUTLAR = setOf("ara", "arar", "misin", "bul", "goster", "ac", "lutfen", "numarasini", "telefonunu", "kisisini", "kisisi",
        "call", "find", "search", "please")

    /** "Ahmet Yılmaz'ı ara" → "Ahmet Yılmaz": sondaki (İngilizcede baştaki) komut sözcükleri ve kesmeden sonraki ek atılır. */
    fun temizle(soz: String): String {
        val l = soz.trim().trimEnd('.', '?', '!').split(' ').filter { it.isNotBlank() }.toMutableList()
        while (l.size > 1 && sade(l.last()) in KOMUTLAR) l.removeAt(l.lastIndex)
        while (l.size > 1 && sade(l.first()) in setOf("call", "find", "search")) l.removeAt(0)
        l[l.lastIndex] = l.last().split('\'', '’').first().ifEmpty { l.last() }
        return l.joinToString(" ")
    }

    /** Önerilenlerden rehberde en iyi eşleşen; hiçbiri eşleşmezse ilk öneri. Söylenen olduğu gibi de denenir (soyadı "Ara" olabilir). */
    fun sec(adaylar: List<String>, rehber: List<Kisi>, ekler: Map<Long, String> = emptyMap()): String? {
        if (adaylar.isEmpty()) return null
        val hepsi = adaylar.flatMap { listOf(it.trim(), temizle(it)) }.filter { it.isNotBlank() }.distinct()
        return hepsi.mapNotNull { s ->
            val a = AkilliArama(s)
            rehber.minOfOrNull { a.puan(it.ad, it.numara, ekler[it.kisiId]) ?: Int.MAX_VALUE }?.takeIf { it != Int.MAX_VALUE }?.let { s to it }
        }.minByOrNull { it.second }?.first ?: temizle(adaylar.first())
    }
}
