# Boox Page Turner

Android telefonunuzu, **Onyx Boox Go Color 7 (2. Nesil)** gibi e-kitap okuyucular iÃ§in kablosuz bir sayfa Ã§evirici kumandaya dÃ¶nÃ¼ÅŸtÃ¼ren Android uygulamasÄ±.

Uygulama, telefona kurulur ve telefonu Bluetooth Ã¼zerinden standart bir **HID klavye / medya kumandasÄ±** gibi tanÄ±tÄ±r. BÃ¶ylece e-kitap okuyucu tarafÄ±na hiÃ§bir ek uygulama, APK veya servis kurulmadan sayfa deÄŸiÅŸtirme ihtiyacÄ± karÅŸÄ±lanÄ±r.

## Ã‡Ä±kÄ±ÅŸ NoktasÄ± ve TasarÄ±m

Bu proje tamamen kendi **e-kitap okuyucu sayfa deÄŸiÅŸtirme ihtiyacÄ±mÄ±** karÅŸÄ±lamak iÃ§in tasarlandÄ±.

Okuma sÄ±rasÄ±nda telefonu elime alÄ±p ekranÄ±na bakmadan, tek elle ve gÃ¶zÃ¼mÃ¼ kitaptan ayÄ±rmadan sayfa Ã§evirmek istiyordum. Bunu yaparken:

- E-kitap okuyucuya (Onyx Boox Go Color 7 2. Nesil) **hiÃ§bir ekstra uygulama kurmamak**,
- Mevcut Android telefonumu **Bluetooth HID (sanal klavye)** profiliyle bir kumanda gibi kullanmak,
- KaranlÄ±kta gÃ¶zÃ¼ yormayan, tek elle kullanÄ±labilen sade bir arayÃ¼z sunmak

hedeflendi.

## GeliÅŸtirme SÃ¼reci

Bu uygulamanÄ±n fikri ve kullanÄ±m senaryosu tarafÄ±mdan belirlendi; mimari kurgusu ve kodlama sÃ¼reci **yapay zeka destekli bir kodlama asistanÄ± (AI / OpenCode)** yardÄ±mÄ±yla geliÅŸtirildi.

GeliÅŸtirme sÄ±rasÄ±nda Ã¶zellikle ÅŸu noktalar birlikte ele alÄ±ndÄ±:

- Android `BluetoothHidDevice` API'sinin cihazlar arasÄ± davranÄ±ÅŸÄ±,
- FarklÄ± Ã¼reticilerin Bluetooth/HID yÄ±ÄŸÄ±nÄ± farklarÄ±,
- Android 10 ve Android 12+ izin modeli uyumluluÄŸu,
- Tek elde "gÃ¶zsÃ¼z" kullanÄ±m iÃ§in ergonomik arayÃ¼z tasarÄ±mÄ±.

## Ã–zellikler

- **Bluetooth HID kumanda:** Telefonu, eÅŸleÅŸtirilmiÅŸ cihaza kablosuz klavye/medya kumandasÄ± olarak tanÄ±tÄ±r.
- **Ã‡ift raporlu HID descriptor:** Tek bir HID uygulamasÄ± iÃ§inde iki rapor tipi sunar:
  - **Klavye (Report ID 1):** Ok tuÅŸlarÄ± ve Page Up / Page Down
  - **Consumer Control (Report ID 2):** Ses aÃ§ma / kÄ±sma medya tuÅŸlarÄ±
- **3 tuÅŸ modu:** FarklÄ± okuyucu/uygulama davranÄ±ÅŸlarÄ±na uyum iÃ§in mod seÃ§imi:
  - **Ok TuÅŸlarÄ±:** SaÄŸ / Sol ok
  - **Page TuÅŸlarÄ±:** Page Down / Page Up
  - **Ses TuÅŸlarÄ±:** Volume Down / Volume Up
- **BÃ¼yÃ¼k dokunma alanlarÄ±:** Ekran iki bÃ¶lgeye ayrÄ±lÄ±r:
  - Ãœst/Sol **%35**: **GERÄ°**
  - Alt/SaÄŸ **%65**: **Ä°LERÄ°**
  - Dikey ekranda Ã¼st/alt, yatay ekranda sol/saÄŸ yerleÅŸim
