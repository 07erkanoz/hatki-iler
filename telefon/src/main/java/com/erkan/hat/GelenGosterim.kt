package com.erkan.hat

/*
 * Gelen aramanın nasıl gösterileceği: TEK karar noktası. Hizmet (HatServisi) ve yüzer kart (YuzerCagri) bu kararı
 * okur; kendi başlarına karar vermezler. Bütün birleşimler GelenGosterimTest'te sınanır.
 */

/** Kararın dayandığı durum. */
internal data class GelenOrtami(
    /** Ekran açık ve kilit yok (telefon kullanılıyor). */
    val etkilesimli: Boolean,
    /** Ayarlar > Gelen arama > Uygulama kullanırken: Tam ekran. */
    val tamEkranTercihi: Boolean,
    /** "Üstte göster" izni (yüzer kart ve arka plandan ekran açma). */
    val ustteIzni: Boolean,
    /** Android'in tam ekran bildirim izni (kilitliyken ekranı sistem açar). */
    val tamEkranBildirimIzni: Boolean,
    /** Önde ana ekran (launcher) var, bir uygulama değil: tercih ne olursa olsun tam ekran (Kullanım erişimi gerekir). */
    val anaEkranda: Boolean = false,
    /** Hat'ın arama ekranı şu an açık (görüşme sürüyor): yeni arama onun üstünde kart olarak gösterilir. */
    val cagriEkraniAcik: Boolean = false,
    /** Hat'ın kendi ana ekranı (Aramalar, Rehber...) önde: gelen arama her zaman tam ekran açılır. */
    val hatOnde: Boolean = false,
    /** Hat'ın kuralı aramayı sessize aldı (gizli, rehberde yok, ön ek, spam): ekran açılmaz, yalnız sessiz bildirim. */
    val kuralSessiz: Boolean = false,
)

internal enum class GelenYolu {
    /** Hat'ın arama ekranı zaten açık: gelen arama orada kart olarak çıkar (kilitli ya da ekran kararmış olsa da). */
    EKRANDA,
    /** Hat gelen arama ekranını kendisi açar. */
    EKRANI_AC,
    /** Hat'ın yüzer kartı (telefon kullanılırken). */
    YUZER_KART,
    /** Kilitliyken Android tam ekran bildirimle Hat'ın ekranını açar. */
    SISTEM_TAM_EKRAN,
    /** Yalnız Android'in küçük bildirimi: başka yol kalmadığında. */
    SISTEM_BILDIRIMI,
}

internal fun gelenYolu(o: GelenOrtami): GelenYolu = when {
    // Görüşme ekranı açıkken Android'in bildirimi ya da ikinci bir pencere çıkmaz.
    o.cagriEkraniAcik -> GelenYolu.EKRANDA
    o.kuralSessiz -> GelenYolu.SISTEM_BILDIRIMI
    // Telefon kullanılıyor. Yüzen pencere yalnız bir uygulama açıkken; ana ekrandayken tam ekran.
    // Hat'ın kendi ekranı öndeyken izin gerekmez: ön plandaki uygulama kendi ekranını her zaman açabilir.
    o.etkilesimli && o.hatOnde -> GelenYolu.EKRANI_AC
    o.etkilesimli && (o.tamEkranTercihi || o.anaEkranda) && (o.ustteIzni || o.tamEkranBildirimIzni) -> GelenYolu.EKRANI_AC
    o.etkilesimli && o.ustteIzni -> GelenYolu.YUZER_KART
    o.etkilesimli -> GelenYolu.SISTEM_BILDIRIMI
    // Kilitli ya da ekran kapalı: önce Android'in kendi tam ekranı, o izin yoksa Hat ekranı kendisi açar.
    o.tamEkranBildirimIzni -> GelenYolu.SISTEM_TAM_EKRAN
    o.ustteIzni -> GelenYolu.EKRANI_AC
    else -> GelenYolu.SISTEM_BILDIRIMI
}

/** [GelenYolu.EKRANI_AC] denendi ama ekran açılamadıysa ikinci yol (Android'in küçük bildirimi en son). */
internal fun ekranAcilamadiysa(o: GelenOrtami): GelenYolu = when {
    o.etkilesimli && o.ustteIzni -> GelenYolu.YUZER_KART
    !o.etkilesimli && o.tamEkranBildirimIzni -> GelenYolu.SISTEM_TAM_EKRAN
    else -> GelenYolu.SISTEM_BILDIRIMI
}

/**
 * Çalarken arama ekranından çıkıldı (ana ekran hareketi, geri, başka uygulama): arama yalnız bildirimde kalmasın.
 * Ekran yeniden açılmaz (kullanıcı çıktı; Android de ana ekran hareketinden sonra birkaç saniye engeller), yüzer kart gelir.
 * null: karar değişmez (ekran kapandıysa arama ekranı yerindedir, açılınca yine görünür).
 */
internal fun ekrandanCikinca(o: GelenOrtami, ekranAcik: Boolean): GelenYolu? = when {
    o.cagriEkraniAcik || !ekranAcik -> null
    o.kuralSessiz -> GelenYolu.SISTEM_BILDIRIMI
    else -> ekranAcilamadiysa(o)
}

/** Hat kendi ekranını ya da kartını gösteriyorsa sistemin bildirimi üstten düşmez (sessiz kanalda, çekmecede durur). */
internal fun bildirimSessiz(y: GelenYolu): Boolean = y == GelenYolu.EKRANDA || y == GelenYolu.EKRANI_AC || y == GelenYolu.YUZER_KART

/** Bildirimde tam ekran amacı (kilit ekranında Android'in açması) yalnız bu yolda gerekir. */
internal fun sistemTamEkranAcsin(y: GelenYolu): Boolean = y == GelenYolu.SISTEM_TAM_EKRAN
