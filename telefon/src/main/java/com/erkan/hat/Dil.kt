package com.erkan.hat

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.compose.runtime.mutableStateOf
import java.util.Locale

/**
 * Uygulama dili: telefonun dili, Türkçe ya da İngilizce. Android 13 ve sonrasında sistemin uygulamaya özel dil
 * ayarı kullanılır (telefon ayarlarındaki "Uygulama dilleri" ile aynı yer); daha eski sürümlerde seçim saklanır ve
 * ekranlar açılırken o dile çevrilir.
 */
object Dil {
    enum class Secim(val etiket: String?) { TELEFON(null), TR("tr"), EN("en") }

    private const val TERCIH = "dil"
    private val _secim = mutableStateOf(Secim.TELEFON)
    val secim: Secim get() = _secim.value

    fun baslat(c: Context) { _secim.value = oku(c) }

    private fun oku(c: Context): Secim {
        if (Build.VERSION.SDK_INT >= 33) {
            val l = c.getSystemService(LocaleManager::class.java)?.applicationLocales
            if (l == null || l.isEmpty) return Secim.TELEFON
            return Secim.entries.firstOrNull { it.etiket == l[0].language } ?: Secim.TELEFON
        }
        return eskiSecim(c)
    }

    private fun eskiSecim(c: Context): Secim {
        val ad = c.getSharedPreferences("hat", Context.MODE_PRIVATE).getString(TERCIH, null)
        return Secim.entries.firstOrNull { it.name == ad } ?: Secim.TELEFON
    }

    /** Dili değiştirir; ekranlar o dille yeniden çizilir. */
    fun sec(c: Context, s: Secim) {
        if (s == secim) return
        _secim.value = s
        if (Build.VERSION.SDK_INT >= 33) {
            c.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (s.etiket == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(s.etiket)
        } else {
            c.getSharedPreferences("hat", Context.MODE_PRIVATE).edit().putString(TERCIH, s.name).apply()
            (c as? Activity)?.recreate()
        }
    }

    /** Android 12 ve öncesi: ekranın bağlamını seçilen dile çevirir (13+ sistem kendisi yapar). */
    fun sar(taban: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return taban
        val etiket = eskiSecim(taban).etiket ?: return taban
        val ayar = Configuration(taban.resources.configuration).apply { setLocales(LocaleList.forLanguageTags(etiket)) }
        return taban.createConfigurationContext(ayar)
    }

    /** Telefonun kendi dili (uygulamaya özel seçimden bağımsız). */
    fun telefonDili(c: Context): Locale {
        if (Build.VERSION.SDK_INT >= 33) {
            c.getSystemService(LocaleManager::class.java)?.systemLocales?.takeIf { !it.isEmpty }?.let { return it[0] }
        }
        return Resources.getSystem().configuration.locales[0]
    }
}
