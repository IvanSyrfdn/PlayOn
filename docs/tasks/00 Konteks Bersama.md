# PlayOn: Konteks Bersama untuk Task Lanjutan

Dec 9, 2026

Baca file ini dulu sebelum mengerjakan brief task mana pun di folder `docs/tasks/`. Isinya kondisi kode setelah Task 2 sampai 9 dan brief "Cek Ulang Peta dan Desain", aturan kerja, dan cara verifikasi.

## 1. Sumber kebenaran

1. `docs/PlayOn Plan Master.md` (Draf 3): rencana utama. Ikuti ini. Keputusan 9 Desember (Record layar penuh, mode tamu tidak diingat, peta MapLibre + OpenFreeMap, acuan desain Opsi 7, tombol Mulai Lari di Maps) sudah dimasukkan ke bagian 1, 3, 6, 15, dan 19.
2. `docs/PlayOn Catatan Keputusan.md`: log keputusan, dipakai kalau plan kurang jelas.
3. **Acuan desain:** `docs/design/referensi/Opsi 7 — Velocity Light (Refined UX × Line Chart).svg`. Boleh disempurnakan demi UX; pedomannya di plan master bagian 15.
4. **Ritme kerja** (belum tertulis di plan): kerjakan task berurutan sampai selesai tanpa berhenti di tiap langkah. Berhenti hanya untuk keputusan produk. Lapor di akhir.

Abaikan `docs/PlayOn Rencana Implementasi (Revisi).md` dan `docs/PlayOn Ringkasan Plan.md` karena sudah usang.

## 2. Aturan

- **Jangan jalankan perintah git apa pun.** Git diurus pemilik repo.
- **Jangan buka, tampilkan, atau ubah `local.properties`** (berisi `ORS_KEY` dan `GEMINI_KEY`). Gradle membacanya sendiri lewat `BuildConfig`.
- Kalau plan tidak jelas, bertentangan dengan kode, atau butuh keputusan produk: **tanya dulu, jangan menebak**. Keputusan teknis kecil boleh diambil sendiri, tapi sebutkan di laporan akhir.
- Kalau sebuah bagian ternyata jauh lebih sulit dari perkiraan, bilang lebih awal dan beri pilihan.
- Java 11, bukan Kotlin. Logika murni di package `domain` tanpa class Android, dan wajib dites.
- Semua layout memakai token di `colors.xml`, `dimens.xml`, dan `styles.xml`, bukan angka atau warna langsung.
- Teks UI berbahasa Indonesia, disimpan di `strings.xml`.

## 3. Kondisi kode saat ini

Build hijau, 229 unit test lulus, 5 test Room (instrumented) lulus di emulator. Package di `app/src/main/java/com/example/playon/`:

