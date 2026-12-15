# PRD & BRD: Aplikasi Pencatatan Bukti Drop-Off Kurir SPX Instan

* **Versi Dokumen:** 1.1 (MVP - Native Android)
* **Tanggal:** 15 Desember 2026
* **Target Platform:** Android (Minimum SDK 26 / Android 8.0+)
* **Tech Stack Utama:** Kotlin, Jetpack Compose, Room Database (MVVM + Repository Pattern)
* **Target Penggunaan:** Personal / Single-User (Kurir SPX Instan)
* **Tujuan Dokumen:** Panduan spesifikasi bisnis dan teknis siap eksekusi untuk *vibe coding* menggunakan AI coding assistant.

---

## Bagian 1: Business Requirements Document (BRD)

### 1.1 Latar Belakang & Masalah Bisnis

Dalam operasional pengiriman paket SPX Instan, kurir sering melakukan *drop-off* langsung ke rumah atau titik serah terima *customer*. Risiko utama di lapangan adalah terjadinya **klaim palsu (*false claim* / pengajuan pengembalian dana)** oleh *customer* yang menyatakan paket belum diterima, padahal paket sudah diserahkan atau diletakkan di lokasi tujuan.

Tanpa catatan pribadi yang rapi, terstruktur, dan mudah dicari ulang, kurir kesulitan membuktikan riwayat pengantaran secara cepat ketika terjadi sengketa (*dispute*).

### 1.2 Tujuan Bisnis (Business Objectives)

* **BO-01 (Perlindungan Bukti Pengiriman):** Menyediakan arsip pribadi yang akurat dan cepat diakses untuk setiap paket yang telah di-*drop-off*.
* **BO-02 (Kecepatan Pencatatan di Lapangan):** Memastikan kurir dapat mencatat data *drop-off* dalam waktu kurang dari 20 detik per paket tanpa mengganggu ritme pengantaran.
* **BO-03 (Kemudahan Pencarian Sengketa):** Memungkinkan pencarian bukti berdasarkan nomor resi, kode paket, nama, atau alamat dalam hitungan detik saat ada komplain/klaim.
* **BO-04 (Keandalan Offline-First):** Aplikasi tetap berjalan lancar dan responsif di area dengan sinyal seluler lemah atau tanpa koneksi internet sama sekali.

### 1.3 User Role & Persona

* **Role Tunggal:** Kurir SPX Instan (Pemilik Aplikasi).
* **Karakteristik Pengguna:**
  * Bekerja secara mobile di lapangan dengan satu tangan atau waktu jeda singkat.
  * Membutuhkan antarmuka Material 3 kontras tinggi (mudah dibaca di bawah sinar matahari), tombol besar, minim ketikan berulang, serta akses cepat ke kamera dan lokasi GPS.

### 1.4 Kriteria Keberhasilan (Success Metrics)

* 100% paket yang di-*drop-off* dapat dicatat secara lokal ke Room Database meskipun perangkat dalam mode pesawat/offline.
* Waktu pencarian data paket berdasarkan nomor resi atau nama di bawah 2 detik melalui reactive `Flow` query.
* Setiap catatan bukti memiliki stempel waktu (*timestamp*) otomatis dan koordinat lokasi (opsional/otomatis saat GPS aktif) yang terlindungi dari penghapusan tidak sengaja.

---

## Bagian 2: Product Requirements Document (PRD)

### 2.1 Arsitektur & Tech Stack (Native Android)

Aplikasi dibangun menggunakan standar modern pengembangan Android native agar performa ringan, stabil, dan relevan sebagai portofolio teknis:

* **Bahasa Pemrograman:** **Kotlin** (dengan Kotlin Coroutines & StateFlow untuk operasi asinkron yang aman).
* **UI Toolkit:** **Jetpack Compose** dengan **Material Design 3** (komponen deklaratif, responsif, dan mendukung tema kontras tinggi).
* **Arsitektur Aplikasi:** **MVVM (Model-View-ViewModel) + Repository Pattern** untuk memisahkan logika tampilan Compose dari akses database lokal.
* **Database Lokal (Offline-First):** **Room Persistence Library** (membungkus SQLite dengan validasi query saat compile-time dan dukungan `Flow` real-time).
* **Penyimpanan Foto Bukti:** **Internal App Storage (`context.filesDir`)** dengan kompresi bitmap otomatis + penyimpanan *file path* (`fotoUri`) di Room.
* **Library Pendukung Android:**
  * **CameraX + ML Kit Barcode Scanning:** Untuk mengambil foto bukti drop-off serta memindai barcode/QR nomor resi secara instan tanpa ketik manual.
  * **Google Play Services Location (`FusedLocationProviderClient`):** Untuk mengambil titik koordinat GPS (`latitude` & `longitude`) secara hemat baterai saat pencatatan.
  * **Coil (`coil-compose`):** Untuk memuat pratinjau foto bukti dari penyimpanan lokal secara ringan dan cepat.
  * **Android ShareSheet (`Intent.ACTION_SEND` + `FileProvider`):** Untuk membagikan ringkasan teks bukti beserta lampiran foto langsung ke WhatsApp saat terjadi sengketa.

