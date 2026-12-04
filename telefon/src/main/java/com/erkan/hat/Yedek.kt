package com.erkan.hat

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.CallLog
import android.provider.ContactsContract
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Hat'ın yedeği: tek bir .hat dosyası (içi zip). Arama geçmişi, arama görselleri (dosyalarıyla), kişiye özel zil
 * sesleri (telefona sonradan eklenmiş ses dosyasının kendisi de), notlar, görevler, hızlı yanıtlar, kurallar, spam,
 * kişiye özel hat ve ayarlar. Rehber Google hesabında yedeklendiği için girmez; WhatsApp mesajları girmez.
 */
object Yedek {
    enum class Parca { GECMIS, GORSELLER, ZILLER, NOTLAR, KURALLAR, AYARLAR }

    const val MIME = "application/vnd.hat.yedek"
    private const val SURUM = 1

    /** Yedeğin özeti (dosyanın başındaki bilgi). */
    data class Ozet(val tarih: Long, val cihaz: String, val sayilar: Map<Parca, Int>, val boyut: Long = 0)

    private val notTercihleri = listOf("notlar", "gorevler", "hizli_yanitlar")
    private val kuralTercihleri = listOf("hatlar", "sik_gizli")
    private val gorselTercihleri = listOf("afisler", "afis_ayar", "video_zili")
    private val ayarTercihleri = listOf("arama_gorunumleri")
    private val kuralAnahtarlari = setOf("spam_numaralar", "sessizde_calsin", "ters_sus")
    private fun kuralAnahtari(k: String) = k.startsWith("kural_") || k in kuralAnahtarlari

    fun dosyaAdi(zaman: Long = System.currentTimeMillis()): String =
        "Hat-yedek-" + java.time.Instant.ofEpochMilli(zaman).atZone(java.time.ZoneId.systemDefault()).toLocalDate() + ".hat"

    // --- Yedek alma ---

    fun yaz(c: Context, hedef: Uri, parcalar: Set<Parca> = Parca.entries.toSet()): Ozet =
        c.contentResolver.openOutputStream(hedef, "wt")!!.use { cikis -> yaz(c, cikis, parcalar) }

    fun yaz(c: Context, cikis: java.io.OutputStream, parcalar: Set<Parca>): Ozet {
        val sayilar = HashMap<Parca, Int>()
        ZipOutputStream(cikis.buffered()).use { z ->
            fun metin(ad: String, s: String) { z.putNextEntry(ZipEntry(ad)); z.write(s.toByteArray()); z.closeEntry() }
            if (Parca.AYARLAR in parcalar) {
                val o = JSONObject()
                o.put("hat", tercihJson(c.getSharedPreferences("hat", Context.MODE_PRIVATE)) { !kuralAnahtari(it) })
                ayarTercihleri.forEach { o.put(it, tercihJson(c.getSharedPreferences(it, Context.MODE_PRIVATE))) }
                metin("ayarlar.json", o.toString()); sayilar[Parca.AYARLAR] = 1
            }
            if (Parca.KURALLAR in parcalar) {
                val o = JSONObject()
                o.put("hat", tercihJson(c.getSharedPreferences("hat", Context.MODE_PRIVATE)) { kuralAnahtari(it) })
                kuralTercihleri.forEach { o.put(it, tercihJson(c.getSharedPreferences(it, Context.MODE_PRIVATE))) }
                metin("kurallar.json", o.toString())
                sayilar[Parca.KURALLAR] = AramaKurallari.onekler.size + AramaKurallari.spamSayisi()
            }
            if (Parca.NOTLAR in parcalar) {
                val o = JSONObject()
                notTercihleri.forEach { o.put(it, tercihJson(c.getSharedPreferences(it, Context.MODE_PRIVATE))) }
                metin("notlar.json", o.toString())
                sayilar[Parca.NOTLAR] = c.getSharedPreferences("notlar", Context.MODE_PRIVATE).all.size
            }
            if (Parca.GORSELLER in parcalar) {
                val o = JSONObject()
                gorselTercihleri.forEach { o.put(it, tercihJson(c.getSharedPreferences(it, Context.MODE_PRIVATE))) }
                metin("gorseller.json", o.toString())
                val klasor = File(c.filesDir, "afis")
                var adet = 0
                klasor.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.forEach { f ->
                    z.putNextEntry(ZipEntry("afis/" + f.name)); f.inputStream().use { it.copyTo(z) }; z.closeEntry(); adet++
                }
                sayilar[Parca.GORSELLER] = c.getSharedPreferences("afisler", Context.MODE_PRIVATE).all.size.coerceAtLeast(if (adet > 0) 1 else 0)
            }
            if (Parca.ZILLER in parcalar) sayilar[Parca.ZILLER] = zilleriYaz(c, z)
            if (Parca.GECMIS in parcalar) {
                val l = gecmisJson(c)
                metin("gecmis.json", l.toString()); sayilar[Parca.GECMIS] = l.length()
            }
            val ozet = Ozet(System.currentTimeMillis(), android.os.Build.MODEL.orEmpty(), sayilar)
            metin("yedek.json", ozetJson(ozet).toString())
            return ozet
        }
    }

