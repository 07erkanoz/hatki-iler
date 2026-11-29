package com.erkan.hat.samsung

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.TelecomManager
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

/** Süren aramalar; arayüz buradan okur. */
object Cagri {
    val cagrilar = MutableStateFlow<List<Call>>(emptyList())
    /** Arama durumu ya da ayrıntısı değiştikçe artar. */
    val surum = MutableStateFlow(0)
    val ses = MutableStateFlow<CallAudioState?>(null)
    @Volatile var servis: HatCagriServisi? = null

    fun asil(): Call? = cagrilar.value.let { l ->
        l.firstOrNull { it.details.state == Call.STATE_RINGING } ?: l.firstOrNull { it.details.state == Call.STATE_ACTIVE } ?: l.firstOrNull()
    }
}

/**
 * Samsung'un arama arayüzü. Nubia köprüye bağlıyken ekran hiç açılmaz, zil susturulur, ses ahizeye zorlanır
 * (köprü ahizeyi susturur) ve Nubia'dan gelen tuşlar karşıya gönderilir. Nubia yoksa normal arama ekranı.
 */
class HatCagriServisi : InCallService() {
    private val ana = Handler(Looper.getMainLooper())
    private val kapsam = MainScope()
    private val geri = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) { Cagri.surum.value++; guncelle() }
        override fun onDetailsChanged(call: Call, details: Call.Details) { Cagri.surum.value++ }
    }

    override fun onCreate() {
        super.onCreate()
        Cagri.servis = this
        Yerel.tus = { c -> ana.post { tusla(c) } }
        Yerel.baslat()
        kapsam.launch { Yerel.nubia.collect { guncelle() } }
    }

    override fun onDestroy() {
        Cagri.servis = null
        kapsam.cancel()
        Yerel.durdur()
        Bildirim.kaldir(this)
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        call.registerCallback(geri)
        Cagri.cagrilar.value = Cagri.cagrilar.value + call
        Cagri.surum.value++
        // Köprünün yanıtını bekle; Nubia bağlıyken ekranı bir anlığına bile açmamak için.
        thread { Yerel.bekle(500); ana.post { guncelle() } }
    }

    override fun onCallRemoved(call: Call) {
        call.unregisterCallback(geri)
        Cagri.cagrilar.value = Cagri.cagrilar.value - call
        Cagri.surum.value++
        guncelle()
    }

    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        Cagri.ses.value = audioState
        if (Yerel.nubia.value) ahizeyeZorla()
    }

    fun guncelle() {
        if (!Yerel.hazir) return
        val l = Cagri.cagrilar.value
        if (l.isEmpty()) { Bildirim.kaldir(this); return }
        if (Yerel.nubia.value) {
            Bildirim.kaldir(this)
            if (l.any { it.details.state == Call.STATE_RINGING })
                runCatching { getSystemService(TelecomManager::class.java).silenceRinger() }
            ahizeyeZorla()
        } else {
            val c = Cagri.asil() ?: return
            Bildirim.goster(this, c)
            if (c.details.state != Call.STATE_RINGING || !AramaActivity.onde) ac()
        }
    }

    private fun ac() {
        if (AramaActivity.onde) return
        runCatching {
            startActivity(Intent(this, AramaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        }
    }

    /** Nubia bağlıyken ses ahizede tutulur (Bluetooth gibi başka bir yere kaçmasın; köprü ahizeyi susturur). */
    private fun ahizeyeZorla() {
        val s = callAudioState ?: return
        if (s.route != CallAudioState.ROUTE_EARPIECE && s.supportedRouteMask and CallAudioState.ROUTE_EARPIECE != 0)
            setAudioRoute(CallAudioState.ROUTE_EARPIECE)
    }

    fun hoparlor(ac: Boolean) = setAudioRoute(if (ac) CallAudioState.ROUTE_SPEAKER else CallAudioState.ROUTE_WIRED_OR_EARPIECE)
    fun sessiz(ac: Boolean) = setMuted(ac)

    /** Görüşmedeki aramaya DTMF tonu gönderir. */
    fun tusla(c: Char) {
        val call = Cagri.cagrilar.value.firstOrNull { it.details.state == Call.STATE_ACTIVE } ?: return
        call.playDtmfTone(c)
        ana.postDelayed({ call.stopDtmfTone() }, 160)
    }
}
