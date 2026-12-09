# PlayOn: Catatan Keputusan Briefing

Log keputusan dari sesi briefing, sebagai bahan plan master. Urut sesuai waktu disepakati.

## Arah umum

- Tidak ada lagi plan khusus demo 10 Desember. Langsung disusun **plan master** utuh.
- PlayOn terinspirasi dari Strava: merekam lari dengan peta dan sensor HP.
- UI/UX yang dituju: clean, modern, simple, stylized, minim teks, tidak "AI-centric" atau slop. Desain teman (FigCraft) dijadikan referensi saja, bukan acuan final.

## Struktur aplikasi

- **Login** dengan akun Google, hanya untuk identitas (nama dan foto profil).
- **Bottom bar:** Beranda, Maps, Record, Profil.
- **Beranda:** top bar (logo app di kiri, foto profil di kanan); grafik aktivitas minggu berjalan (Senin sampai Minggu); ikon api streak; saran rute di sekitar.
- **Maps:** peta layar penuh; search bar untuk mencari riwayat rute sekaligus AI search; tombol History dan Saved; tombol jenis peta (standar/satelit) dan tombol kembali ke lokasi saya.
  - Rute dari History ditampilkan menyala seperti saat "get direction".
- **Record:** peta tanpa search bar; bottom bar aplikasi disembunyikan.
  - Sebelum lari: 3 tombol, yaitu Setting, Start, Add Route.
  - Setelah Start: diganti tombol Pause dan Selesai.
  - Di atas tombol: waktu, pace rata-rata, jarak.
  - Add Route membuka daftar rute (tanpa peta): AI search, saran, dan rute tersimpan.
  - Bisa lari dengan rute atau bebas (free run).
- **Setting Record:** audio cue (start, pause, stop, keluar rute + getar), coach suara (TTS) on/off, layar tetap menyala on/off, navigasi suara on/off, hitung langkah on/off (hanya muncul kalau HP punya Step Counter), auto-pause on/off beserta ambang waktunya.
- **Profil:** statistik lebih detail (jarak, waktu, elevation gain minggu ini); grafik bulanan; kalender streak bulanan (tanggal aktif menyala); tombol Activities yang membuka riwayat lari ala Strava.
- **Summary** muncul setelah lari selesai. Semua data tersimpan.
- Daftar rute dan AI search sengaja ada di dua tempat: Maps untuk menjelajah, Record untuk memilih rute sebelum lari.
- "History" di Maps dan "Activities" di Profil diambil dari data yang sama: setiap sesi lari menyimpan rutenya.

## Sensor dan perangkat

- **Sensor wajib:** GPS, Accelerometer, Magnetometer (kompas untuk arah hadap avatar di peta).
- **Sensor opsional:** Step Counter dan Barometer. Dipakai kalau ada di HP. Kalau tidak ada:
  - langkah disembunyikan;
  - ketinggian memakai altitude GPS.
- Getar dipakai untuk haptic feedback, tapi tidak dihitung sebagai sensor.

## Data dan latar belakang

- Semua data disimpan **lokal** di HP (Room). Tidak ada sinkronisasi ke server.
- Tracking tetap jalan saat layar mati (Foreground Service). Meminta izin terkait baterai atau latar belakang ke pengguna tidak masalah.
- Saat lari, lock screen menampilkan progres lari dengan tampilan ringkas (bukan peta layar penuh). Bentuk teknisnya belum diputuskan.

## Fitur

- **Suara:** TextToSpeech bawaan Android, untuk audio cue, coach, dan navigasi.
- **Peta:** tile gratis tanpa API key yang merepotkan. Sebelumnya pernah memakai OpenTopo.
- **Saran rute:** dari riwayat pengguna dan rute baru buatan ORS di sekitar lokasi, dengan label manfaat.
- **AI search:** Gemini mengubah kalimat pengguna menjadi parameter, lalu ORS membuat rutenya. Search bar diberi contoh input supaya pengguna tahu apa yang bisa diketik.
- **Elevation gain:** barometer kalau ada, altitude GPS sebagai cadangan.
- **Filter GPS:**
  - buang titik dengan akurasi buruk dan titik yang "loncat";
  - Start baru aktif setelah sinyal bagus;
  - abaikan gerakan kecil saat diam;
  - haluskan jejak lari;
  - tidak memakai snap-to-road.
