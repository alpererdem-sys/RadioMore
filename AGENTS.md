# RadioMore

Media3 tabanlı Android radyo oynatıcı.
Depo: https://github.com/alpererdem-sys/RadioMore.git (ana dal: master)

## Çalışma merkezi
- Asıl kopya bu yerel klasördür. GitHub yalnızca biten işin yedeğidir.
- İşe başlarken aktif dala ve commit edilmemiş değişikliklere bak. Bana ait değişiklikleri silme, geri alma veya ezme.
- origin/master yerelden ilerideyse üzerine yazma, önce bana sor.

## Korunan alanlar
- Media3 oynatma motoru, MediaSession, ön plan servisi, kilit ekranı ve bildirim davranışı açık onayım olmadan değiştirilemez.
- Onaysız dokunulmayacak dosya: `app/src/main/java/tr/com/radiomore/app/service/RadioPlaybackService.kt`
- `MainActivity.kt` içindeki MediaController bağlantısı korunur.
- Bir iş bu alanlara dokunmayı gerektiriyorsa dur, nedenini ve etkisini yaz, onay bekle.
- Media3, Gradle, AGP ve Kotlin sürümlerini onaysız değiştirme.

## Arayüz
- Referans mevcut web player'dır (HTML/CSS/JS veya ekran görüntüleri).
- Renk, ölçü, yazı tipi, ikon, metin ve animasyonları birebir aktar. Referansta olmayan öğe ekleme.
- Eksik ekran veya durum varsa uydurma, bana sor.
- Arayüz mevcut oynatma motoruna bağlanır, ikinci bir oynatıcı oluşturulmaz.

## Dallar
- master her zaman derlenen, çalışan sürümdür. Doğrudan master üzerinde geliştirme yapma.
- Her iş için ayrı dal aç: ui/<konu>, fix/<konu>, feature/<konu>.
- Bir dalda tek iş yap.

## Derleme ve test
- Java olarak Android Studio'nunkini kullan: `C:\Program Files\Android\Android Studio\jbr`. Sistemdeki Java 8 bu proje için eski.
- Derleme: `.\gradlew.bat assembleDebug`. Release imzası henüz ayarlı değil.
- "Test geçti", başarılı assembleDebug derlemesi ve telefonda kontrol demektir. JUnit altyapısı şimdilik kurulmaz.
- Telefonda dene: çal/duraklat, istasyon değiştirme, arka planda çalma, bildirim düğmeleri, kilit ekranı, kulaklık/Bluetooth, ağ kopup gelince devam.
- Deneyemediğin maddeyi "denenmedi" diye açıkça yaz.
- Komutları sen çalıştır, bana çalıştırtma.

## Commit ve yedek
1. Test geçmeden commit atma.
2. Commit'i iş dalına at. Mesaj kısa ve Türkçe olsun.
3. Sonucu bana göster. Ben onaylayınca master'a birleştir.
4. Birleştirmeden sonra master'da yeniden derle. Başarılıysa origin/master'a gönder.
5. Force push yapma, geçmişi yeniden yazma.
- Keystore, şifre, API anahtarı, local.properties ve build çıktıları commit edilmez.

## Yanıt biçimi
- Türkçe, kısa ve doğrudan uygulanabilir yaz.
- Git veya Gradle komutu ezberletme. İşi yap, sonucu söyle.
- Sonuçta şunlar olsun: ne değişti, derleme/test durumu, benden beklenen.