| Package | Isi yang sudah ada |
| --- | --- |
| root | `MainActivity` (`singleTop`): satu Activity, 4 tab di `tab_container` (disembunyikan/ditampilkan, bukan dibuat ulang) dan layar tambahan di `overlay_container`. Memanggil `MapLibre.getInstance` sebelum `setContentView`, dan menggeser garis magenta penanda tab aktif di bottom bar. Orientasi dikunci portrait. Selama ada lari aktif, app selalu dibuka di tab Record (juga dari tap notifikasi, `ACTION_OPEN_RECORD`) |
| `ui` | `Navigator` (interface navigasi, ambil lewat `Navigator.of(fragment)`): `push`, `back`, `selectTab`, `closeRecord`, `openSummary(runId, afterRun)`, `openLogin`, `requireLogin`, `onLoggedIn`, `onLoggedOut`, dll. `openSummary` membuka `ui.summary.SummaryFragment`; dengan `afterRun = true`, menutup Summary juga menutup Record |
| `ui.common` | `AvatarView`, `Event` (LiveData sekali pakai), `CurrentUserViewModel`, `LineChartView` (`setSparseDots`), `WeekStatsViewModel`, `StreakViewModel`, `StreakText`, `StreakCalendarView`, `RouteNameDialog` |
| `ui.consent` | `ConsentFragment`, `PermissionFragment` (izin satu per satu) |
| `ui.auth` | `LoginFragment`, `RegisterFragment`, `AuthViewModel` |
| `ui.home`, `ui.profile` | Beranda (minggu ini, badge streak, banner repair) dan Profil (minggu ini, grafik bulan ini, kalender streak) |
| `ui.maps` | `MapsFragment`, `MapsViewModel`: peta, jenis peta, lokasi saya, kompas, mode ikuti. Peta dan sensor hanya aktif saat tab terlihat (`onHiddenChanged`). Task 14: kolom cari ("5 km dalam 30 menit" lewat `domain.RouteQueryParser`, juga menyaring History/Saved), panel History dan Saved, kartu rute terpilih (Mulai Lari, Simpan). `RouteBrowserViewModel`, `RouteListAdapter`. Tamu diminta login |
| `ui.map` | Peta MapLibre. `MapController` (satu pintu untuk semua layar berpeta), `MapStyles` (OpenFreeMap Liberty dan Esri World Imagery, atribusi, zoom maksimum), `AppCompassEngine` (mengisi kerucut arah dari `CompassLiveData`) |
| `ui.record` | `RecordFragment` + `RecordViewModel`: peta, panel waktu/pace rata-rata/jarak, chip status GPS/pause, tombol Setting, Start, Rute (sebelum lari) dan Pause/Lanjut, Selesai (saat lari). Start aktif setelah akurasi ≤ 20 m atau dengan peringatan setelah 30 detik. Selesai membuka dialog (Selesai, Lanjut lari, Buang). Saat lari tombol X disembunyikan dan back memindah app ke belakang. Tombol Rute membuka `ui.route.RoutePickerFragment`; baris rute terpilih punya tombol "Rute lain" (seed ORS baru) untuk rute yang belum tersimpan. `RecordSettingsFragment`: setting bagian 9 kecuali navigasi suara (P2) |
| `data` | `AppPrefs`, `SessionStore` (userId login), `AppExecutors` (`db`, `work`, `main`, `dbThenMain`), `Callback`, `RunRepository`, `RouteRepository` (bagian database saja), `RouteJson`, `SettingsRepository`, `LocationRepository` (LiveData lokasi untuk layar di luar sesi lari), `AuthRepository` dan `LocalAuthRepository`, `PhotoStore` |
| `db` | Entity `users`, `runs`, `track_points` (dengan `segment`), `routes`, `streak_repairs`; DAO-nya; `AppDatabase` versi 1 dengan `fallbackToDestructiveMigration` |
| `domain` | `GeoUtils`, `PaceCalculator`, `RunValidator`, `SplitCalculator` (sadar segmen), `Initials`, `PasswordHasher`, `AccountValidator`, `HeadingMath`, `RunSession` (filter GPS, auto-pause, segmen, pace, langkah, elevation), `StillnessDetector`, `ElevationGainCalculator`, `StepTracker`, `GpsReadiness`, `TrackSmoother`, `RunFormat` (format "4:05", "2,45" km) |
| `model` | `GeoPoint` (lat, lon milik app, bukan class library peta), `Route`, `RouteStep`, `RunSnapshot` (ditambah `autoPaused`), `RunPlan` (rute + target untuk lari berikutnya), `Split`, `ValidationResult` (dengan `warning`), `RecordSettings` |
| `sensor` | `SensorAvailability` (GPS, accelerometer, magnetometer, step counter, barometer), `CompassLiveData` (magnetometer + accelerometer lewat `getRotationMatrix`, dengan koreksi deklinasi), `RunSensors` (accelerometer untuk deteksi diam, Step Counter, barometer; sensor yang tidak ada dilewati) |
| `service` | `RunTrackingService` (foreground service jenis lokasi, GPS 1 detik, wake lock parsial, notifikasi dengan Pause/Lanjut dan Selesai, pengingat "Masih lari?" setelah 2 menit pause, TrackPoint ke Room tiap 10 titik atau 30 detik). `RunSessionStore` (singleton LiveData: `status`, `snapshot`, `track`, `plan`, `finished`, `errors`) |
| `coach` | `Speaker` (TTS id-ID, audio focus ducking), `Haptics` (getar keluar/kembali ke rute), `TurnNavigator` (teks belokan), `RunCoach` (satu pintu untuk cue suara, pace per km, keluar rute, navigasi; tiap fitur mengikuti setting-nya). Dibuat dan dilepas oleh `RunTrackingService` |
| `res` | Font Inter dan JetBrains Mono (`res/font`), logo (`ic_logo_mark`, `layout/view_logo.xml`), ikon bottom bar terisi/bergaris (`nav_*.xml`), token di `colors.xml`, `dimens.xml`, `styles.xml`, `themes.xml` |

