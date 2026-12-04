package com.erkan.hat

import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract

/** O an süren takvim etkinliği (isteğe bağlı takvim izniyle); hızlı yanıtta bitiş saati için. */
object Takvim {
    data class Etkinlik(val baslik: String, val baslangic: Long, val bitis: Long)

    fun izinVar(c: Context): Boolean =
        c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Şu an süren, tüm gün olmayan ve "meşgul" görünen etkinliklerden en erken biteni; yoksa null. */
    fun suAnki(c: Context, simdi: Long = System.currentTimeMillis()): Etkinlik? {
        if (!izinVar(c)) return null
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, simdi - 1)
            android.content.ContentUris.appendId(it, simdi + 1)
        }.build()
        return runCatching {
            c.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.AVAILABILITY),
                null, null, "${CalendarContract.Instances.END} ASC")?.use { k ->
                while (k.moveToNext()) {
                    if (k.getInt(3) == 1) continue
                    if (k.getInt(4) == CalendarContract.Events.AVAILABILITY_FREE) continue
                    val bas = k.getLong(1); val bit = k.getLong(2)
                    if (simdi in bas until bit) return@runCatching Etkinlik(k.getString(0).orEmpty(), bas, bit)
                }
                null
            }
        }.getOrNull()
    }

    fun saat(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault())
        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
}