    private fun tercihJson(sp: SharedPreferences, sec: (String) -> Boolean = { true }): JSONObject {
        val o = JSONObject()
        sp.all.forEach { (k, v) ->
            if (!sec(k) || v == null) return@forEach
            val d = JSONObject()
            when (v) {
                is String -> d.put("t", "s").put("v", v)
                is Int -> d.put("t", "i").put("v", v)
                is Long -> d.put("t", "l").put("v", v)
                is Boolean -> d.put("t", "b").put("v", v)
                is Float -> d.put("t", "f").put("v", v.toDouble())
                is Set<*> -> d.put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                else -> return@forEach
            }
            o.put(k, d)
        }
        return o
    }

    private fun tercihYukle(sp: SharedPreferences, o: JSONObject?) {
        if (o == null) return
        val e = sp.edit()
        o.keys().forEach { k ->
            val d = o.getJSONObject(k)
            when (d.getString("t")) {
                "s" -> e.putString(k, d.getString("v"))
                "i" -> e.putInt(k, d.getInt("v"))
                "l" -> e.putLong(k, d.getLong("v"))
                "b" -> e.putBoolean(k, d.getBoolean("v"))
                "f" -> e.putFloat(k, d.getDouble("v").toFloat())
                "ss" -> { val a = d.getJSONArray("v"); e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            }
        }
        e.commit()
    }

    private fun ozetJson(o: Ozet) = JSONObject().put("surum", SURUM).put("tarih", o.tarih).put("cihaz", o.cihaz)
        .put("sayilar", JSONObject().apply { o.sayilar.forEach { (p, n) -> put(p.name, n) } })

    /** Arama geçmişi: numara, tarih, süre, tür ve hat yuvası (yeni telefonda SIM kimliği değişir). */
    private fun gecmisJson(c: Context): JSONArray {
        val a = JSONArray()
        val yuva = Hatlar.liste.value.associate { it.kimlik to it.sira }
        runCatching {
            c.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE,
                CallLog.Calls.DURATION, CallLog.Calls.TYPE, CallLog.Calls.PHONE_ACCOUNT_ID, CallLog.Calls.NUMBER_PRESENTATION),
                null, null, "${CallLog.Calls.DATE} ASC")?.use { k ->
                while (k.moveToNext()) {
                    a.put(JSONObject().put("n", k.getString(0).orEmpty()).put("d", k.getLong(1)).put("s", k.getLong(2))
                        .put("t", k.getInt(3)).put("y", yuva[k.getString(4)] ?: 0).put("p", k.getInt(5)))
                }
            }
        }
        return a
    }

    /** Kişiye özel zil sesleri: kişinin numaraları, sesin adı ve (telefona eklenmiş bir dosyaysa) dosyanın kendisi. */
    private fun zilleriYaz(c: Context, z: ZipOutputStream): Int {
        val l = JSONArray()
        runCatching {
            c.contentResolver.query(ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.CUSTOM_RINGTONE),
                "${ContactsContract.Contacts.CUSTOM_RINGTONE} IS NOT NULL", null, null)?.use { k ->
                while (k.moveToNext()) {
                    val id = k.getLong(0)
                    val uri = k.getString(1)?.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: continue
                    val numaralar = kisiNumaralari(c, id)
                    if (numaralar.isEmpty()) continue
                    val o = JSONObject().put("numaralar", JSONArray(numaralar)).put("ad", KisiZili.ad(c, uri).orEmpty())
                        .put("uri", uri.toString())
                    // Sistemin kendi sesi değilse dosya yedeğe kopyalanır.
                    if (!uri.toString().contains("/internal/")) runCatching {
                        c.contentResolver.openInputStream(uri)?.use { g ->
                            val ad = "zil/${l.length()}"
                            z.putNextEntry(ZipEntry(ad)); g.copyTo(z); z.closeEntry()
                            o.put("dosya", ad)
                            o.put("tur", c.contentResolver.getType(uri) ?: "audio/mpeg")
                        }
                    }
                    l.put(o)
                }
            }
        }
        z.putNextEntry(ZipEntry("ziller.json")); z.write(l.toString().toByteArray()); z.closeEntry()
        return l.length()
    }

    private fun kisiNumaralari(c: Context, kisiId: Long): List<String> = runCatching {
        c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER), "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(kisiId.toString()), null)?.use { k -> buildList { while (k.moveToNext()) k.getString(0)?.let(::add) } }
    }.getOrNull().orEmpty()

    // --- Geri yükleme ---

    /** Dosyanın özeti (geri yükleme ekranında gösterilir); .hat değilse null. */
    fun ozetOku(c: Context, kaynak: Uri): Ozet? = runCatching {
        val boyut = c.contentResolver.openAssetFileDescriptor(kaynak, "r")?.use { it.length } ?: 0L
        c.contentResolver.openInputStream(kaynak)?.use { g ->
            ZipInputStream(g.buffered()).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    if (e.name == "yedek.json") {
                        val o = JSONObject(z.readBytes().decodeToString())
                        val s = o.optJSONObject("sayilar")
                        val sayilar = Parca.entries.mapNotNull { p -> s?.takeIf { it.has(p.name) }?.let { p to it.getInt(p.name) } }.toMap()
                        return@runCatching Ozet(o.getLong("tarih"), o.optString("cihaz"), sayilar, boyut)
                    }
                    e = z.nextEntry
                }
                null
            }
        }
    }.getOrNull()

    /** Geri yükler; dönen: eklenen arama kaydı sayısı. Ayarların geçmesi için uygulama sonra yeniden başlatılır. */
    fun geriYukle(c: Context, kaynak: Uri, parcalar: Set<Parca>): Int =
        c.contentResolver.openInputStream(kaynak)!!.use { geriYukle(c, it, parcalar) }

    internal fun geriYukle(c: Context, giris: java.io.InputStream, parcalar: Set<Parca>): Int {
        var eklenen = 0
        val zilDosyalari = HashMap<String, ByteArray>()
        var zilListesi: JSONArray? = null
        giris.let { g ->
            ZipInputStream(g.buffered()).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    val ad = e.name
                    // Yol dışına yazmayı önle: yalnız bilinen adlar.
                    when {
                        ad == "ayarlar.json" && Parca.AYARLAR in parcalar -> {
                            val o = JSONObject(z.readBytes().decodeToString())
                            tercihYukle(c.getSharedPreferences("hat", Context.MODE_PRIVATE), o.optJSONObject("hat"))
                            ayarTercihleri.forEach { tercihYukle(c.getSharedPreferences(it, Context.MODE_PRIVATE), o.optJSONObject(it)) }
                        }
                        ad == "kurallar.json" && Parca.KURALLAR in parcalar -> {
                            val o = JSONObject(z.readBytes().decodeToString())
                            tercihYukle(c.getSharedPreferences("hat", Context.MODE_PRIVATE), o.optJSONObject("hat"))
                            kuralTercihleri.forEach { tercihYukle(c.getSharedPreferences(it, Context.MODE_PRIVATE), o.optJSONObject(it)) }
                        }
                        ad == "notlar.json" && Parca.NOTLAR in parcalar -> {
                            val o = JSONObject(z.readBytes().decodeToString())
                            notTercihleri.forEach { tercihYukle(c.getSharedPreferences(it, Context.MODE_PRIVATE), o.optJSONObject(it)) }
                        }
                        ad == "gorseller.json" && Parca.GORSELLER in parcalar -> {
                            val o = JSONObject(z.readBytes().decodeToString())
                            gorselTercihleri.forEach { tercihYukle(c.getSharedPreferences(it, Context.MODE_PRIVATE), o.optJSONObject(it)) }
                        }
                        ad.startsWith("afis/") && Parca.GORSELLER in parcalar -> {
                            val dosyaAdi = ad.removePrefix("afis/")
                            if (dosyaAdi.isNotBlank() && !dosyaAdi.contains('/') && !dosyaAdi.contains("..")) {
                                val k = File(c.filesDir, "afis").apply { mkdirs() }
                                File(k, dosyaAdi).outputStream().use { z.copyTo(it) }
                            }
                        }
                        ad == "ziller.json" && Parca.ZILLER in parcalar -> zilListesi = JSONArray(z.readBytes().decodeToString())
                        ad.startsWith("zil/") && Parca.ZILLER in parcalar -> zilDosyalari[ad] = z.readBytes()
                        ad == "gecmis.json" && Parca.GECMIS in parcalar -> eklenen = gecmisYukle(c, JSONArray(z.readBytes().decodeToString()))
                    }
                    e = z.nextEntry
                }
            }
        }
        zilListesi?.let { zilleriYukle(c, it, zilDosyalari) }
        return eklenen
    }

    /** Arama geçmişini ekler; aynı numara ve saatte kayıt zaten varsa atlar (Smart Switch'le gelen ikilenmez). */
    private fun gecmisYukle(c: Context, a: JSONArray): Int {
        val mevcut = HashSet<String>()
        runCatching {
            c.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE), null, null, null)?.use { k ->
                while (k.moveToNext()) mevcut += numaraAnahtari(k.getString(0).orEmpty()) + "|" + k.getLong(1) / 1000
            }
        }
        val hatlar = Hatlar.liste.value.associateBy { it.sira }
        val yeni = ArrayList<ContentValues>()
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            val n = o.optString("n"); val d = o.getLong("d")
            if (!mevcut.add(numaraAnahtari(n) + "|" + d / 1000)) continue
            yeni += ContentValues().apply {
                put(CallLog.Calls.NUMBER, n); put(CallLog.Calls.DATE, d); put(CallLog.Calls.DURATION, o.optLong("s"))
                put(CallLog.Calls.TYPE, o.optInt("t", CallLog.Calls.INCOMING_TYPE)); put(CallLog.Calls.NEW, 0)
                put(CallLog.Calls.NUMBER_PRESENTATION, o.optInt("p", CallLog.Calls.PRESENTATION_ALLOWED))
                hatlar[o.optInt("y")]?.let { h ->
                    put(CallLog.Calls.PHONE_ACCOUNT_COMPONENT_NAME, h.tutamac.componentName.flattenToString())
                    put(CallLog.Calls.PHONE_ACCOUNT_ID, h.tutamac.id)
                }
            }
        }
        if (yeni.isEmpty()) return 0
        return runCatching { yeni.chunked(200).sumOf { c.contentResolver.bulkInsert(CallLog.Calls.CONTENT_URI, it.toTypedArray()) } }.getOrDefault(0)
    }

    /** Zil seslerini telefona yazar (dosya Ringtones/Hat'a kopyalanır, sistem sesi adından bulunur) ve rehbere bağlar. */
    private fun zilleriYukle(c: Context, l: JSONArray, dosyalar: Map<String, ByteArray>) {
        val sistemSesleri: Map<String, Uri> by lazy {
            runCatching {
                val rm = android.media.RingtoneManager(c).apply { setType(android.media.RingtoneManager.TYPE_RINGTONE) }
                val k = rm.cursor
                buildMap { while (k.moveToNext()) put(k.getString(android.media.RingtoneManager.TITLE_COLUMN_INDEX), rm.getRingtoneUri(k.position)) }
            }.getOrDefault(emptyMap())
        }
        for (i in 0 until l.length()) {
            val o = l.getJSONObject(i)
            val uri: Uri? = o.optString("dosya").takeIf { it.isNotBlank() }?.let { dosyalar[it] }?.let { veri ->
                runCatching {
                    val d = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, o.optString("ad").ifBlank { "Hat zil $i" })
                        put(MediaStore.Audio.Media.MIME_TYPE, o.optString("tur", "audio/mpeg"))
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "Ringtones/Hat")
                        put(MediaStore.Audio.Media.IS_RINGTONE, 1)
                    }
                    c.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, d)?.also { yeni ->
                        c.contentResolver.openOutputStream(yeni)?.use { it.write(veri) }
                    }
                }.getOrNull()
            } ?: sistemSesleri[o.optString("ad")]
            if (uri == null) continue
            val numaralar = o.getJSONArray("numaralar")
            val kisi = (0 until numaralar.length()).firstNotNullOfOrNull { j -> kisiBul(c, numaralar.getString(j)) } ?: continue
            KisiZili.yaz(c, kisi, uri)
        }
    }

    private fun kisiBul(c: Context, numara: String): Long? = runCatching {
        c.contentResolver.query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(numara)),
            arrayOf(ContactsContract.PhoneLookup._ID), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else null }
    }.getOrNull()

    /** Geri yüklemeden sonra ayarların ve önbelleklerin yeniden okunması için uygulama baştan açılır. */
    fun yenidenBaslat(c: Context) {
        val i = c.packageManager.getLaunchIntentForPackage(c.packageName)
            ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK) ?: return
        c.startActivity(i)
        Runtime.getRuntime().exit(0)
    }

    // --- Haftalık otomatik yedek (seçilen klasöre, son 3 tutulur) ---

    var otomatikKlasor: String
        get() = Tercih.metin("yedek_klasor")
        set(v) = Tercih.metinYaz("yedek_klasor", v)
    var sonYedek: Long
        get() = Tercih.metin("yedek_son").toLongOrNull() ?: 0L
        set(v) = Tercih.metinYaz("yedek_son", v.toString())

    /** Klasöre yeni yedek yazar, eski Hat yedeklerinden en yeni üçünü bırakır. */
    fun klasoreYedekle(c: Context): Boolean {
        val agac = otomatikKlasor.takeIf { it.isNotBlank() }?.let(Uri::parse) ?: return false
        return runCatching {
            val ust = android.provider.DocumentsContract.buildDocumentUriUsingTree(agac,
                android.provider.DocumentsContract.getTreeDocumentId(agac))
            val dosya = android.provider.DocumentsContract.createDocument(c.contentResolver, ust, MIME, dosyaAdi())!!
            yaz(c, dosya)
            sonYedek = System.currentTimeMillis()
            val cocuklar = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(agac,
                android.provider.DocumentsContract.getTreeDocumentId(agac))
            val yedekler = ArrayList<Pair<String, Long>>()
            c.contentResolver.query(cocuklar, arrayOf(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null)?.use { k ->
                while (k.moveToNext()) if (k.getString(1).orEmpty().startsWith("Hat-yedek-")) yedekler += k.getString(0) to k.getLong(2)
            }
            yedekler.sortedByDescending { it.second }.drop(3).forEach { (id, _) ->
                runCatching { android.provider.DocumentsContract.deleteDocument(c.contentResolver,
                    android.provider.DocumentsContract.buildDocumentUriUsingTree(agac, id)) }
            }
            true
        }.getOrDefault(false)
    }

    private const val IS_NO = 4711

    /** Haftalık işi kurar ya da kaldırır (JobScheduler; telefon şarjdayken ve boştayken çalışır). */
    fun otomatikPlanla(c: Context, acik: Boolean) {
        val js = c.getSystemService(android.app.job.JobScheduler::class.java) ?: return
        if (!acik) { js.cancel(IS_NO); return }
        js.schedule(android.app.job.JobInfo.Builder(IS_NO, android.content.ComponentName(c, YedekIsi::class.java))
            .setPeriodic(7L * 24 * 60 * 60 * 1000).setPersisted(true).setRequiresCharging(true).setRequiresDeviceIdle(false).build())
    }
}

/** Haftalık otomatik yedeği arka planda yazar. */
class YedekIsi : android.app.job.JobService() {
    override fun onStartJob(p: android.app.job.JobParameters): Boolean {
        Thread {
            Tercih.baslat(applicationContext)
            Hatlar.baslat(applicationContext)
            Yedek.klasoreYedekle(applicationContext)
            jobFinished(p, false)
        }.start()
        return true
    }

    override fun onStopJob(p: android.app.job.JobParameters) = true
}
