package com.erkan.hat

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Hat simgesine basılı tutunca: Tuşlar, son aranan ve en sık aranan iki kişi (geçmiş değiştikçe güncellenir).
 * Hızlı ayarlar: "Cevapsıza dön" ve "Sessiz saatler" düğmeleri.
 */
object Kisayollar {
    private var son: List<String> = emptyList()

    internal fun secilenler(gecmis: List<Kayit>): Pair<Kayit?, List<Kayit>> {
        val sonAranan = gecmis.firstOrNull { it.tur == KayitTuru.GIDEN && it.numara.isNotBlank() }
        val sik = sikArananlar(gecmis, emptyMap(), 90, 4).map { it.first }
            .filterNot { sonAranan != null && ayniNumara(it.numara, sonAranan.numara) }.take(2)
        return sonAranan to sik
    }

    fun guncelle(c: Context, gecmis: List<Kayit>) {
        val sm = c.getSystemService(ShortcutManager::class.java) ?: return
        val (sonAranan, sik) = secilenler(gecmis)
        val imza = listOfNotNull(sonAranan?.numara) + sik.map { it.numara }
        if (imza == son) return
        son = imza
        val ana = ComponentName(c, MainActivity::class.java)
        val l = ArrayList<ShortcutInfo>()
        l += ShortcutInfo.Builder(c, "tuslar").setShortLabel(c.getString(R.string.tuslar)).setActivity(ana)
            .setIcon(Icon.createWithResource(c, R.drawable.ic_kisayol_tuslar))
            .setIntent(Intent(Intent.ACTION_DIAL, Uri.parse("tel:")).setComponent(ana)).setRank(0).build()
        fun ara(id: String, k: Kayit, etiket: String, sira: Int) = ShortcutInfo.Builder(c, id)
            .setShortLabel(etiket.take(24)).setLongLabel(etiket).setActivity(ana)
            .setIcon(Icon.createWithResource(c, R.drawable.ic_kisayol_ara))
            .setIntent(Intent(Intent.ACTION_CALL, Uri.fromParts("tel", k.numara, null)).setComponent(ana)).setRank(sira).build()
        sonAranan?.let {
            val ad = Telefon.kisiAdi(it.numara) ?: it.numara
            l += ara("son", it, c.getString(R.string.kisayol_son_aranan, ad), 1)
        }
        sik.forEachIndexed { i, k -> l += ara("sik$i", k, Telefon.kisiAdi(k.numara) ?: k.numara, 2 + i) }
        runCatching { sm.dynamicShortcuts = l.take(sm.maxShortcutCountPerActivity.coerceAtLeast(1)) }
    }

    /** Dönülmemiş en son cevapsız arama (hızlı ayarlar düğmesi için). */
    internal fun sonCevapsiz(gecmis: List<Kayit>): Kayit? {
        val temas = sonTemaslar(gecmis)
        return gecmis.firstOrNull { donulmemisCevapsiz(it, temas) && it.numara.isNotBlank() }
    }
}

/** Hızlı ayarlar: dönülmemiş son cevapsız aramayı arar; yoksa Aramalar açılır. */
class CevapsizKutucugu : TileService() {
    override fun onStartListening() {
        val t = qsTile ?: return
        Tercih.baslat(applicationContext)
        Telefon.baslat(applicationContext)
        val k = Kisayollar.sonCevapsiz(Telefon.gecmis.value)
        t.state = if (k != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(R.string.kisayol_cevapsiza_don)
        if (android.os.Build.VERSION.SDK_INT >= 29) t.subtitle = k?.let { Telefon.kisiAdi(it.numara) ?: it.numara } ?: getString(R.string.kisayol_cevapsiz_yok)
        t.updateTile()
    }

    override fun onClick() {
        val k = Kisayollar.sonCevapsiz(Telefon.gecmis.value)
        val i = if (k != null) Intent(Intent.ACTION_CALL, Uri.fromParts("tel", k.numara, null))
            else Intent(this, MainActivity::class.java).setAction(Bildirim.EYLEM_CEVAPSIZLAR)
        i.setClass(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(android.app.PendingIntent.getActivity(this, 0, i,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
        } else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}

/** Hızlı ayarlar: sessiz saatleri açar / kapatır. */
class SessizSaatKutucugu : TileService() {
    override fun onStartListening() = guncelle()

    override fun onClick() {
        Tercih.baslat(applicationContext)
        AramaKurallari.sessizSaat = !AramaKurallari.sessizSaat
        guncelle()
    }

    private fun guncelle() {
        val t = qsTile ?: return
        Tercih.baslat(applicationContext)
        val acik = AramaKurallari.sessizSaat
        t.state = if (acik) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = getString(R.string.sessiz_saatler)
        if (android.os.Build.VERSION.SDK_INT >= 29) t.subtitle = if (!acik) getString(R.string.sessiz_kapali) else
            "%02d:%02d – %02d:%02d".format(AramaKurallari.sessizBaslangic / 60, AramaKurallari.sessizBaslangic % 60,
                AramaKurallari.sessizBitis / 60, AramaKurallari.sessizBitis % 60)
        t.updateTile()
    }
}
