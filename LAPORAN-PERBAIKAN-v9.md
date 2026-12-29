# Laporan Perbaikan Audit v9 — Hermes Control (`feat-chat-typography`)

Tanggal: 29 Desember 2026
Source: `hermes-app-feat-chat-typography-v9 (1).zip` (baseline) → diperbaiki di salinan kerja yang sama, commit `4b45f67 fix: audit v9 (tests, security hardening, deps, lint)` (66 file berubah).
Prinsip: semua perbaikan bersifat aditif/kompatibel — tidak ada fitur yang dihapus atau diubah perilakunya selain hardening keamanan yang disengaja. Build dan tes dijalankan di VPS `vps2`.

## Hasil verifikasi akhir

| Pemeriksaan | Sebelum | Sesudah |
|---|---|---|
| `assembleDebug` | ✅ sukses | ✅ sukses |
| `:app:compileReleaseKotlin` | ✅ sukses | ✅ sukses |
| `:app:compileDebugAndroidTestKotlin` | (tidak dijalankan) | ✅ sukses |
| `testDebugUnitTest` (3769 tes) | ❌ 5 gagal | ✅ **3769 lulus, 0 gagal, 0 error, 0 skipped** |
| `lintDebug` | 0 error, 626 warning | ✅ **0 error, 380 warning** (tersisa kategori i18n/kosmetik, lihat §5) |
| Kerentanan dependensi (OSV, Maven) | 1 temuan (Guava) | ✅ **0 temuan dari 227 modul** |
| Warning compiler `TimelineModels.kt` (`when` tidak exhaustive) | ada | ✅ hilang |

APK debug final: `hermescontrol-feat-chat-typography-v9-fixed-debug.apk` (di Downloads)
SHA-256 `fe71155be42cbb7dfb4d2622918c58a3c02d1f85e0d8cb9812b8277da3879dab`, 95.268.521 byte, package `com.m57.hermescontrol.dev`, versionName `1.0-dev-dev`.

Catatan proses: pada satu run gabungan berat (tes+lint+build sekaligus, disk VPS 98% penuh) muncul 1 kegagalan flaky `ChatViewModelTest` (`UncaughtExceptionsBeforeTest`, exception dari `RpcChannel.resolvePending` pada dispatcher tes). Run suite penuh terisolasi sesudahnya lulus 3769/3769, dan tes tersebut juga lulus pada run penuh sebelumnya — disimpulkan flaky terkait beban mesin, bukan akibat perubahan (tidak ada perubahan logika di `RpcChannel`/`ChatViewModel` selain penghapusan panggilan `super.onCleared()` yang kosong).

---

## 1. Perbaikan 5 unit test yang gagal

1. **`FullBleedTurnsTest > reasoning with visible reasoning card does not duplicate thinking status`**
   `deriveAgentStatus` (`ui/chat/fullbleed/AgentStatusIndicator.kt`) mengembalikan status `Thinking(livePreview)` saat teks reasoning streaming ada — padahal teks yang sama sudah tampil sebagai kartu reasoning. Logika lama (cek `hasVisibleReasoningCard` → `null`) dikembalikan; indikator "thinking" generik tetap muncul sebelum teks kartu datang. Tipe `AgentStatus.Thinking(livePreview)` dipertahankan untuk kompatibilitas UI.

2. **`PrivateWindowBoundaryTest`** — `TimelineSummarySheet.kt` dan `CustomFontsSection.kt` memakai `ModalBottomSheet` material3 langsung. Diganti ke adapter `applock.ModalBottomSheet` (gate app-lock/privasi yang sama seperti seluruh app).

