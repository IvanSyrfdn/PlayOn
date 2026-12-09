# PlayOn: Plan Master

Dec 9, 2026 · Draf 3

Plan ini menggantikan "PlayOn Rencana Implementasi (Revisi)". Isinya disusun dari keputusan briefing (lihat "PlayOn Catatan Keputusan"). Bagian yang masih terbuka ditandai **[TERBUKA]**; saat ini tidak ada.

Draf 3: peta pindah ke MapLibre + OpenFreeMap, acuan desain Opsi 7, dan keputusan 9 Desember (Record layar penuh, mode tamu tidak diingat, tombol Mulai Lari di Maps). Bagian yang berubah: 1, 3, 6, 15, dan 19.

## 1. Ringkasan

PlayOn adalah aplikasi lari Android yang terinspirasi Strava. Pengguna bisa:

- merekam lari bebas, atau lari mengikuti rute loop yang dibuat otomatis sesuai target jarak (target waktu opsional);
- melihat statistik, streak lari yang ramah rest day, dan riwayat lari;
- dipandu suara dan getar selama lari.

Semua data disimpan lokal di HP dan dipisahkan per akun lokal.

- **Platform:** Java 11, minSdk 26, satu modul `app`, satu Activity dengan beberapa Fragment (MVVM).
- **Library utama:**
  - MapLibre (peta), Fused Location (GPS), SensorManager (sensor), Room (database), Retrofit + Gson (API);
  - TextToSpeech (suara).
- **Layanan luar:** OpenRouteService (ORS) untuk rute, Gemini untuk AI, OpenFreeMap dan Esri untuk tile peta. ORS dan Gemini opsional saat offline. App tetap bisa merekam lari tanpa internet.
- **Ketentuan FP:** 3 sensor wajib terpenuhi oleh **GPS, Accelerometer, dan Magnetometer**. Step Counter dan Barometer menjadi bonus kalau HP punya.

## 2. Realita waktu

Aplikasi harus jadi **Kamis, 10 Desember**. Skop di plan ini lebih besar dari yang bisa selesai dalam satu hari, jadi setiap fitur diberi prioritas:

| Prioritas | Arti | Target |
| --- | --- | --- |
| **P0** | Inti yang wajib jalan: login, record, peta, 3 sensor, simpan data, rute, ringkasan | Wajib selesai |
| **P1** | Yang membuatnya terasa seperti Strava: statistik, streak, rute tersimpan, AI, suara | Sebanyak mungkin |
| **P2** | Pemanis: navigasi belokan per belokan, nama rute otomatis | Kalau ada sisa waktu |

Aturan main:
- Fitur P1 tidak dikerjakan sebelum alur P0 jalan dari ujung ke ujung.
- Lebih baik P0 mulus dan P1 sedikit, daripada semuanya setengah jadi.

## 3. Struktur layar

### Navigasi

- **Bottom bar:** Beranda, Maps, Record, Profil. Tab aktif ditandai garis magenta di atas ikon, dan ikonnya terisi.
- **Record layar penuh:** bottom bar hilang begitu tab Record dibuka, bukan hanya saat lari. Tombol X kembali ke tab sebelumnya.
- Layar tambahan: Persetujuan (pertama kali buka), Login/Daftar, Setting Record, Pilih Rute, Summary, Activities. Mengetuk satu lari di Activities membuka Summary-nya, jadi tidak ada layar detail terpisah.

### Mode tamu

Pengguna bisa melewati login dengan "Lanjut tanpa akun", tapi hanya bisa melihat-lihat. Mode tamu tidak diingat: setiap app dibuka tanpa sesi login, halaman Login tampil lagi.

| Layar | Tamu | Login |
| --- | --- | --- |
| Beranda | Tampil kosong dengan ajakan masuk | Lengkap |
| Maps | Peta dan posisi saja. Search, History, dan Saved memunculkan popup login | Lengkap |
| Record | Popup login | Lengkap |
| Profil | Dialihkan ke halaman Login | Lengkap |

### Isi tiap layar