Hal penting:

- `RunSnapshot` **tidak** memakai `android.location.Location`. Isinya: `distanceM`, `durationS`, `currentPaceSecPerKm`, `avgPaceSecPerKm`, `steps`, `cadenceSpm`, `elevGainM`, `paused`, `autoPaused`, `offRoute`, `gpsReady`, `hasLocation`, `lat`, `lon`, `accuracyM`. Dengan begitu `RunSession` di `domain` bisa membuatnya tanpa class Android.
- **Memilih rute untuk lari** (Task 10 Pilih Rute, Task 14 tombol Mulai Lari): panggil `RunSessionStore.get().setPlan(RunPlan.forRoute(route, targetDistM, targetTimeS))`, lalu `Navigator.selectTab(R.id.tab_record)` (dan `back()` dulu kalau dari layar tambahan). Layar Record langsung menampilkan rute dan kartu "RUTE TERPILIH". Rute yang belum ada di database (`route.id == 0`) disimpan otomatis sebagai `GENERATED` saat Start. `setPlan` diabaikan selama lari.
- **Setelah lari selesai:** service mengisi `RunSessionStore.finished()` dengan id run, lalu `RecordFragment` memanggil `Navigator.openSummary(runId, true)`.
- `RunSession` memotong waktu diam sebelum auto-pause terpicu (pause dihitung sejak mulai diam), dan lanjut otomatis setelah 3 detik bergerak. Pause manual tidak lanjut sendiri. Proses dimatikan sistem saat lari: run tertinggal berstatus `RUNNING` dengan TrackPoint yang sudah tersimpan (pemulihan = Task 17).
- `RunRepository` selalu memakai userId dari `SessionStore`. Method-nya: `startRun(run, cb)`, `insertPoints(list)`, `finishRun(run, cb)`, `update`, `history()`, `runsBetween`, `getRun`, `getPoints`, `allFinished`, `findUnfinished`, `deleteRun`.
- `RecordSettings` sudah punya semua setting di bagian 9 plan. Default sesuai plan. Dibaca dan disimpan lewat `SettingsRepository` (SharedPreferences `settings_<userId>`).
- Manifest sudah punya izin `ACCESS_FINE_LOCATION`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `POST_NOTIFICATIONS`, `ACTIVITY_RECOGNITION`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `WAKE_LOCK`, dan `<service>` `RunTrackingService` (`foregroundServiceType="location"`).
- Style tambahan dari Task 9: `Widget.PlayOn.RoundButton` (tombol ikon bulat 56dp), `.StatusChip` (chip putih di atas peta), `.SettingRow` (baris setting dengan switch), `.SegmentButton` (pilihan bersegmen di `MaterialButtonToggleGroup`).
- Style siap pakai:
  - tombol dan field: `Widget.PlayOn.Button`, `.Button.Secondary`, `.Button.Text`, `.MapButton` (tombol peta kotak membulat putih), `.IconButton` (tombol ikon datar), `.TextField`;
  - chip: `Widget.PlayOn.ValueChip` (angka monospace putih di atas navy, misalnya "7,0 km") dan `Widget.PlayOn.Tag` (tag kecil berwarna, misalnya "RUTE TERPILIH"; warnanya bisa diganti lewat `backgroundTint` dan `textColor`);
  - teks: `TextAppearance.PlayOn.Display/Headline/Title/Subtitle/Body/BodyLarge/Caption/Overline/Number/Mono/Wordmark`. `Number` memakai digit lebar tetap, `Overline` untuk label kapital kecil seperti "MINGGU INI", `Mono` untuk chip angka.
