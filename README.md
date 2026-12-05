# Boox Page Turner

Android telefonunuzu, **Onyx Boox Go Color 7 (2. Nesil)** gibi e-kitap okuyucular için kablosuz bir sayfa çevirici kumandaya dönüştüren Android uygulaması.

Uygulama, telefona kurulur ve telefonu Bluetooth üzerinden standart bir **HID klavye / medya kumandası** gibi tanıtır. Böylece e-kitap okuyucu tarafına hiçbir ek uygulama, APK veya servis kurulmadan sayfa değiştirme ihtiyacı karşılanır.

## Çıkış Noktası ve Tasarım

Bu proje tamamen kendi **e-kitap okuyucu sayfa değiştirme ihtiyacımı** karşılamak için tasarlandı.

Okuma sırasında telefonu elime alıp ekranına bakmadan, tek elle ve gözümü kitaptan ayırmadan sayfa çevirmek istiyordum. Bunu yaparken:

- E-kitap okuyucuya (Onyx Boox Go Color 7 2. Nesil) **hiçbir ekstra uygulama kurmamak**,
- Mevcut Android telefonumu **Bluetooth HID (sanal klavye)** profiliyle bir kumanda gibi kullanmak,
- Karanlıkta gözü yormayan, tek elle kullanılabilen sade bir arayüz sunmak

hedeflendi.

## Geliştirme Süreci

Bu uygulamanın fikri ve kullanım senaryosu tarafımdan belirlendi; mimari kurgusu ve kodlama süreci **yapay zeka destekli bir kodlama asistanı (AI / OpenCode)** yardımıyla geliştirildi.

Geliştirme sırasında özellikle şu noktalar birlikte ele alındı:

- Android `BluetoothHidDevice` API'sinin cihazlar arası davranışı,
- Farklı üreticilerin Bluetooth/HID yığını farkları,
- Android 10 ve Android 12+ izin modeli uyumluluğu,
- Tek elde "gözsüz" kullanım için ergonomik arayüz tasarımı.

## Özellikler

- **Bluetooth HID kumanda:** Telefonu, eşleştirilmiş cihaza kablosuz klavye/medya kumandası olarak tanıtır.
- **Çift raporlu HID descriptor:** Tek bir HID uygulaması içinde iki rapor tipi sunar:
  - **Klavye (Report ID 1):** Ok tuşları ve Page Up / Page Down
  - **Consumer Control (Report ID 2):** Ses açma / kısma medya tuşları
- **3 tuş modu:** Farklı okuyucu/uygulama davranışlarına uyum için mod seçimi:
  - **Ok Tuşları:** Sağ / Sol ok
  - **Page Tuşları:** Page Down / Page Up
  - **Ses Tuşları:** Volume Down / Volume Up
- **Büyük dokunma alanları:** Ekran iki bölgeye ayrılır:
  - Üst/Sol **%35**: **GERİ**
  - Alt/Sağ **%65**: **İLERİ**
  - Dikey ekranda üst/alt, yatay ekranda sol/sağ yerleşim
- **Fiziksel ses tuşu desteği:** Uygulama açıkken
  - **Ses Kısma** = İLERİ
  - **Ses Açma** = GERİ
- **Haptik geri bildirim:** Her sayfa çevirme eyleminde kısa titreşim.
- **Ekranı açık tutma:** Okuma sırasında telefon ekranı kapanmaz (`FLAG_KEEP_SCREEN_ON`).
- **AMOLED koyu tema:** Karanlık ortamda gözü yormayan siyah ağırlıklı arayüz.
- **Durum göstergesi:** Bluetooth/HID/bağlantı durumu ve kullanıcıya yönlendirici kısa mesajlar.
- **Güvenli hata yönetimi:** Bluetooth kapalıysa, izin yoksa veya cihaz HID profilini desteklemiyorsa uygulama çökmez; anlaşılır durum mesajı gösterir.

## Teknik Detaylar

| Başlık | Değer |
|---|---|
| Dil | Kotlin |
| Minimum Android | Android 9+ / API 28 (`minSdk 28`) |
| Hedef SDK | API 37 (`targetSdk 37`) |
| Derleme SDK | API 37 |
| Bluetooth profili | `BluetoothProfile.HID_DEVICE` / `BluetoothHidDevice` |
| HID raporları | Keyboard (ID 1) + Consumer Control (ID 2) |
| Bağımlılıklar | AndroidX + Material (Google Play Services bağımlılığı yok) |

### Mimari

