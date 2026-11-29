package com.erkan.hat

import android.content.Context
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSuggestion
import android.util.Log

/**
 * Samsung'un erişim noktası (evden çıkınca açılır). Android'e "önerilen ağ" olarak bir kez verilir;
 * sonra Nubia ona kendiliğinden bağlanır. İlk öneride Android bir kez izin sorar.
 */
object Ag {
    @Volatile private var ctx: Context? = null

    fun baslat(c: Context) {
        ctx = c.applicationContext
        val s = Tercih.agAdi
        if (s.isNotBlank()) oner(s, Tercih.agParolasi, Tercih.agTuru)
    }

    /** Samsung'un internet paylaşımı; [tur] open, wpa2 ya da wpa3. Kullanıcı paylaşımın adını değiştirirse yenilenir. */
    fun kaydet(ad: String, parola: String, tur: String) {
        if (ad.isBlank()) return
        if (ad == Tercih.agAdi && parola == Tercih.agParolasi && tur == Tercih.agTuru && Tercih.agOnerildi) return
        Tercih.agAdi = ad
        Tercih.agParolasi = parola
        Tercih.agTuru = tur
        oner(ad, parola, tur)
    }

    private fun oner(ad: String, parola: String, tur: String) {
        val c = ctx ?: return
        val wm = c.getSystemService(WifiManager::class.java)
        val oneri = WifiNetworkSuggestion.Builder()
            .setSsid(ad)
            .apply {
                when {
                    tur == "open" || parola.isEmpty() -> {}
                    tur == "wpa3" -> setWpa3Passphrase(parola)
                    else -> setWpa2Passphrase(parola)
                }
            }
            .setIsAppInteractionRequired(false)
            .setIsMetered(true) // Samsung'un mobil verisi: büyük indirmeler beklesin
            .build()
        runCatching { wm.removeNetworkSuggestions(wm.networkSuggestions.filter { it.ssid != ad }) }
        val r = wm.addNetworkSuggestions(listOf(oneri))
        Tercih.agOnerildi = r == WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS ||
            r == WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE
        Log.i("Ag", "öneri $ad: $r")
    }
}
