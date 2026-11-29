# Hat Android Geliştirme Planı

## Kapsam ve öncelikler

Hat, cihazın kendi SIM aramalarını Android Telecom üzerinden yöneten varsayılan telefon uygulamasıdır. Geliştirme alanı GitHub’daki 07erkanoz/hatki-iler deposunun telefon/ dizini, Gradle hedefi :telefon ve paket kimliği com.erkan.hat.telefon’dur. Telefonlar arası hat köprüsü iptal edildi. [Depo kapsamı](https://github.com/07erkanoz/hatki-iler/blob/main/AGENTS.md)

İlk teslimde çağrı düğmeleri doğru çağrıyı kontrol etmeli, çağrı ekranı tek pencerede yönetilmeli ve cevapsız kartı doğru geçmiş ekranına gitmeli. Ardından ses çıkışı ile yakınlık karartması ve Fold’da kapak ile iç ekran arasındaki süreklilik gelir. Performans ölçümü ilk değişiklikten önce başlar ve her teslimde tekrar edilir.

| Sıra | İş paketi | Bittiğinde |
| --- | --- | --- |
| 0 | Başlangıç ölçümü | Karşılaştırılabilir cihaz, veri ve akış kayıtları hazır |
| 1 | Çağrı güvenilirliği ve bildirimler | Çağrı düğmeleri doğru hedefte, cevapsız kartları ve geçmiş bağlantısı çalışıyor |
| 2 | Ses çıkışı ve Fold uyumu | Ses cihazı seçilebiliyor, pencere değişiminde aktif kullanım sürüyor |
| 3 | Performans ve telefon özellikleri | Ölçülen darboğazlar giderilmiş, sonraki telefon özellikleri ayrı kararlarla ilerliyor |

## Başlangıç ölçümü

1. Mevcut imzalı APK’yı test cihazında referans sürüm olarak kaydet. APK sürümünü, commit’i, Android ve One UI sürümünü, ekran yenileme modunu ve test rehberi boyutunu not et.

2. Aynı cihaz ve verilerle soğuk açılışta ilk kareyi ve arama listesinin kullanılabilir olduğu anı ölç. Gelen aramada Telecom olayından ilk görünür karta veya ekrana kadar geçen süreyi, geçmiş kaydırmada kare süresini ve kaçırılan kareleri kaydet.

3. Açılış ve kaydırma için Macrobenchmark kullan. Çağrı için zaman damgalarıyla fiziksel SIM aramasını ölç. İsim, telefon numarası ve mesaj içeriği ölçüm kayıtlarına yazılmasın.

4. Her karşılaştırmada aynı senaryoyu tekrarla. Açılış için medyanı, kaydırma için uzun karelerdeki P95 değerini raporla. Yüzdelik iyileştirme hedeflerini ilk ölçümden sonra belirle. Dağılımı ve tekrar sayısını rapora ekle. [Android performans ölçümleri](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics)

## Birinci paket Çağrı güvenilirliği ve bildirimler

### Doğru çağrıyı kontrol eden düğmeler

- HatServisi ve Telefon, her canlı Telecom çağrısı için oturum boyunca geçerli bir kimlik tutsun. Bildirim ve görüşme ekranı eylemlerini bu kimliğe bağla. Çağrı nesnesi servisle birlikte yönetilsin.

- Cevapla ve Reddet yalnız hedef çağrı çalıyorsa çalışsın. Kapat yalnız hedef görüşmeyi sonlandırsın. Eski bir bildirimden gelen eylem, çağrı artık geçerli değilse güvenli biçimde sonlansın. Aynı eylemin art arda tetiklenmesini ve çağrının aynı anda kapanmasını test et.

- Kilit ekranı, açık ekran ve tam ekran bildirim izni kapalı durumlarını ayrı doğrula. Etkileşimli kullanımda yüzen kart, kilitli ekranda Android’in izin verdiği gelen çağrı yüzeyi kullanılsın. [Mevcut bildirim eylemleri](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/Bildirim.kt#L189) · [Android Telecom arama uygulaması](https://developer.android.com/develop/connectivity/telecom/dialer-app)

### Tam ekran çağrı izni

Android 14 ve üzerinde Ayarlar’daki mevcut tam ekran bildirim satırını doğrula. Kod zaten `NotificationManager.canUseFullScreenIntent()` ile durumu okuyor, paket URI’siyle `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT` açıyor ve Ayarlar’a dönüldüğünde durumu yeniliyor. İzin eksikken uygulama içindeki uyarıdan bu satıra doğrudan erişilebilmeli. İmzalı GitHub APK’sının temiz kurulumunda verilen ve kapatılan izinle, ekran kilitli ve açıkken ayrı test et. İzin kapalıyken yüzen çağrı kartında Cevapla ve Reddet kullanılabilmeli. [Mevcut izin akışı](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/ui/AyarlarEkrani.kt#L78) · [Android tam ekran bildirim izni](https://developer.android.com/about/versions/14/behavior-changes-14#secure-fsi)

### Çağrı ekranının tek sahibi

- Gelen arama ve tam görüşme arayüzünü yalnız `GelenActivity` çizsin. `MainActivity` içindeki `AramaKatmani()` kaldırılır. Devam eden görüşmede ana ekranın üstünde yeşil, erişilebilir **Devam eden görüşmeye dön · 01:24** şeridi görünür. Süre Telecom bağlantı zamanından hesaplanır.

- Şeride, görüşme bildirimine veya sistemin görüşmeye dönme isteğine dokunulduğunda var olan çağrı penceresi öne getirilir. Yeni bir arama başlatılmaz ve ikinci bir çağrı arayüzü oluşturulmaz. Çağrı sona erdiğinde şerit kaybolur. Rehber ve Arama ekle akışlarında seçim ile yazılan numara korunur.

- Bölünmüş ekran, hızlı katlama ve açma, arka plandan dönüş, kilit ekranı ve çağrı bitişi sırasında pencere sahipliğini doğrula. Telecom durumu ve bildirim eylemleri pencerenin yaşam döngüsünden bağımsız çalışır. [Ana ekrandaki çağrı katmanı](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/MainActivity.kt#L236) · [GelenActivity çağrı katmanı](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/GelenActivity.kt#L36)

### Cevapsız bildirim ve geçmiş

- Tek arayanda isim veya numara, saat ve varsa tekrar adedini göster. Rehber fotoğrafı yoksa baş harfli veya nötr avatar kullan. Gizli numarada nötr metin göster ve geri arama eylemi sunma.

- Birden çok arayan varsa çağrı geçmişindeki doğrulanmış cevapsız kayıtlarla genişletilebilir bir özet oluştur. Sistemden gelen adet ile geçmiş sorgusu zamanlama nedeniyle ayrışırsa güvenli bir özet kullan ve kayıtlar hazır olduğunda güncelle. Tek bir kişiye ait gibi görünen hatalı gruplama veya belirsiz geri arama eylemi üretme.

- Karta dokunulduğunda Aramalar ekranı Cevapsız filtresiyle açılsın. Okundu işaretleme ile kartı kaydırarak kapatma davranışını ayrı senaryolarla doğrula. Yeni gelen bir kaydın eski bildirim eylemiyle yanlışlıkla kaybolmamasını kontrol et.

- Rehber eşlemesini ve fotoğraf yüklemeyi arka planda yap. İlk kartı hızlı göster. Avatar hazır olduğunda aynı bildirim kimliğini `setOnlyAlertOnce(true)` ile güncelle. Güncelleme ikinci ses veya titreşim üretmemeli.

- Kilit ekranında kişi adı ve numarasının görünürlüğünü sistem gizlilik ayarına uygun tut. Geri ara mevcut Telecom akışını kullansın. Mesaj yaz, ürün kararı verilene kadar mevcut SMS sekmesinden bağımsız ele alınsın. Sistem mesaj uygulamasına yönlendirme bu eylem için önerilen davranıştır. [Android bildirim şablonları](https://developer.android.com/develop/ui/compose/notifications/call-style)

### Bildirim simgeleri ve çağrı renkleri

- Cevapsız arama, aktif görüşme ve hatırlatma için ayrı, küçük boyutta ayırt edilebilen tek renk vektör simgeler kullan. Cevapsız çağrıya vurgu rengi, gelen ve süren CallStyle kartlarına kişi avatarı ekle.

- Gelen ve süren CallStyle bildirimlerinde `setColor(...)` ve `setColorized(true)` uygula. Hat adı mevcutsa `setSubText(hatAdi)` kullan ve çağrıya ait SIM/hat bilgisini tercih et. Cevapla ile Reddet veya Kapat için ilgili renk ipuçlarını ver. `setAnswerButtonColorHint` ve `setDeclineButtonColorHint` Android 12 / API 31’den beri kullanılabilir.

- One UI açık ve koyu temada, yüzen kartta ve bildirim çekmecesinde kontrastı ve eylemleri kontrol et. Sistem, renk ipuçlarını veya alt metni yüzeye göre değiştirebilir. Durum çubuğu ve kart zemini için kabul ölçütü cihazdaki okunabilirliktir. [CallStyle renk ipuçları](https://developer.android.com/reference/android/app/Notification.CallStyle.html) · [Android bildirim özellikleri](https://developer.android.com/reference/android/app/Notification.Builder)

### İlk performans düzeltmesi

Rehber ve geçmiş dosyalarının açılıştaki senkron okumasını arka plana taşı. Yerel dosyadan gelen eski veri, sistem sağlayıcısından daha sonra gelen güncel verinin üzerine yazılmamalı. İzin verilmemiş veya dosya boşsa ilk ekran açılabilmeli. Kişi adı henüz hazır olmasa da gelen arama hemen cevaplanabilmeli. [Başlangıç kodu](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/Telefon.kt#L52)

## İkinci paket Ses çıkışı ve Fold uyumu

### Ses çıkışı seçimi

- Android 14 ve üzerinde Telecom’un sunduğu ses uçlarını ve geçerli ucu dinle. Kullanıcı yalnız o anda kullanılabilen ahize, hoparlör, kablolu kulaklık ve Bluetooth aygıtlarını seçebilsin. Arayüz, seçimi Telecom doğrulayınca güncellensin.

- Android 13’te mevcut ses yönlendirme bilgisiyle çalış. Çağrı sırasında Bluetooth kopması veya değişiklik isteğinin reddedilmesi hâlinde geçerli çıkış ekranda doğru görünsün. Yakınlık sensörünün kullanıcının elle seçtiği ses çıkışını değiştirmesini önle.

- Fiziksel cihazda ahize, hoparlör ve en az bir Bluetooth kulaklıkla iki yönlü sesi doğrula. Sessize alma, DTMF ve bekletmeyi yeniden kontrol et. [InCallService ses yönlendirme API’si](https://developer.android.com/reference/android/telecom/InCallService)

### Yakınlık sensörü ve ekran karartması

`GelenActivity` şu anda hoparlör kapalıyken karartma kilidini kullanabiliyor. Bu koşul Bluetooth veya kablolu kulaklığı ahizeden ayırmıyor. `PROXIMITY_SCREEN_OFF_WAKE_LOCK` yalnız sensör destekleniyorsa, bağlı görüşmede gerçek ses çıkışı cihazın ahizesiyse ve cihaz normal telefon ya da Fold kapak ekranı duruşundaysa alınsın. Fold açık iç ekranda veya Flex Mode’da, hoparlör, Bluetooth veya kablolu kulaklık seçildiğinde kilit bırakılır. Duruş veya ses ucu bilinmiyorsa ekran açık kalır. Ses ucu ve pencere duruşu değişimini dinle. Çağrı sonu ve etkinlik yok edilirken kilidi bırak. HatServisi’ndeki otomatik hoparlör davranışı, ekran karartmasından bağımsız değerlendirilir. [Mevcut karartma koşulu](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/GelenActivity.kt#L29)

### Pencere boyutu ve ekran sürekliliği

- Önce portre kilidini kaldırıp ana ekran ve çağrı ekranında dar ve kısa pencere taşmalarını gider. Pencere genişliği ve yüksekliğini temel al. Menteşe ayırıcıysa kontrolleri menteşe alanının dışında tut.

- Kapak ekranında tek sütun ve erişilebilir tuş takımı kullan. Yeterli alanı olan iç ekranda geçmiş veya rehber solda, kişi ayrıntısı veya tuş takımı sağda açılsın. Yatay yarı açık konumda arayan bilgisi ve görüşme kontrollerini ayrı bölgelere yerleştir.

- Seçili sekmeyi, kişiyi, filtreyi ve tuş takımına yazılan numarayı ekran yeniden oluşturulduğunda geri yükle. Aktif çağrı ve süreyi Telecom ile servis durumundan besle. Açma, kapama ve döndürme işlemleri yeni bir çağrı eylemi tetiklemesin.

- Telefonu açıp kapatarak hem çalan çağrıda hem görüşmede test et. Ardından bölünmüş ekranı, büyük yazı boyutunu ve TalkBack etiketlerini denetle. [Android katlanabilir ekran rehberi](https://developer.android.com/develop/adaptive-apps/guides/foldables/make-your-app-fold-aware)

### Geri hareketi ve tek el seçeneği

Rehber ve kişi ayrıntısında standart Android geri hareketi varsayılan olsun. Uygulamanın özel katmanlarında Predictive Back ile hareketin tamamlanması ve iptali doğru çalışsın. `AltGeri` kontrolünü Ayarlar’da varsayılanı kapalı **Tek El / Alt Geri Düğmesi** seçeneği olarak tut. Düğme açıkken alt sistem çubuğu, Fold menteşesi ve görüşmeye dönüş şeridiyle çakışmasın. Sistem hareketini tamamlamak veya iptal etmek aktif görüşmeyi sonlandırmamalı. [Mevcut geri düğmesi](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/ui/Ortak.kt#L189) · [Android Predictive Back](https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture)

## Üçüncü paket Performans ve telefon özellikleri

### Ölçüme göre performans iyileştirmeleri

- Rehber ve çağrı geçmişi yenilemelerini ilgili veri kaynağı değiştiğinde tetikle. Geçmişin tarih gruplamasını ve favorilerin son arama eşleşmesini, girdiler değiştiğinde hesapla.

- Avatar yükleme işini kişi kimliği ve gerekli fotoğraf boyutuyla sınırla. Önbellek geçersizleştirmesinin tüm görünen satırları yeniden yüklemesine yol açıp açmadığını ölç. Gerekiyorsa kişi bazlı güncelleme yap.

- Çağrı ekranı animasyonlarını kare izlerinde incele. Sürekli animasyonlar maliyetliyse çizim güncellemelerini ait oldukları katmana taşı ve görünmeyen animasyonları durdur. Baseline Profile’ın açılış ve liste akıcılığına etkisini aynı senaryoda karşılaştır. Veri deposu değişikliğine ancak ölçüm işaret ederse gir.

### Son 600 kaydın ötesinde geçmiş araması

Varsayılan geçmiş görünümünün 600 kayıt sınırını koru. İsim veya numara yazıldığında aramayı arka planda Android `CallLog` sağlayıcısına da gönder. Aramayı kısa bir gecikmeyle başlat, önceki sorguyu iptal et ve geç gelen sonucun daha yeni arama metninin üzerine yazmasını önle. İsim araması için güncel rehber eşleşmelerinin numaralarını da kullan. Sonuçları çağrı kaydı kimliğiyle tekilleştirip sıralı ve sınırlı sayfalar hâlinde göster. Sorgu temizlendiğinde son 600 kayda dön. İzin kaldırıldığında çağrı geçmişi hatasını anlaşılır göster. 600’den eski bilinen bir kaydı hem isim hem numarayla bulmayı test et. [Mevcut sorgu sınırı](https://github.com/07erkanoz/hatki-iler/blob/main/telefon/src/main/java/com/erkan/hat/Telefon.kt#L99)

### Sonraki telefon özellikleri

- **Çift SIM ve eSIM.** Önce Telecom’un sunduğu telefon hesaplarıyla sistemin varsayılan hat tercihini doğrula. Sonra hat seçimini ve çağrı geçmişindeki hat etiketini ekle. İki etkin hatlı fiziksel cihazla test et.

- **Hızlı ret mesajı ve birden çok kişi numarası.** Operatör ve Telecom desteği doğrulandığında hızlı ret şablonlarını ekle. Kişi ayrıntısında cep, iş ve ev numaralarını ayrı eylemler olarak sun.

- **Arama taraması.** Ayrı kullanıcı rolü gerektiren, isteğe bağlı bir özellik olarak tasarla. Bir çağrının yanlış sessize alınması veya engellenmesi ihtimaline karşı açık kurallar ve kapatma seçeneği ekle. [Android çağrı tarama rolü](https://developer.android.com/reference/android/telecom/CallScreeningService)

- **SMS sekmesi ve görsel tercihler.** SMS sekmesini koruma veya kaldırma, aydınlık tema ve hızlı kaydırma eylemleri ayrı ürün kararlarıdır. Bunları ilk paketlerin teslim şartı yapma.

### Görüşme göstergeleri ve tuş sesleri

- **HD ve Wi-Fi araması.** Telecom çağrı ayrıntıları değiştikçe `PROPERTY_HIGH_DEF_AUDIO` ile HD, `PROPERTY_WIFI` ile Wi‑Fi araması rozetini güncelle. VoLTE etiketi yalnız ayrı ve doğrulanmış bir sistem sinyali varsa gösterilsin. HD göstergesi tek başına VoLTE bilgisini vermez. [Android çağrı özellikleri](https://developer.android.com/reference/android/telecom/Call.Details)

- **Tuş sesleri.** Numara çevirme ekranında sistemin `DTMF_TONE_WHEN_DIALING` ayarını okuyarak yerel `ToneGenerator` tonu çal. Aktif görüşmede karşı tarafa giden mevcut Telecom DTMF akışı korunur. Yerel ses kapalıyken menü tuşlarının karşı tarafa ulaşması ve iki kez ton duyulmaması test edilir. [Android tuş sesi ayarı](https://developer.android.com/reference/android/provider/Settings.System#DTMF_TONE_WHEN_DIALING)

- **Servis kodları ve acil arama.** Operatörün desteklediği zararsız bir USSD kodunu, örneğin destekleniyorsa `*123#`, fiziksel SIM ile doğrula. `*#06#` cihazın özel IMEI kodu olarak ayrı ele alınır. Cihaz destekliyorsa sistem davranışını doğrula ve IMEI’yi test kaydına alma. 112 için `TelecomManager.placeCall()` üzerinden Android’in yerleşik acil arama akışına devir, sahte Telecom katmanı veya yetkili test ortamında doğrulanır. Gerçek 112 hattı rutin testte aranmaz. [Android acil arama yönlendirmesi](https://developer.android.com/develop/connectivity/telecom/dialer-app)

## Cihaz testleri ve kabul ölçütleri

| Senaryo | Ortam | Kabul ölçütü |
| --- | --- | --- |
| Çalan ve aktif iki çağrı | Fiziksel SIM, çağrı bekletme açık | Reddet yalnız çalanı etkiler. Aktif görüşmenin Kapat eylemi yalnız hedef görüşmeyi bitirir. Gecikmiş eylem yeni çağrıyı etkilemez. |
| Cevapsız bildirim | One UI açık ve koyu tema, kilitli ve açık ekran | Kayıtlı, kayıt dışı, gizli, tekrarlanan ve farklı kişilerden aramalar doğru özetlenir. Bildirim Cevapsız filtresini açar. |
| Soğuk süreç ve izinler | Süreç çalışmazken SIM araması, rehber ve tam ekran izinleri ayrı ayrı kapalı | Gelen çağrı desteklenen yüzeyde görünür. Rehber izni yoksa numara veya nötr metin yeterlidir. |
| Ses çıkışı | Android 13 ve Android 14 veya üzeri, Bluetooth takılı ve çıkarılmış | Seçili çıkış Telecom ile tutarlı. Bağlantı kopunca kontrol ve ses yeniden kullanılabilir. |
| Ekran geçişi | Galaxy Z Fold veya eşdeğer katlanabilir, emülatör ve fiziksel cihaz | Kapak ile iç ekran arasında görüşme, süre, seçili kişi ve yazılan tuş takımı numarası korunur. |
| Performans | Aynı fiziksel cihaz ve veriyle referans ve aday sürüm | Açılış ve kaydırma metrikleri karşılaştırılmış. Belirgin gerileme açıklanmadan paket yayınlanmaz. |
| Sürüm güncellemesi | Önceki release imzalı Hat kurulu fiziksel cihaz | Yeni sürüm aynı sertifikayla kurulur. Uygulama verisi ve arama rolü kontrol edilir. |
| Tam ekran izin yönlendirmesi | İmzalı GitHub APK’sı, Android 14 veya üzeri | Eksik izin satırı paket ayarını açar, dönüşte durum yenilenir. İzin kapalıyken yüzen çağrıda iki eylem çalışır. |
| Bildirim görsel güncellemesi | One UI açık ve koyu tema | Üç küçük simge ayırt edilir, renk ve eylemler okunur. Avatar sonradan eklenirken ikinci ses veya titreşim olmaz. |
| Tek görüşme arayüzü ve geri hareketi | Bölünmüş ekran, Fold açma kapama ve Arama ekle | Tek tam çağrı arayüzü görünür. Şerit aynı görüşmeye döner. Geri hareketi iptal edilince çıkılmaz ve aktif çağrı etkilenmez. |
| Yakınlık karartması | Ahize, hoparlör, Bluetooth, kablolu kulaklık, Fold kapak ve Flex | Uygun ahize kullanımında ekran kararır. Kulaklık, hoparlör, iç ekran ve Flex’te ekran açık kalır. Çağrı bitince kilit bırakılır. |
| HD, Wi-Fi ve DTMF | Destekleyen cihaz veya operatör, tuş sesi açık ve kapalı | Rozetler Telecom bilgisini izler. Yerel tuş sesi sistem ayarına uyar ve aktif görüşmedeki DTMF çalışır. |
| USSD, IMEI ve acil yönlendirme | Destekleyen fiziksel SIM, yetkili test ortamı veya sahte Telecom | USSD ve özel cihaz kodu ayrı akışlarda doğrulanır. 112 yerleşik acil çağrı akışına devredilir. |
| Eski geçmiş kaydı | 600’den fazla çağrı kaydı olan test cihazı | İsim ve numarayla 600’den eski kayıt bulunur. Sorgu temizlenince son 600 listeye döner. |

Otomatik regresyon kapsamına çağrı hedefleme, cevapsız kayıt gruplama ve bildirimden filtre açma girer. Emülatör yerleşim ve durum geçişlerini doğrular. Gerçek zil, operatör, Bluetooth ve One UI bildirim davranışı için fiziksel cihaz sonuçları teslim kaydına yazılır.

## GitHub geliştirme ve yayın akışı

### Cloud’da uygulanacak ilk değişiklikler

1. İlk pull request’te açık çağrıları kimlikle hedefle ve tam çağrı arayüzünü GelenActivity’de birleştir. MainActivity’ye görüşmeye dönüş şeridini ekle. İki çağrı, kapanmış çağrı ve izin kapalıyken gelen çağrı için regresyon testi ekle.

2. İkinci pull request’te cevapsız kartı, özgün küçük simgeleri, CallStyle görsel düzenini ve Cevapsız filtresine giden bağlantıyı ekle. Tek ve çoklu arayanı, sessiz avatar güncellemesini ve açık koyu tema görünümünü doğrula.

3. Üçüncü pull request’te açılıştaki rehber ve geçmiş okumalarını arka plana taşı. Önce ve sonra ölçümlerini karşılaştır.

4. Sonraki pull request’lerde önce ses çıkışı ve yakınlık karartması, ardından Fold sürekliliği, Predictive Back ve isteğe bağlı Alt Geri davranışı gelir. Eski kayıt araması, görüşme göstergeleri ve tuş tonlarını bağımsız değişiklikler olarak ele al. USSD, cihaz kodu ve 112 yönlendirme kontrollerini yayın testlerine dahil et.

### Derleme ve yayın

- Her pull request’te en az :telefon:assembleDebug çalıştır. GitHub’daki mevcut Android APK iş akışı main’e gönderimde debug derliyor. PR doğrulamasını ayrı bir iş olarak eklerken imzalama secret’larını yalnız main’deki elle başlatılan release akışında kullan.

- Test edilen commit’i main’e aldıktan sonra GitHub’da Actions → Android APK → Run workflow üzerinden release seç. İmzalanmış APK’nın sertifikasını ve sürüm kodunu doğrula. İlk yayımdan sonra dağıtıma çıkan her güncellemede versionCode artırılsın ve aynı yayın anahtarı kullanılsın.

- Her teslim kaydına commit bağlantısını, GitHub Actions çalışmasını, APK’yı, test cihazlarını ve bilinen sorunları ekle. Kritik çağrı regresyonu görülürse sorunlu değişikliği geri alan yeni bir commit ile aynı sertifikalı ve daha yüksek sürüm kodlu bir düzeltme yayımla.

- İlk yayın APK’sı daha önce debug imzalı kurulumun üstüne yüklenemez. Aynı yayın sertifikasını kullanan sonraki sürümler normal güncelleme yoluyla kurulabilir. [GitHub derleme akışı](https://github.com/07erkanoz/hatki-iler/actions/workflows/android.yml) · [Doğrulanmış yayın derlemesi](https://github.com/07erkanoz/hatki-iler/actions/runs/46308737652)
