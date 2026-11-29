package com.erkan.hat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Arama bildirimleri. Zili Telecom çalar; bildirim kanalları sessizdir. */
object Bildirim {
    const val KANAL_GELEN = "gelen"
    const val KANAL_GORUSME = "gorusme"
    const val KANAL_HATIRLAT = "hatirlat"
    const val KANAL_GELEN_SESSIZ = "gelen_sessiz"
    const val KANAL_CEVAPSIZ = "cevapsiz"
    const val KANAL_SMS = "sms"

    const val NO_ARAMA = 2
    const val NO_HATIRLAT = 4
    const val NO_CEVAPSIZ = 5

    const val EYLEM_CEVAPLA = "com.erkan.hat.CEVAPLA"
    const val EYLEM_REDDET = "com.erkan.hat.REDDET"
    const val EYLEM_KAPAT = "com.erkan.hat.KAPAT"
    const val EYLEM_GERI_ARA = "com.erkan.hat.GERI_ARA"
    const val EYLEM_HATIRLAT = "com.erkan.hat.HATIRLAT"
    const val EYLEM_SOHBET = "com.erkan.hat.SOHBET"
    const val EYLEM_CEVAPSIZLAR = "com.erkan.hat.CEVAPSIZLAR"
    const val EYLEM_CEVAPSIZ_SIL = "com.erkan.hat.CEVAPSIZ_SIL"
    const val EYLEM_OKUNDU = "com.erkan.hat.OKUNDU"
    const val EK_NUMARA = "numara"

