# تېست كېيسلىرى (`tests/test-cases.md`) — «ئۇچقۇر» v1.0.0

| ID | تۈرى | مەقسىتى | ئالدىنقى شەرت | باسقۇچلار | كۈتۈلگەن نەتىجە |
|----|------|----------|---------------|-----------|------------------|
| TC-U01 | Unit | SHA-256 ھېسابلاش توغرىلىقى | `ChecksumUtil` تەييار | `"UyghurAI-Uchqur"` بايتلىرىغا `sha256()` چاقىرىش | 64 خانىلىق توغرا hex قىممەت قايتىدۇ |
| TC-U02 | Unit | Path Traversal توسۇش | `ChecksumUtil` تەييار | `"../../etc/passwd"` ۋە `"..\\secret.txt"` ناملىرىنى تازىلاش | `..` ۋە يول ئايرىغۇچلار پۈتۈنلەي تازىلىنىدۇ، نىشان مۇندەرىجىدىن چىقمايدۇ |
| TC-U03 | Unit | ISO QR كود ھاسىل قىلىش | `QrCodeGenerator` تەييار | `"http://192.168.43.1:8787/download/uchqur.apk"` نى كودلاش | توغرا چوڭلۇقتىكى (`21+4k`) ماترىتسا ۋە 3 بۇلۇڭدىكى ئىزدىگۈچى شەكىل ھاسىل بولىدۇ |
| TC-U04 | Unit | AES-256-GCM مەخپىيلەشتۈرۈش | `LocalCryptoVault` تەييار | JSON نى مەخپىيلەشتۈرۈپ، توغرا ۋە خاتا پارول بىلەن يېشىپ سىناش | توغرا پارول ئەسلى تېكىستنى قايتۇرىدۇ، خاتا پارول خاتالىق بىلەن رەت قىلىدۇ |
| TC-U05 | Unit | JSON / Markdown Export-Import | `DataPortabilityManager` تەييار | يوللاش ۋە پاراڭ خاتىرىلىرىنى JSON چىقىرىپ قايتا ئوقۇش | بارلىق سانلىق مەلۇمات %100 ئەسلىگە كېلىدۇ |
| TC-U06 | Unit | يەرلىك خاتىرە PII سۈزۈش | `LocalLogger` تەييار | پارول ۋە تېلېفون نومۇرى بار ئۇچۇر يېزىش | خاتىرىدە `[REDACTED]` بولۇپ ساقلىنىدۇ |
| TC-U07 | Unit | پەقەت خۇسۇسىي LAN IP رۇخسىتى | `LocalNetworkUtils` تەييار | `192.168.43.1` ۋە `8.8.8.8` نى تەكشۈرۈش | `192.168.43.1` قوبۇل، `8.8.8.8` قەتئىي رەت قىلىنىدۇ |
| TC-I01 | Integration / E2E | يەرلىك تور كۆرگۈچ بېتى + XSS قوغدىنىشى | `UchqurHttpServer` ئوچۇق | ئۈسكۈنە نامىغا `<script>` قويۇپ `GET /` چاقىرىش | HTTP 200، `dir="rtl"` بار، خام `<script>` قاچۇرۇلغان، تاشقى CDN يوق |
| TC-I02 | Integration / E2E | ئاقما ھۆججەت يوللاش ۋە SHA-256 دەلىللەش | `UchqurHttpServer` ئوچۇق | `TransferClient.sendFileStream` بىلەن 1MB ھۆججەت يوللاش | HTTP 200، قوبۇل قىلىنغان ھۆججەتنىڭ SHA-256 قىممىتى ئەسلى بىلەن بىردەك |
| TC-I03 | Integration / E2E | ھۆججەت چۈشۈرۈش ۋە APK تارقىتىش | `UchqurHttpServer` ئوچۇق | `GET /api/files/{id}` ۋە `GET /download/uchqur.apk` چاقىرىش | تولۇق بايت ۋە `X-Uchqur-Sha256` بېشى قايتىدۇ |
| TC-I04 | Integration / E2E | يەرلىك تور گۇرۇپپا پاراڭلىشىش | `UchqurHttpServer` ئوچۇق | `TransferClient.sendChatMessage` -> `GET /api/chat` | ئۇيغۇرچە ئۇچۇر بۇزۇلماي قايتىدۇ |
| TC-S01 | Security | HTTP Path Traversal ھۇجۇمىنى توسۇش | `UchqurHttpServer` ئوچۇق | `GET /../../etc/passwd` ئەۋەتىش | HTTP 400 Bad Request قايتۇرىدۇ |
| TC-S02 | Security | ستاتىك كود ۋە SBOM بىخەتەرلىك تەكشۈرۈشى | مەنبە كودى تولۇق | پۈتۈن `app/src/main` ۋە `app/build.gradle.kts` نى تەكشۈرۈش | 0 خىتاي API/CDN/AI، 0 تېلېمېتىرىيە، 0 قاتتىق ئاچقۇچ، 0 `eval()` |
| TC-P01 | Performance | QR كود ۋە 2MB ئاقما يوللاش ئۈنۈمى | `UchqurHttpServer` ئوچۇق | 2MB ھۆججەت يوللاش ۋە QR كود ۋاقتىنى ئۆلچەش | QR < 150ms، يەرلىك يوللاش سۈرئىتى > 5 MB/s |
| TC-L01 | Localization / UI | ئۇيغۇرچە تىل، فونت ۋە Robolectric UI | Robolectric SDK 36 | `R.string.app_name` ۋە يەرلىك فونت/ئېكرانلارنى تەكشۈرۈش | `"ئۇچقۇر"` توغرا ئوقۇلىدۇ، Compose ئېكرانلىرى خاتالىقسىز سىزىلىدۇ |
