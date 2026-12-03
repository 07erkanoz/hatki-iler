package com.erkan.hat

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.ui.graphics.toArgb
import com.erkan.hat.ui.Renk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalTime
import java.time.ZonedDateTime

/** "Geri ara" görevi: [zaman] hatırlatma anı (ms), [metin] isteğe bağlı açıklama (genelde görüşme notu). */
data class Gorev(val id: Long, val numara: String, val metin: String, val zaman: Long, val tamam: Boolean = false,
                 val tamamZamani: Long = 0)

/** Görüşme sonrası hızlı süreler. */
enum class GorevSuresi { BIR_SAAT, BU_AKSAM, YARIN_SABAH }

/** Seçilen hızlı sürenin anı: bir saat sonra; bu akşam 20:00 (geçtiyse yarın 20:00); yarın 10:00. */
internal fun gorevZamani(s: GorevSuresi, simdi: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime = when (s) {
    GorevSuresi.BIR_SAAT -> simdi.plusHours(1).withSecond(0).withNano(0)
    GorevSuresi.BU_AKSAM -> simdi.with(LocalTime.of(20, 0)).let { if (!it.isAfter(simdi.plusMinutes(30))) it.plusDays(1) else it }
    GorevSuresi.YARIN_SABAH -> simdi.plusDays(1).with(LocalTime.of(10, 0))
}

/**
 * Geri dönüş görevleri. Telefonda kalır (Hat'ın kendi tercihlerinde). Zamanı gelince bildirim çıkar: Ara ve Tamamlandı.
 * Telefon yeniden başlayınca bekleyen hatırlatmalar yeniden kurulur ([GorevAlici]).
 */
object Gorevler {
    private lateinit var ctx: Context
    private val sp by lazy { ctx.getSharedPreferences("gorevler", Context.MODE_PRIVATE) }
    private val _liste = MutableStateFlow<List<Gorev>>(emptyList())
    val liste: StateFlow<List<Gorev>> = _liste

    const val EYLEM_GOREV = "com.erkan.hat.GOREV"
    const val EYLEM_GOREV_TAMAM = "com.erkan.hat.GOREV_TAMAM"
    const val EK_GOREV = "gorev"

    fun baslat(c: Context) {
        ctx = c.applicationContext
        _liste.value = oku()
    }

    private fun oku(): List<Gorev> = sp.getString("liste", "").orEmpty().lines().mapNotNull { s ->
        val p = s.split('\t')
        if (p.size < 4) null else Gorev(p[0].toLongOrNull() ?: return@mapNotNull null, p[1], p[2].replace("\\n", "\n"),
            p[3].toLongOrNull() ?: 0, p.getOrNull(4) == "1", p.getOrNull(5)?.toLongOrNull() ?: 0)
    }

    private fun yaz(l: List<Gorev>) {
        // Tamamlananlar 30 gün sonra listeden düşer.
        val sinir = System.currentTimeMillis() - 30L * 86_400_000L
        val kalan = l.filter { !it.tamam || it.tamamZamani > sinir }.sortedBy { it.zaman }
        _liste.value = kalan
        sp.edit().putString("liste", kalan.joinToString("\n") {
            listOf(it.id, it.numara, it.metin.replace("\t", " ").replace("\n", "\\n"), it.zaman, if (it.tamam) 1 else 0, it.tamamZamani)
                .joinToString("\t")
        }).apply()
    }

    fun ekle(numara: String, metin: String, zaman: Long): Gorev {
        val g = Gorev(System.currentTimeMillis(), numara, metin.trim(), zaman)
        yaz(_liste.value + g)
        kur(g)
        return g
    }

    fun ertele(id: Long, yeniZaman: Long) {
        val g = _liste.value.firstOrNull { it.id == id } ?: return
        val yeni = g.copy(zaman = yeniZaman, tamam = false)
        yaz(_liste.value.map { if (it.id == id) yeni else it })
        kur(yeni)
    }

    fun tamamla(id: Long) {
        yaz(_liste.value.map { if (it.id == id) it.copy(tamam = true, tamamZamani = System.currentTimeMillis()) else it })
        iptal(id)
        ctx.getSystemService(NotificationManager::class.java).cancel(bildirimNo(id))
    }

    fun sil(id: Long) {
        yaz(_liste.value.filterNot { it.id == id })
        iptal(id)
    }

    /** Numaranın açık görevleri (en yakını önce). */
    fun acik(numara: String): List<Gorev> = _liste.value.filter { !it.tamam && ayniNumara(it.numara, numara) }

    /** Bekleyen bütün hatırlatmaları yeniden kurar (telefon yeniden başlayınca). */
    fun hepsiniKur() = _liste.value.filter { !it.tamam }.forEach(::kur)

    private fun bildirimNo(id: Long) = 600_000 + (id % 100_000).toInt()

    private fun alarm(id: Long): PendingIntent = PendingIntent.getBroadcast(ctx, bildirimNo(id),
        Intent(ctx, GorevAlici::class.java).setAction(EYLEM_GOREV).setData(Uri.parse("hat-gorev:$id")).putExtra(EK_GOREV, id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun kur(g: Gorev) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val kalan = (g.zaman - System.currentTimeMillis()).coerceAtLeast(1_000L)
        runCatching { am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + kalan, alarm(g.id)) }
    }

    private fun iptal(id: Long) {
        runCatching { ctx.getSystemService(AlarmManager::class.java).cancel(alarm(id)) }
    }

    /** Zamanı gelen görevin bildirimi: "Geri ara: Ad", metin, Ara ve Tamamlandı. */
    internal fun bildir(c: Context, id: Long) {
        val g = _liste.value.firstOrNull { it.id == id && !it.tamam } ?: return
        val ad = Telefon.kisiAdi(g.numara) ?: g.numara.ifBlank { c.getString(R.string.bilinmeyen) }
        val no = bildirimNo(id)
        val ara = Bildirim.acilis(c, Bildirim.EYLEM_GERI_ARA, no, g.numara, Uri.fromParts("tel", g.numara, null))
        val tamam = PendingIntent.getBroadcast(c, no, Intent(c, GorevAlici::class.java).setAction(EYLEM_GOREV_TAMAM)
            .setData(Uri.parse("hat-gorev-tamam:$id")).putExtra(EK_GOREV, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = Notification.Builder(c, Bildirim.KANAL_HATIRLAT)
            .setSmallIcon(R.drawable.ic_bildirim_hatirlat)
            .setColor(Renk.Nane.toArgb())
            .setContentTitle(c.getString(R.string.gorev_bildirim_baslik, ad))
            .setContentText(g.metin.ifBlank { g.numara })
            .setContentIntent(Bildirim.acilis(c))
            .setAutoCancel(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .addAction(Notification.Action.Builder(null, c.getString(R.string.ara), ara).build())
            .addAction(Notification.Action.Builder(null, c.getString(R.string.gorev_tamamlandi), tamam).build())
            .build()
        c.getSystemService(NotificationManager::class.java).notify(no, n)
    }
}

/** Görev alarmı ve bildirimdeki Tamamlandı (yalnız uygulamanın kendisinden). */
class GorevAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        when (i.action) {
            Gorevler.EYLEM_GOREV -> Gorevler.bildir(c, i.getLongExtra(Gorevler.EK_GOREV, 0))
            Gorevler.EYLEM_GOREV_TAMAM -> Gorevler.tamamla(i.getLongExtra(Gorevler.EK_GOREV, 0))
        }
    }
}

/** Telefon açılınca ya da Hat güncellenince bekleyen görev hatırlatmaları yeniden kurulur (alarmlar silinir). */
class AcilisAlici : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Gorevler.hepsiniKur()
    }
}
