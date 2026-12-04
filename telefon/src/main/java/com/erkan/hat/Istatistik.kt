package com.erkan.hat

import android.content.Context
import android.provider.CallLog
import java.time.LocalDate
import java.time.ZoneId

/** Arama istatistiği: dönem özeti, hat dakikaları ve paket uyarısı, CSV dışa aktarma. Hepsi telefonda hesaplanır. */
object Istatistik {
    data class Satir(val numara: String, val ad: String, val tur: KayitTuru, val zaman: Long, val sure: Int, val hat: String?)
    data class KisiSuresi(val numara: String, val ad: String, val sure: Int)
    data class Ozet(val toplamSure: Int, val arama: Int, val cevapsiz: Int, val enCok: List<KisiSuresi>)

    /** Çağrı geçmişinden [baslangic] sonrası (600 kayıt sınırı yok). */
    fun oku(c: Context, baslangic: Long): List<Satir> {
        val l = ArrayList<Satir>()
        runCatching {
            c.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION, CallLog.Calls.PHONE_ACCOUNT_ID, CallLog.Calls.CACHED_LOOKUP_URI),
                "${CallLog.Calls.DATE} >= ?", arrayOf(baslangic.toString()), "${CallLog.Calls.DATE} DESC")?.use { k ->
                while (k.moveToNext()) {
                    val tur = when (k.getInt(2)) {
                        CallLog.Calls.INCOMING_TYPE, CallLog.Calls.ANSWERED_EXTERNALLY_TYPE -> KayitTuru.GELEN
                        CallLog.Calls.OUTGOING_TYPE -> KayitTuru.GIDEN
                        CallLog.Calls.MISSED_TYPE, CallLog.Calls.VOICEMAIL_TYPE -> KayitTuru.CEVAPSIZ
                        CallLog.Calls.BLOCKED_TYPE -> KayitTuru.ENGELLI
                        else -> KayitTuru.REDDEDILEN
                    }
                    val no = k.getString(0).orEmpty()
                    // Kişi silinmişse ya da Hat'ta kapatılmış bir hesaptaysa sistemin kaydettiği ad kullanılmaz.
                    val ad = k.getString(1).orEmpty().takeIf {
                        Telefon.kisiBul(no) != null || (RehberHesaplari.gizli.isEmpty() &&
                            (Telefon.rehber.value.isEmpty() || k.getString(6).isNullOrEmpty()))
                    }.orEmpty()
                    l += Satir(no, ad, tur, k.getLong(3), k.getInt(4), k.getString(5))
                }
            }
        }
        return l
    }

    internal fun ozet(l: List<Satir>, adBul: (String) -> String?): Ozet {
        val enCok = l.filter { it.sure > 0 && it.numara.isNotBlank() }.groupBy { numaraAnahtari(it.numara) }
            .map { (_, g) -> KisiSuresi(g.first().numara, adBul(g.first().numara) ?: g.first().ad.ifBlank { g.first().numara }, g.sumOf { it.sure }) }
            .sortedByDescending { it.sure }.take(5)
        return Ozet(l.sumOf { it.sure }, l.size, l.count { it.tur == KayitTuru.CEVAPSIZ }, enCok)
    }

    // --- Hat dakikaları ve paket ---

    fun donemGunu(hat: String): Int = Tercih.sayi("donem_$hat", 1).coerceIn(1, 28)
    fun donemGunuYaz(hat: String, gun: Int) = Tercih.sayiYaz("donem_$hat", gun.coerceIn(1, 28))
    /** Paket dakikası; 0 girilmemiş. */
    fun paket(hat: String): Int = Tercih.sayi("paket_$hat", 0)
    fun paketYaz(hat: String, dk: Int) = Tercih.sayiYaz("paket_$hat", dk.coerceAtLeast(0))

    /** Bu dönemin başı: dönem günü bugünden sonraysa bir önceki ay. */
    internal fun donemBasi(gun: Int, bugun: LocalDate = LocalDate.now()): LocalDate {
        val buAy = bugun.withDayOfMonth(gun.coerceAtMost(bugun.lengthOfMonth()))
        return if (buAy.isAfter(bugun)) bugun.minusMonths(1).let { it.withDayOfMonth(gun.coerceAtMost(it.lengthOfMonth())) } else buAy
    }

    fun donemBasiMs(hat: String): Long = donemBasi(donemGunu(hat)).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Hattın bu dönemde giden aramalarının dakikası (her arama yukarı yuvarlanır; operatör hesabı farklı olabilir). */
    internal fun gidenDakika(l: List<Satir>, hat: String, basi: Long): Int =
        l.filter { it.hat == hat && it.tur == KayitTuru.GIDEN && it.zaman >= basi && it.sure > 0 }.sumOf { (it.sure + 59) / 60 }

    /** Arama bitince: paketin %80'i geçildiyse dönemde bir kez bildirim. */
    fun paketDenetle(c: Context, hat: String) {
        val p = paket(hat)
        if (p <= 0) return
        val basi = donemBasiMs(hat)
        val dk = gidenDakika(oku(c, basi), hat, basi)
        if (dk * 100 < p * 80) return
        val anahtar = "paket_uyari_$hat"
        if (Tercih.metin(anahtar) == basi.toString()) return
        Tercih.metinYaz(anahtar, basi.toString())
        Bildirim.paketUyarisi(c, Hatlar.bul(hat)?.ad ?: "SIM", dk, p)
    }

    // --- CSV ---

    /** Bütün geçmiş: tarih, saat, kişi, numara, tür, süre (sn), hat. Excel'de açılır (UTF-8 BOM, noktalı virgül). */
    fun csvYaz(c: Context, hedef: android.net.Uri, turAdi: (KayitTuru) -> String) {
        val l = oku(c, 0)
        val bicim = java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy;HH:mm")
        c.contentResolver.openOutputStream(hedef, "wt")!!.bufferedWriter(Charsets.UTF_8).use { w ->
            w.write("﻿Tarih;Saat;Kişi;Numara;Tür;Süre (sn);Hat\n")
            l.forEach { s ->
                val z = java.time.Instant.ofEpochMilli(s.zaman).atZone(ZoneId.systemDefault())
                val ad = (Telefon.kisiAdi(s.numara) ?: s.ad).replace(';', ',')
                w.write("${z.format(bicim)};$ad;${s.numara};${turAdi(s.tur)};${s.sure};${s.hat?.let { Hatlar.bul(it)?.ad }.orEmpty()}\n")
            }
        }
    }
}
