# Hat

Hat, cihazın kendi SIM aramalarını Android Telecom üzerinden yöneten bir varsayılan telefon uygulamasıdır. Uygulamada tuş takımı, rehber, arama geçmişi, gelen arama ve görüşme ekranları bulunur.

Aktif uygulama `telefon/` dizinindeki `:telefon` modülüdür (`com.erkan.hat.telefon`). Telefonlar arası hat köprüsü iptal edildi. `app/` ve `samsung/` dizinleri eski deneme kodunu içerir ve Gradle projesine dahil edilmez.

## Derleme

```sh
./gradlew :telefon:assembleDebug
```