### 2.2 Ruang Lingkup Produk (Scope)

#### Termasuk dalam MVP (In-Scope)

1. **Tambah Catatan Drop-Off Cepat:** Input/scan no. resi, kode paket, nama *customer*, alamat rumah, no. telepon (opsional), catatan lokasi taruh (misal: *"ditaruh di rak sepatu teras"*), foto bukti, dan stempel waktu + titik GPS otomatis.
2. **Daftar & Pencarian Riwayat Real-Time:** Tampilan daftar paket terbaru menggunakan `LazyColumn` dengan filter tanggal/status dan pencarian instan berdasarkan No. Resi, Kode Paket, Nama, atau Alamat.
3. **Detail Bukti & Ekspor Cepat:** Halaman detail berisi foto ukuran penuh, waktu kirim, koordinat lokasi (bisa langsung dibuka lewat Intent Google Maps), dan tombol **"Bagikan Bukti"** (teks terformat + foto) untuk keperluan banding/klaim.
4. **Edit & Tandai Status Sengketa:** Kemampuan memperbarui data jika salah ketik serta menandai paket dengan label **"Terkirim"**, **"Diklaim Customer"**, atau **"Banding Selesai"**.
5. **Backup & Restore Lokal:** Ekspor data riwayat ke file JSON/CSV menggunakan Storage Access Framework (`ActivityResultContracts.CreateDocument`) agar arsip aman saat ganti perangkat.

#### Ditunda untuk Versi Berikutnya (Out-of-Scope)

* Sistem login multi-user dan manajemen akun admin.
* Sinkronisasi cloud real-time (Firebase/Supabase) secara otomatis.
* Integrasi langsung ke API internal Shopee/SPX.
* Fitur pelacakan rute navigasi *turn-by-turn*.

### 2.3 Functional Requirements (FR)

| ID | Fitur | Deskripsi Spesifikasi | Prioritas |
| :--- | :--- | :--- | :--- |
| **FR-01** | **Input Data Paket** | Pengguna dapat menginput **No. Resi** (wajib), **Kode Paket** (wajib), **Nama Customer** (wajib), **Alamat Rumah** (wajib), dan **No. Telepon** (opsional). | Must Have |
| **FR-02** | **Scan Barcode Resi** | Pengguna dapat menekan ikon pemindai pada kolom No. Resi untuk memindai *barcode*/QR label paket via CameraX + ML Kit dan mengisi kolom No. Resi otomatis. | Must Have |
| **FR-03** | **Ambil Foto Bukti Drop-Off** | Pengguna dapat mengambil foto langsung dari kamera (atau memilih dari galeri) sebagai bukti paket diletakkan/diterima. Foto dikompresi otomatis (maks. lebar `1280px`, kualitas `75%`) dan disimpan di `filesDir`. | Must Have |
| **FR-04** | **Auto-Timestamp & GPS** | Saat catatan disimpan, sistem otomatis merekam waktu pengiriman (`createdAt` dalam epoch millis) serta koordinat GPS (`latitude`, `longitude`) jika izin lokasi aktif. | Must Have |
| **FR-05** | **Catatan Cepat Lokasi Taruh** | Menyediakan pilihan `FilterChip` sekali tap (misal: *"Diterima langsung"*, *"Ditaruh di teras"*, *"Titip satpam/keluarga"*, *"Masuk pagar"*) + kolom catatan tambahan opsional. | Should Have |
| **FR-06** | **Pencarian & Filter Riwayat** | Pengguna dapat mencari data secara *real-time* berdasarkan kata kunci No. Resi, Kode Paket, Nama, atau Alamat, serta memfilter berdasarkan rentang waktu (Hari Ini, 7 Hari Terakhir, Semua) dan status klaim. | Must Have |
| **FR-07** | **Halaman Detail & Buka Maps** | Menampilkan seluruh detail paket, pratinjau foto dengan fitur zoom, waktu akurat, dan tombol **"Lihat Titik di Google Maps"** menggunakan `geo:` URI Intent. | Must Have |
| **FR-08** | **Bagikan Bukti Klaim** | Tombol satu klik untuk membagikan ringkasan teks bukti pengiriman beserta file foto (via `FileProvider`) ke WhatsApp / aplikasi lain saat terjadi komplain. | Must Have |
| **FR-09** | **Manajemen Status Klaim** | Pengguna dapat mengubah status paket menjadi `TERKIRIM`, `DIKLAIM`, atau `BANDING_SELESAI` untuk memantau kasus *false claim*. | Should Have |
| **FR-10** | **Edit & Hapus dengan Konfirmasi** | Pengguna dapat mengedit kesalahan penulisan data. Penghapusan catatan memerlukan `AlertDialog` konfirmasi dan ikut menghapus file foto terkait di penyimpanan internal. | Must Have |

