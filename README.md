# Aolon GTR3 Studio

Aplikasi companion Android Native (**Kotlin + Jetpack Compose + Material 3**) bertema gelap AMOLED ala **Apple Watch** yang dirancang khusus untuk **Aolon GTR3** (layar bulat 1,43" AMOLED **466 × 466 px**).

## Fitur Utama

1. **Galeri Wajah (`Galeri`)**
   - 6 preset ala Apple Watch (*Ultra Modular*, *Activity Pro*, *Meridian Classic*, *Chronograph Pro*, *Typography Aurora*, *Portrait Sunset*).
   - Filter kategori & tombol favorit.
   - Live circular AMOLED preview lengkap dengan bingkai bezel Aolon GTR3.

2. **Watch Face Studio (`Studio`)**
   - Renderer `Canvas` terpadu **466 × 466 px** (live preview dan file export 100% identik).
   - Pilihan gaya dial: *Modular Digital*, *Activity Rings*, *Analog Classic*, *Chronograph*, *Typography*, dan *Foto Custom*.
   - **Photo Picker** untuk memakai foto dari galeri HP + slider penggelapan (*dim overlay*).
   - Palet warna aksen ala Apple Watch, gaya indeks/tick (Polos / 12 / 60), format 24 jam, dan toggle detik.
   - 4 slot komplikasi (*Atas / Kiri / Kanan / Bawah*): Tanggal, Langkah, Detak Jantung, SpO2, Baterai, Cuaca, Kalori, Kosong.
   - **Export PNG 466×466** ke `Pictures/AolonGTR3Studio/`:
     - *Background Saja (466×466 Kotak)* — siap dipakai di fitur Custom Photo Dial aplikasi resmi **Aolon**.
     - *Full Watch Face (466×466 Bulat)* — untuk preview / koleksi / arsip.
   - **Export JSON Bundle** konfigurasi desain.

3. **Koleksi Saya (`Koleksi`)**
   - Penyimpanan lokal persisten (edit ulang, duplikat, favorit, hapus).
   - Menampilkan daftar preset yang difavoritkan.

4. **Perangkat & BLE GATT Inspector (`Perangkat`)**
   - Scan perangkat BLE asli (izin Android 12+ & fallback Android ≤11).
   - Auto-highlight perangkat bernama `Aolon`, `GTR3`, `GTR`, atau `Watch`.
   - Membaca layanan standar BLE: **Battery (`0x180F`)**, **Device Info (`0x180A`)**, dan notifikasi **Heart Rate (`0x180D`)**.
   - Inspector UUID GATT lengkap + tombol **Salin Laporan** untuk memetakan protokol proprietary Aolon GTR3.

> **Catatan tentang kirim watch face langsung via BLE:**  
> Firmware Aolon GTR3 menggunakan protokol biner tertutup yang belum terdokumentasi publik. Demi keamanan jam, aplikasi ini tidak mengirim byte acak ke karakteristik proprietary yang belum dikenal. Kamu bisa langsung memakai hasil **Export Background 466×466** di aplikasi resmi **Aolon** → *Custom Photo Dial*, atau salin laporan UUID GATT dari tab **Perangkat** untuk tahap pemetaan protokol upload langsung.

## Cara Build APK

Proyek ini **tidak** menyertakan binary `gradlew` — gunakan **Android Studio** atau **GitHub Actions**:

### Opsi 1 — Otomatis lewat GitHub Actions (tanpa install Android Studio)
1. Upload folder ini ke repository GitHub baru (branch `main`).
2. Buka tab **Actions** → workflow **Build Android APK** akan berjalan otomatis.
3. Download file `aolon-gtr3-studio-debug-apk` (`app-debug.apk`), lalu install di HP Android.

### Opsi 2 — Lokal lewat Android Studio
1. Buka folder `aolon-gtr3-studio` di **Android Studio** (JDK 17 disarankan).
2. Tunggu Gradle Sync selesai.
3. Pilih **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. File APK akan berada di `app/build/outputs/apk/debug/app-debug.apk`.
