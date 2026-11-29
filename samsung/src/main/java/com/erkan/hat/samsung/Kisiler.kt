package com.erkan.hat.samsung

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call

object Kisiler {
    private val onbellek = HashMap<String, String?>()

    fun numara(c: Call): String = c.details.handle?.schemeSpecificPart.orEmpty()

    /** Rehberdeki ad; yoksa null. */
    fun ad(ctx: Context, numara: String): String? {
        if (numara.isBlank()) return null
        synchronized(onbellek) { if (onbellek.containsKey(numara)) return onbellek[numara] }
        val ad = runCatching {
            ctx.contentResolver.query(
                Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numara)),
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null
            )?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
        synchronized(onbellek) { onbellek[numara] = ad }
        return ad
    }
}