### 2.4 Non-Functional Requirements (NFR)

* **NFR-01 (Offline Reliability):** 100% fitur pencatatan, pengambilan foto, penyimpanan Room, dan pencarian harus berfungsi penuh tanpa koneksi internet.
* **NFR-02 (Performa & Penyimpanan):** Ukuran foto dikompresi ke resolusi maksimal `1280px` agar mampu menampung ribuan catatan tanpa membebani memori internal perangkat.
* **NFR-03 (Ergonomi Lapangan):** Ukuran tombol aksi utama minimal tinggi `48.dp`, mendukung tema terang/gelap kontras tinggi, dan menghindari navigasi layar yang terlalu dalam.
* **NFR-04 (Keamanan Data Lokal):** Data tersimpan lokal di ruang privat aplikasi Android; tidak ada pengiriman data pribadi *customer* ke server pihak ketiga.

### 2.5 Rancangan Struktur Data & Room Database

#### 1. Entity (`DropOffEntity.kt`)

```kotlin
@Entity(
    tableName = "dropoffs",
    indices = [
        Index(value = ["noResi"]),
        Index(value = ["namaCustomer"]),
        Index(value = ["createdAt"])
    ]
)
data class DropOffEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val noResi: String,
    val kodePaket: String,
    val namaCustomer: String,
    val alamatRumah: String,
    val noTelp: String? = null,
    val catatanLokasi: String? = null,
    val fotoPath: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val statusKlaim: StatusKlaim = StatusKlaim.TERKIRIM,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class StatusKlaim {
    TERKIRIM,
    DIKLAIM,
    BANDING_SELESAI
}
```

#### 2. Data Access Object (`DropOffDao.kt`)

```kotlin
@Dao
interface DropOffDao {
    @Query("""
        SELECT * FROM dropoffs 
        WHERE (:query = '' OR noResi LIKE '%' || :query || '%' 
               OR kodePaket LIKE '%' || :query || '%' 
               OR namaCustomer LIKE '%' || :query || '%' 
               OR alamatRumah LIKE '%' || :query || '%')
        ORDER BY createdAt DESC
    """)
    fun observeDropOffs(query: String): Flow<List<DropOffEntity>>

    @Query("SELECT * FROM dropoffs WHERE id = :id LIMIT 1")
    suspend fun getDropOffById(id: Long): DropOffEntity?

    @Query("SELECT * FROM dropoffs WHERE noResi = :noResi LIMIT 1")
    suspend fun findByNoResi(noResi: String): DropOffEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDropOff(dropOff: DropOffEntity): Long

    @Update
    suspend fun updateDropOff(dropOff: DropOffEntity)

    @Delete
    suspend fun deleteDropOff(dropOff: DropOffEntity)
}
```

### 2.6 Struktur Paket Proyek (Recommended Package Structure)

```text
com.kurir.spxtracker/
├── data/
│   ├── local/
│   │   ├── AppDatabase.kt
│   │   ├── Converters.kt
│   │   ├── DropOffDao.kt
│   │   └── DropOffEntity.kt
│   ├── repository/
│   │   └── DropOffRepository.kt
│   └── storage/
│       └── ImageStorageHelper.kt
├── ui/
│   ├── components/
│   │   ├── DropOffCard.kt
│   │   └── StatusBadge.kt
│   ├── screens/
│   │   ├── home/
│   │   │   ├── HomeScreen.kt
│   │   │   └── HomeViewModel.kt
│   │   ├── form/
│   │   │   ├── DropOffFormScreen.kt
│   │   │   └── DropOffFormViewModel.kt
│   │   └── detail/
│   │       ├── DropOffDetailScreen.kt
│   │       └── DropOffDetailViewModel.kt
│   ├── navigation/
│   │   └── AppNavGraph.kt
│   └── theme/
│       ├── Color.kt
│       ├── Theme.kt
│       └── Type.kt
├── util/
│   ├── LocationHelper.kt
│   └── ShareHelper.kt
└── MainActivity.kt
```

