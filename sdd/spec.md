# تېخنىكىلىق لايىھە ھۆججىتى (Technical Specification) — «ئۇچقۇر» (Uchqur)

- **نەشرى:** v1.0.0
- **گۇرۇپپا:** UyghurAI
- **بىناكارلىق ئۇسلۇبى:** Clean Architecture + MVVM (Kotlin + Jetpack Compose + Room + Coroutines/Flow)

---

## 1. سىستېما قۇرۇلمىسى (System Architecture)

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-Edge، RTL LayoutDirection، يىلتىز كۆرۈنمە يۈز
├── data/
│   ├── local/
│   │   ├── UchqurDatabase.kt        # Room ساندانى (يوللاش تارىخى، پاراڭلار، گۇرۇپپا)
│   │   ├── TransferRecordEntity.kt  # ھۆججەت يوللاش خاتىرىسى (SHA-256 بىلەن)
│   │   ├── ChatMessageEntity.kt     # يەرلىك تور پاراڭ ئۇچۇرلىرى
│   │   ├── UchqurDao.kt             # پارامېتىرلاشتۇرۇلغان SQLite سۇئاللىرى (Flow)
│   │   ├── LocalLogger.kt           # يەرلىك قۇرۇلمىلىق خاتىرە (filesDir/logs/uchqur.log)
│   │   ├── LocalCryptoVault.kt      # AES-256-GCM يەرلىك مەخپىيلەشتۈرۈش ۋە PBKDF2
│   │   └── DataPortabilityManager.kt# JSON / Markdown چىقىرىش ۋە ئەسلىگە كەلتۈرۈش
│   └── repository/
│       └── UchqurRepository.kt      # بارلىق سانلىق مەلۇمات مەنبەلىرىنى بىرلەشتۈرۈش
├── network/
│   ├── UchqurHttpServer.kt          # ساپ Kotlin ServerSocket يەرلىك HTTP مۇلازىمېتىرى
│   ├── EmbeddedWebPortal.kt         # iOS/Windows/macOS ئۈچۈن يەرلىك ئۇيغۇرچە RTL تور بېتى
│   ├── UdpDiscoveryService.kt       # يەرلىك LAN ئۈسكۈنە تېپىش (UDP Broadcast 47892)
│   ├── LocalNetworkUtils.kt         # يەرلىك Wi-Fi / Hotspot IP ئادرېسىنى تېپىش
│   ├── HotspotController.kt         # Android LocalOnlyHotspot / Wi-Fi باشقۇرغۇچى
│   └── TransferClient.kt            # باشقا ئۈسكۈنىلەرگە يۇقىرى سۈرئەتلىك ھۆججەت يوللاش
├── device/
│   ├── ShakeDetector.kt             # Accelerometer ئارقىلىق تېلېفون سىلكىشنى بايقاش
│   ├── ApkExtractor.kt              # ئۆز APK ۋە باشقا ئەپلەرنى چىقىرىش + SHA-256
│   ├── PhoneCloneManager.kt         # ئالاقىداش (vCard)، رەسىم، ھۆججەت ۋە ئەپ كۆچۈرۈش
│   └── ChecksumUtil.kt              # ئاقما SHA-256 تەكشۈرۈش قىممىتى ھېسابلاش
├── qr/
│   └── QrCodeGenerator.kt           # %100 يەرلىك، تاشقى كۇتۇپخانسىز ISO QR كود ماتورى
├── ui/
│   ├── theme/                       # شەرقىي تۈركىستان كۆك-ئاق ۋە ئەتلەس رەڭلىرى + فونت
│   ├── components/                  # UyghurPatternCanvas، QrCodeCard، كارتا ۋە كۇنۇپكىلار
│   ├── screens/                     # HomeTransfer، GroupChat، PhoneClone، ShareAppQr، Settings
│   └── viewmodel/                   # UchqurViewModel (StateFlow + ئۇيغۇرچە خاتالىق ھالىتى)
```

---

## 2. يەرلىك تور كېلىشىمى (Offline LAN Protocol)

1. **يەرلىك HTTP مۇلازىمېتىرى (`UchqurHttpServer`):**
   - پورت: تاللانغان يەرلىك پورت (سۈكۈتتە `8787`، ئالدىراش بولسا ئاپتوماتىك بىكار پورت).
   - پەقەت يەرلىك LAN / Hotspot ئىچىدە ئىشلەيدۇ، سىرتقى ئىنتېرنېتقا ھېچقانداق ئۇلىنىش قىلمايدۇ.
   - API ئۇچلىرى (Endpoints):
     - `GET /` — ئۇيغۇرچە RTL، ئۇيغۇر نەقىشلىك تور كۆرگۈچ بېتى (iOS / Windows / macOS ئۈچۈن).
     - `GET /api/info` — ئۈسكۈنە نامى، گۇرۇپپا نامى، قوشۇلغان ھۆججەتلەر تىزىملىكى ۋە ئۇچقۇر APK ئۇچۇرى.
     - `GET /api/files/{id}` — 64KB ئاقما بۇففېر بىلەن ھۆججەت چۈشۈرۈش + `X-Uchqur-Sha256` بېشى.
     - `POST /api/upload` — باشقا ئۈسكۈنىلەردىن (ياكى تور كۆرگۈچتىن) ھۆججەت قوبۇل قىلىش ۋە SHA-256 ھېسابلاش.
     - `GET /api/chat` / `POST /api/chat` — يەرلىك تور 1-1 ۋە گۇرۇپپا پاراڭلىشىش.
     - `GET /download/uchqur.apk` — 0 ئىنتېرنېت بىلەن ئەپنىڭ ئۆز APK ھۆججىتىنى چۈشۈرۈش.
2. **ئۈسكۈنە تېپىش (`UdpDiscoveryService`):**
   - پورت `47892` دا UDP تارقىتىش ئارقىلىق ئوخشاش Wi-Fi/Hotspot تىكى باشقا «ئۇچقۇر» ئۈسكۈنىلىرىنى تېپىش (بولۇپمۇ تېلېفون سىلكىلگەندە تېز ئىزدەش).

---

## 3. بىخەتەرلىك مودېلى (Threat Model & Hardening)

| تەھدىت تۈرى | قوغداش تەدبىرى |
|-------------|----------------|
| سىرتقا ئۇچۇر ئېقىپ كېتىش (Exfiltration) | بارلىق بۇلۇت/Firebase/تېلېمېتىرىيە SDK لىرى چىقىرىۋېتىلگەن؛ پەقەت يەرلىك LAN كودى يېزىلغان. |
| Path Traversal ھۇجۇمى | بارلىق ھۆججەت ناملىرىدىن `..`, `/`, `\`, نۆل بايت تازىلىنىدۇ؛ بارلىق يوللار `canonicalFile` ئارقىلىق نىشان مۇندەرىجىدە ئىكەنلىكى تەكشۈرۈلىدۇ. |
| XSS (تور كۆرگۈچ بېتىدە) | تور بېتىدە كۆرسىتىلىدىغان بارلىق ھۆججەت نامى، ئۈسكۈنە نامى ۋە پاراڭ ئۇچۇرلىرى HTML/JSON قاچۇرۇش (Escaping) ئارقىلىق پاكلىنىدۇ. |
| SQL Injection | بارلىق Room DAO سۇئاللىرى قاتتىق پارامېتىرلاشتۇرۇلغان (`:param`). |
| ساقلانغان سانلىق مەلۇمات بىخەتەرلىكى | مەخپىيلەشتۈرۈلگەن زاپاسلاش ئۈچۈن AES-256-GCM + تەساددىپىي IV + PBKDF2WithHmacSHA256 ئىشلىتىلىدۇ. |
| ھۆججەت بۇزۇلۇش ياكى ئۆزگەرتىلىش | ھەر بىر يوللانغان ھۆججەت ۋە APK ئۈچۈن SHA-256 تەكشۈرۈش قىممىتى ھېسابلىنىدۇ ۋە سېلىشتۇرۇلىدۇ. |
| خاتىرىدە شەخسىي ئۇچۇر ئاشكارىلىنىش | `LocalLogger` شەخسىي تېلېفون نومۇرى، پارول ۋە ئاچقۇچلارنى ئاپتوماتىك `[REDACTED]` قىلىپ سۈزۈۋېتىدۇ. |

---

## 4. يەرلىك ساقلاش ۋە Google Play سىياسىتىگە ماسلىشىش

- رەسىم ۋە فىلىم تاللاش ئۈچۈن ھېچقانداق كەڭ ساقلاش ھوقۇقى تەلەپ قىلمايدىغان Android **Photo Picker** (`PickMultipleVisualMedia`) ۋە **SAF** (`OpenMultipleDocuments`) ئىشلىتىلىدۇ.
- بارلىق يەرلىك تارىخ ۋە پاراڭلار Room (SQLite) دا ساقلىنىپ، ئىشلەتكۈچى خالىغان ۋاقىتتا JSON ياكى Markdown شەكلىدە چىقىرالايدۇ ياكى پاكىز ئۆچۈرەلەيدۇ.