| Layar | Isi | Prioritas |
| --- | --- | --- |
| **Persetujuan** | Muncul sekali saat pertama buka: penjelasan singkat data apa yang dipakai (lokasi, sensor, aktivitas fisik) dan checkbox "Saya setuju". Setelah itu dialog izin bawaan Android tampil | P0 |
| **Login / Daftar** | Masuk dengan username dan password, daftar akun baru, atau "Lanjut tanpa akun" | P0 |
| **Beranda** | Top bar (logo di kiri, foto profil di kanan). Kartu navy "Minggu ini" berisi total jarak dan jumlah sesi, lalu grafik garis jarak per hari Senin sampai Minggu (P0). Di kartu yang sama: ikon api, angka streak, dan pengingat "Lari sebelum ..." (P1). Kartu saran rute (P1) | P0/P1 |
| **Maps** | Peta penuh. Tombol jenis peta (standar/satelit) dan tombol lokasi saya (P0). Search bar untuk cari riwayat dan AI search, tombol History dan Saved, rute yang dipilih tampil menyala (P1). Kartu rute terpilih (jarak, estimasi waktu, target pace) dengan tombol **Mulai Lari** dan **Simpan** (P1). Mulai Lari membuka tab Record dengan rute itu sudah terpilih; lari tetap dimulai dengan tombol Start di Record | P0/P1 |
| **Record, sebelum lari** | Tombol X (kembali ke tab sebelumnya). Peta, tombol jenis peta dan lokasi saya. Panel waktu, pace rata-rata, dan jarak (mulai dari 0). Tombol Setting, Start, Add Route (P0). Setelah rute dipilih: kartu kecil saran AI sebelum lari yang bisa ditutup (P1) | P0/P1 |
| **Record, saat lari** | Panel angka berjalan. Tombol Start berganti jadi Pause dan Selesai. Garis rute (kalau ada) dan jejak lari | P0 |
| **Pilih Rute** (dari Add Route) | Form target jarak (wajib) dan waktu (opsional) (P0). AI search, saran, dan rute tersimpan dalam bentuk list tanpa peta (P1) | P0/P1 |
| **Setting Record** | Lihat bagian 9 | P0/P1 |
| **Summary** | Peta jejak, jarak, waktu, pace, langkah, elevation gain, tabel pace per km (P0). Ringkasan AI dan tombol simpan rute (P1) | P0/P1 |
| **Profil** | Statistik minggu ini (jarak, waktu, elevation gain) dan tombol Activities (P0). Grafik bulanan dan kalender streak (P1) | P0/P1 |
| **Activities** | Daftar lari terbaru. Ketuk untuk membuka Summary-nya | P0 |

Search bar selalu menampilkan contoh input, misalnya *"Coba: 5 km dalam 30 menit"*, supaya pengguna tahu apa yang bisa diketik.

## 4. Arsitektur

- **MVVM:** Fragment menampilkan data, ViewModel menyimpan state layar, Repository mengurus sumber data.
  - Fragment tidak pernah memanggil ORS, Gemini, sensor, atau Room secara langsung.
- **Tracking lari** berjalan di **Foreground Service** (`RunTrackingService`), jadi tetap hidup saat layar mati.
  - Service menggabungkan GPS dan sensor ke `RunSession` (logika murni).
  - Kondisi terbaru dikirim lewat `RunSessionStore` (singleton berisi LiveData).
  - TrackPoint ditulis ke Room secara berkala.
- **Logika murni** (perhitungan, filter, aturan streak, validasi) ada di package `domain`, tanpa class Android, dan dites dengan `./gradlew test`.

| Package | Isi |
| --- | --- |
| `ui` | Fragment dan ViewModel, dikelompokkan per layar (`ui.home`, `ui.maps`, `ui.record`, dst.) |
| `data` | Repository: Auth, Location, Route, Run, Settings |
| `domain` | Logika murni |
| `model` | Kontrak data bersama |
| `sensor` | Akses SensorManager |
| `service` | Foreground Service dan notifikasi |
| `db` | Room: entity, DAO, AppDatabase |
| `coach` | Gemini, coach berbasis aturan, TextToSpeech, getar |

## 5. Login dan akun