### 2.7 Alur Pengguna Utama (User Flow)

1. **Alur Pencatatan Paket Baru (Target < 20 Detik):**
   * Buka aplikasi -> Tap `ExtendedFloatingActionButton` **"+ Catat Drop-Off"**.
   * Tap ikon **Scan Resi** (atau ketik manual) -> Isi **Kode Paket**, **Nama**, **Alamat Rumah**, dan **No. Telp** *(opsional, bisa dilewati)*.
   * Tap `FilterChip` keterangan cepat (misal: *"Ditaruh di teras"*) -> Tap **"Ambil Foto Bukti"**.
   * Tap **"Simpan Catatan"** -> Sistem otomatis menyimpan waktu saat ini + koordinat GPS ke Room -> Kembali ke layar utama dengan `Snackbar` sukses.
2. **Alur Penanganan Saat Ada Customer Klaim Paket Tidak Diterima:**
   * Buka aplikasi -> Ketik **No. Resi** atau **Nama Customer** di `OutlinedTextField` pencarian atas.
   * Buka detail paket -> Ubah status menjadi **"Diklaim Customer"** agar terpantau.
   * Tap **"Bagikan Bukti"** -> Mengirim otomatis teks lengkap (Resi, Kode Paket, Nama, Alamat, Jam Drop-Off, Link Koordinat Maps) + Foto Bukti ke WhatsApp/tim banding.

### 2.8 Edge Cases & Penanganan Error

* **Izin GPS Mati / Sinyal GPS Lemah:** Aplikasi tetap mengizinkan penyimpanan catatan tanpa koordinat (`latitude = null`, `longitude = null`) sambil menampilkan informasi ringan, bukan memblokir proses simpan.
* **No. Resi Duplikat:** Sebelum menyimpan, `ViewModel` memeriksa `findByNoResi()`. Jika sudah ada, tampilkan `AlertDialog` konfirmasi (*"No. Resi ini sudah tercatat pada [Tanggal/Jam]. Tetap simpan sebagai catatan baru?"*).
* **No. Telepon Kosong:** Kolom `noTelp` bersifat nullable (`String?`); pada halaman detail tampilkan tanda `-` dan sembunyikan tombol pintasan telepon/WA jika kosong.
* **Foto Gagal Diambil / Batal Foto:** Pengguna tetap dapat menyimpan catatan terlebih dahulu dan melampirkan foto menyusul lewat menu Edit.

### 2.9 Milestone Pengerjaan (Panduan Prompting Vibe Coding)

Gunakan tahapan berikut secara berurutan saat membangun aplikasi bersama AI coding assistant di Android Studio:

* **Milestone 1 — Setup Proyek, Gradle & Room Database:**
  * Buat proyek Android Studio baru (Empty Activity - Jetpack Compose, Kotlin DSL).
  * Tambahkan dependensi Room (`ksp`), Navigation Compose, Coil, CameraX, ML Kit Barcode, dan Location Services.
  * Implementasikan `DropOffEntity`, `DropOffDao`, `AppDatabase`, dan `DropOffRepository`.
* **Milestone 2 — Halaman Utama (`HomeScreen`) & Pencarian Real-Time:**
  * Buat `HomeViewModel` dengan `StateFlow` pencarian dan filter status.
  * Bangun `HomeScreen` berisi ringkasan paket hari ini, kolom pencarian, chip filter, daftar `DropOffCard`, dan FAB **"+ Catat Drop-Off"**.
* **Milestone 3 — Form Pencatatan, Kamera & Scan Barcode:**
  * Buat `DropOffFormScreen` dan `DropOffFormViewModel` untuk tambah/edit data.
  * Integrasikan pengambilan & kompresi foto ke `filesDir`, pemindai barcode resi, serta pengambilan koordinat GPS otomatis.
* **Milestone 4 — Halaman Detail, Buka Maps & Bagikan Bukti:**
  * Buat `DropOffDetailScreen` lengkap dengan pratinjau foto, pengubah status klaim, tombol buka Google Maps (`geo:` Intent), dan fitur *share* teks + foto via `FileProvider`.
* **Milestone 5 — Polish UI Lapangan, Backup Data & Build APK:**
  * Uji coba alur penuh secara offline di perangkat Android fisik, tambahkan ekspor backup JSON/CSV, dan generate signed/debug `.apk` untuk pemakaian harian.