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
        // Hat'ın bir ekranı önde mi: gelen aramada kendi ekranımızı mı, yüzen bildirimi mi göstereceğimizi belirler.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { onde++ }
            override fun onActivityStopped(a: android.app.Activity) { onde = maxOf(0, onde - 1) }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }

    companion object {
        /** Görünür Hat etkinliği sayısı. */
        @Volatile var onde = 0
    }
}