- **Font:** jangan set `android:fontFamily` di tema atau style view. Itu menimpa font dari `textAppearance` (judul jadi tidak bold). Pakai `textAppearance` saja.
- **Peta (`MapController`)**, dipakai lagi di Task 9 (Record), 11 (Summary), dan 14 (Maps):
  - Dibuat di `onViewCreated`: `new MapController(context, mapView, attributionTextView, type, savedInstanceState)`. Layout memakai `org.maplibre.android.maps.MapView` dan satu `TextView` atribusi.
  - Fragment wajib meneruskan siklus hidup: `onStart`/`onResume` saat tab terlihat, `onPause`/`onStop` saat disembunyikan, `onDestroy` di `onDestroyView`, plus `onSaveInstanceState` dan `onLowMemory`. Contohnya di `MapsFragment.setActive`.
  - API: `setType`, `setUserLocation(Location)`, `setHeading(Float)` (null menyembunyikan kerucut), `setRoute(List<GeoPoint>)` (garis glow + garis terang), `setTrack(List<GeoPoint>)` (jejak navy), `moveTo(point, zoom, animate)` (zoom ≤ 0 berarti zoom tetap), `showAll(points, paddingPx, animate)` (atau padding per sisi: `showAll(points, left, top, right, bottom, animate)`), `getUserPosition`, `getZoom`, `setOnUserMoveListener` (untuk mematikan mode ikuti), `setOnLoadFailedListener`, `retryIfFailed`.
  - Semua method boleh dipanggil sebelum peta siap, dan rute/jejak tetap ada setelah jenis peta diganti.
  - Zoom ikuti: `MapController.FOLLOW_ZOOM` (16). Peta tidak bisa diputar atau dimiringkan.

## 4. Lingkungan dan verifikasi

- Windows dengan **Git Bash**. `python` tidak ada, tapi `py` (Python 3.14) ada; modul `sqlite3`-nya bisa dipakai untuk mengisi data uji di database hasil `exec-out`. Jangan pakai `adb shell cat` untuk file biner (byte-nya rusak), selalu `adb exec-out`.
- Build dan test: `./gradlew test assembleDebug` dari root repo. Hasil test ada di `app/build/test-results/testDebugUnitTest/*.xml`. Perintah `-q` tidak mencetak apa pun kalau sukses, jadi cek file XML-nya.
- Test Room di emulator: `./gradlew connectedDebugAndroidTest`.
- Emulator: `"$LOCALAPPDATA/Android/Sdk/emulator/emulator" -avd Pixel_10 -no-snapshot-save -no-boot-anim -no-audio` (jalankan di background). adb ada di `"$LOCALAPPDATA/Android/Sdk/platform-tools/adb"`.
  - Di Git Bash, set `MSYS_NO_PATHCONV=1` sebelum `adb shell` dengan path `/sdcard/...`, supaya path tidak diubah jadi path Windows.
  - Lokasi palsu: `adb emu geo fix <lon> <lat>` (urutan **lon dulu**). Contoh ITS: `adb emu geo fix 112.7951 -7.2820`.
  - **Simulasi lari:** tanpa argumen kecepatan, emulator melaporkan kecepatan 0, sehingga RunSession menganggap diam dan langsung auto-pause. Kirim kecepatan dalam knot: `adb emu geo fix <lon> <lat> <alt> <satelit> <knot>`, misalnya `adb emu geo fix 112.7951 -7.2820 5 8 5.8` (≈ 3 m/s). Geser lintang 0,000027° per detik untuk 3 m/s.
  - Emulator mengulang fix terakhir tiap detik (posisi dan kecepatan sama). Untuk menguji auto-pause, kirim fix diam dengan kecepatan `0`.
  - Accelerometer emulator konstan, jadi selalu terbaca "diam".
  - Isi database: `adb exec-out run-as com.example.playon cat databases/playon.db > playon.db` (juga `-wal` dan `-shm`), lalu buka dengan `"$LOCALAPPDATA/Android/Sdk/platform-tools/sqlite3.exe"`. Emulator tidak punya `sqlite3`.
  - Untuk mencari tombol: `adb shell uiautomator dump /sdcard/ui.xml` lalu `adb exec-out cat /sdcard/ui.xml`. Selama lari, peta terus bergerak sehingga dump gagal ("could not get idle state") dan file lama yang terbaca; pakai screenshot dan koordinat. Screenshot: `adb exec-out screencap -p > file.png`.
  - Emulator tidak punya Step Counter dan barometer. Fitur itu harus diuji di HP asli.
  - Kompas emulator selalu menghadap utara, jadi kerucut arah yang berputar hanya bisa dicek di HP asli.
  - MapLibre jalan di emulator Pixel_10 dengan renderer bawaan. Peta butuh internet saat pertama dimuat.
  - `adb shell input keyevent 66` (Enter) membuat app keluar dari mode sentuh, sehingga penanda fokus tampil di screenshot. Untuk screenshot yang bersih, ketuk layar sekali dulu.
  - Matikan emulator setelah selesai: `adb emu kill`.
