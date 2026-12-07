# تطبيق سند للإدارة — SAND Admin (Android)

لوحة تحكم سند كاملة جوه تطبيق أندرويد: الواجهة نفسها مدمجة داخل التطبيق (assets)،
مش WebView بيفتح لينك. بتتكلم مباشرة مع الـAPI (sand-api).

- Package: `com.sandstore.admin` — minSdk 26, targetSdk 34
- إشعارات حقيقية عبر Firebase Cloud Messaging: channel `sand_push` بأهمية MAX (heads-up عائمة)
- تحديث داخل التطبيق: يقرأ آخر إصدار من GitHub Releases وينزّل ويثبّت من جوه التطبيق
- الطباعة (فواتير/تقارير) عبر نظام الطباعة في أندرويد، وتنزيل CSV/JSON محفوظ في مجلد التنزيلات
- رفع الصور (صور المنتجات والإيصالات) عبر منتقي ملفات أندرويد

## Build
```
# JDK 17 + Android SDK 34 + Gradle 8.7
gradle :app:assembleRelease
```
Needs (not committed): `keys/signing.properties` + `keys/sand-release.jks` (SAND release key)
and `app/google-services.json` (Firebase Android app for `com.sandstore.admin`).

## Signing
Signed with the SAND release key (alias `sand`). Certificate SHA-256:
`69B95F298F97BD40F519C9ECDA9F65885CCD62C34F791385E324E854F62343C3`.
Every release must match it or Android refuses the update over the installed app.
