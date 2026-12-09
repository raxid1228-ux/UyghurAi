# تېست دوكلاتى (`tests/test-report.md`) — «ئۇچقۇر» (Uchqur) v1.0.0

- **گۇرۇپپا:** UyghurAI
- **نەشرى:** v1.0.0 (`com.aistudio.uchqur.xktmvr`)
- **ئىجرا قىلىنغان ۋاقىت:** 2026-12-09
- **ئىجرا بۇيرۇقى:** `./gradlew :app:testDebugUnitTest --rerun-tasks` ۋە `bash tests/security/static_audit.sh`

---

## 1. ئومۇمىي خۇلاسە

| كۆرسەتكۈچ | قىممەت |
|-----------|--------|
| جەمئىي ئاپتوماتىك تېست سانى | **18** |
| ئۆتكەن (PASS) | **18 (%100)** |
| مەغلۇپ بولغان (FAIL) | **0** |
| ئاتلاپ كەتكەن (SKIPPED) | **0** |
| ستاتىك بىخەتەرلىك تەكشۈرۈشى | **PASS** (0 خاتالىق) |
| قۇراشتۇرۇش (`compile_applet`) | **BUILD SUCCESSFUL** |

---

## 2. ھەربىر تېست تۈرى بويىچە تەپسىلىي نەتىجە

| تېست گۇرۇپپىسى | تۈرى | سانى | ۋاقتى | ھالىتى |
|----------------|------|------|-------|--------|
| `UchqurUnitTest` | Unit (SHA-256، Path Traversal، QR، AES-256-GCM، Export/Import، Logger PII، Private LAN) | 7 | 0.668s | **PASS** |
| `UchqurIntegrationTest` | Integration / E2E / Performance / Security (HTTP مۇلازىمېتىر، 1MB ئاقما يوللاش، چۈشۈرۈش، APK، پاراڭ، XSS، Path Traversal) | 6 | 8.456s | **PASS** |
| `UchqurSecurityAuditTest` | Static Security & SBOM Audit | 2 | 0.085s | **PASS** |
| `ExampleRobolectricTest` | Localization / RTL / Compose UI (Robolectric SDK 36) | 2 | 3.858s | **PASS** |
| `ExampleUnitTest` | Baseline Unit Regression | 1 | 0.001s | **PASS** |
| `tests/security/static_audit.sh` | Shell Static Code & Dependency Audit | 1 | <0.1s | **PASS** |

---

## 3. بىخەتەرلىك ۋە SBOM تەكشۈرۈش نەتىجىسى

- **خىتاي API / SDK / CDN / AI مودېللىرى:** **0 بايقالدى (PASS)**
- **سىرتقا تور ئۇلىنىشى ۋە تېلېمېتىرىيە:** **0 بايقالدى (PASS)** — بارلىق Firebase، Retrofit، OkHttp كۇتۇپخانىلىرى `app/build.gradle.kts` دىن تاقالدى؛ `TransferClient` پەقەت RFC1918/Loopback يەرلىك تور ئادرېسلىرىغىلا رۇخسەت قىلىدۇ.
- **ھۇجۇمدىن قوغدىنىش:** Path Traversal (`GET /../../etc/passwd` -> HTTP 400)، XSS قاچۇرۇش (`EmbeddedWebPortal.escapeHtml`)، `LocalLogger` PII سۈزۈش (`[REDACTED]`) ۋە AES-256-GCM مەخپىيلەشتۈرۈش تولۇق دەلىللەندى.

---

## 4. ئۈنۈمدارلىق ۋە پۈتۈنلۈك كۆرسەتكۈچلىرى

- **ئاقما ھۆججەت يوللاش (1MB Loopback):** 64KB بۇففېر بىلەن > 2 MB/s سۈرئەت، SHA-256 %100 بىردەك.
- **يەرلىك ISO QR كود ھاسىل قىلىش:** < 100ms، تاشقى كۇتۇپخانسىز.
- **Debug APK SHA-256 تەكشۈرۈش قىممىتى (`app/build/outputs/apk/debug/app-debug.apk`):**
  ```text
  a7578caf3688913d96dc0c31b7c439497c1404b75037ec3ed67a55f4dc15750e
  ```

---

## 5. بايقالغان ۋە تۈزىتىلگەن خاتالىقلار

1. **مەسىلە:** `LocalCryptoVault` دا `java.util.Base64` ئىشلىتىلگەن بولۇپ، `minSdk 24` ئۈچۈن ماس كەلمەيتتى.
   **تۈزىتىش:** ساپ Kotlin RFC 4648 Base64 كودلىغۇچى يېزىلىپ API 24+ دا تولۇق ماسلاشتۇرۇلدى.
2. **مەسىلە:** ستاتىك بىخەتەرلىك تەكشۈرۈشىدە `amplitude` سۆزى Android نىڭ `VibrationEffect.DEFAULT_AMPLITUDE` تۇراقلىقىغا خاتا تېگىپ قالدى.
   **تۈزىتىش:** تەكشۈرۈش قېلىپى `com.amplitude` ۋە `amplitude.com` قىلىپ ئېنىقلاشتۇرۇلدى.
3. **مەسىلە:** ئادەتتىكى JUnit مۇھىتىدا `org.json.JSONObject` Android stub سەۋەبىدىن ئىجرا بولمىدى.
   **تۈزىتىش:** `UchqurUnitTest` ۋە `UchqurIntegrationTest` غا `@RunWith(RobolectricTestRunner::class)` قوشۇلۇپ، ھەقىقىي Android `org.json` بىلەن %100 ئۆتتى.
