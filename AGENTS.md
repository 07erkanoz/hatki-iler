# Geliştirme kapsamı

- Geliştirilen Android uygulaması `:telefon` modülüdür (`telefon/`, paket `com.erkan.hat.telefon`). Android'in varsayılan telefon uygulaması rolünü kullanır ve cihazın kendi SIM aramalarını Android Telecom ile yönetir.
- Arama, bildirim, performans ve katlanabilir ekran çalışmalarını `:telefon` üzerinde yap.
- Bu modülde geliştirmeye başlamadan önce [Hat Android Geliştirme Planı](docs/GELISTIRME-PLANI.md) dosyasındaki ilgili iş paketini ve kabul ölçütlerini oku.
- Telefonlar arası hat köprüsü iptal edildi. `app/` ve `samsung/` eski deneme kodudur. Bu modülleri geliştirme veya Gradle projesine yeniden ekleme.
- Telefon uygulamasını `./gradlew :telefon:assembleDebug` ile derle.
