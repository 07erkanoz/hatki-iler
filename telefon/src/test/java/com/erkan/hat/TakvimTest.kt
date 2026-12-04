package com.erkan.hat

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class TakvimTest {
    @Test fun izinYoksaEtkinlikYok() {
        assertNull(Takvim.suAnki(ApplicationProvider.getApplicationContext()))
    }
}