- Akun dibuat dan disimpan **lokal** di HP. Tidak ada login Google dan tidak ada server.
- **Daftar:** nama tampilan, username (unik di HP itu), password minimal 6 karakter, dan foto profil opsional dari galeri. Kalau tidak ada foto, avatar berupa inisial nama.
- **Password** tidak disimpan apa adanya. Yang disimpan adalah hash PBKDF2 dengan salt acak per akun.
- **Sesi:** user yang sedang login disimpan di SharedPreferences, jadi tidak perlu login ulang setiap buka app.
- **Logout** hanya menghapus sesi. Data lari tetap di HP dan muncul lagi saat akun yang sama login.
- Setiap query database selalu difilter dengan `userId` yang sedang login.
- Semua akses lewat interface `AuthRepository`, supaya login Google bisa ditambahkan nanti tanpa mengubah layar lain.

## 6. Peta

- **Library:** MapLibre Native Android (`org.maplibre.gl:android-sdk`). `MapLibre.getInstance` dipanggil di `MainActivity` sebelum layout berisi peta dibuat.
- **Tile** (gratis, tanpa API key dan tanpa registrasi):
  - Standar: **OpenFreeMap** style Liberty. Tile vektor, jadi tetap tajam di zoom berapa pun (dibatasi zoom 20). Menampilkan bangunan, ikon tempat, dan nama gedung.
  - Satelit: **Esri World Imagery**, dipasang sebagai sumber raster (sampai zoom 19).
  - Atribusi wajib tampil di pojok peta: "© OpenFreeMap © OpenMapTiles © OpenStreetMap contributors" untuk standar, "© Esri, Maxar, Earthstar Geographics" untuk satelit. Logo dan tombol atribusi bawaan MapLibre dimatikan, diganti teks sendiri yang selalu terlihat.
- **Satu pintu:** semua layar (Maps, Record, Summary) memakai `ui/map/MapController`: jenis peta, avatar, rute, jejak, kamera, dan siklus hidup MapView. Fragment tidak memanggil API MapLibre langsung.
- **Koordinat:** `model.GeoPoint` (lat, lon) milik app, bukan class library peta, supaya `model` dan `domain` bisa dites tanpa Android.
- **Avatar pengguna:** titik navy bercincin putih, lingkaran akurasi, dan kerucut arah hadap. Memakai LocationComponent MapLibre, tapi arah hadapnya diisi dari `CompassLiveData` milik app lewat `CompassEngine` sendiri, bukan dari kompas bawaan MapLibre. Kerucut disembunyikan kalau HP tidak punya magnetometer.
- **Peta selalu menghadap utara.** Putar dan miringkan peta dimatikan; arah hadap cukup ditunjukkan kerucut avatar.
- **Rute menyala:** dua garis bertumpuk, yaitu garis lebar transparan sebagai "glow" dan garis tipis terang di atasnya. **Jejak lari** berupa garis navy di atas rute. Keduanya di bawah label jalan dan avatar, dan tetap ada setelah jenis peta diganti.
- **Tombol lokasi saya:** kamera kembali ke posisi pengguna dan mode ikuti aktif lagi. Menggeser peta dengan jari mematikan mode ikuti.
- **Tanpa internet:** style yang pernah dimuat diambil dari cache MapLibre. Kalau gagal total, tampil pesan "Peta gagal dimuat" dan peta dicoba lagi saat tab dibuka kembali.

## 7. Sensor

| Sensor | Wajib | Dipakai untuk | Kalau tidak ada |
| --- | --- | --- | --- |
| GPS (Fused Location) | Ya | Posisi, jarak, pace, jejak | App tidak bisa merekam. Tampilkan pesan |
| Accelerometer | Ya | Deteksi diam untuk auto-pause | Auto-pause hanya dari kecepatan GPS |
| Magnetometer | Ya | Arah hadap avatar di peta | Kerucut arah disembunyikan |
| Step Counter | Tidak | Langkah dan cadence | Toggle di Setting disembunyikan |
| Barometer | Tidak | Elevation gain | Pakai altitude GPS |