- Render SVG desain ke PNG (Edge headless):
  `"/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" --headless=new --disable-gpu --hide-scrollbars --window-size=420,860 --screenshot="C:\path\out.png" "file:///d:/Tugas/Semester_5/Mobile/PlayOn/docs/design/referensi/05_Beranda.svg"`

## 5. Urutan yang disarankan

`Cek Ulang Peta dan Desain.md` **sudah selesai** (9 Desember): peta pindah ke MapLibre + OpenFreeMap, font, logo, dan bottom bar sudah diterapkan. Screenshot sebelum/sesudah ada di `docs/design/screenshots/cek-ulang/`.

Task 7 (sensor), 8 (tracking service), dan 9 (layar Record dan Setting Record, bagian P0) **sudah selesai** (9 Desember), dikerjakan langsung dari plan master tanpa brief terpisah.

Task 10, 11, dan 12 **sudah selesai** (9 Desember):

- **Task 10:** `data.ors` (Retrofit ORS: `OrsApi`, `OrsRequest`, `OrsResponse`, `OrsClient`), `RouteRepository.generateLoop` (satu request, konversi [lon, lat] hanya di `fromOrs`), `RouteResult` (jenis kegagalan: tanpa key, offline, 403, 429, 404), `ui.route.RoutePickerFragment` (form jarak wajib, waktu opsional, target pace langsung dihitung). `domain.NumberInput` menerima koma dan titik. `local.properties` punya baris `ORS_KEY=` dan `GEMINI_KEY=` yang diisi pemilik repo (jangan dibuka atau diubah oleh agent). **Alamat ORS sekarang `https://api.heigit.org/openrouteservice/`**: `api.openrouteservice.org` ditutup November 2026 dan menjawab HTTP 410; key lama tetap berlaku. Rute ORS sungguhan sudah diuji 9 Desember (rute loop, koreksi panjang, nama otomatis, instruksi bahasa Indonesia). Log debug: tag `RouteRepository` (tiap percobaan dan error HTTP) dan `Speaker` (kalimat yang dibacakan). Tanpa key, app menampilkan pesan dan lari bebas tetap bisa.
- **Task 11:** `ui.summary` (peta jejak + rute, jarak, waktu, pace, langkah, elevation gain, target pace, pace per km, hapus lari) dan `ui.activities` (daftar lari, kosong dengan ajakan mulai lari). `MapController.setGesturesEnabled(false)` untuk peta kecil di layar yang bisa di-scroll; MapView di kartu memakai `maplibre_renderTextureMode` supaya sudutnya terpotong. Judul lari dari jam mulai (`domain.DayPeriod`: Lari Pagi/Siang/Sore/Malam).
- **Task 12:** `ui.common.LineChartView` (grafik garis custom), `ui.common.WeekStatsViewModel` + `domain.PeriodStats` (minggu Senin–Minggu, per hari, total; juga `monthStart`/`daysInMonth` untuk grafik bulanan Task 13). Beranda: kartu navy "Minggu ini" + grafik jarak harian. Profil: statistik minggu ini (jarak, waktu, elevasi) dan tombol Activities.

Task 13, 14, 16, 17, dan 18 **sudah selesai** (9 Desember):

