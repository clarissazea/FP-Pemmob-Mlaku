# TripMind — AI Travel Planner Surabaya

Proyek Android Studio **Java** dengan UI modern yang terinspirasi dari referensi pengguna. Aplikasi dapat dijalankan tanpa akun pihak ketiga dalam mode rencana lokal. Mode Gemini AI memerlukan backend Java dan API key milik Anda.

![Beranda TripMind](docs/preview-home.png)

![Hasil perencanaan budget](docs/preview-result.png)

## Menjalankan aplikasi

1. Buka folder ini (`D:\FP-Pemmob-Mlaku`) di Android Studio sebagai proyek Gradle.
2. Pastikan JDK 17 dan Android SDK API 36 tersedia. Android Studio dapat mengunduh komponen yang belum ada.
3. Tunggu **Gradle Sync**, pilih emulator atau perangkat Android API 26+, lalu klik **Run app**.
4. Izinkan lokasi dan aktivitas fisik jika ingin memakai GPS dan step counter.

Build dari terminal Windows: `./gradlew.bat assembleDebug`. APK debug ada di `app/build/outputs/apk/debug/app-debug.apk`.

## Mencoba skenario Rp300.000

Buka tab **Plan**, isi budget `300000` dan jumlah peserta `1`, centang makan siang dan malam, lalu tekan **Buat rencana**. Aplikasi menampilkan destinasi Surabaya, makan siang di Sate Klopo Ondomohen Bu Asih, makan malam di Rawon Setan, rincian biaya, dan sisa budget. Tekan **Simpan perjalanan** untuk menyimpannya dalam SQLite pada perangkat. Tekan **Lihat destinasi di peta** untuk membuka peta OSM.

Harga makan, transportasi, dan beberapa tiket pada katalog adalah **angka simulasi** untuk demonstrasi algoritma budget. Periksa harga dan jam buka sebelum berangkat. Lokasi kedua tempat makan mengikuti [Surabaya Digital Archive](https://www.kotasurabaya.id/en/itinerary/kuliner-warga-siang-malam). Tarif umum Museum Sepuluh Nopember Rp8.000 mengikuti [peraturan tarif Kota Surabaya](https://jdih.surabaya.go.id/uploads/peraturan/2026perda3578009.pdf#page=182) yang ditemukan saat proyek dibuat. Tidak ada harga langsung yang diambil otomatis dari penyedia tiket atau restoran.

## Mengaktifkan Gemini AI

Backend juga ditulis dalam Java 17. Di PowerShell pada komputer yang menjalankan Android Studio:

```powershell
$env:GEMINI_API_KEY = "ISI_KUNCI_ANDA_DI_KOMPUTER_SENDIRI"
.\gradlew.bat :backend:run
```

Jangan menyimpan API key di kode atau mengirimkannya dalam chat. Pada emulator Android Studio, alamat backend default `http://10.0.2.2:8787` sudah sesuai. Di perangkat fisik, atur `$env:HOST = "0.0.0.0"` sebelum menjalankan backend, buka tab **Activity**, isi alamat `http://IP_KOMPUTER:8787`, dan pastikan ponsel serta komputer ada di jaringan yang sama. Gunakan jaringan tepercaya; backend contoh ini belum memiliki autentikasi. Endpoint pemeriksaan: `http://localhost:8787/health`.

Tekan **Buat dengan AI ✦** untuk meminta Gemini memilih destinasi dari katalog yang sudah tersedia. Aplikasi menghitung ulang biaya sendiri dan menolak pilihan yang melewati budget. Model default `gemini-2.5-flash` bisa diganti lewat environment variable `GEMINI_MODEL`. Koneksi dan penggunaan Gemini memerlukan internet serta ketersediaan API dari akun Anda.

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
