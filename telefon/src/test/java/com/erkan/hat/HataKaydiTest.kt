package com.erkan.hat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class HataKaydiTest {
    @Test fun ayniAndaYazilanSatirlarKaybolmaz() {
        HataKaydi.baslat(ApplicationProvider.getApplicationContext<Context>())
        HataKaydi.temizle()
        (0 until 4).map { t -> Thread { repeat(25) { HataKaydi.olay("satır $t-$it") } } }.onEach { it.start() }.forEach { it.join() }
        val m = HataKaydi.metin()
        for (t in 0 until 4) for (i in 0 until 25) assertTrue("$t-$i", m.lines().any { it.endsWith("satır $t-$i") })
        repeat(300) { HataKaydi.olay("yeni $it") }
        assertEquals(200, HataKaydi.metin().lines().count { " yeni " in it })
        HataKaydi.temizle()
        assertEquals("", HataKaydi.metin())
    }
}