3. **`ExpressiveComponentCoverageTest`** — tiga file yang mengimpor komponen native:
   - `ChatScreen.kt`: `IconButton` → `HermesIconButton` (tombol overflow) dan overload konten baru (tombol new-chat, ikon Canvas digambar persis sama).
   - `TimelineSummarySheet.kt`: dua `IconButton` → `HermesIconButton` (label "Tutup"/"Kembali", ikon 20dp tetap).
   - `CustomFontsSection.kt`: `Button`→`ExpressiveButton`, `OutlinedButton`→`ExpressiveOutlinedButton` (×2), `Switch`→`ExpressiveSwitch`, dua `IconButton`→`HermesIconButton` ("Reset target", "Hapus font").
   Adapter baru di `HermesIconButton.kt`: overload `(label, onClick, modifier, enabled, content)` untuk glyph Canvas — tooltip long-press + label aksesibilitas sama seperti overload ImageVector.

4. **`TopBarIconActionRatchetTest` (2 tes)** — teratasi oleh perubahan (3) di atas: top bar `ChatScreen` kini memakai `HermesIconButton` di semua aksi ikon; `TimelineSummarySheet`/`CustomFontsSection` tidak lagi punya `IconButton(` mentah.

## 2. Perbaikan keamanan (S1–S4, R1–R6)

### S1 — Cleartext HTTP global
- `OkHttpProvider`: `followSslRedirects(false)` untuk **semua** build (sebelumnya hanya build Play yang dilindungi) — redirect HTTPS→HTTP tidak pernah diikuti diam-diam. Berlaku juga untuk klien eksternal (GitHub).
- Dialog konfirmasi gateway HTTP off-device (`HttpGatewayConfirmation`) kini berlaku di **semua** build (sebelumnya hanya `PLAY_DISTRIBUTION`). Loopback (`127.0.0.1`/`::1`) tetap bebas konfirmasi; URL yang diubah selalu meminta konfirmasi ulang.
- `AndroidManifest.xml`: atribut `usesCleartextTraffic` dihapus (config jaringan yang mengatur).
- `network_security_config.xml`: ditambah `domain-config` cleartext eksplisit untuk loopback + komentar justifikasi + `tools:ignore="InsecureBaseConfiguration"`.
- **Trade-off yang disengaja:** platform cleartext tetap diizinkan karena endpoint dashboard adalah konfigurasi pengguna di IP LAN arbitrer (tidak bisa dienumerasi sebagai domain). Perlindungan ditegakkan di lapisan aplikasi: konfirmasi eksplisit per URL, tanpa downgrade redirect, dan peringatan transport di UI yang sudah ada. Menonaktifkan cleartext global akan merusak koneksi LAN HTTP — fungsi inti app.

### S2 — FileProvider mengekspos seluruh cache
`res/xml/file_paths.xml` yang tadinya `<cache-path path=".">` kini hanya mengizinkan subdirektori khusus: `shared/`, `updates/`, `hosted-attachments/`, `artifact_share/`, `pasted_images/`, `shared_in/`, `wrapped/`, `shared_media/`, `gateway_files/`. Penulis file yang sebelumnya di root cache dipindah ke subdirektori + `mkdirs()`: unduhan file (`FilesScreen`), foto kamera (`ChatMediaLaunchers`, `PetCreateScreen`), dan APK update (`AppUpdateViewModel` → `updates/`). Alur buka/kirim/install tidak berubah.

### S3 — APK update tanpa verifikasi integritas
Berlapis dua, tanpa mengubah alur unduh/install:
1. **Digest:** model aset GitHub kini membaca field `digest`; nilai diteruskan ke `AppUpdateState.UpdateAvailable.apkDigest` (default kosong — kompatibel). `AppUpdateViewModel` memverifikasi SHA-256 file hasil unduhan terhadap digest rilis sebelum file dipakai; tidak cocok → file dibuang + error "Downloaded update failed verification".
2. **Signature:** sebelum installer dibuka, APK diperiksa ditandatangani kunci yang sama dengan aplikasi terpasang (`apkMatchesInstalledSignature`); ketidaksesuaian positif → dibatalkan. File yang tidak ter-parse tetap diserahkan ke installer sistem (menolaknya sendiri).
HTTPS-only + larangan downgrade redirect pada downloader tetap seperti semula.

