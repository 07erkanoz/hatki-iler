package com.erkan.hat

import android.app.Application
import androidx.compose.runtime.snapshotFlow
import com.erkan.hat.ui.Gorunum
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class HatUygulamasi : Application() {
    override fun onCreate() {
        super.onCreate()
        HataKaydi.baslat(this)
        Tercih.baslat(this)
        Dil.baslat(this)
        com.erkan.hat.ui.HizliYanitlar.baslat(this)
        com.erkan.hat.ui.AramaGorunumleri.baslat(this)
        Notlar.baslat(this)
        SikArananlar.baslat(this)
        Gorevler.baslat(this)
        Afisler.baslat(this)
        Gorunum.baslat()
        // Duvar kağıdı değişince "Duvar kağıdından" vurgu rengi de güncellenir.
        Gorunum.duvarRenginiOku(this)
        runCatching {
            android.app.WallpaperManager.getInstance(this).addOnColorsChangedListener(
                { _, _ -> Gorunum.duvarRenginiOku(this) }, android.os.Handler(mainLooper))
        }
        Foto.baslat(this)
        Bildirim.kanallar(this)
        Hatlar.baslat(this)
        Telefon.baslat(this)
        Widgetlar.baslat(this)
        // Görüşme ekranı dışında biten aramanın özeti: yüzer pencerede.
        CoroutineScope(Dispatchers.Main.immediate).launch {
            kotlinx.coroutines.flow.combine(Telefon.sonBiten, Telefon.ekranGorunur) { _, _ -> Unit }.collect {
                // Görüşme ekranı kapanırken bir an "görünmez" olur; özet orada açıksa yüzer kopya çıkmasın diye kısa bekleme.
                kotlinx.coroutines.delay(350)
                OzetPenceresi.guncelle(this@HatUygulamasi)
            }
        }
        CoroutineScope(Dispatchers.Main.immediate).launch {
            snapshotFlow { Gorunum.tema to Gorunum.vurgu }.drop(1).collect {
                Bildirim.temayiGuncelle(this@HatUygulamasi)
                Telefon.bildirimTemasiniGuncelle()
            }
        }
    }
}
