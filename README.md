# SPX Drop-Off Tracker (`kurir-spx-tracker`)

Aplikasi Android native **offline-first** berbasis Kotlin, Jetpack Compose, dan Room Database untuk membantu kurir SPX Instan mencatat, menyimpan, mencari, dan mengelola bukti pengantaran (*drop-off*) paket secara lokal di perangkat.

Spesifikasi bisnis dan teknis mengacu pada [prd_brd_aplikasi_drop_off_kurir_spx_instan.md](prd_brd_aplikasi_drop_off_kurir_spx_instan.md).

---

## Fitur yang Sudah Tersedia

- **Catat & Edit Drop-Off (`DropOffFormScreen`)**
  - Input field wajib dengan validasi per kolom: **No. Resi**, **Kode Paket**, **Nama Penerima**, dan **Alamat Rumah**.
  - Field opsional: **No. Telepon** (kosong atau spasi tetap aman tersimpan sebagai `null` dan tampil sebagai `-`), **Keterangan Cepat Lokasi Taruh** (*Diterima langsung*, *Ditaruh di teras*, *Titip satpam/keluarga*, *Masuk pagar*), serta **Catatan Lokasi Tambahan**.
  - Deteksi duplikasi **No. Resi** sebelum menyimpan dengan dialog konfirmasi agar kurir tidak menyimpan catatan ganda secara tidak sengaja.
- **Foto Bukti Drop-Off Lokal (`ImageStorageHelper`)**
  - Ambil foto langsung dari kamera bawaan (`ActivityResultContracts.TakePicture` + `FileProvider`) atau unggah foto dari galeri (`ActivityResultContracts.PickVisualMedia`).
  - Koreksi orientasi EXIF otomatis, *resize* proporsional maksimal `1280px`, kompresi JPEG `75%`, dan penyimpanan di ruang privat aplikasi (`filesDir/dropoff_photos`).
  - Pembersihan otomatis file foto lama saat foto diganti/dihapus atau saat catatan dihapus.
  - Apabila kamera/galeri dibatalkan atau gagal diproses, catatan tetap bisa disimpan terlebih dahulu.
- **Riwayat, Pencarian Real-Time & Filter (`HomeScreen`)**
  - Kartu ringkasan jumlah paket **Hari Ini**, **Total Arsip**, dan **Diklaim**.
  - Pencarian real-time berbasis `Flow` Room berdasarkan **No. Resi**, **Kode Paket**, **Nama Penerima**, atau **Alamat Rumah**.
  - Filter rentang waktu (`Semua`, `Hari Ini`, `7 Hari`) dan status klaim (`Semua`, `Terkirim`, `Diklaim`, `Banding Selesai`).
  - Pratinjau thumbnail foto pada kartu riwayat (ketuk thumbnail untuk melihat foto ukuran penuh), ubah status klaim langsung dari kartu, edit catatan, dan hapus catatan dengan dialog konfirmasi.

---

## Tech Stack & Arsitektur

- **Bahasa:** Kotlin `2.0.21` (Coroutines & StateFlow)
- **UI:** Jetpack Compose (BOM `2024.12.01`, Material Design 3, Navigation Compose `2.8.5`, Coil `2.7.0`)
- **Database Lokal:** Room `2.6.1` dengan KSP (`exportSchema = true`, versi `2` + `MIGRATION_1_2`)
- **Pemrosesan Gambar:** `BitmapFactory` + `androidx.exifinterface` + `FileProvider`
- **Arsitektur:** MVVM + Repository Pattern dengan dependency container ringan (`AppContainer`)
- **Konfigurasi SDK:** `minSdk = 26` (Android 8.0+), `compileSdk = 35`, `targetSdk = 35`, JVM target `17`

---

## Skema Database Lokal (`dropoffs`)

