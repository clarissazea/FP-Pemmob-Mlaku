# Mlaku V5 — Personal Travel Planner

Panduan instalasi dan batasan versi terbaru: [docs/MLAKU_V5.md](docs/MLAKU_V5.md).

# Mlaku V3 — AI Travel Planner Surabaya

Proyek Android Studio **Java** dengan UI modern yang terinspirasi dari referensi pengguna. Aplikasi dapat dijalankan tanpa akun pihak ketiga dalam mode rencana lokal. Mode Gemini AI memerlukan backend Java dan API key milik Anda.

![Beranda versi sebelumnya](docs/preview-home.png)

![Hasil perencanaan versi sebelumnya](docs/preview-result.png)

## Menjalankan aplikasi

1. Buka folder proyek di Antigravity atau Android Studio. Pertahankan konfigurasi Gradle 9.6.0 dan checksum yang telah diperbaiki.
2. Pastikan Java 17, Android SDK API 36, dan toolchain daemon Java 25 sesuai konfigurasi proyek tersedia. Android Studio perlu mendukung AGP 9.4.1 agar Sync berhasil.
3. Nyalakan Pixel 6/API 34 atau perangkat Android API 26+. Jika Android Studio tidak mendukung AGP 9.4.1, gunakan terminal `./gradlew.bat installDebug` tanpa Sync Android Studio.
4. Izinkan lokasi dan aktivitas fisik jika ingin memakai GPS dan step counter.

Build dari terminal Windows: `./gradlew.bat assembleDebug`. APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Mencoba skenario Rp300.000

Buka tab **Plan**, masukkan cerita `Aku punya uang 300 include makan siang dan malam, aku sebaiknya ke mana?`, periksa budget `300000`, peserta `1`, serta centang makan siang dan malam. Pilih **Maksimalkan Budget**, tekan **Buat rencana**. Planner mencoba menggunakan 90–98% anggaran (termasuk dana cadangan 10%) bila kombinasi yang sesuai tersedia. Sisa dana bukan kewajiban untuk dibelanjakan.

- **Cari rencana lain** menghindari kombinasi destinasi identik berdasarkan riwayat lokal (40 rencana terakhir dan perjalanan tersimpan).
- **Optimalkan budget** membuat alternatif baru dalam mode maksimal; bukan sekadar menaikkan angka harga.
- Mode **Hemat**, **Seimbang**, **Maksimalkan Budget** memiliki target berbeda. Kartu alternatif dapat dipilih langsung.
- Ketuk item itinerary untuk mengganti destinasi/tempat makan; tekan lama destinasi untuk menghapus; pilih **Tambah destinasi** jika masih tersedia slot dan anggaran.
- **Lihat destinasi di peta** menandai pilihan aktif. Tombol **Rute seluruh itinerary** meminta rute kendaraan OSRM menggunakan urutan kegiatan dan GPS bila tersedia di Surabaya.
- **Mulai perjalanan** mengaktifkan tracking; **Simpan perjalanan** menyimpan itinerary ke SQLite.

## Pembaruan V3 dan sumber katalog

Katalog lokal dikembangkan dari 8 menjadi 39 pilihan wisata/aktivitas dan dari 2 menjadi 22 pilihan makan, termasuk restoran bernama dan rekomendasi kawasan kuliner. Katalog adalah seed demo, bukan database live. Nama beberapa tujuan dan tempat makan dirujuk dari:

