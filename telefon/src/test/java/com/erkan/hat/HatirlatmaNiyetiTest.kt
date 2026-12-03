package com.erkan.hat

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HatirlatmaNiyetiTest {
    /** İki hatırlatmanın "Geri ara" eylemi ayrı PendingIntent olmalı; biri ötekinin numarasını değiştirmemeli. */
    @Test fun ikiHatirlatmaAyriNiyet() {
        val c = ApplicationProvider.getApplicationContext<android.content.Context>()
        val a = Bildirim.acilis(c, Bildirim.EYLEM_GERI_ARA, 1001, "05321112233", Uri.fromParts("tel", "05321112233", null))
        val b = Bildirim.acilis(c, Bildirim.EYLEM_GERI_ARA, 1001, "05445556677", Uri.fromParts("tel", "05445556677", null))
        assertNotEquals(a, b)
    }
}