- **Kompas:** `TYPE_MAGNETIC_FIELD` digabung `TYPE_ACCELEROMETER` lewat `SensorManager.getRotationMatrix`, lalu dihaluskan. Sengaja tidak memakai Rotation Vector, supaya pemakaian magnetometer jelas terlihat untuk penilaian FP.
- **Elevation gain:**
  - Ketinggian dihaluskan dulu.
  - Kenaikan baru dihitung kalau melewati ambang 2 m (barometer) atau 5 m (GPS), supaya getaran angka tidak ikut terjumlah.
- Getar (vibrator) dipakai untuk haptic feedback, tapi **bukan sensor**.

## 8. Tracking dan filter GPS

- Lokasi diambil dengan akurasi tinggi, interval 1 detik, hanya dari service selama lari.
- **Siap start:** tombol Start aktif setelah akurasi ≤ 20 m. Setelah 30 detik tanpa sinyal bagus, Start boleh ditekan dengan peringatan.
- **Filter titik:**
  - buang titik dengan akurasi > 25 m;
  - buang titik yang menghasilkan kecepatan > 12 m/s dari titik sebelumnya;
  - saat diam, abaikan perpindahan < 3 m.
- **Jejak** di peta dihaluskan untuk tampilan saja. Jarak tetap dihitung dari titik yang lolos filter. Tidak memakai snap-to-road.
- **Auto-pause:**
  - Pause kalau accelerometer diam **dan** kecepatan GPS < 0,5 m/s selama ambang waktu (pilihan 5, 10, atau 30 detik; default 10).
  - Lanjut otomatis setelah bergerak lagi selama 3 detik.
- **Pengingat:** setelah 2 menit dalam keadaan pause, muncul notifikasi "Masih lari? Selesaikan sesi?". Sesi tidak diakhiri otomatis.
- **Segmen:** setiap kali pause, nomor segmen TrackPoint bertambah. Pace per km dihitung tanpa celah antar-segmen, jadi waktu berhenti tidak ikut terhitung.
- **Simpan:** TrackPoint ditulis ke Room tiap 10 titik atau 30 detik.
- **Pemulihan:** kalau app mati saat lari, sesi berstatus `RUNNING` ditawarkan untuk dilanjutkan atau diselesaikan saat app dibuka lagi (P1).
- **Lock screen:**
  - Notifikasi service menampilkan waktu, jarak, dan pace, dengan tombol Pause dan Selesai (P0).
  - Selama lari, layar Record tampil di atas lock screen saat layar dinyalakan (`setShowWhenLocked`) (P1).
- **Layar tetap menyala:** `FLAG_KEEP_SCREEN_ON` sesuai toggle di Setting.
- **Izin:**
  - Lokasi (presisi).
  - Notifikasi (Android 13 ke atas).
  - Aktivitas fisik (Android 10 ke atas, hanya kalau langkah diaktifkan).
  - Pengecualian optimasi baterai, diminta dengan penjelasan. Ini penting untuk HP Xiaomi, Oppo, dan Vivo.
  - Semua izin diminta setelah layar Persetujuan, masing-masing dengan penjelasan singkat.
  - Yang diminta adalah lokasi "saat aplikasi digunakan". Izin "sepanjang waktu" tidak diperlukan, karena service dimulai saat app terbuka.

## 9. Setting Record

Setting disimpan per akun.

| Setting | Default | Prioritas |
| --- | --- | --- |
| Layar tetap menyala | Mati | P0 |
| Auto-pause | Nyala, 10 detik | P0 |
| Hitung langkah (hanya kalau HP punya Step Counter) | Nyala | P0 |
| Audio cue start, pause, dan selesai | Nyala | P1 |
| Coach suara (pace per km; peringatan pace melenceng hanya kalau ada target waktu) | Nyala | P1 |
| Peringatan keluar rute (suara dan getar) | Nyala | P1 |
| Navigasi suara belokan per belokan | Mati | P2 |

## 10. Rute dan AI

- **Membuat rute:**
  - ORS `POST /v2/directions/foot-walking/geojson` dengan opsi `round_trip` (`length`, `points`, `seed`).
  - Koordinat ORS berurutan [lon, lat]. Konversi ke `GeoPoint` (lat, lon) **hanya** dilakukan di `RouteRepository`.
- **Panjang rute:**
  - Kalau selisih dengan target > 15%, minta ulang dengan panjang yang dikoreksi, maksimal 3 kali (P1).
  - Untuk P0 cukup 1 kali request, lalu tampilkan jarak aslinya.