### S4 — Data sensitif di luar SQLCipher
- **Outbox kirim pesan** (`ChatSendStore`): teks pesan pending kini disimpan di `EncryptedSharedPreferences` (`chat_send_outbox_enc`, pola sama dengan `AuthManager`). Baris plaintext lama dimigrasi sekali lalu file lama dikosongkan; bila Keystore gagal total, file lama dipertahankan agar antrean tidak hilang (mode kegagalan yang sama sudah memblokir init `AuthManager`).
- **Cache daftar sesi** (`SessionListCacheStore`): pindah ke encrypted prefs (`hermes_sessions_cache_enc`); file cache plaintext lama dihapus best-effort; kegagalan Keystore menonaktifkan cache (fungsi optimalisasi, bukan data penting). Baca cache kini juga tahan exception dekripsi.

### R1 — Redaksi token WS di log
`WsTransport` tidak lagi memakai regex `token=` saja; kini `ServerEndpoint.redactWebSocketUrlForLog()` menghapus seluruh query (menutup juga `ticket=` mode gated).

### R2 — `MainActivity` exported
Cabang `ACTION_OPEN_CHAT_FROM_NOTIFICATION` kini menerapkan gerbang yang sama dengan varian scoped: wajib extra scope yang cocok dengan scope aktif + menunggu auth siap. Aman karena semua notifikasi in-app memang sudah memakai action scoped (`ACTION_OPEN_SCOPED_CHAT_FROM_NOTIFICATION`); tidak ada pengirim sah yang memakai action lama.

### R4 — Keystore debug ter-commit
Tidak diubah (disengaja agar signature debug stabil antar CI). Release tidak memakai signing config debug (CI menandatangani di luar Gradle) — terverifikasi di `app/build.gradle.kts`.

### R5 — `StaticFieldLeak` (`ClientCertificates`)
Field konteks kini bertipe `Application` (sebelumnya `Context` umum). Perilaku sama.

### R6 — `dataExtractionRules`
Manifest kini mereferensikan `res/xml/data_extraction_rules.xml` (exclude total `root "."` untuk cloud-backup dan device-transfer — diperkuat dari isi file yang sebelumnya yatim/tidak direferensikan) plus pendamping pre-Android-12 `res/xml/full_backup_content.xml`. `allowBackup="false"` tetap.

### Lint keamanan terkait
- `CustomX509TrustManager`: anotasi `@SuppressLint` pada `OriginCaTrustManager` dengan justifikasi — kelas ini tidak pernah trust-all, semua cek didelegasikan ke trust manager platform / CA terpilih per-origin.

## 3. Dependensi & CVE

| Paket | Sebelum | Sesudah |
|---|---|---|
| AndroidX Lifecycle | 2.11.0 | 2.11.1 |
| AndroidX Media3 | 1.11.1 | 1.11.2 |
| AndroidX Activity | 1.13.0 | 1.13.1 |
| Navigation3 | 1.1.7 | 1.2.2 |
| Kotlin (+ plugin compose/serialization) | 2.4.21 | 2.5.0 |
| JSCh (mwiede) | 2.28.9 | 2.28.10 |
| Guava (transitif via Media3) | 33.3.1-android (rentan) | **33.8.0-android** (constraint eksplisit) |

- **GHSA-xxph-c9ww-hj94 / CVE-2026-102554** (Guava `CompactHashMap/CompactHashSet` deserialization OOM): diperbaiki dengan pin constraint `com.google.guava:guava:33.8.0-android` (fix pertama 33.7.2-android) di `app/build.gradle.kts`, kini juga lewat version catalog (`libs.guava.android`). Resolved path terkonfirmasi: `guava:33.3.1-android -> 33.8.0-android`.
- Dua dependensi hardcoded di `app/build.gradle.kts` dipindah ke version catalog: guava constraint dan `androidx.startup:startup-runtime` (`libs.androidx.startup.runtime`, versi sama 1.2.0) — menutup lint `UseTomlInstead`.
- Scan ulang OSV (`querybatch`, Maven, 227 modul ter-resolve): **0 kerentanan**.

## 4. Warning lint lain yang diperbaiki (626 → 380)