    fun kanallar(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(KANAL_GELEN, c.getString(R.string.kanal_gelen),
            NotificationManager.IMPORTANCE_HIGH).apply {
            description = c.getString(R.string.kanal_gelen_aciklama)
            setSound(null, null); enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(KANAL_GORUSME, c.getString(R.string.kanal_gorusme),
            NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null); enableVibration(false); setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(KANAL_HATIRLAT, c.getString(R.string.kanal_hatirlat),
            NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(KANAL_GELEN_SESSIZ, c.getString(R.string.kanal_gelen_sessiz),
            NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); enableVibration(false); setShowBadge(false) })
        nm.createNotificationChannel(NotificationChannel(KANAL_CEVAPSIZ, c.getString(R.string.kanal_cevapsiz),
            NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(KANAL_SMS, c.getString(R.string.kanal_sms),
            NotificationManager.IMPORTANCE_HIGH))
    }

    private fun ekran(c: Context, eylem: String?, istek: Int): PendingIntent =
        PendingIntent.getActivity(c, istek, Intent(c, GelenActivity::class.java).apply {
            action = eylem
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
        }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun acilis(c: Context, eylem: String? = null, istek: Int = 0, numara: String = ""): PendingIntent =
        PendingIntent.getActivity(c, istek, Intent(c, MainActivity::class.java).apply {
            action = eylem ?: Intent.ACTION_MAIN
            putExtra(EK_NUMARA, numara)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun yayin(c: Context, eylem: String, istek: Int, numara: String = ""): PendingIntent =
        PendingIntent.getBroadcast(c, istek, Intent(c, BildirimAlici::class.java).setAction(eylem)
            .putExtra(EK_NUMARA, numara), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun kisi(c: Context, numara: String): Person {
        val ad = Telefon.kisiAdi(numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }
        return Person.Builder().setName(ad).setImportant(true).build()
    }

    /** [sessiz]: arama ekranımız zaten açık; bildirim üstte belirmez, yalnız çekmecede durur. */
    fun gelen(c: Context, numara: String, sessiz: Boolean = false) {
        val tamEkran = ekran(c, null, 10)
        val n = Notification.Builder(c, if (sessiz) KANAL_GELEN_SESSIZ else KANAL_GELEN)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setStyle(Notification.CallStyle.forIncomingCall(kisi(c, numara),
                yayin(c, EYLEM_REDDET, 11), ekran(c, EYLEM_CEVAPLA, 12)))
            .setFullScreenIntent(tamEkran, true)
            .setContentIntent(tamEkran)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        c.getSystemService(NotificationManager::class.java).notify(NO_ARAMA, n)
    }

    /** [tamEkran]: ön plan hizmeti kurulamazsa CallStyle ancak tam ekran amacıyla gösterilebilir. */
    fun gorusme(c: Context, numara: String, baslangic: Long, tamEkran: Boolean = false): Notification =
        Notification.Builder(c, KANAL_GORUSME)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setStyle(Notification.CallStyle.forOngoingCall(kisi(c, numara), yayin(c, EYLEM_KAPAT, 13)))
            .setContentIntent(ekran(c, null, 14))
            .apply { if (tamEkran) setFullScreenIntent(ekran(c, null, 17), false) }
            .apply { if (baslangic > 0) setUsesChronometer(true).setWhen(baslangic) else setShowWhen(false) }
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_CALL)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()

    /** Telecom'un bildirdiği cevapsız aramalar (varsayılan telefon uygulaması olduğumuz için sistem değil biz gösteririz). */
    fun cevapsiz(c: Context, sayi: Int, numara: String) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (sayi <= 0) { nm.cancel(NO_CEVAPSIZ); return }
        val ad = if (numara.isBlank()) c.getString(R.string.bilinmeyen) else Telefon.kisiAdi(numara) ?: numara
        val n = Notification.Builder(c, KANAL_CEVAPSIZ)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(if (sayi > 1) c.getString(R.string.cevapsiz_sayi, sayi) else c.getString(R.string.cevapsiz_baslik))
            .setContentText(ad)
            .setNumber(sayi)
            .setContentIntent(acilis(c, EYLEM_CEVAPSIZLAR, 20))
            .setDeleteIntent(yayin(c, EYLEM_CEVAPSIZ_SIL, 21))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MISSED_CALL)
            .apply {
                if (numara.isNotBlank()) {
                    addAction(Notification.Action.Builder(null, c.getString(R.string.geri_ara), acilis(c, EYLEM_GERI_ARA, 22, numara)).build())
                    addAction(Notification.Action.Builder(null, c.getString(R.string.mesaj), acilis(c, EYLEM_SOHBET, 23, numara)).build())
                }
            }
            .build()
        nm.notify(NO_CEVAPSIZ, n)
    }

    /** Cevapsız aramaları görüldü yapar: arama kaydındaki "yeni" işareti kalkar, Telecom sayıyı sıfırlar. */
    fun cevapsizlariSil(c: Context) {
        runCatching { c.getSystemService(android.telecom.TelecomManager::class.java).cancelMissedCallsNotification() }
        c.getSystemService(NotificationManager::class.java).cancel(NO_CEVAPSIZ)
    }

    private fun smsNo(numara: String) = 1000 + (numaraAnahtari(numara).ifBlank { numara.lowercase() }).hashCode() % 100000

    /** Yeni SMS bildirimi: dokununca Hat'ta yazışma açılır; Okundu iletiyi okundu yapar. */
    fun sms(c: Context, numara: String, metin: String) {
        val ad = Telefon.kisiAdi(numara) ?: numara
        val no = smsNo(numara)
        val n = Notification.Builder(c, KANAL_SMS)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(ad)
            .setContentText(metin)
            .setStyle(Notification.BigTextStyle().bigText(metin))
            .setContentIntent(acilis(c, EYLEM_SOHBET, no, numara))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .addAction(Notification.Action.Builder(null, c.getString(R.string.okundu), yayin(c, EYLEM_OKUNDU, no, numara)).build())
            .addAction(Notification.Action.Builder(null, c.getString(R.string.yanitla), acilis(c, EYLEM_SOHBET, no + 1, numara)).build())
            .build()
        c.getSystemService(NotificationManager::class.java).notify(no, n)
    }

    fun smsKaldir(c: Context, numara: String) = c.getSystemService(NotificationManager::class.java).cancel(smsNo(numara))

    fun goster(c: Context, n: Notification) = c.getSystemService(NotificationManager::class.java).notify(NO_ARAMA, n)

    fun aramaKaldir(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(NO_ARAMA)

    /** "Hatırlat": 10 dakika sonra geri arama bildirimi. Kesin olmayan alarm; ek izin istemez. */
    fun hatirlatKur(c: Context, numara: String) {
        val am = c.getSystemService(android.app.AlarmManager::class.java)
        am.set(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 10 * 60_000L,
            yayin(c, EYLEM_HATIRLAT, 15, numara))
    }

    fun hatirlat(c: Context, numara: String) {
        val ad = Telefon.kisiAdi(numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }
        val n = Notification.Builder(c, KANAL_HATIRLAT)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(c.getString(R.string.hatirlat_baslik, ad))
            .setContentText(numara)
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

/** Bildirimdeki Reddet ve Kapat düğmeleri (etkinlik açmadan) ve hatırlatma alarmı. */
class BildirimAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Bildirim.EYLEM_REDDET, Bildirim.EYLEM_KAPAT -> Telefon.kapat()
            Bildirim.EYLEM_HATIRLAT -> Bildirim.hatirlat(c, i.getStringExtra(Bildirim.EK_NUMARA).orEmpty())
            Bildirim.EYLEM_CEVAPSIZ_SIL -> Bildirim.cevapsizlariSil(c)
            Bildirim.EYLEM_OKUNDU -> i.getStringExtra(Bildirim.EK_NUMARA)?.let { n ->
                Mesajlar.okunduYap(n); Bildirim.smsKaldir(c, n)
            }
        }
    }
}

/** Telecom: cevapsız arama sayısı değişti (varsayılan telefon uygulamasına gönderilir). */
class CevapsizAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != android.telecom.TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION) return
        Bildirim.cevapsiz(c, i.getIntExtra(android.telecom.TelecomManager.EXTRA_NOTIFICATION_COUNT, 0),
            i.getStringExtra(android.telecom.TelecomManager.EXTRA_NOTIFICATION_PHONE_NUMBER).orEmpty())
    }
}

/** Gelen SMS. Kutuya mesaj uygulaması yazar; biz yalnız kendi bildirimimizi gösteririz. */
class SmsAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != android.provider.Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parcalar = runCatching { android.provider.Telephony.Sms.Intents.getMessagesFromIntent(i) }.getOrNull() ?: return
        parcalar.filterNotNull().groupBy { it.displayOriginatingAddress.orEmpty() }.forEach { (numara, l) ->
            Bildirim.sms(c, numara, l.joinToString("") { it.displayMessageBody.orEmpty() })
        }
        Mesajlar.yenile()
    }
}