- **Fiziksel ses tuÅŸu desteÄŸi:** Uygulama aÃ§Ä±kken
  - **Ses KÄ±sma** = Ä°LERÄ°
  - **Ses AÃ§ma** = GERÄ°
- **Haptik geri bildirim:** Her sayfa Ã§evirme eyleminde kÄ±sa titreÅŸim.
- **EkranÄ± aÃ§Ä±k tutma:** Okuma sÄ±rasÄ±nda telefon ekranÄ± kapanmaz (`FLAG_KEEP_SCREEN_ON`).
- **AMOLED koyu tema:** KaranlÄ±k ortamda gÃ¶zÃ¼ yormayan siyah aÄŸÄ±rlÄ±klÄ± arayÃ¼z.
- **Durum gÃ¶stergesi:** Bluetooth/HID/baÄŸlantÄ± durumu ve kullanÄ±cÄ±ya yÃ¶nlendirici kÄ±sa mesajlar.
- **GÃ¼venli hata yÃ¶netimi:** Bluetooth kapalÄ±ysa, izin yoksa veya cihaz HID profilini desteklemiyorsa uygulama Ã§Ã¶kmez; anlaÅŸÄ±lÄ±r durum mesajÄ± gÃ¶sterir.

## Teknik Detaylar

| BaÅŸlÄ±k | DeÄŸer |
|---|---|
| Dil | Kotlin |
| Minimum Android | Android 9+ / API 28 (`minSdk 28`) |
| Hedef SDK | API 37 (`targetSdk 37`) |
| Derleme SDK | API 37 |
| Bluetooth profili | `BluetoothProfile.HID_DEVICE` / `BluetoothHidDevice` |
| HID raporlarÄ± | Keyboard (ID 1) + Consumer Control (ID 2) |
| BaÄŸÄ±mlÄ±lÄ±klar | AndroidX + Material (Google Play Services baÄŸÄ±mlÄ±lÄ±ÄŸÄ± yok) |

### Mimari

- `MainActivity.kt` â€” Ä°zin akÄ±ÅŸÄ±, keÅŸfedilebilirlik, baÄŸlantÄ± durumu, dokunma alanlarÄ±, fiziksel ses tuÅŸlarÄ±, haptik geri bildirim.
- `BluetoothHidController.kt` â€” HID proxy yÃ¶netimi, SDP/rapor tanÄ±mlayÄ±cÄ±sÄ±, kayÄ±t, baÄŸlantÄ± durumu, tuÅŸ gÃ¶nderimi (key down/up).
- `PageTurnMode.kt` â€” Ok / Page / Ses modlarÄ± iÃ§in HID kullanÄ±m kodlarÄ±.
- `BooxPageTurnerApp.kt` â€” Controller'Ä±n uygulama yaÅŸam dÃ¶ngÃ¼sÃ¼nde tutulmasÄ± (ekran dÃ¶ndÃ¼rmede baÄŸlantÄ±nÄ±n kopmamasÄ± iÃ§in).

### Ä°zinler

Uygulama yalnÄ±zca gerekli izinleri ister:

- Android 12+ (`API 31+`): `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`, `BLUETOOTH_SCAN`
- Android 10 ve altÄ± (`API 30-`): `BLUETOOTH`, `BLUETOOTH_ADMIN`
- `VIBRATE`: dokunsal geri bildirim iÃ§in

> Not: Uygulamada Google Play Services baÄŸÄ±mlÄ±lÄ±ÄŸÄ± yoktur; saf Android/AOSP Bluetooth API'leri kullanÄ±lÄ±r.

## Test Edilen Cihazlar

### Hedef e-kitap okuyucu
- **Onyx Boox Go Color 7 (2. Nesil)** â€” sorunsuz Ã§alÄ±ÅŸtÄ±.

### Kumanda olarak test edilen Android telefonlar

| Cihaz | Android / ArayÃ¼z | SonuÃ§ |
|---|---|---|
| Samsung Galaxy S24+ | Android 14+ (One UI) | âœ… Sorunsuz Ã§alÄ±ÅŸtÄ± |
| Xiaomi Redmi Note 11 Pro | Android / MIUI | âœ… Sorunsuz Ã§alÄ±ÅŸtÄ± |
| Huawei P40 Lite | Android 10 (EMUI, GMS yok) | âš ï¸ HID profili sistem seviyesinde kÄ±sÄ±tlandÄ±ÄŸÄ± iÃ§in desteklenmedi |

