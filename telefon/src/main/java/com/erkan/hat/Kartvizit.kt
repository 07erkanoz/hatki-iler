package com.erkan.hat

import android.provider.ContactsContract.CommonDataKinds.Phone

/**
 * Kartvizit metninden alanlar: ad, şirket, unvan, numaralar (türüyle), e-posta. Okuma (ML Kit) telefonda yapılır; bu
 * sınıf yalnız okunan satırları ayırır. Sonuç her zaman kullanıcıya gösterilip düzeltilir, doğrudan kaydedilmez.
 */
object Kartvizit {
    /** Okunan satır; [boy] satırın piksel yüksekliği (büyük yazılan ad olma olasılığı yüksek). */
    data class Satir(val metin: String, val boy: Int = 0)

    enum class Alan { AD, SIRKET, CEP, IS, EV, FAKS, EPOSTA }

    data class Bulunan(val metin: String, val alan: Alan, val unvan: String = "")

    // Android'in düzenli ifade motoru (ICU) JVM'in U (UNICODE_CHARACTER_CLASS) bayrağını tanımaz; JVM'de de \b ve \w o bayrak
    // olmadan yalnız ASCII harfleri sayar. Türkçe harfler için sınırlar \p{L} ile yazılır; büyük/küçük harf IGNORE_CASE ile.
    private val EPOSTA = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val WEB = Regex("(?i)(www\\.|https?://|\\.com(\\.tr)?\\b|\\.net\\b|\\.org\\b)")
    /** Numara adayı: rakam, boşluk, nokta, tire, parantez ve başta +. */
    private val NUMARA = Regex("\\+?\\(?\\d[\\d\\s().-]{8,}\\d")
    private val SIRKET = Regex("(?<!\\p{L})(ltd|şti|sti|a\\.?ş|san\\.?|tic\\.?|holding|inşaat|insaat|group|grup|inc|llc|gmbh|co\\.|" +
        "hukuk bürosu|avukatlık|danışmanlık|mühendislik|yapı|sanayi|ticaret|limited|anonim|şirketi|kooperatif|vakfı|derneği|ajans|" +
        "bank|sigorta|otel|hotel|restoran|mağaza|market|eczane|klinik|hastane|tekstil|lojistik|emlak|gayrimenkul)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val UNVAN = Regex("(?<!\\p{L})(müdür\\p{L}*|mudur\\p{L}*|uzman\\p{L}*|mühendis\\p{L}*|muhendis\\p{L}*|avukat\\p{L}*|direktör\\p{L}*|direktor\\p{L}*|" +
        "yönetici\\p{L}*|yonetici\\p{L}*|temsilci\\p{L}*|sorumlu\\p{L}*|danışman\\p{L}*|danisman\\p{L}*|asistan\\p{L}*|sekreter\\p{L}*|koordinatör\\p{L}*|" +
        "başkan\\p{L}*|baskan\\p{L}*|kurucu\\p{L}*|ortağı|ortak|şef|sef|ceo|cfo|cto|manager|director|engineer|consultant|founder|partner|specialist)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val ON_EK = Regex("^(av\\.|dr\\.|op\\.\\s*dr\\.|prof\\.\\s*dr\\.|doç\\.\\s*dr\\.|mim\\.|müh\\.|uzm\\.|ecz\\.|dt\\.)\\s*", RegexOption.IGNORE_CASE)

    fun ayir(satirlar: List<Satir>): List<Bulunan> {
        val sonuc = ArrayList<Bulunan>()
        val kalan = ArrayList<Satir>()
        var unvan = ""
        for (s in satirlar) {
            val m = s.metin.trim()
            if (m.isEmpty()) continue
            val eposta = EPOSTA.find(m)
            var kullanildi = false
            if (eposta != null) { sonuc += Bulunan(eposta.value.lowercase(), Alan.EPOSTA); kullanildi = true }
            val temiz = m.replace(EPOSTA, " ")
            val eslesmeler = NUMARA.findAll(temiz).filter { it.value.count(Char::isDigit) in 10..15 }.toList()
            if (eslesmeler.isNotEmpty()) {
                // Her numaranın etiketi, kendinden önceki numaradan sonraki metindir ("GSM: … Tel: …").
                var bas = 0
                eslesmeler.forEach { e -> sonuc += Bulunan(bicim(e.value), numaraTuru(temiz.substring(bas, e.range.first), e.value)); bas = e.range.last + 1 }
                kullanildi = true
            }
            if (kullanildi) continue
            if (WEB.containsMatchIn(m)) continue
            if (SIRKET.containsMatchIn(m)) { sonuc += Bulunan(duzelt(m), Alan.SIRKET); continue }
            if (UNVAN.containsMatchIn(m) && m.split(' ').size <= 6 && ON_EK.find(m) == null) { if (unvan.isEmpty()) unvan = duzelt(m); continue }
            kalan += s
        }
        // Ad: rakamsız, 2–4 kelimelik, harflerden oluşan satırlardan en büyük yazılanı (eşitse ilki).
        val adlar = kalan.filter { adOlabilir(it.metin) }
        val ad = adlar.maxWithOrNull(compareBy<Satir> { it.boy }.thenBy { -adlar.indexOf(it) })
        if (ad != null) sonuc.add(0, Bulunan(duzelt(ON_EK.replace(ad.metin.trim(), "")), Alan.AD))
        // Unvan şirkete eklenir (rehberde şirketin unvan alanı); şirket yoksa tek başına kalır.
        if (unvan.isNotEmpty()) {
            val i = sonuc.indexOfFirst { it.alan == Alan.SIRKET }
            if (i >= 0) sonuc[i] = sonuc[i].copy(unvan = unvan) else sonuc += Bulunan("", Alan.SIRKET, unvan)
        }
        return sonuc.distinctBy { it.alan to if (it.alan in NUMARA_ALANLARI) numaraAnahtari(it.metin) else it.metin.lowercase() }
    }

    private val NUMARA_ALANLARI = setOf(Alan.CEP, Alan.IS, Alan.EV, Alan.FAKS)

    internal fun adOlabilir(m: String): Boolean {
        val t = ON_EK.replace(m.trim(), "")
        if (t.any { it.isDigit() } || t.contains('@') || t.length > 40) return false
        val kelimeler = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return kelimeler.size in 2..4 && kelimeler.all { k -> k.all { it.isLetter() || it == '-' || it == '\'' || it == '.' } && k.any(Char::isLetter) }
    }

    /** Satırdaki etikete göre (GSM, Tel, Faks…) ya da numaranın kendisine göre (5 ile başlayan cep). */
    internal fun numaraTuru(etiket: String, numara: String): Alan {
        val once = etiket.lowercase()
        return when {
            Regex("(faks|fax|\\bf\\s*[:.])").containsMatchIn(once) -> Alan.FAKS
            Regex("(gsm|cep|mobil|mobile|\\bm\\s*[:.]|\\bc\\s*[:.])").containsMatchIn(once) -> Alan.CEP
            Regex("(ev\\b|home|\\bh\\s*[:.])").containsMatchIn(once) -> Alan.EV
            Regex("(tel|telefon|phone|iş|is\\b|\\bt\\s*[:.]|\\bo\\s*[:.])").containsMatchIn(once) -> Alan.IS
            ulusal(numara).startsWith("5") -> Alan.CEP
            else -> Alan.IS
        }
    }

    /** Türkiye numarasının ülke kodu ve baştaki 0 atılmış 10 hanesi. */
    private fun ulusal(n: String): String {
        var d = n.filter(Char::isDigit)
        if (d.startsWith("0090")) d = d.drop(4) else if (d.startsWith("90") && d.length == 12) d = d.drop(2)
        return d.removePrefix("0")
    }

    /** "+90 (532) 418-22-18" → "0532 418 22 18"; Türkiye dışı numara olduğu gibi (boşlukları sadeleşmiş). */
    internal fun bicim(n: String): String {
        val u = ulusal(n)
        val yerli = !n.trim().startsWith("+") || n.filter(Char::isDigit).startsWith("90")
        return if (yerli && u.length == 10) "0${u.take(3)} ${u.substring(3, 6)} ${u.substring(6, 8)} ${u.substring(8)}"
        else n.trim().replace(Regex("[\\s().-]+"), " ").trim()
    }

    /** BÜYÜK HARFLE yazılmışsa Türkçe kurallarla Baş Harfleri Büyük; değilse olduğu gibi. */
    internal fun duzelt(m: String): String {
        val t = m.trim().replace(Regex("\\s+"), " ")
        val harfler = t.filter { it.isLetter() }
        if (harfler.isEmpty() || harfler.any { it.isLowerCase() }) return t
        val tr = java.util.Locale.forLanguageTag("tr")
        return t.lowercase(tr).split(' ').joinToString(" ") { k ->
            if (k.length <= 1) k.uppercase(tr) else k.substring(0, 1).uppercase(tr) + k.substring(1)
        }
    }

    /** Bulunanları forma aktarır: ad/soyad (son kelime soyad), şirket, unvan, numaralar (formdakiler korunur), e-posta. */
    fun formaAktar(f: KisiKaydi.Form, l: List<Bulunan>): KisiKaydi.Form {
        var yeni = f
        l.firstOrNull { it.alan == Alan.AD }?.metin?.let { ad ->
            val k = ad.split(' ').filter { it.isNotBlank() }
            yeni = if (k.size >= 2) yeni.copy(ad = k.dropLast(1).joinToString(" "), soyad = k.last()) else yeni.copy(ad = ad, soyad = "")
        }
        l.firstOrNull { it.alan == Alan.SIRKET }?.let { yeni = yeni.copy(sirket = it.metin.ifBlank { yeni.sirket }, unvan = it.unvan.ifBlank { yeni.unvan }) }
        l.firstOrNull { it.alan == Alan.EPOSTA }?.let { yeni = yeni.copy(eposta = it.metin) }
        val numaralar = yeni.numaralar.toMutableList()
        l.filter { it.alan in NUMARA_ALANLARI }.forEach { b ->
            val tur = when (b.alan) {
                Alan.CEP -> Phone.TYPE_MOBILE; Alan.EV -> Phone.TYPE_HOME; Alan.FAKS -> Phone.TYPE_FAX_WORK; else -> Phone.TYPE_WORK
            }
            val i = numaralar.indexOfFirst { ayniNumara(it.numara, b.metin) }
            if (i >= 0) numaralar[i] = numaralar[i].copy(tur = tur) else numaralar += KisiKaydi.Numara(b.metin, tur)
        }
        return yeni.copy(numaralar = numaralar.filter { it.numara.isNotBlank() }.ifEmpty { numaralar })
    }
}
