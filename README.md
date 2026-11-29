# Hat

Hat, cihazın kendi SIM aramalarını Android Telecom üzerinden yöneten bir varsayılan telefon uygulamasıdır. Uygulamada tuş takımı, rehber, arama geçmişi, gelen arama ve görüşme ekranları bulunur.

Aktif uygulama `telefon/` dizinindeki `:telefon` modülüdür (`com.erkan.hat.telefon`). Telefonlar arası hat köprüsü iptal edildi. `app/` ve `samsung/` dizinleri eski deneme kodunu içerir ve Gradle projesine dahil edilmez.

## Geliştirme planı

İş sırası, kabul ölçütleri ve cihaz testleri [Hat Android Geliştirme Planı](docs/GELISTIRME-PLANI.md) dosyasında yer alır.

## Derleme

```sh
./gradlew :telefon:assembleDebug
```

## GitHub Actions

`main` dalına gönderilen değişiklikler otomatik olarak debug APK derler. Elle derlemek için **Actions → Android APK → Run workflow** yolunu izleyip `debug` veya `release` seç. Başarılı çalışmanın **Artifacts** bölümünde APK bulunur.

İmzalı yayın APK’sı için **Settings → Secrets and variables → Actions → New repository secret** bölümüne şu değerleri ekle:

| Secret | Değer |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Yayın keystore dosyasının tek satırlık Base64 karşılığı |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore parolası |
| `ANDROID_KEY_ALIAS` | Anahtar takma adı |
| `ANDROID_KEY_PASSWORD` | Anahtar parolası |

Mevcut kurulumlara güncelleme göndermek için aynı imzalama anahtarını kullan. Keystore ve parolaları özel bir yedekte sakla. GitHub Actions, `release` derlemesini `main` dalında imzalayıp APK imzasını doğrular. Yerelde `./gradlew :telefon:assembleRelease` imzasız APK üretir.