| Kategori lint | Jumlah awal | Perbaikan |
|---|---|---|
| `TypographyEllipsis` | 197 | `...` → `…` di seluruh `res/values*/**/*.xml` (teks tampilan saja) |
| `EmptySuperCall` | 9 | Hapus `super.onCleared()` kosong di 9 ViewModel (cleanup lain tetap) |
| `AutoboxingStateCreation` | 12 | `mutableIntStateOf`/`mutableFloatStateOf`/`mutableLongStateOf` di 9 file |
| `StringFormatCount` | 8 | String `settings_notify_kanban_alerts_desc` di 8 locale (de/es/it/lt/ru/zh/ko/ar) kehilangan placeholder `%1$d` — dilengkapi; jumlah board kini tampil benar |
| `Typos` | 3 | "...signing in in the browser..." → "Complete the browser sign-in..." (3 string EN) |
| `ComposableNaming` | 2 | `renderUserBubble`→`RenderUserBubble`, `TileNavigationGuard`→`tileNavigationGuard` (+ pemanggil & androidTest) |
| `DefaultLocale` | 1 | `String.format(Locale.US, ...)` di `CronExpressionFormatter` |
| `ExifInterface` | 2 | `android.media.ExifInterface` → `androidx.exifinterface.media.ExifInterface` (API kompatibel) |
| `UseOfNonLambdaOffsetOverload` | 1 | `Modifier.offset { IntOffset(...) }` di `ChatReactions` |
| `UseTomlInstead` | 2 | Lihat §3 |
| `GradleDependency` + `NewerVersionAvailable` | 13 | Lihat §3 (kini 0) |
| `InsecureBaseConfiguration`, `CustomX509TrustManager`, `DataExtractionRules`, `StaticFieldLeak` | 5 | Lihat §2 (kini 0) |
| Warning compiler `when` non-exhaustive | 1 | Cabang `null, JSONObject.NULL` eksplisit di `TimelineModels` |

## 5. Yang sengaja TIDAK diubah (380 warning tersisa)

Semua tersisa berstatus warning (0 error), mayoritas i18n/kosmetik historis, bukan cacat fungsi/keamanan:

- `MissingQuantity` (96), `UnusedQuantity` (27), `InconsistentArrays` (6): butuh terjemahan bentuk jamak yang benar per bahasa — tidak dibuatkan terjemahan karangan.
- `PluralsCandidate` (54): konversi string→plurals butuh perubahan kode + terjemahan.
- `UseKtx` (73): saran API convenience, churn besar tanpa manfaat fungsi.
- `UnusedResources` (37): menghapus resource berisiko bila direferensikan dinamis; resource tak terpakai tidak berbahaya.
- `ModifierParameter` (27): reorder parameter composable = churn API internal.
- `UnusedAttribute` (17), `InlinedApi` (9), `ObsoleteSdkInt` (7): guard/atribut kompatibilitas lama yang tidak aktif berbahaya.
- `ApplySharedPref` (5): `commit()` pada penyimpanan keamanan memang disengaja (persistensi sinkron) — tidak diubah ke `apply()`.
- `AutoboxingStateValueProperty` (5) dan sisanya (SmallSp, ConfigurationScreenWidthHeight, dll.): kosmetik.
- Komponen library exported (`MessagingReceiverImpl` UnifiedPush) adalah desain library untuk menerima pesan dari aplikasi distributor — menutupnya akan merusak push. `ProfileInstallReceiver` sudah terproteksi permission `DUMP`. Komponen debug (LeakCanary, PreviewActivity) hanya ada di build debug — terkonfirmasi tidak ada di classpath release.

## 6. Verifikasi ulang

```bash
export ANDROID_HOME=/data/home/android-sdk ANDROID_SDK_ROOT=/data/home/android-sdk
./gradlew testDebugUnitTest lintDebug assembleDebug compileReleaseKotlin compileDebugAndroidTestKotlin
```

Hasil: BUILD SUCCESSFUL; 3769 unit test lulus; lint 0 error.
