# Laporan Perbaikan & Audit v10 — Hermes Control (feat-chat-typography + Smart Tool Renderer)

Tanggal: 29 Desember 2026
Basis: `hermes-app-feat-chat-typography-v9-fixed.zip` → modifikasi v10 `hermes-app-feat-chat-typography-v10-smart-tools.zip`, diaudit dan diverifikasi di VPS `vps2`.

**Status push:** v9 sudah ter-push ke GitHub branch `feat/chat-typography` (commit `76cb039`). Perubahan v10 saat ini **hanya commit lokal** (`48e3e4d` feat, `6ded3fb` style, `853ad1d` fix theme, `c82497f` refactor dead code, `50e7510` i18n, + commit docs ini) — **belum di-push, menunggu arahan**.

## Hasil verifikasi v10 (VPS `vps2`)

| Pemeriksaan | Hasil |
|---|---|
| `testDebugUnitTest` | ✅ **3775 tes lulus, 0 gagal** (3769 lama + 6 baru `ToolKindDetectorTest`) |
| `ktlintCheck` (ktlint 1.8.0) | ✅ lulus (setelah `ktlintFormat` + perbaikan manual, lihat §3) |
| `checkColorLiterals` (color guard #622) | ✅ lulus (setelah pemindahan token, lihat §3) |
| `lintDebug` | ✅ 0 error, 386 warning (kategori sama seperti v9; delta +6 dari kode v10 baru) |
| `assembleDebug` | ✅ sukses |
| `:app:compileReleaseKotlin` | ✅ sukses |
| `:app:compileDebugAndroidTestKotlin` | ✅ sukses |

APK v10: `hermescontrol-feat-chat-typography-v10-fixed-debug.apk` (Downloads), SHA-256 `5e54244efa0381c5d6fe5021cd5cdb4aeb6eaa4e08b804127959561c25f5a7cd` (termasuk terjemahan §2 dan tanpa `ToolSchemaRegistry`).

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
3. **`UnusedResources`** (39 warning): **belum dihapus** — belum diaudit menyeluruh untuk pemakaian dinamis/refleksi.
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

- **Push ke GitHub belum dilakukan** untuk v10 (commit lokal `48e3e4d`, `6ded3fb`, `853ad1d`, `c82497f`, `50e7510`, docs) — menunggu instruksi.
- Keputusan UX cabang ERROR (stdout pada terminal gagal) menunggu keputusan pemilik fitur.
- Penghapusan `UnusedResources` dan penanganan 386 warning historis (kategori i18n/kosmetik) menunggu keputusan terpisah.