- **Rute lain:** request ulang dengan seed baru.
- **Kuota ORS:** 2.000 request per hari dan 40 per menit. Saran rute di Beranda di-cache per hari.
- **AI search (P1):**
  - Gemini mengubah kalimat pengguna menjadi JSON `{distanceM, timeS, preference}`. Rutenya tetap dibuat ORS.
  - Kalau offline atau Gemini gagal, parser sederhana menangkap pola "X km" dan "Y menit".
  - Permintaan yang tidak dipahami dijawab dengan contoh input.
- **Saran rute (P1):** tiga kartu.
  - *Rute favorit:* paling sering dipakai.
  - *Jaga streak:* sekitar 70% dari rata-rata jarak, minimal 1,5 km.
  - *Naik level:* sekitar 120% dari rata-rata jarak.
- **Gemini (P1):**
  - Dipakai di 3 tempat:
    - AI search di search bar (tab Maps dan Pilih Rute);
    - saran sebelum lari, sebagai kartu kecil di layar Record setelah rute dipilih;
    - ringkasan setelah lari di Summary.
  - Coach selama lari, saran rute di Beranda, streak, dan statistik **tidak** memakai Gemini.
  - Prompt berbahasa Indonesia, jawaban maksimal 3 kalimat, timeout 10 detik.
  - Kalau gagal, pakai teks berbasis aturan.
  - Model: **Gemini 3.5 Flash-Lite** (`gemini-3.5-flash-lite`), disimpan sebagai konstanta `GeminiClient.MODEL`.
  - Kuota gratis kecil, jadi panggilan dihemat: AI search hanya memanggil Gemini kalau parser sederhana tidak menemukan jarak, saran sebelum lari di-cache per target, dan evaluasi lari di bawah 1 km memakai aturan saja.
- **Keluar rute (P1):**
  - Peringatan kalau jarak ke garis rute > 40 m selama 10 detik.
  - Dianggap kembali ke rute kalau < 25 m.
  - Peringatan diulang paling cepat tiap 30 detik.
- **Navigasi suara (P2):**
  - Memakai instruksi belokan dari ORS (parameter bahasa `id`, perlu dicek).
  - Dibacakan TextToSpeech 100 m dan 20 m sebelum belokan.

## 11. Aturan bisnis

### Validasi target

Jarak wajib diisi. Target waktu opsional: `timeS = 0` berarti tanpa target waktu, dan aturan pace di bawah hanya berlaku kalau waktu diisi.

| Aturan | Hasil |
| --- | --- |
| Jarak < 0,5 km atau > 42,2 km | Ditolak |
| Waktu < 0 | Ditolak |
| Waktu = 0 | Diterima tanpa target pace |
| Pace lebih cepat dari batas rekor dunia: 2:30 (≤ 5 km), 2:35 (≤ 10 km), 2:40 (≤ 21,1 km), 2:50 per km (di atas itu) | Ditolak |
| Pace lebih cepat dari 3:30 per km | Diterima, dengan peringatan "setara atlet elite" |
| Pace lebih lambat dari 15:00 per km | Ditolak |

### Lari minimal disimpan

Lari disimpan hanya kalau ≥ 250 m **dan** ≥ 5 menit. Di bawah itu pengguna hanya bisa melanjutkan atau membuang lari. Lari yang tersimpan tapi belum memenuhi syarat hari lari streak diberi catatan di Summary.

### Streak (P1)

Streak dibuat ramah rest day: orang tidak harus lari setiap hari, cukup tidak absen terlalu lama.

- **Hari lari:** ada minimal satu lari ≥ 1 km atau ≥ 10 menit pada hari itu (zona waktu HP). Lari lebih dari sekali dalam sehari tetap dihitung 1 hari.
- **Angka streak:** jumlah hari lari selama streak masih hidup. Rest day tidak menambah angka dan tidak memutus streak.
  - Senin lari, Selasa lari: streak 2.
  - Senin lari, Selasa rest, Rabu lari: streak 2.