- [Portal pariwisata Surabaya](https://tourism.surabaya.go.id/) dan [portal tiket wisata](https://tiketwisata.surabaya.go.id/).
- [Museum Pendidikan](https://tiketwisata.surabaya.go.id/destination/museum-pendidikan), [Museum Olahraga](https://tiketwisata.surabaya.go.id/destination/museum-olahraga), [Wisata Perahu Kalimas](https://tiketwisata.surabaya.go.id/destination/wisata-perahu-kalimasrute-taman-prestasi---museum-pendidikan).
- [Surabaya Digital Archive — Rasa Tunjungan](https://www.kotasurabaya.id/id/itinerary/kuliner-warga-siang-malam), [Lontong Balap Pak Gendut](https://lontongbalap.id/), [referensi kuliner Surabaya](https://metroloka.com/surabaya/culinaries).

**Harga dan koordinat katalog V3 belum diverifikasi satu per satu.** Biaya tiap item adalah estimasi simulasi per orang; untuk mal, itu alokasi aktivitas, bukan tarif masuk. Titik koordinat adalah perkiraan lokasi/kawasan, bukan jaminan posisi pintu masuk. Jam itinerary merupakan template kunjungan, bukan konfirmasi jam operasional. Transportasi masih asumsi Rp25.000 per orang. Periksa harga, rute, jam buka, dan ketersediaan aktual sebelum berangkat.

Algoritma mencoba hingga 10.000 kombinasi per mode, menilai kesesuaian kategori, kedekatan perkiraan antarlokasi, variasi dibanding riwayat dan pencapaian target anggaran. Anggaran adalah batas keras; semua harga dihitung ulang oleh Java. Jika budget/durasi tidak memungkinkan, aplikasi memberikan peringatan; tidak menjamin selalu mencapai 90–98% untuk setiap input.

## Mengaktifkan Gemini AI

Backend juga ditulis dalam Java 17. Di PowerShell pada komputer yang menjalankan Android Studio:

```powershell
$env:GEMINI_API_KEY = "ISI_KUNCI_ANDA_DI_KOMPUTER_SENDIRI"
.\gradlew.bat :backend:run
```

Jangan menyimpan API key di kode atau mengirimkannya dalam chat. Pada emulator Android Studio, alamat backend default `http://10.0.2.2:8787` sudah sesuai. Di perangkat fisik, atur `$env:HOST = "0.0.0.0"` sebelum menjalankan backend, buka tab **Activity**, isi alamat `http://IP_KOMPUTER:8787`, dan pastikan ponsel serta komputer ada di jaringan yang sama. Gunakan jaringan tepercaya; backend contoh ini belum memiliki autentikasi. Endpoint pemeriksaan: `http://localhost:8787/health`.

Tekan **Buat dengan AI ✦** untuk meminta Gemini memilih preferensi destinasi dari katalog. Pemilihan akhir dan perhitungan biaya tetap dilakukan algoritma lokal. Jika koneksi/API gagal, aplikasi menampilkan rencana lokal dinamis dengan label yang sesuai. Model default `gemini-2.5-flash` bisa diganti lewat environment variable `GEMINI_MODEL`. Koneksi dan penggunaan Gemini memerlukan internet serta ketersediaan API dari akun Anda.

## Fitur yang tersedia

- Halaman Home, Explore, Plan, Result, Trips, dan Activity.
- Peta OpenStreetMap, marker destinasi/makan, lokasi GPS, rute jalan **kendaraan** dan estimasi jarak/waktu dari OSRM publik.
- Rencana budget lokal dengan makan siang dan malam, tiket, transportasi, cadangan, peserta, total, dan sisa.
- Rekomendasi Gemini lewat backend Java jika dikonfigurasi.
- Penyimpanan perjalanan lokal dengan SQLite.
- Pelacakan GPS dan langkah saat aplikasi terbuka; status accelerometer, gyroscope, dan magnetometer.
- Kamera untuk mengambil pratinjau foto perjalanan. Pengenalan objek melalui AI Vision belum disertakan.

## Batasan teknis

Rute dari server demo OSRM menggunakan profil **driving**, sehingga aplikasi memberi label “kendaraan”. Data POI pada contoh berasal dari katalog lokal, bukan sinkronisasi Overpass. Tracking berhenti saat aplikasi ditutup karena belum memakai foreground service. Beberapa emulator tidak memiliki step counter; gunakan perangkat fisik untuk demonstrasi sensor tersebut. Tidak ada Firebase atau login karena proyek ini disiapkan agar langsung berjalan tanpa kredensial. Backend AI hanya menerima permintaan dari aplikasi lokal pada contoh ini; tambahkan autentikasi dan HTTPS sebelum dipakai sebagai layanan publik.

Peta menggunakan [osmdroid 6.1.20](https://github.com/osmdroid/osmdroid/releases) dan tile publik OpenStreetMap. osmdroid sudah diarsipkan; untuk produk jangka panjang, evaluasi pustaka peta yang aktif dipelihara. Aplikasi mencantumkan atribusi OSM dan memakai User-Agent khusus sesuai [kebijakan tile OSM](https://operations.osmfoundation.org/policies/tiles/). Jangan melakukan unduhan massal tile. Integrasi backend mengikuti [contoh REST Gemini](https://ai.google.dev/gemini-api/docs/text-generation).

## Pengujian V3

Logika TripPlanner.java diuji dengan javac dan smoke test menggunakan stub org.json untuk mengisolasi algoritma dari Android. Lihat `docs/planner-smoke-test.txt`. Test JUnit versi baru tersedia di `app/src/test/java/com/tripmind/app/TripPlannerTest.java`. Build dan uji integrasi Android belum dilakukan pada lingkungan pembuatan patch karena Android SDK tidak tersedia. Jalankan di komputer pengembang:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat installDebug
```

Tidak ada Firebase/login atau AI Vision yang ditambahkan dalam update ini; backend asli Java dan SQLite tetap dipertahankan. Overpass dan verifikasi harga/jam otomatis belum diimplementasikan.
