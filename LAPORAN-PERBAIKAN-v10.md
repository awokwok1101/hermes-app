# Laporan Perbaikan & Audit v10 — Hermes Control (feat-chat-typography + Smart Tool Renderer)

Tanggal: 29 Desember 2026
Basis: `hermes-app-feat-chat-typography-v9-fixed.zip` → modifikasi v10 `hermes-app-feat-chat-typography-v10-smart-tools.zip`, diaudit dan diverifikasi di VPS `vps2`.

**Status push:** v9 dan v10 sudah ter-push ke GitHub branch `feat/chat-typography`. v10 di-push 31 Desember 2026 (`76cb039` → `1e5c346`, 13 commit: `48e3e4d` feat, `6ded3fb` style, `853ad1d` fix theme, `c82497f` refactor dead code, `50e7510` i18n, `f7beb4d` fix error streams, `2afef13` perf autoboxing, `ca6d7c5` chore resources, `d9d2cb1`/`b947bdc`/`ee75684` docs, `eb85a91` custom-font mapping, `1e5c346` timeline shared parser) — PR #1 terupdate ke head `1e5c346`, status MERGEABLE. Dua commit terakhir (`eb85a91`, `1e5c346`) ikut ter-push dalam batch ini dan belum tercakup tabel verifikasi §"Hasil verifikasi v10" di laporan ini.

## Hasil verifikasi v10 (VPS `vps2`)

