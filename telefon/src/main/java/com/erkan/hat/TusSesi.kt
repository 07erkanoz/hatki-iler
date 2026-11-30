package com.erkan.hat

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.Settings

internal fun dtmfTonu(tus: Char): Int? = when (tus) {
    in '0'..'9' -> ToneGenerator.TONE_DTMF_0 + (tus - '0')
    '*' -> ToneGenerator.TONE_DTMF_S
    '#' -> ToneGenerator.TONE_DTMF_P
    else -> null
}

/** Numara çevirirken yerel ses üretir. Görüşme içindeki DTMF Telecom üzerinden gider. */
internal class TusSesi(private val baglam: Context) {
    private var uretici: ToneGenerator? = null

    fun cal(tus: Char) {
        val ton = dtmfTonu(tus) ?: return
        val ayar = Settings.System.getInt(baglam.contentResolver, Settings.System.DTMF_TONE_WHEN_DIALING, 1)
        if (ayar != 1 || baglam.getSystemService(AudioManager::class.java).ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        runCatching {
            val ses = uretici ?: ToneGenerator(AudioManager.STREAM_DTMF, 75).also { uretici = it }
            ses.startTone(ton, 120)
        }
    }

    fun birak() {
        uretici?.release()
        uretici = null
    }
}
