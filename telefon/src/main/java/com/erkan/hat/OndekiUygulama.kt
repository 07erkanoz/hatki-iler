package com.erkan.hat

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.Settings

/*
 * Gelen arama için: önde ana ekran (launcher) mı, yoksa bir uygulama mı açık? Android bunu ancak "Kullanım erişimi"
 * izniyle söyler. İzin yoksa "bir uygulama açık" sayılır (eski davranış: yüzen pencere).
 */

internal fun kullanimIzni(c: Context): Boolean = runCatching {
    c.getSystemService(AppOpsManager::class.java)
        .unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) ==
        AppOpsManager.MODE_ALLOWED
}.getOrDefault(false)

internal fun kullanimIzniIste(c: Context): Boolean {
    val yeni = { i: Intent -> runCatching { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
    // Paketli sayfa her cihazda yok; yoksa genel liste.
    return yeni(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + c.packageName))) ||
        yeni(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
}

/** Önde ana ekran mı? İzin yoksa ya da bilinemiyorsa false. */
internal fun anaEkranOnde(c: Context): Boolean = runCatching {
    if (!kullanimIzni(c)) return@runCatching false
    val onde = ondekiPaket(c) ?: return@runCatching false
    onde in anaEkranPaketleri(c)
}.getOrDefault(false)

/**
 * En son öne gelen etkinliğin paketi. Ana ekranda uzun süre durulduysa son olay saatler öncesinde kalır (eskiden
 * yalnız son 10 dakikaya bakılıyordu; ana ekranda bekleyince "bir uygulama açık" sanılıp yüzen kart çıkıyordu).
 */
private fun ondekiPaket(c: Context): String? {
    val usm = c.getSystemService(UsageStatsManager::class.java) ?: return null
    val simdi = System.currentTimeMillis()
    val olaylar = usm.queryEvents(simdi - 24 * 3_600_000L, simdi)
    val e = UsageEvents.Event()
    var son: String? = null
    while (olaylar.hasNextEvent()) {
        olaylar.getNextEvent(e)
        if (e.eventType == UsageEvents.Event.ACTIVITY_RESUMED) son = e.packageName
    }
    return son
}

private fun anaEkranPaketleri(c: Context): Set<String> {
    val ev = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return c.packageManager.queryIntentActivities(ev, PackageManager.MATCH_DEFAULT_ONLY)
        .mapNotNull { it.activityInfo?.packageName }.toSet() -
        // Ayarlar'ın açılış yedeği (FallbackHome) ve seçici ana ekran değildir.
        setOf("com.android.settings", "android")
}
