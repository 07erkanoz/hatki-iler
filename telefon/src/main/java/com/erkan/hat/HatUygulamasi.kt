package com.erkan.hat

import android.app.Application
import com.erkan.hat.ui.Gorunum

class HatUygulamasi : Application() {
    override fun onCreate() {
        super.onCreate()
        Tercih.baslat(this)
        Gorunum.baslat()
        Foto.baslat(this)
        Bildirim.kanallar(this)
        Telefon.baslat(this)
        Mesajlar.baslat(this)
    }
}
