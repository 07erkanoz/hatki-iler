package com.erkan.hat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager

object Bildirim {
    const val KANAL_BEKLEME = "bekleme"
    const val KANAL_GELEN = "gelen2"
    const val KANAL_GELEN_SESSIZ = "gelen_sessiz"
    const val KANAL_GORUSME = "gorusme"
    const val KANAL_CEVAPSIZ = "cevapsiz"

    const val NO_SERVIS = 1
    const val NO_GELEN = 2
    const val NO_CEVAPSIZ = 3

    const val EYLEM_CEVAPLA = "com.erkan.hat.CEVAPLA"
    const val EYLEM_REDDET = "com.erkan.hat.REDDET"
    const val EYLEM_KAPAT = "com.erkan.hat.KAPAT"
    const val EYLEM_GERI_ARA = "com.erkan.hat.GERI_ARA"
    const val EYLEM_HATIRLAT = "com.erkan.hat.HATIRLAT"
    const val EK_NUMARA = "numara"
    const val NO_HATIRLAT = 4

    fun kanallar(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL_BEKLEME, c.getString(R.string.kanal_bekleme),
            NotificationManager.IMPORTANCE_MIN).apply {
            description = c.getString(R.string.kanal_bekleme_aciklama)
            setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_GELEN, c.getString(R.string.kanal_gelen),
            NotificationManager.IMPORTANCE_HIGH).apply {
            description = c.getString(R.string.kanal_gelen_aciklama)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 900, 700, 900, 700)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(false)
        })
        // Zil susturulunca aynı arama bu sessiz kanaldan yeniden gösterilir (sistem kanalı sesi bildirimde değiştirmeye izin vermez).
        nm.createNotificationChannel(NotificationChannel(KANAL_GELEN_SESSIZ, c.getString(R.string.kanal_gelen_sessiz),
            NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null); enableVibration(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC; setShowBadge(false)
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_GORUSME, c.getString(R.string.kanal_gorusme),
            NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(KANAL_CEVAPSIZ, c.getString(R.string.kanal_cevapsiz),
            NotificationManager.IMPORTANCE_DEFAULT))
    }

    private fun acilis(c: Context, eylem: String? = null, istek: Int = 0, numara: String = ""): PendingIntent =
        PendingIntent.getActivity(c, istek, Intent(c, MainActivity::class.java).apply {
            action = eylem ?: Intent.ACTION_MAIN
            putExtra(EK_NUMARA, numara)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun yayin(c: Context, eylem: String, istek: Int, numara: String = ""): PendingIntent =
        PendingIntent.getBroadcast(c, istek, Intent(c, BildirimAlici::class.java).setAction(eylem)
            .putExtra(EK_NUMARA, numara), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun bekleme(c: Context, b: Baglanti): Notification {
        val baslik = when (b) {
            Baglanti.BAGLI -> R.string.bekleme_bagli
            Baglanti.BAGLANIYOR -> R.string.bekleme_baglaniyor
            Baglanti.AYAR_YOK, Baglanti.ANAHTAR_YANLIS -> R.string.bekleme_ayar_yok
            Baglanti.KAPALI -> R.string.bekleme_kapali
        }
        return Notification.Builder(c, KANAL_BEKLEME)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(c.getString(baslik))
            .setContentText(if (b == Baglanti.BAGLI) c.getString(R.string.bekleme_metin) else null)
            .setContentIntent(acilis(c))
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun kisi(c: Context, numara: String): Person {
        val ad = Kopru.kisiAdi(numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }
        return Person.Builder().setName(ad).setImportant(true).build()
    }

    fun gelen(c: Context, numara: String, sessiz: Boolean = false): Notification {
        val tamEkran = PendingIntent.getActivity(c, 10, Intent(c, GelenActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(c, if (sessiz) KANAL_GELEN_SESSIZ else KANAL_GELEN)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setStyle(Notification.CallStyle.forIncomingCall(kisi(c, numara),
                yayin(c, EYLEM_REDDET, 11), acilis(c, EYLEM_CEVAPLA, 12)))
            .setContentText(c.getString(R.string.samsung_hatti))
            .setFullScreenIntent(tamEkran, true)
            .setContentIntent(tamEkran)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        if (!sessiz) n.flags = n.flags or Notification.FLAG_INSISTENT
        return n
    }

    /** Zili susturur: bildirim kaldırılıp sessiz olarak yeniden gösterilir (güncelleme sesi her zaman kesmez). */
    fun zilSustur(c: Context, numara: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.cancel(NO_GELEN)
        nm.notify(NO_GELEN, gelen(c, numara, sessiz = true))
    }

    fun gorusme(c: Context, numara: String, baslangic: Long): Notification =
        Notification.Builder(c, KANAL_GORUSME)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setStyle(Notification.CallStyle.forOngoingCall(kisi(c, numara), yayin(c, EYLEM_KAPAT, 13)))
            .setContentText(c.getString(R.string.gorusme_baslik))
            .setContentIntent(acilis(c))
            .setUsesChronometer(true)
            .setWhen(baslangic)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_CALL)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    fun cevapsiz(c: Context, numara: String) {
        val ad = Kopru.kisiAdi(numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }
        val n = Notification.Builder(c, KANAL_CEVAPSIZ)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(c.getString(R.string.cevapsiz_baslik))
            .setContentText(ad)
            .setContentIntent(acilis(c))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MISSED_CALL)
            .apply {
                if (numara.isNotBlank()) addAction(Notification.Action.Builder(null, c.getString(R.string.geri_ara),
                    acilis(c, EYLEM_GERI_ARA, 14, numara)).build())
            }
            .build()
        c.getSystemService(NotificationManager::class.java).notify(NO_CEVAPSIZ, n)
    }

    /** "Hatırlat": 10 dakika sonra geri arama bildirimi. Kesin olmayan alarm; ek izin istemez, pili zorlamaz. */
    fun hatirlatKur(c: Context, numara: String) {
        val am = c.getSystemService(android.app.AlarmManager::class.java)
        am.set(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 10 * 60_000L,
            yayin(c, EYLEM_HATIRLAT, 15, numara))
    }

    fun hatirlat(c: Context, numara: String) {
        val ad = Kopru.kisiAdi(numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }
        val n = Notification.Builder(c, KANAL_CEVAPSIZ)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(c.getString(R.string.hatirlat_baslik, ad))
            .setContentText(c.getString(R.string.samsung_hatti))
            .setContentIntent(acilis(c))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .apply {
                if (numara.isNotBlank()) addAction(Notification.Action.Builder(null, c.getString(R.string.geri_ara),
                    acilis(c, EYLEM_GERI_ARA, 16, numara)).build())
            }
            .build()
        c.getSystemService(NotificationManager::class.java).notify(NO_HATIRLAT, n)
    }
}

/** Bildirimdeki Reddet ve Kapat düğmeleri (etkinlik açmadan). */
class BildirimAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Bildirim.EYLEM_REDDET, Bildirim.EYLEM_KAPAT -> Kopru.kapat()
            Bildirim.EYLEM_HATIRLAT -> Bildirim.hatirlat(c, i.getStringExtra(Bildirim.EK_NUMARA).orEmpty())
        }
    }
}

/** Telefon açılınca ya da uygulama güncellenince bekleme hizmeti kendiliğinden başlar. */
class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        KopruServisi.baslat(c)
    }
}