- **Task 13:** `domain.StreakCalculator` (hari lari = ≥ 1 km atau ≥ 10 menit; maksimal 2 hari istirahat; repair dalam 2 hari setelah padam, jatah per bulan), `data.StreakRepository` (repair dicek ulang di thread database), badge dan banner repair di Beranda, grafik bulan ini dan `StreakCalendarView` di Profil.
- **Task 14:** tab Maps (lihat tabel). `RouteRepository.recordedRoute` (jejak lari jadi rute `RECORDED`, tidak dobel untuk `pointsJson` yang sama), `save`/`unsave`, `Route.saved`. Tombol bookmark di Summary, daftar "RUTE TERSIMPAN" di Pilih Rute.
- **Task 16:** `domain.PolylineMatcher`, `OffRouteDetector` (keluar > 40 m selama 10 detik, kembali < 25 m, peringatan ulang tiap 30 detik), `KmAnnouncer`; paket `coach`; chip "Keluar rute" di Record; izin `VIBRATE`.
- **Task 17:** `setShowWhenLocked` selama lari aktif; `domain.RecoveredRun` + `ui.RunRecovery` (dialog Lanjutkan/Simpan/Buang untuk run `RUNNING`, dicek saat app dibuka dan setelah login; Lanjutkan memakai `RunTrackingService.recover`); `domain.RouteLengthCorrector` (ulang request ORS kalau panjang meleset > 15 %, maksimal 3 kali, ambil yang terdekat). `generateLoop` sekarang mengembalikan `data.RouteRequest` yang bisa dibatalkan.
- **Task 18:** ORS diminta `language: "id"` (fallback tanpa bahasa kalau HTTP 400), `RouteStep.name`, `domain.RouteNamer` (nama rute dari dua jalan terpanjang), `domain.TurnAnnouncer` (100 m dan 20 m sebelum belokan), switch "Navigasi suara" di Setting Record. Langkah rute tidak disimpan ke database, jadi navigasi suara hanya untuk rute ORS yang baru dibuat.

Task 15 **sudah selesai** (9 Desember):

- **Gemini:** `coach.gemini` (`GeminiApi`, `GeminiRequest`, `GeminiResponse`, `GeminiClient`: model `gemini-3.5-flash-lite`, timeout 10 detik, `thinkingLevel: minimal` dengan fallback tanpa itu kalau HTTP 400, jenis kegagalan NO_KEY/OFFLINE/QUOTA (429)/FAILED). Log tag `Gemini`. `coach.AiCoach` satu pintu untuk tiga pemakaian, selalu jatuh ke teks berbasis aturan kalau gagal.
- **Domain (dites):** `RunFacts` (fakta sebelum/sesudah lari), `CoachPrompts` (prompt Indonesia), `RuleBasedCoach` (cadangan), `AiQuery` (baca JSON Gemini; cadangan parser, "30 menit" → jarak dari pace), `RouteSuggester` (70% / 120% rata-rata 10 lari terakhir), `RunHistory`.
- **AI search:** Maps (`RouteBrowserViewModel.search`) dan search bar baru di Pilih Rute (mengisi form lalu membuat rute). Kalimat yang sudah berisi jarak tidak memanggil Gemini.
- **Saran sebelum lari:** kartu "SARAN" di Record setelah rute dipilih, bisa ditutup; di-cache per target jarak + waktu, jadi "Rute lain" tidak memanggil Gemini lagi.
- **Evaluasi sesi:** kartu di Summary. Jawaban Gemini disimpan ke `runs.aiSummary`; teks cadangan tidak disimpan, jadi dicoba lagi saat Summary dibuka online.
- **Saran rute (tanpa Gemini):** `data.SuggestionRepository` (satu instance; favorit dari `RunDao.favoriteRoute`, loop ORS di-cache per hari di `suggest_<userId>` selama posisi bergeser < 500 m), `ui.common.SuggestionRows` + `RouteThumbView`. Beranda: ketuk kartu → tab Maps lewat `ui.maps.MapsRequest`. Pilih Rute: tombol "Pilih".

Berikutnya: update UI ke Ref2 (mulai dari Record).

**Pengingat untuk pemilik repo (belum dikerjakan):** tambahkan petunjuk di README untuk anggota kelompok yang clone repo. `local.properties` tidak ikut ter-push, jadi mereka harus menambah sendiri `ORS_KEY=` (daftar di openrouteservice.org, dipakai lewat `api.heigit.org`) dan `GEMINI_KEY=` (Google AI Studio) dengan key masing-masing, lalu Sync Gradle. Acuan tata letak terbaru: `docs/design/referensi/Ref2.svg` (mockup 12 layar milik pemilik repo).

Kalau brief-nya belum ada, kerjakan langsung dari plan master dan file ini.

Setiap brief bisa dikerjakan di chat baru. Di akhir setiap task, laporkan: yang selesai, hasil test, yang diuji di emulator, keputusan teknis kecil yang diambil, dan yang perlu dicek di HP asli.