- `MainActivity.kt` — İzin akışı, keşfedilebilirlik, bağlantı durumu, dokunma alanları, fiziksel ses tuşları, haptik geri bildirim.
- `BluetoothHidController.kt` — HID proxy yönetimi, SDP/rapor tanımlayıcısı, kayıt, bağlantı durumu, tuş gönderimi (key down/up).
- `PageTurnMode.kt` — Ok / Page / Ses modları için HID kullanım kodları.
- `BooxPageTurnerApp.kt` — Controller'ın uygulama yaşam döngüsünde tutulması (ekran döndürmede bağlantının kopmaması için).

### İzinler

Uygulama yalnızca gerekli izinleri ister:

- Android 12+ (`API 31+`): `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_SCAN`
- Android 10 ve altı (`API 30-`): `BLUETOOTH`, `BLUETOOTH_ADMIN`
- `VIBRATE`: dokunsal geri bildirim için

> Not: Uygulamada Google Play Services bağımlılığı yoktur; saf Android/AOSP Bluetooth API'leri kullanılır.

## Test Edilen Cihazlar

### Hedef e-kitap okuyucu
- **Onyx Boox Go Color 7 (2. Nesil)** — sorunsuz çalıştı.

### Kumanda olarak test edilen Android telefonlar

| Cihaz | Android / Arayüz | Sonuç |
|---|---|---|
| Samsung Galaxy S24+ | Android 14+ (One UI) | ✅ Sorunsuz çalıştı |
| Xiaomi Redmi Note 11 Pro | Android / MIUI | ✅ Sorunsuz çalıştı |
| Huawei P40 Lite | Android 10 (EMUI, GMS yok) | ⚠️ HID profili sistem seviyesinde kısıtlandığı için desteklenmedi |

Huawei P40 Lite üzerinde Bluetooth HID profili EMUI/ROM seviyesinde kısıtlanabildiği için bu durum uygulama kaynaklı bir çökme değildir; uygulama bu senaryoyu tespit edip kullanıcıya anlaşılır bir durum mesajı gösterir.

## Kurulum

### Önkoşul

- Android Studio (güncel sürüm)
- Android SDK 37
- JDK 17+ (Android Studio JBR ile uyumlu)

### Kaynaktan derleme

```bash
git clone https://github.com/BusranurGuzoglu/BooxPageTurner.git
cd BooxPageTurner
```

Windows (PowerShell):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat :app:assembleDebug
```

macOS / Linux:

```bash
./gradlew :app:assembleDebug
```

Oluşan APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

> Not: `local.properties` dosyası makineye özeldir ve repoya dahil edilmez.

## Kullanım

1. Uygulamayı Android telefona kurun ve açın.
2. **Bağla** butonuna dokunun; gerekirse Bluetooth izinlerini verin.
3. Telefon keşfedilebilir moda geçer.
4. Onyx Boox cihazında **Ayarlar > Bluetooth** bölümünden telefonu eşleştirin.
5. Eşleşme tamamlandığında uygulama "Bağlı" durumuna geçer.
6. İhtiyacınıza göre modu seçin:
   - **Ok Tuşları** (çoğu okuyucu için iyi başlangıç)
   - **Page Tuşları**
   - **Ses Tuşları**
7. Sayfa çevirmek için:
   - Ekrandaki büyük **İLERİ / GERİ** alanlarına dokunun, veya
   - Telefonun fiziksel **Ses Kısma / Ses Açma** tuşlarını kullanın.

### İpuçları

- Hangi modun çalıştığı, kullanılan okuma uygulamasına göre değişebilir. Önce **Ok Tuşları** modunu deneyin.
- Bağlantı/HID kaydı takılırsa üstteki ana butona **uzun basarak** HID kaydını sıfırlayıp tekrar bağlanın.
- Uygulama arka planda sistem tarafından kapatılırsa Bluetooth HID bağlantısı düşebilir; okumadan önce uygulamayı açık tutun.

## Bilinen Sınırlamalar

- Bluetooth HID **device** rolü tüm Android cihazlarda/ROM'larda desteklenmeyebilir (özellikle bazı EMUI sürümleri).
- E-kitap okuyucu tarafındaki uygulamalar farklı tuş kodlarını bekleyebilir; bu yüzden üç mod sunulur.
- Uygulama bir "evrensel uzaktan kumanda" değil, özellikle e-okuyucu sayfa çevirme senaryosu için tasarlanmıştır.

## Gizlilik

- Uygulama kişisel veri toplamaz.
- Uygulama internet erişimi gerektirmez.
- Bağlantı yalnızca yerel Bluetooth eşleştirmesi üzerinden kurulur.

## Lisans

Bu depo kişisel bir ihtiyaçtan doğan bir proje olarak paylaşılmıştır. Lisans eklemek isterseniz `LICENSE` dosyası ekleyebilirsiniz.
