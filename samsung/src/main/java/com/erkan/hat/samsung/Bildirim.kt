package com.erkan.hat.samsung

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telecom.Call

object Bildirim {
    private const val KANAL = "arama"
    private const val NO = 1

    private fun kanal(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(KANAL) != null) return
        nm.createNotificationChannel(NotificationChannel(KANAL, c.getString(R.string.kanal_arama), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null) // zili Telecom çalar
            enableVibration(false)
        })
    }

    private fun eylem(c: Context, ne: String, kod: Int) = PendingIntent.getBroadcast(
        c, kod, Intent(c, EylemAlici::class.java).setAction(ne), PendingIntent.FLAG_IMMUTABLE)

    fun goster(c: Context, call: Call) {
        kanal(c)
        val numara = Kisiler.numara(call)
        val kisi = Person.Builder().setName(Kisiler.ad(c, numara) ?: numara.ifBlank { c.getString(R.string.bilinmeyen) }).build()
        val ekran = PendingIntent.getActivity(c, 0, Intent(c, AramaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE)
        val stil = if (call.details.state == Call.STATE_RINGING)
            Notification.CallStyle.forIncomingCall(kisi, eylem(c, EylemAlici.REDDET, 1), eylem(c, EylemAlici.CEVAPLA, 2))
        else Notification.CallStyle.forOngoingCall(kisi, eylem(c, EylemAlici.KAPAT, 3))
        val n = Notification.Builder(c, KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setCategory(Notification.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(ekran)
            .setFullScreenIntent(ekran, true)
            .setStyle(stil)
            .apply { if (call.details.state == Call.STATE_ACTIVE) setUsesChronometer(true).setWhen(call.details.connectTimeMillis) }
            .build()
        c.getSystemService(NotificationManager::class.java).notify(NO, n)
    }

    fun kaldir(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(NO)
}

class EylemAlici : BroadcastReceiver() {
    companion object {
        const val CEVAPLA = "com.erkan.hat.samsung.CEVAPLA"
        const val REDDET = "com.erkan.hat.samsung.REDDET"
        const val KAPAT = "com.erkan.hat.samsung.KAPAT"
    }

    override fun onReceive(c: Context, i: Intent) {
        val call = Cagri.asil() ?: return
        when (i.action) {
            CEVAPLA -> { call.answer(0); c.startActivity(Intent(c, AramaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            REDDET -> call.reject(false, null)
            KAPAT -> call.disconnect()
        }
    }
}