| Kolom | Tipe | Keterangan |
| :--- | :--- | :--- |
| `id` | `Long` | Primary key auto-generate |
| `no_resi` | `String` | Wajib, terindeks |
| `kode_paket` | `String` | Wajib |
| `nama_penerima` | `String` | Wajib, terindeks |
| `alamat_rumah` | `String` | Wajib |
| `no_telp` | `String?` | Opsional (`null` jika kosong/spasi) |
| `catatan_lokasi` | `String?` | Opsional |
| `foto_path` | `String?` | Opsional, path file foto terkompresi di `filesDir` |
| `status_klaim` | `StatusKlaim` | `TERKIRIM`, `DIKLAIM`, atau `BANDING_SELESAI` |
| `dropped_off_at` | `Long` | Timestamp epoch millis saat drop-off, terindeks |
| `updated_at` | `Long` | Timestamp epoch millis pembaruan terakhir |

---

## Struktur Proyek

```text
app/src/main/java/com/kurir/spxtracker/
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt          # Konfigurasi RoomDatabase v2 + MIGRATION_1_2
│   │   ├── Converters.kt           # TypeConverter enum StatusKlaim
│   │   ├── DropOffDao.kt           # Query reactive Flow, pencarian, CRUD
│   │   └── DropOffEntity.kt        # Entitas tabel dropoffs & enum StatusKlaim
│   ├── repository/
│   │   └── DropOffRepository.kt    # Validasi, normalisasi, error & cleanup foto aman
│   ├── storage/
│   │   └── ImageStorageHelper.kt   # Kompresi foto <= 1280px (JPEG 75%) + FileProvider
│   └── AppContainer.kt             # Dependency container lokal
├── ui/
│   ├── components/
│   │   ├── DropOffCard.kt          # Kartu riwayat, thumbnail foto, menu status, edit/hapus
│   │   └── StatusBadge.kt          # Badge status klaim kontras tinggi
│   ├── model/
│   │   └── DropOffUiModel.kt       # Model UI DropOffItem, DropOffDraft, dan mapper
│   ├── navigation/
│   │   └── AppNavGraph.kt          # Navigasi Home <-> Form (Tambah & Edit)
│   ├── screens/
│   │   ├── form/
│   │   │   ├── DropOffFormScreen.kt
│   │   │   └── DropOffFormViewModel.kt
│   │   └── home/
│   │       ├── HomeScreen.kt
│   │       └── HomeViewModel.kt
│   └── theme/
│       ├── Color.kt
│       ├── Theme.kt
│       └── Type.kt
├── util/
│   └── DateFormatter.kt            # Format tanggal/jam Indonesia & batas filter waktu
├── MainActivity.kt
└── SpxTrackerApplication.kt
```

---

## Cara Menjalankan Proyek

1. Buka folder proyek ini di **Android Studio** (**File > Open**).
2. Pastikan **Android SDK Platform 35** dan **JDK 17 / 21** sudah terpasang (Android Studio akan membuat `local.properties` secara otomatis).
3. Tunggu **Gradle Sync** selesai, lalu jalankan target **`app`** pada emulator atau perangkat Android fisik (Android 8.0+).

### Menjalankan Unit Test & Build Debug via CLI

Jika menggunakan Gradle `8.11.1` dengan JDK 17/21:

```bash
gradle testDebugUnitTest assembleDebug
```

Unit test tersedia di `app/src/test/java/com/kurir/spxtracker/`:
- `LocalDropOffRepositoryTest` — menguji normalisasi input (`no_telp` opsional), deteksi duplikasi `no_resi`, penanganan error database, pencarian/urutan terbaru, pembaruan status/data, serta pembersihan file foto.
- `DropOffViewModelTest` — menguji validasi form wajib, mode edit, dialog duplikasi resi, filter status & pencarian di `HomeViewModel`, serta alur lampir/ganti/error foto di `DropOffFormViewModel`.

---

## Ruang Lingkup Saat Ini & Rencana Pengembangan

Aplikasi saat ini berjalan penuh secara lokal (*offline-first*) untuk pencatatan, pencarian, pengelolaan status klaim, dan lampiran foto bukti. Fitur lanjutan pada PRD yang belum diimplementasikan pada versi ini meliputi:
- Halaman detail khusus dan tombol buka koordinat di Google Maps.
- Pemindai barcode/QR otomatis (CameraX + ML Kit).
- Pengambilan koordinat GPS otomatis.
- Bagikan ringkasan bukti + foto ke WhatsApp via `Intent.ACTION_SEND`.
- Ekspor backup & restore lokal (JSON/CSV).
