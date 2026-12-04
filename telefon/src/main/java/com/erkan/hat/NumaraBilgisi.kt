package com.erkan.hat

/**
 * Rehberde olmayan numaranın ne olduğu, internetsiz: cep (ön ekin ilk operatörü), sabit hat (il), 0850 / 444 / 0800,
 * yurt dışı (ülke). Taşınan numarada operatör, numaranın ilk verildiği operatördür; Android gerçeğini söylemez.
 */
object NumaraBilgisi {
    enum class Tur { CEP, SABIT, KURUMSAL, UCRETSIZ, YURT_DISI }

    /** [ek]: operatör adı (CEP), il adı (SABIT), ön ek (KURUMSAL: "0850" / "444"), ülke ISO kodu (YURT_DISI). */
    data class Bilgi(val tur: Tur, val ek: String? = null)

    private val operatorler = mapOf(
        "50" to "Türk Telekom", "55" to "Türk Telekom", "53" to "Turkcell", "54" to "Vodafone",
    )

    private val iller: Map<String, String> = """
        212 İstanbul|216 İstanbul|222 Eskişehir|224 Bursa|226 Yalova|228 Bilecik|232 İzmir|236 Manisa|242 Antalya|
        246 Isparta|248 Burdur|252 Muğla|256 Aydın|258 Denizli|262 Kocaeli|264 Sakarya|266 Balıkesir|272 Afyonkarahisar|
        274 Kütahya|276 Uşak|282 Tekirdağ|284 Edirne|286 Çanakkale|288 Kırklareli|312 Ankara|318 Kırıkkale|322 Adana|
        324 Mersin|326 Hatay|328 Osmaniye|332 Konya|338 Karaman|342 Gaziantep|344 Kahramanmaraş|346 Sivas|348 Kilis|
        352 Kayseri|354 Yozgat|356 Tokat|358 Amasya|362 Samsun|364 Çorum|366 Kastamonu|368 Sinop|370 Karabük|
        372 Zonguldak|374 Bolu|376 Çankırı|378 Bartın|380 Düzce|382 Aksaray|384 Nevşehir|386 Kırşehir|388 Niğde|
        412 Diyarbakır|414 Şanlıurfa|416 Adıyaman|422 Malatya|424 Elazığ|426 Bingöl|428 Tunceli|432 Van|434 Bitlis|
        436 Muş|438 Hakkari|442 Erzurum|446 Erzincan|452 Ordu|454 Giresun|456 Gümüşhane|458 Bayburt|462 Trabzon|
        464 Rize|466 Artvin|472 Ağrı|474 Kars|476 Iğdır|478 Ardahan|482 Mardin|484 Siirt|486 Şırnak|488 Batman
    """.split('|').map { it.trim() }.filter { it.isNotEmpty() }.associate { it.substring(0, 3) to it.substring(4) }

    /** [simUlkesi]: SIM'in ülkesi (ISO, büyük harf); yalnız Türkiye numaraları ayrıntılı tanınır. */
    fun bul(numara: String, simUlkesi: String = "TR"): Bilgi? {
        val t = numara.trim()
        val rakam = t.filter { it.isDigit() }
        if (rakam.length < 7) return null
        val ulke = UlkeKodu.bul(t)
        val yurtici: String? = when {
            ulke != null && ulke.kod == "90" -> rakam.removePrefix("00").removePrefix("90")
            ulke != null -> return if (ulke.iso.equals(simUlkesi, true)) null else Bilgi(Tur.YURT_DISI, ulke.iso)
            simUlkesi.equals("TR", true) -> rakam.removePrefix("0")
            else -> null
        }
        if (yurtici == null) return null
        if (yurtici.length == 7 && yurtici.startsWith("444")) return Bilgi(Tur.KURUMSAL, "444")
        if (yurtici.length != 10) return null
        val ilk3 = yurtici.substring(0, 3)
        return when {
            yurtici.startsWith("5") -> Bilgi(Tur.CEP, operatorler[yurtici.substring(0, 2)])
            ilk3 == "850" -> Bilgi(Tur.KURUMSAL, "0850")
            ilk3 == "800" -> Bilgi(Tur.UCRETSIZ)
            iller.containsKey(ilk3) -> Bilgi(Tur.SABIT, iller[ilk3])
            else -> null
        }
    }

    fun simUlkesi(c: android.content.Context): String = runCatching {
        c.getSystemService(android.telephony.TelephonyManager::class.java).simCountryIso.uppercase()
    }.getOrNull().orEmpty().ifBlank { "TR" }
}
