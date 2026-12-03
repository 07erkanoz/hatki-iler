package com.erkan.hat.ui

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HizliYanitlarTest {
    private val c = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun duzenlenmediyseVarsayilanDortMesaj() {
        HizliYanitlar.baslat(c); HizliYanitlar.sifirla()
        assertEquals(4, HizliYanitlar.liste(c).size)
    }

    @Test fun kaydedilenListeBosluklariAtarVeEnCokAlti() {
        HizliYanitlar.baslat(c)
        HizliYanitlar.yaz(listOf(" a ", "", "b", "c", "d", "e", "f", "g"))
        assertEquals(listOf("a", "b", "c", "d", "e", "f"), HizliYanitlar.liste(c))
        HizliYanitlar.baslat(c)
        assertEquals(6, HizliYanitlar.liste(c).size)
        HizliYanitlar.sifirla()
    }
}
