package com.erkan.hat

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Arka planda bekleyen tek hizmet. Boşta yalnız sessiz bir bildirim ve Kopru'nun tek bağlantısı vardır;
 * arama gelince tam ekran bildirim, görüşmede ses ve mikrofon açılır.
 */
class KopruServisi : Service() {
    companion object {
        fun baslat(c: Context) {
            runCatching { c.startForegroundService(Intent(c, KopruServisi::class.java)) }
                .onFailure { Log.w("KopruServisi", "başlatılamadı: ${it.message}") }
        }
    }

    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var onceki = AramaHali.BOSTA
    private var oncekiNumara = ""
    private var cevaplandi = false
    private var gorusmeBasi = 0L

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        on(Bildirim.bekleme(this, Kopru.baglanti.value), mikrofon = false)
        Kopru.baslat(this)
        kapsam.launch {
            combine(Kopru.baglanti, Kopru.arama, Kopru.kopruAcik) { b, a, k -> Triple(b, a, k) }.collect { (b, a, k) ->
                guncelle(b, a, k)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        kapsam.cancel()
        Ses.durdur()
        super.onDestroy()
    }

    private fun on(n: android.app.Notification, mikrofon: Boolean) {
        val tur = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
            (if (mikrofon) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0)
        try {
            startForeground(Bildirim.NO_SERVIS, n, tur)
        } catch (e: Exception) {
            // Arka plandayken mikrofon türü açılamaz; bağlantı türüyle sürer.
            Log.w("KopruServisi", "ön plan: ${e.message}")
            if (mikrofon) runCatching { startForeground(Bildirim.NO_SERVIS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) }
        }
    }

    private fun guncelle(b: Baglanti, a: Arama, kopruAcik: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        when (a.hal) {
            AramaHali.CALIYOR -> {
                if (onceki != AramaHali.CALIYOR) {
                    cevaplandi = false
                    Kopru.reddedildi = false
                    nm.notify(Bildirim.NO_GELEN, Bildirim.gelen(this, a.numara))
                }
            }
            AramaHali.ARANIYOR, AramaHali.GORUSMEDE -> {
                nm.cancel(Bildirim.NO_GELEN)
                if (onceki == AramaHali.CALIYOR) cevaplandi = true
                if (onceki == AramaHali.BOSTA || onceki == AramaHali.CALIYOR) gorusmeBasi = System.currentTimeMillis()
                on(Bildirim.gorusme(this, a.numara, gorusmeBasi), mikrofon = true)
                val hedef = Kopru.sunucu
                if (hedef != null && !Ses.acik.value) Ses.baslat(this, hedef)
            }
            AramaHali.BOSTA -> {
                nm.cancel(Bildirim.NO_GELEN)
                if (onceki == AramaHali.CALIYOR && !cevaplandi && !Kopru.reddedildi) Bildirim.cevapsiz(this, oncekiNumara)
                Ses.durdur()
                on(Bildirim.bekleme(this, b), mikrofon = false)
            }
        }
        if (a.hal == AramaHali.BOSTA && onceki == AramaHali.BOSTA) on(Bildirim.bekleme(this, b), mikrofon = false)
        onceki = a.hal
        if (a.numara.isNotBlank()) oncekiNumara = a.numara
    }
}