Huawei P40 Lite Ã¼zerinde Bluetooth HID profili EMUI/ROM seviyesinde kÄ±sÄ±tlanabildiÄŸi iÃ§in bu durum uygulama kaynaklÄ± bir Ã§Ã¶kme deÄŸildir; uygulama bu senaryoyu tespit edip kullanÄ±cÄ±ya anlaÅŸÄ±lÄ±r bir durum mesajÄ± gÃ¶sterir.

## Kurulum

### Ã–nkoÅŸul

- Android Studio (gÃ¼ncel sÃ¼rÃ¼m)
- Android SDK 36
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

OluÅŸan APK:

```text
app/build/outputs/apk/debug/app-debug.apk
```

> Not: `local.properties` dosyasÄ± makineye Ã¶zeldir ve repoya dahil edilmez.

## KullanÄ±m

1. UygulamayÄ± Android telefona kurun ve aÃ§Ä±n.
2. **BaÄŸla** butonuna dokunun; gerekirse Bluetooth izinlerini verin.
3. Telefon keÅŸfedilebilir moda geÃ§er.
4. Onyx Boox cihazÄ±nda **Ayarlar > Bluetooth** bÃ¶lÃ¼mÃ¼nden telefonu eÅŸleÅŸtirin.
5. EÅŸleÅŸme tamamlandÄ±ÄŸÄ±nda uygulama "BaÄŸlÄ±" durumuna geÃ§er.
6. Ä°htiyacÄ±nÄ±za gÃ¶re modu seÃ§in:
   - **Ok TuÅŸlarÄ±** (Ã§oÄŸu okuyucu iÃ§in iyi baÅŸlangÄ±Ã§)
   - **Page TuÅŸlarÄ±**
   - **Ses TuÅŸlarÄ±**
7. Sayfa Ã§evirmek iÃ§in:
   - Ekrandaki bÃ¼yÃ¼k **Ä°LERÄ° / GERÄ°** alanlarÄ±na dokunun, veya
   - Telefonun fiziksel **Ses KÄ±sma / Ses AÃ§ma** tuÅŸlarÄ±nÄ± kullanÄ±n.

### Ä°puÃ§larÄ±

- Hangi modun Ã§alÄ±ÅŸtÄ±ÄŸÄ±, kullanÄ±lan okuma uygulamasÄ±na gÃ¶re deÄŸiÅŸebilir. Ã–nce **Ok TuÅŸlarÄ±** modunu deneyin.
- BaÄŸlantÄ±/HID kaydÄ± takÄ±lÄ±rsa Ã¼stteki ana butona **uzun basarak** HID kaydÄ±nÄ± sÄ±fÄ±rlayÄ±p tekrar baÄŸlanÄ±n.
- Uygulama arka planda sistem tarafÄ±ndan kapatÄ±lÄ±rsa Bluetooth HID baÄŸlantÄ±sÄ± dÃ¼ÅŸebilir; okumadan Ã¶nce uygulamayÄ± aÃ§Ä±k tutun.

## Bilinen SÄ±nÄ±rlamalar

- Bluetooth HID **device** rolÃ¼ tÃ¼m Android cihazlarda/ROM'larda desteklenmeyebilir (Ã¶zellikle bazÄ± EMUI sÃ¼rÃ¼mleri).
- E-kitap okuyucu tarafÄ±ndaki uygulamalar farklÄ± tuÅŸ kodlarÄ±nÄ± bekleyebilir; bu yÃ¼zden Ã¼Ã§ mod sunulur.
- Uygulama bir "evrensel uzaktan kumanda" deÄŸil, Ã¶zellikle e-okuyucu sayfa Ã§evirme senaryosu iÃ§in tasarlanmÄ±ÅŸtÄ±r.

## Gizlilik

- Uygulama kiÅŸisel veri toplamaz.
- Uygulama internet eriÅŸimi gerektirmez.
- BaÄŸlantÄ± yalnÄ±zca yerel Bluetooth eÅŸleÅŸtirmesi Ã¼zerinden kurulur.

## Lisans

Bu depo kiÅŸisel bir ihtiyaÃ§tan doÄŸan bir proje olarak paylaÅŸÄ±lmÄ±ÅŸtÄ±r. Lisans eklemek isterseniz `LICENSE` dosyasÄ± ekleyebilirsiniz.
