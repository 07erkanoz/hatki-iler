package com.erkan.hat

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(application = android.app.Application::class, sdk = [35])
class YedekTest {
    private val c: Context = ApplicationProvider.getApplicationContext()

    @Test fun yazilanYedekGeriYuklenir() {
        Tercih.baslat(c)
        c.getSharedPreferences("hat", Context.MODE_PRIVATE).edit().putInt("tema", 3).putString("kural_onekler", "0850=1")
            .putString("spam_numaralar", "5324182290").commit()
        c.getSharedPreferences("notlar", Context.MODE_PRIVATE).edit().putString("5324182290", "kira konuşuldu").commit()
        c.getSharedPreferences("afisler", Context.MODE_PRIVATE).edit().putString("5324182290", "RESIM").commit()
        File(c.filesDir, "afis").apply { mkdirs() }.resolve("5324182290.jpg").writeBytes(byteArrayOf(1, 2, 3))

        val cikis = ByteArrayOutputStream()
        val ozet = Yedek.yaz(c, cikis, Yedek.Parca.entries.toSet())
        assertTrue(Yedek.Parca.AYARLAR in ozet.sayilar && Yedek.Parca.NOTLAR in ozet.sayilar)

        // Telefon sıfırlanmış gibi: tercihler ve dosyalar silinir.
        listOf("hat", "notlar", "afisler").forEach { c.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        File(c.filesDir, "afis").deleteRecursively()

        Yedek.geriYukle(c, ByteArrayInputStream(cikis.toByteArray()), Yedek.Parca.entries.toSet())
        val hat = c.getSharedPreferences("hat", Context.MODE_PRIVATE)
        assertEquals(3, hat.getInt("tema", 0))
        assertEquals("0850=1", hat.getString("kural_onekler", null))
        assertEquals("5324182290", hat.getString("spam_numaralar", null))
        assertEquals("kira konuşuldu", c.getSharedPreferences("notlar", Context.MODE_PRIVATE).getString("5324182290", null))
        assertEquals(3, File(c.filesDir, "afis/5324182290.jpg").length().toInt())
    }

    @Test fun secilmeyenParcaGeriYuklenmez() {
        Tercih.baslat(c)
        c.getSharedPreferences("hat", Context.MODE_PRIVATE).edit().putInt("tema", 5).commit()
        c.getSharedPreferences("notlar", Context.MODE_PRIVATE).edit().putString("1", "a").commit()
        val cikis = ByteArrayOutputStream()
        Yedek.yaz(c, cikis, Yedek.Parca.entries.toSet())
        listOf("hat", "notlar").forEach { c.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
        Yedek.geriYukle(c, ByteArrayInputStream(cikis.toByteArray()), setOf(Yedek.Parca.NOTLAR))
        assertEquals(0, c.getSharedPreferences("hat", Context.MODE_PRIVATE).getInt("tema", 0))
        assertEquals("a", c.getSharedPreferences("notlar", Context.MODE_PRIVATE).getString("1", null))
    }

    @Test fun dosyaAdiTarihli() {
        assertTrue(Yedek.dosyaAdi(0).matches(Regex("""Hat-yedek-\d{4}-\d{2}-\d{2}\.hat""")))
    }
}