- **Putus:** streak putus kalau ada **3 hari berturut-turut tanpa lari** (rest day maksimal 2 hari berturut-turut). Lari berikutnya memulai streak dari 1.
- **Jatah pemulihan:** 1 kali per bulan, ditambah 1 setiap kali streak menyentuh kelipatan 10 hari lari di bulan itu. Jatah dihitung ulang setiap tanggal 1 dan tidak dibawa ke bulan berikutnya.
- **Cara memulihkan:**
  - Pengguna menekan "Nyalakan lagi" sendiri, paling lambat 2 hari setelah streak putus.
  - Hari ketiga tanpa lari (hari yang membuat streak putus) lalu dianggap "aman", seolah-olah ada lari, sehingga batas rest day dihitung dari hari itu.
  - Pemulihan **hanya menjaga** streak. Angka streak tidak bertambah.
- **Tampilan:**
  - Ikon api di Beranda disertai pengingat singkat, misalnya *"Lari sebelum Kamis"*.
  - Di kalender Profil, hari lari tampil menyala penuh, rest day yang masih aman tampil redup, dan hari yang dipulihkan diberi tanda khusus.

### Statistik

- Minggu = Senin sampai Minggu.
- Grafik Beranda: jarak per hari dalam minggu berjalan.
- Grafik Profil: jarak per hari dalam bulan berjalan.
- Grafik dan kalender dibuat dengan custom View, tanpa library chart, supaya gayanya bebas diatur.

## 12. Data

Satuan: jarak dalam meter, waktu dalam detik, pace dalam detik per km, waktu kejadian dalam epoch millis.

### Entity Room

| Tabel | Kolom penting |
| --- | --- |
| `users` | `id`, `username` (unik), `passwordHash`, `salt`, `name`, `photoUri`, `createdTs` |
| `runs` | `id`, `userId`, `routeId` (boleh null), `status` (RUNNING/FINISHED), `startTs`, `endTs`, `targetDistM` (0 kalau lari bebas), `targetTimeS` (0 kalau tanpa target waktu), `actualDistM`, `durationS`, `steps` (-1 kalau tidak ada), `elevGainM`, `aiSummary` |
| `track_points` | `id`, `runId`, `lat`, `lon`, `alt`, `ts`, `accuracy`, `segment` |
| `routes` | `id`, `userId`, `name`, `pointsJson`, `distanceM`, `source` (GENERATED/RECORDED), `saved`, `createdTs`, `lastUsedTs` |
| `streak_repairs` | `id`, `userId`, `repairedDate` (yyyy-MM-dd), `usedTs` |

- Menghapus satu run ikut menghapus TrackPoint-nya.
- Setting tidak disimpan di Room, tapi di SharedPreferences per user (`settings_<userId>`).

### Perubahan dari kode Task 2 yang sudah ada

| Class | Perubahan |
| --- | --- |
| `RunEntity` | Tambah `userId` (long), `routeId`, `status`, `elevGainM`. Hapus `plannedRouteJson` (pindah ke tabel `routes`) |
| `TrackPointEntity` | Tambah `segment` |
| `Route` | Tambah `id`, `name`. Tambah `steps` untuk navigasi (P2) |
| `RunSnapshot` | Tambah `elevGainM`, `offRoute`, `gpsReady` |
| `ValidationResult` | Tambah `warning` (pesan peringatan tanpa menolak) |
| `RunValidator` | Ikuti aturan validasi baru |
| `SplitCalculator` | Tidak menghitung celah antar-segmen |
| `GeoPoint` (baru) | Titik koordinat (lat, lon) milik app, menggantikan class GeoPoint osmdroid di `Route` dan `RouteJson` |

## 13. Tasks

