package com.erkan.hat

import android.app.Application

class HatUygulamasi : Application() {
    override fun onCreate() {
        super.onCreate()
        Tercih.baslat(this)
        Foto.baslat(this)
        Bildirim.kanallar(this)
        Ag.baslat(this)
        Kopru.baslat(this)
    }
}