- **Pace:** "split avg" berarti pace rata-rata.
- **Target:** input target jarak dan waktu (target pace) tetap dipakai.
- **Coach selama lari:** lewat suara, dengan toggle di Setting.
- **Auto-pause:** ada, dengan toggle dan ambang waktu di Setting.

## Streak

- Model streak harian seperti TikTok atau Duolingo. Satu hari terlewat membuat streak jadi 0.
- Ada kesempatan memulihkan streak (re-ignite):
  - 3 kali per bulan;
  - +1 untuk setiap kelipatan 7 hari streak di bulan itu (contoh: streak 21 hari berarti 3 + 3 = 6 kesempatan).
- Rincian aturannya masih menunggu jawaban.

## Keputusan putaran 3

- **Peta:** tile standar CARTO Voyager, satelit Esri World Imagery.
- **Lock screen:** notifikasi lari (waktu, jarak, pace, tombol Pause dan Selesai), ditambah layar Record yang tampil di atas lock screen.
- **Auto-pause:** ambang 5, 10, atau 30 detik (default 10). Setelah 2 menit dalam keadaan pause, muncul notifikasi "Masih lari?". Sesi tidak diakhiri otomatis.
- **Validasi:** jarak 0,5 sampai 42,2 km; batas pace tercepat mengikuti rekor dunia per jarak; peringatan untuk pace di bawah 3:30 per km; pace di atas 15:00 per km ditolak.
- **Streak:**
  - jatah dihitung ulang setiap tanggal 1 dan tidak dibawa ke bulan berikutnya;
  - +1 jatah setiap streak menyentuh kelipatan 7 hari;
  - pemulihan ditekan manual, maksimal 2 hari setelah hari yang terlewat, hanya untuk 1 hari;
  - hari aktif = lari ≥ 1 km atau ≥ 10 menit.
- **Mode tamu:** hanya bisa melihat menu. Fitur yang butuh data pengguna memunculkan popup login atau mengalihkan ke halaman login.
- **Logout:** data tidak dihapus. Data disimpan per akun dan muncul lagi saat akun yang sama login di HP itu.
- **Deadline:** aplikasi jadi Kamis, 10 Desember. Fitur dibagi P0, P1, P2.
- **FigCraft:** dibahas nanti.

## Keputusan putaran 4

- Login Google dibatalkan dan diganti **akun lokal** (username dan password, foto opsional).
- Ada layar **Persetujuan** saat pertama kali membuka app (simbolis), lalu dialog izin bawaan Android.
- Pemulihan streak hanya menjaga streak, tanpa +1.
- Revisi kontrak Task 2 diizinkan demi pengalaman terbaik.
- Target: kerjakan sebanyak mungkin hari ini.

## Keputusan putaran 5

- **Streak** ramah rest day:
  - putus hanya kalau ada 3 hari berturut-turut tanpa lari;
  - angka streak = jumlah hari lari, jadi rest day tidak menambah angka;
  - aturan ini menggantikan streak harian ala Duolingo.
- **Jatah pemulihan:** 1 kali per bulan, ditambah 1 setiap kelipatan 10 hari lari dalam streak. Pemulihan hanya menjaga streak, tanpa menambah angka.
- **Saran AI sebelum lari:** kartu kecil di layar Record setelah rute dipilih, bisa ditutup.
- **Gemini** hanya dipakai di 3 tempat: AI search, saran sebelum lari, dan ringkasan setelah lari.

## Keputusan putaran 6

- **Target waktu opsional.** Jarak wajib diisi. `timeS = 0` berarti tanpa target, dan coach tidak memberi peringatan pace melenceng.
- Sebagian besar task dikerjakan satu orang secara berurutan, jadi pembagian tugas tidak perlu diseimbangkan dulu.
- Git diurus belakangan. Fokus aplikasinya jadi dulu.

## Keputusan putaran 7 (9 Desember malam)

- AI search dibiarkan seperti sekarang: parser dulu, Gemini hanya untuk kalimat tanpa jarak.
- Lari di bawah 250 m atau di bawah 5 menit tidak disimpan (hanya bisa dibuang).
- Syarat hari lari streak tetap "≥ 1 km atau ≥ 10 menit".

## Lain-lain

- Pembagian tugas dibahas di bagian bawah plan master. Fokus ke teknis dulu.
