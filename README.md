# PlayOn

**PlayOn: Aplikasi Perencana Rute Lari Otomatis Berbasis Target Jarak dan Waktu dengan Integrasi GPS, OpenStreetMap, dan AI Coach**

Aplikasi lari Android yang terinspirasi Strava, dibuat sebagai Final Project.

## Kelompok 5

| Nama | NRP |
| --- | --- |
| Ivan Syarifuddin | 5027241045 |
| Ananda Fitri Wibowo | 5027241057 |
| Hafiz Ramadhan | 5027241096 |

PlayOn merekam lari dengan GPS dan sensor HP, membuat rute loop otomatis sesuai target jarak, dan memberi saran serta evaluasi lari dengan bantuan AI. Semua data disimpan lokal di HP dan dipisahkan per akun.

## Fitur

- **Akun lokal:** daftar dan masuk dengan username dan password (di-hash PBKDF2), foto profil opsional, mode tamu untuk melihat-lihat.
- **Record:** merekam lari bebas atau mengikuti rute, dengan waktu, pace, jarak, langkah, dan elevation gain. Tetap merekam saat layar mati (foreground service), auto-pause, dan bisa dikontrol dari notifikasi.
- **Rute loop otomatis:** dibuat OpenRouteService sesuai target jarak (target waktu opsional), plus rute tersimpan dan riwayat.
- **Saran rute:** rute favorit, "Jaga streak" (sekitar 70% jarak rata-rata), dan "Naik level" (sekitar 120%).
- **AI (Gemini):** pencarian rute dengan kalimat bebas, saran sebelum lari, dan evaluasi setelah lari. Kalau offline atau kuota habis, app memakai teks berbasis aturan.
- **Panduan suara dan getar:** audio cue, pace per km, peringatan keluar rute, dan navigasi belokan.
- **Statistik:** grafik mingguan dan bulanan, streak yang ramah rest day, kalender streak, dan daftar Activities.

### Sensor yang dipakai

| Sensor | Wajib | Kegunaan |
| --- | --- | --- |
| GPS (Fused Location) | Ya | Posisi, jarak, pace, jejak lari |
| Accelerometer | Ya | Deteksi diam untuk auto-pause |
| Magnetometer | Ya | Arah hadap pengguna di peta (kompas) |
| Step Counter | Tidak | Langkah dan cadence |
| Barometer | Tidak | Elevation gain (cadangan: altitude GPS) |

## Teknologi

- Java 11, minSdk 26, satu Activity dengan Fragment (MVVM)
- MapLibre dengan tile OpenFreeMap (standar) dan Esri World Imagery (satelit)
- Room, Retrofit + Gson, Fused Location, SensorManager, TextToSpeech
- OpenRouteService (rute) dan Gemini `gemini-3.5-flash-lite` (AI)

## Cara menjalankan

### 1. Yang dibutuhkan

- Android Studio versi terbaru (proyek memakai Android Gradle Plugin 9.3 dan Gradle 9.5)
- HP Android 8.0 ke atas, atau emulator

### 2. Clone dan buka proyek

```bash
git clone <url-repo>
```

Buka folder `PlayOn` di Android Studio, lalu tunggu Gradle Sync selesai.

### 3. Isi API key di `local.properties`

`local.properties` tidak ikut di-push karena berisi API key. Setiap anggota memakai key miliknya sendiri. Buka file `local.properties` di root proyek (dibuat otomatis oleh Android Studio), lalu tambahkan dua baris ini di bawahnya:

```properties
ORS_KEY=key_openrouteservice_kamu
GEMINI_KEY=key_gemini_kamu
```

- **ORS_KEY:** daftar gratis di [openrouteservice.org](https://openrouteservice.org/dev/#/signup), lalu buat token di dashboard. App memanggil alamat `api.heigit.org`, dan key dari dashboard yang sama tetap berlaku.
- **GEMINI_KEY:** buat di [Google AI Studio](https://aistudio.google.com/apikey).

Setelah itu klik **Sync Project with Gradle Files**. Key dibaca Gradle lewat `BuildConfig`, jadi tidak perlu ditulis di kode.

App tetap bisa dipakai tanpa key: merekam lari bebas tetap jalan, tapi pembuatan rute dan AI menampilkan pesan, dan AI memakai teks cadangan.

### 4. Jalankan

Pilih HP atau emulator, lalu klik **Run**. Peta butuh internet saat pertama kali dibuka.

### Test

```bash
./gradlew test                        # unit test logika (package domain)
./gradlew connectedDebugAndroidTest   # test database Room, butuh emulator atau HP
```

## Struktur kode

Semua kode ada di `app/src/main/java/com/example/playon/`:

| Package | Isi |
| --- | --- |
| `ui` | Fragment dan ViewModel per layar (`home`, `maps`, `record`, `route`, `summary`, `profile`, dst.) |
| `data` | Repository: akun, lokasi, rute, lari, setting, saran rute, ORS |
| `domain` | Logika murni tanpa class Android (perhitungan, filter GPS, streak, validasi), semuanya dites |
| `model` | Kontrak data bersama |
| `sensor` | Akses SensorManager |
| `service` | Foreground service untuk merekam lari |
| `db` | Room: entity, DAO, database |
| `coach` | Gemini, coach berbasis aturan, suara, dan getar |

Rencana lengkap ada di [`docs/PlayOn Plan Master.md`](docs/PlayOn%20Plan%20Master.md).

## Keterbatasan

- API key tersimpan di dalam APK dan bisa diekstrak.
- Akun hanya lokal: tidak bisa login di HP lain, dan tidak ada fitur lupa password.
- Data hanya ada di HP: uninstall berarti data hilang.
- Tile peta dan API memakai layanan gratis pihak ketiga yang bisa berubah atau dibatasi kuotanya.