| No | Task | Prioritas | Bergantung pada |
| --- | --- | --- | --- |
| 1 | Skeleton dan konfigurasi | P0 | Selesai |
| 2 | Revisi kontrak dan logika dasar (bagian 12) | P0 | 1 |
| 3 | Kerangka app: tema, bottom bar, navigasi Fragment, layar Persetujuan dan izin, mode tamu | P0 | 1 |
| 4 | Akun lokal: daftar, login, sesi, logout, foto profil | P0 | 3, 5 |
| 5 | Database: entity, DAO, Repository | P0 | 2 |
| 6 | Peta dasar: tile standar/satelit, lokasi saya, avatar dengan kompas | P0 | 3 |
| 7 | Sensor: accelerometer (diam), magnetometer, step counter, barometer | P0 | 2 |
| 8 | Tracking service: RunSession, filter GPS, auto-pause, notifikasi, simpan berkala | P0 | 5, 7 |
| 9 | Layar Record dan Setting Record (bagian P0) | P0 | 6, 8 |
| 10 | Rute ORS dan form target di Pilih Rute | P0 | 6 |
| 11 | Summary dan Activities | P0 | 5 |
| 12 | Beranda dan Profil (bagian P0: grafik minggu, statistik, Activities) | P0 | 5 |
| 13 | Streak, kalender, dan pemulihan streak | P1 | 12 |
| 14 | Tab Maps: History, Saved, rute menyala, cari riwayat | P1 | 10, 11 |
| 15 | AI: search, saran sebelum lari, ringkasan, saran rute di Beranda | P1 | 10 |
| 16 | Suara dan getar: audio cue, coach, keluar rute | P1 | 9 |
| 17 | Lock screen, pemulihan sesi, retry panjang rute | P1 | 8, 10 |
| 18 | Navigasi suara belokan per belokan, nama rute otomatis | P2 | 10, 16 |

**Test otomatis wajib** untuk semua class di `domain`:
- jarak (haversine);
- pace dan format;
- validasi;
- split per km dengan segmen;
- filter GPS dan auto-pause di RunSession;
- deteksi diam;
- elevation gain dengan ambang;
- streak: angka hari lari, putus setelah 3 hari tanpa lari, jatah pemulihan, dan efek pemulihan;
- jarak titik ke garis rute;
- parser "X km Y menit".

## 14. Hal yang wajib dicek

Dicek di setiap pull request dan saat uji di HP asli.

1. **GPS meleset:** titik jelek dibuang, jarak tidak bertambah saat diam.
2. **Sensor tidak ada:** tidak crash saat `getDefaultSensor` mengembalikan null. Fitur terkait disembunyikan.
3. **Tidak ada internet:** rute dan AI gagal dengan pesan yang jelas. Merekam lari tetap bisa.
4. **Izin ditolak atau dicabut:** diminta dengan penjelasan. Kalau izin lokasi dicabut saat lari, service berhenti rapi dan data yang sudah terekam tetap tersimpan.
5. **Input tidak masuk akal:** ditolak atau diberi peringatan sesuai bagian 11.
6. **Kuota API habis:** ORS 403/429 dan Gemini 429 tampil sebagai pesan, bukan crash.
7. **Koordinat tertukar:** konversi [lon, lat] hanya di `RouteRepository`.
8. **Data antar-akun:** akun B tidak pernah melihat data akun A.
9. **Layar mati 5 menit saat lari:** angka tetap bertambah.

## 15. Desain

Arah yang disepakati: clean, modern, simple, stylized, minim teks, tidak AI-centric.

### Acuan

- **Mockup:** `docs/design/referensi/Opsi 7 — Velocity Light (Refined UX × Line Chart).svg` (Beranda dan Maps). `05_Beranda.svg` dan `06_Maps.svg` isinya sama.
- Mockup **boleh disempurnakan** demi UX yang lebih baik; tidak harus diikuti persis. Layar yang tidak ada di mockup (Record, Summary, Profil, Activities, Login) diturunkan dari gaya yang sama.

### Pedoman