| Pemeriksaan | Hasil |
|---|---|
| `testDebugUnitTest` | ✅ **3775 tes lulus, 0 gagal** (3769 lama + 6 baru `ToolKindDetectorTest`) |
| `ktlintCheck` (ktlint 1.8.0) | ✅ lulus (setelah `ktlintFormat` + perbaikan manual, lihat §3) |
| `checkColorLiterals` (color guard #622) | ✅ lulus (setelah pemindahan token, lihat §3) |
| `lintDebug` | ✅ 0 error, 342 warning (setelah audit lanjutan §7; kategori tersisa i18n/kosmetik) |
| `assembleDebug` | ✅ sukses |
| `:app:compileReleaseKotlin` | ✅ sukses |
| `:app:compileDebugAndroidTestKotlin` | ✅ sukses |

APK v10: `hermescontrol-feat-chat-typography-v10-fixed-debug.apk` (Downloads), SHA-256 `e88c0275dad05839cc2cbd79f7f3af44b50bd69360f55178a415df02d23bc0b1` (termasuk terjemahan §2, tanpa `ToolSchemaRegistry`, resource audit §7).

Catatan: zip v10 kembali menghilangkan `scripts/push-relay/relay.py` + `test_relay.py` saat export (tertahan `.gitignore` `*.py`). File tersebut **tidak dihapus** dari worktree — diverifikasi hash sama dengan versi repo.

---

## 1. Audit perubahan v10 (klaim penulis vs bukti)

### A. Smart Tool Input/Output Renderer — terverifikasi sesuai klaim

- **`ui/chat/tool/ToolContentKind.kt`** (baru): enum CODE/TERMINAL/JSON/FILE/SEARCH/ERROR/RAW_TEXT + `ToolKindDetector` 2 tahap (nama tool → struktur payload) + deteksi bahasa dari ekstensi path. Signature `ToolJson.firstString/clampForDisplay/prettyPrintJson` dan konstanta `MAX_TOOL_RENDER_CHARS = 20_000` terkonfirmasi ada.
- **`ui/chat/tool/SmartToolRenderers.kt`** (baru, 984 baris): `ToolMetadataBar` (badge status/exit code — termasuk 0 — duration/count/kind), `ErrorPanel`, `TerminalToolSection` (command `$`, stdout/stderr terpisah, `softWrap=false` + horizontal scroll, copy, expand/collapse), `CodeToolSection` (highlight via `rememberHighlightedCode` off-main-thread), `StructuredJsonViewer` (tree collapsible, batas 300 node / 80 saat collapsed, fallback raw saat malformed, toggle Format/Compact), `SearchResultViewer`, `RawTextToolRenderer`, `ToolInputArgsSection`, progressive windowing (16 baris awal + 60/klik Show More, cap 20k char).
- **`ToolView.kt` / `ToolViewBuilder.kt`**: field opsional ber-default (`contentKind`, `formattedArgs`, `codeLanguage`, `rawOutput`) — kompatibel dengan pemanggil lama; data asli `message.content` tidak diubah.
- **`ToolResultParser.kt`**: flag envelope `is_error`/`isError` diekstrak (boolean `true`); kontrak lama (null untuk plain text) dipertahankan — `ToolBubbleParsingTest` tetap lulus.
- **`ExpandedToolContent.kt` / `ToolBubble.kt`**: routing per `contentKind`; cabang `view == null` kini menampilkan JSON viewer hanya untuk JSON valid, selain itu raw text polos (tidak ada header "JSON" palsu). Footer duration lama digantikan badge metadata.
- **String UI baru** di `values/strings.xml` (`chat_tool_*`, `tool_status_*`) terkonfirmasi lengkap; `MissingTranslation` memang nonaktif di lint config.

Catatan audit (bukan error, perilaku disengaja penulis — tidak diubah):
- Pada cabang **ERROR**, `stdout` tool terminal yang gagal tidak ditampilkan (panel memakai `stderr`/`detail`). Pertimbangkan menggabung keduanya bila stdout penting untuk diagnosis.
- JSON tree dibatasi jumlah node (300), bukan kedalaman; payload MCP dengan nesting sangat dalam tetap direkursi sebatas budget node — aman untuk kasus realistis.

### B. Perbaikan leak `ResourcesImpl.mAppContext` — terverifikasi

- **`ChatNotificationService.kt`**: seluruh `getString(...)` service diganti `applicationContext.getString(...)` — diverifikasi **0 bare `getString(` tersisa** di file tersebut.
- **`app/src/debug/.../LeakCanaryConfigInstaller.kt` + manifest debug**: `ContentProvider` debug-only (`exported=false`, `initOrder=100`) mendaftarkan `LibraryLeakReferenceMatcher` untuk `ResourcesImpl.mAppContext`. Tidak masuk build release. Catatan: efektivitas matcher bergantung timing konfigurasi LeakCanary saat startup; file ini hanya memfilter laporan (debug), tidak mengubah perilaku aplikasi.

## 2. Dead code & terjemahan (audit susulan 29 Des 2026)

1. **`ToolSchemaRegistry`** (`ui/chat/ToolSchemaRegistry.kt`): **dihapus** (commit lokal `c82497f`) setelah verifikasi ulang 0 referensi di `main/`, `test/`, `androidTest/` (hanya deklarasinya sendiri) dan tidak ada pemakaian `getIdentifier`/refleksi di codebase. Compile+test hijau sesudah penghapusan.
2. **`ToolBubblePreview.kt`**: hanya `@Preview` — bukan dead code fungsional, dibiarkan.
3. **`UnusedResources`** (39 warning): **dihapus setelah audit** (commit lokal `ca6d7c5`, detail §7) — verifikasi repo-wide termasuk cek nama persis (kunci `mtls_title`/`mtls_delete_help` berbeda dari yang terpakai `tls_mtls_*`) dan tidak adanya `getIdentifier` di codebase.
4. **Terjemahan 19 string renderer**: **selesai** (commit lokal `50e7510`) — ditambahkan ke `values-de`, `values-es`, `values-it`, `values-lt`, `values-ru`, `values-zh`, `values-ko`, `values-ar` (19/19 per locale, placeholder `%1$d` dipertahankan, XML tervalidasi; `StringFormatCount` tetap 0). Locale lain (mis. `values-b+zh+Hant`) tetap fallback ke English default.

## 3. Perbaikan oleh auditor selama pemeriksaan v10

Pemeriksaan awal menemukan gate CI (AGENTS.md) yang gagal pada kode v9+v10; semuanya diperbaiki dan diverifikasi ulang hijau:

1. **ktlint (1.8.0)**: 1074 pelanggaran di 36 file (mayoritas bawaan branch typography, termasuk `MarkdownText.kt` 510) → dijalankan `ktlintFormat`, lalu perbaikan manual 15 pelanggaran yang tidak bisa auto-fix: wrap baris >120 karakter di `CustomFontStore`, `AppUpdateChecker` (regex versi dipecah verbatim), `ChatNotificationService` (3 string log), `ChatScreen`, `ChatComposer`, `LucideIcons`, `ToolContentKind` (regex code-hint dipecah verbatim), `LeakCanaryConfigInstaller`; perbaikan urutan komentar KDoc di `OriginCaTrustManager`; chain-call & multiline-expression di `CustomFontStore`/`MarkdownInlineStyler`. Hasil akhir: `ktlintCheck` ✅ (commit `6ded3fb`, 38 file, format-only + wrap).
2. **Color guard (`checkColorLiterals`)**: 1 pelanggaran lama — `SolidColor(Color.Black)` di `LucideIcons.kt:19`. Brush dipindah ke token bersama `theme.LucideStrokeBrush` di `theme/Color.kt` (path yang diizinkan guard); nilai & rendering tidak berubah karena yang dipakai adalah alpha mask (tint `Icon` yang menentukan warna). Hasil akhir: ✅ (commit `853ad1d`).

Tidak ada perubahan perilaku dari dua perbaikan di atas selain format dan lokasi definisi brush.

## 4. Ringkasan audit v9 (sudah ter-push di `76cb039`)

Untuk konteks, isi laporan v9 sebelumnya (file ini adalah penerusnya):

- **5 unit test gagal diperbaiki**: `deriveAgentStatus` tidak lagi menduplikasi kartu reasoning; `TimelineSummarySheet`/`CustomFontsSection`/`ChatScreen` memakai adapter `applock.PrivateWindows` + Expressive/`HermesIconButton` (+ overload konten baru).
- **Keamanan**: HTTP off-device wajib konfirmasi di semua build + `followSslRedirects(false)`; `FileProvider` dibatasi per-subdirektori; APK update diverifikasi digest SHA-256 + signature; outbox chat & cache sesi terenkripsi; redaksi log WS (`token`/`ticket`); gerbang scope intent notifikasi; `dataExtractionRules` + `fullBackupContent`.
- **Dependensi**: lifecycle 2.11.1, media3 1.11.2, activity 1.13.1, nav3 1.2.2, Kotlin 2.5.0, jsch 2.28.10; Guava di-pin 33.8.0-android (CVE-2026-102554/GHSA-xxph-c9ww-hj94). OSV: 0 kerentanan.
- **Lint v9**: 626 → 380 warning, 0 error. Tersisa kategori i18n/kosmetik (MissingQuantity, UseKtx, PluralsCandidate, UnusedResources, ModifierParameter, dll.) yang tidak diubah karena butuh terjemahan native / churn tanpa manfaat fungsi.
- **File berisiko yang terpublikasi di branch** (sudah ada sebelum v9, tidak ditambah): `app/debug.keystore` (hanya untuk build debug `.dev`) dan fixture TLS test di `app/src/test/resources/tls/` (kunci dummy publik, tidak masuk APK).

## 5. File berubah pada v10 (vs `76cb039`)

Baru: `ui/chat/tool/ToolContentKind.kt`, `ui/chat/tool/SmartToolRenderers.kt`, `app/src/debug/AndroidManifest.xml`, `app/src/debug/.../LeakCanaryConfigInstaller.kt`, `app/src/test/.../tool/ToolKindDetectorTest.kt`, `res/xml/full_backup_content.xml` (dari v9).
Diubah: `ToolView.kt`, `ToolViewBuilder.kt`, `ToolResultParser.kt`, `ExpandedToolContent.kt`, `ToolBubble.kt`, `ChatNotificationService.kt`, `res/values/strings.xml`, `README.md` (fitur baru), laporan ini — ditambah commit style (38 file ktlint) dan fix token warna (2 file) pada §3.

## 6. Belum dikerjakan / menunggu arahan

- ~~**Push ke GitHub belum dilakukan** untuk v10~~ — **selesai 31 Desember 2026**: 13 commit ter-push (`76cb039` → `1e5c346`), PR #1 MERGEABLE, menunggu review/merge.
- Keputusan UX cabang ERROR (stdout pada terminal gagal) ditangani interim di `f7beb4d` (§7).
- Penanganan 342 warning historis tersisa (kategori i18n/kosmetik, §7) menunggu keputusan terpisah.

## 7. Audit lanjutan (29 Des 2026, sebelum push)

### 7.1 UnusedResources — 39 item diaudit dan dihapus (`ca6d7c5`)

Metode: daftar dari lint SARIF, lalu grep nama persis di seluruh repo (kode, XML, docs, scripts, fastlane, `.github`) di luar definisi locale, plus cek `getIdentifier` (0 pemakaian di `main/`). Hasil: 37 string + 1 color (`widget_accent_on`) + `xml/backup_rules.xml` (legacy pre-API31; manifest kini memakai `data_extraction_rules` + `full_backup_content`) terbukti tak terpakai — termasuk `chat_tool_execution_error` dan `tool_duration` yang menjadi yatim akibat redesign v10. Nuansa penting: kunci `mtls_title`/`mtls_delete_help` memang tak terpakai karena kode memakai varian bernama `tls_mtls_title`/`tls_mtls_delete_help`. Penghapusan: 401 baris di 18 file locale + 1 file dihapus; semua XML tervalidasi parse; lint sesudahnya `UnusedResources` = 0.

### 7.2 Cabang ERROR menyembunyikan stdout — diperbaiki (`f7beb4d`)

Audit jalur data: `detail` ToolView sudah menggabungkan error + body (`renderer.detail` terminal = output/stdout, `TerminalRenderers.detail`), tetapi cabang ERROR lama memakai `details = view.stderr ?: detail`. Karena extras stream-split mengisi `stderr = ""` (bukan null) saat hanya stdout/merged-output yang ada, detail berujung string kosong → stdout tak terlihat; saat stdout+stderr keduanya ada, stdout juga tertutup. UI lama menampilkan keduanya. Perbaikan aditif: details = gabungan `stdout` + `stderr` yang non-blank (fallback ke `detail` lama bila keduanya kosong) — tidak ada informasi yang hilang dari perilaku v10 awal, dan error text tidak terduplikasi. Keputusan UX final tetap milik pemilik fitur.

### 7.3 AutoboxingStateValueProperty — diperbaiki (`2afef13`)

`recordingAmplitude` (`ChatMediaLaunchers`) dan `voiceSlideProgress` (`ChatComposer`) adalah `MutableFloatState` yang diakses via `.value` (boxing per akses di jalur rekaman suara). Diganti ke `.floatValue` (API non-boxing resmi) di 5 site. Semantik identik.

### 7.4 Daftar 342 warning tersisa (0 error) + rekomendasi

| Warning | Jumlah | Rekomendasi |
|---|---|---|
| MissingQuantity | 96 | Tambah bentuk jamak per locale — butuh terjemahan benar per bahasa |
| UseKtx | 73 | Saran convenience API; churn besar, manfaat nol — abaikan/suppress per file bila diinginkan |
| PluralsCandidate | 55 | Konversi string→plurals butuh ubah kode + terjemahan |
| ModifierParameter | 30 | Reorder parameter composable — churn API internal |
| UnusedQuantity | 27 | Hapus item jamak tak relevan per CLDR locale (aman, mekanis) — kandidat batch berikut |
| UnusedAttribute | 17 | Atribut hanya-API-baru pada layout lama — tidak berbahaya |
| InlinedApi | 9 | Referensi konstanta API baru di kode lama (sudah ter-guard runtime) |
| ObsoleteSdkInt | 7 | Cek `SDK_INT` yang selalu benar — hapus cabang mati per site |
| InconsistentArrays | 6 | Array lokal tak sebanding default (`pet_bubble_*`, ar 2 vs en 3) — butuh terjemahan |
| ApplySharedPref | 5 | `commit()` disengaja untuk persistensi sinkron penulisan keamanan — jangan diubah ke `apply()` |
| ConfigurationScreenWidthHeight | 4 | Ganti ke `LocalWindowInfo` — kosmetik |
| SmallSp | 4 | Ukuran teks widget 10sp → 11sp — kosmetik |
| Lainnya (@1) | 9 | AppBundleLocaleChanges, InflateParams, VisibleForTests, LocalContextResourcesRead, UseCompoundDrawables, FrequentlyChangingValue, ButtonCase, ReportShortcutUsage, ContentDescription — kosmetik/informasional |

Verifikasi sesudah audit lanjutan: `ktlintCheck` ✅, `checkColorLiterals` ✅, `lintDebug` 0 error (342 warning), `assembleDebug` ✅, compile release + androidTest ✅, unit test penuh 3775 ✅.
