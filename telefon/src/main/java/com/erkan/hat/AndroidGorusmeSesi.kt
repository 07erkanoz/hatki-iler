package com.erkan.hat

import android.bluetooth.BluetoothDevice
import android.os.Build
import android.os.Handler
import android.os.OutcomeReceiver
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import androidx.annotation.RequiresApi

/** Android sürümüne göre Telecom'dan gelen ses bilgilerini tek bir duruma dönüştürür. */
internal class AndroidGorusmeSesi(private val servis: InCallService, private val ana: Handler) {
    private val denetim = SesCikisiDenetimi()
    private var uclar = emptyMap<String, CallEndpoint>()
    private val bluetoothKimlikleri = mutableMapOf<BluetoothDevice, String>()
    private var bluetooth = emptyMap<String, BluetoothDevice>()
    private var zamanAsimi: Runnable? = null

    private val eskiYollar = mapOf(
        CallAudioState.ROUTE_EARPIECE to SesTuru.AHIZE,
        CallAudioState.ROUTE_SPEAKER to SesTuru.HOPARLOR,
        CallAudioState.ROUTE_WIRED_HEADSET to SesTuru.KABLOLU,
        CallAudioState.ROUTE_BLUETOOTH to SesTuru.BLUETOOTH,
    )

    val cikisBiliniyor get() = denetim.durum.etkin != null && denetim.durum.secenekler.isNotEmpty()

    @RequiresApi(34)
    fun seceneklerGeldi(endpointler: List<CallEndpoint>) {
        uclar = endpointler.associateBy { it.identifier.toString() }
        denetim.seceneklerGeldi(endpointler.map { it.sesCikisi() }.filter { it.tur != SesTuru.DIGER })
        yayinla()
    }

    @RequiresApi(34)
    fun etkinGeldi(endpoint: CallEndpoint?) {
        denetim.etkinGeldi(endpoint?.sesCikisi())
        yayinla()
    }

    @RequiresApi(34)
    private fun CallEndpoint.sesCikisi(): SesCikisi {
        val tur = when (endpointType) {
            CallEndpoint.TYPE_EARPIECE -> SesTuru.AHIZE
            CallEndpoint.TYPE_SPEAKER -> SesTuru.HOPARLOR
            CallEndpoint.TYPE_WIRED_HEADSET -> SesTuru.KABLOLU
            CallEndpoint.TYPE_BLUETOOTH -> SesTuru.BLUETOOTH
            else -> SesTuru.DIGER
        }
        val ad = endpointName.toString().takeIf { it.isNotBlank() && (tur == SesTuru.BLUETOOTH || tur == SesTuru.DIGER) }
        return SesCikisi(identifier.toString(), tur, ad)
    }

    @Suppress("DEPRECATION")
    fun eskiDurumGeldi(ses: CallAudioState) {
        val secenekler = ArrayList<SesCikisi>()
        val aygitlar = if (ses.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH != 0) {
            ses.supportedBluetoothDevices
        } else emptyList()
        bluetooth = aygitlar.associateBy { bluetoothKimlikleri.getOrPut(it) { "bt-${bluetoothKimlikleri.size + 1}" } }
        for ((yol, tur) in eskiYollar) {
            if (ses.supportedRouteMask and yol == 0) continue
            if (tur != SesTuru.BLUETOOTH || bluetooth.isEmpty()) {
                secenekler.add(SesCikisi(yol.toString(), tur))
            } else {
                bluetooth.entries.forEachIndexed { i, (kimlik, aygit) ->
                    val adIzni = Build.VERSION.SDK_INT < 31 ||
                        servis.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val ad = if (!adIzni) null else runCatching { aygit.name }.getOrNull()?.takeIf(String::isNotBlank)
                        ?: servis.getString(R.string.ses_bluetooth_aygiti, i + 1)
                    secenekler.add(SesCikisi(kimlik, tur, ad))
                }
            }
        }
        val etkin = if (ses.route == CallAudioState.ROUTE_BLUETOOTH) {
            val kimlik = ses.activeBluetoothDevice?.let { bluetoothKimlikleri[it] }
            secenekler.firstOrNull { it.kimlik == kimlik } ?: SesCikisi(ses.route.toString(), SesTuru.BLUETOOTH)
        } else {
            eskiYollar[ses.route]?.let { SesCikisi(ses.route.toString(), it) }
        }
        denetim.seceneklerGeldi(secenekler)
        denetim.etkinGeldi(etkin)
        Telefon.sessizGeldi(ses.isMuted)
        yayinla()
    }

    fun elleSec(kimlik: String) = sec(kimlik, elle = true)

    val otomatikEngeli get() = denetim.otomatikEngeli()
    val etkinTur get() = denetim.durum.etkin?.tur

    fun otomatikSec(uzak: Boolean) {
        denetim.otomatikHedef(uzak)?.let { sec(it.kimlik, elle = false) }
    }

    private fun sec(kimlik: String, elle: Boolean) {
        val istek = denetim.iste(kimlik, elle)
        yayinla()
        if (istek == null) return
        zamanAsimi?.let(ana::removeCallbacks)
        val zamanlayici = Runnable { reddedildi(istek) }
        zamanAsimi = zamanlayici
        ana.postDelayed(zamanlayici, 5_000L)
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) guncelCikisiIste(istek)
            else eskiCikisiIste(kimlik)
        }.onFailure { reddedildi(istek) }
    }

    @RequiresApi(34)
    private fun guncelCikisiIste(istek: SesCikisiDenetimi.Istek) {
        val uc = uclar[istek.hedef.kimlik]
        if (uc == null) {
            reddedildi(istek)
            return
        }
        servis.requestCallEndpointChange(uc, servis.mainExecutor, object : OutcomeReceiver<Void, CallEndpointException> {
            override fun onResult(result: Void?) = Unit
            override fun onError(error: CallEndpointException) = reddedildi(istek)
        })
    }

    @Suppress("DEPRECATION")
    private fun eskiCikisiIste(kimlik: String) {
        val aygit = bluetooth[kimlik]
        if (aygit != null) servis.requestBluetoothAudio(aygit)
        else servis.setAudioRoute(kimlik.toInt())
    }

    private fun reddedildi(istek: SesCikisiDenetimi.Istek) {
        denetim.reddedildi(istek)
        yayinla()
    }

    private fun yayinla() {
        if (denetim.durum.bekleyen == null) {
            zamanAsimi?.let(ana::removeCallbacks)
            zamanAsimi = null
        }
        Telefon.sesCikisiGeldi(denetim.durum)
    }

    fun sifirla() {
        denetim.sifirla()
        bluetooth = emptyMap()
        bluetoothKimlikleri.clear()
        yayinla()
    }

    @RequiresApi(34)
    fun mevcutUclariYayinla() {
        seceneklerGeldi(uclar.values.toList())
        etkinGeldi(servis.currentCallEndpoint)
    }
}