| Unsur | Isi |
| --- | --- |
| **Warna** | Brand magenta `#EE005A`, navy `#012641` (teks utama, kartu gelap), slate `#546D82` (teks sekunder), latar `#F3F6FA`, permukaan `#FFFFFF`, garis `#DCE4EE`, oranye streak `#E86A17`. Pembagian kasar: latar terang mendominasi, navy untuk teks dan satu kartu utama, magenta hanya untuk aksi utama dan penanda aktif |
| **Tipografi** | **Inter** untuk semua teks (judul bold, subjudul semibold, isi regular). **JetBrains Mono** untuk chip angka kecil di grafik dan peta (misalnya "7,0 km"). Keduanya berlisensi OFL dan dibundel di `res/font`. Angka statistik memakai digit lebar tetap (`tnum`) |
| **Logo** | Kotak magenta membulat dengan panah putih ke kanan, di samping tulisan "PlayOn" navy (`view_logo.xml`). Dipakai di Persetujuan, Login, dan Beranda. Ikon launcher memakai panah yang sama |
| **Bottom bar** | Item aktif: garis magenta di atas, ikon terisi, label magenta. Item nonaktif: ikon bergaris, label slate |
| **Komponen** | Kartu putih bersudut 12 sampai 20dp dengan garis tipis, tanpa bayangan berat. Tombol utama magenta berbentuk pil. Tombol peta kotak putih membulat; ikon lokasi saya berwarna magenta. Chip angka navy (`Widget.PlayOn.ValueChip`) dan tag kecil berwarna (`Widget.PlayOn.Tag`, misalnya "RUTE TERPILIH") |
| **Grafik** | Grafik garis dengan area lembut di bawahnya; hari ini atau nilai tertinggi diberi titik dan chip angka. Dibuat dengan custom View (bagian 11) |
| **Ikon** | Gaya Material, bergaris untuk keadaan biasa dan terisi untuk keadaan aktif |

### Token

Semua warna, ukuran teks, jarak, sudut, dan gaya ada di satu tempat: `colors.xml`, `dimens.xml`, `styles.xml`, dan `themes.xml`. Semua layar wajib memakai token ini, bukan angka atau warna langsung di layout. Komponen Material bawaan (dialog, field, tombol) ikut memakai Inter lewat peran teks di tema, dan permukaannya tetap putih tanpa tint brand.

## 16. Jadwal

| Waktu | Target |
| --- | --- |
| Rabu, 9 Des pagi | Plan master final. Task 2 direvisi. Task 3 dimulai |
| Rabu siang sampai malam | Task 4 sampai 12 dikerjakan paralel per jalur |
| Rabu malam | Integrasi P0, lalu uji alur penuh di HP asli: login, pilih rute, lari ≥ 1 km dengan layar mati, Summary, Activities |
| Kamis pagi | P1 sesuai sisa waktu |
| Kamis, sebelum pengumpulan | Batas fitur. Hanya perbaikan bug |

## 17. Pembagian tugas

| Anggota | Jalur | Task |
| --- | --- | --- |
| Anggota 1 | Peta dan rute | 6, 10, 14, 15 (AI search dan saran rute), 18 |
| Anggota 2 | Sensor dan tracking | 7, 8, 9, 16, 17 |
| Anggota 3 | Fondasi dan data | 2, 3, 4, 5, 11, 12, 13, 15 (ringkasan AI) |

- Untuk saat ini sebagian besar task dikerjakan oleh satu orang secara berurutan, jadi tabel di atas hanya acuan kalau nanti dibagi.
- Task 2 dan 3 di-merge paling awal, karena semua jalur bergantung padanya.
- Sampai bagian anggota lain siap, setiap anggota memakai data palsu dari class di `model`.

## 18. Workflow Git

- Branch utama repo adalah **`master`**. Semua perubahan masuk lewat pull request yang direview satu anggota lain.
- Satu branch per task, misalnya `task-8-tracking`.
- Sebelum PR: `./gradlew test` hijau dan cek bagian 14 yang terkait.
- `local.properties` (berisi `ORS_KEY` dan `GEMINI_KEY`) dan `.idea/` tidak di-commit.
- Class di `model` dan entity Room hanya diubah setelah dikabari di grup.

## 19. Keterbatasan yang dicatat di laporan

- API key tersimpan di dalam APK dan bisa diekstrak.
- Akun hanya lokal: tidak bisa login di HP lain, dan tidak ada fitur lupa password.
- Data hanya ada di HP: uninstall berarti data hilang.
- Saran rute hanya berbasis data pengguna sendiri, bukan rute populer dari banyak orang.
- Tile peta bergantung pada layanan gratis pihak ketiga (OpenFreeMap dan Esri) yang diberikan apa adanya, tanpa jaminan ketersediaan. Peta butuh internet saat pertama dibuka; setelah itu sebagian tersimpan di cache.
