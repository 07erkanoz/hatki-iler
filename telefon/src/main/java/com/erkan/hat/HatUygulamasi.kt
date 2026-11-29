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
        Tercih.baslat(this)
        Gorunum.baslat()
        Foto.baslat(this)
        Bildirim.kanallar(this)
        Telefon.baslat(this)
        Mesajlar.baslat(this)
        CoroutineScope(Dispatchers.Main.immediate).launch {
            snapshotFlow { Gorunum.tema to Gorunum.vurgu }.drop(1).collect {
                Bildirim.temayiGuncelle(this@HatUygulamasi)
                Telefon.bildirimTemasiniGuncelle()
            }
        }
    }
}
