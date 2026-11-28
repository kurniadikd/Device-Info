Aplikasi yang ada di video (**Device Info**) menggunakan arsitektur UI klasik Android yang sangat rapi dan modular: **Single-Shell Navigation** berbasis *Top Scrollable Tabs* (`TabLayout` + `ViewPager2` jika pakai XML, atau `ScrollableTabRow` + `HorizontalPager` jika pakai Jetpack Compose).

Berikut adalah analisis detail alur UI, struktur *tree* navigasi, serta pola komponen yang bisa Anda jadikan blueprint untuk membuat APK serupa.

---

### 1. Analisis Struktur Utama (App Shell)

Sebelum masuk ke tiap tab, perhatikan kerangka luarnya (*outer shell*) yang selalu menempel di atas:
1. **Top App Bar (Dinamis/Kontekstual):**
   * **Default (Tab 1–13 & 15):** Judul `"Device Info"`, ikon **Bintang** (Rating/Favorit/Pro), dan ikon **Titik Tiga** (Menu Pengaturan, Ekspor Laporan, Tema, dll.).
   * **Kontekstual (khusus Tab `Aplikasi` di menit 01:40):** App Bar otomatis memunculkan ikon **Cari (Search)** dan **Filter/Urutkan (Sort)** karena daftar aplikasi jumlahnya ratusan.
2. **Scrollable Tab Bar (15 Tab Horizontal):**
   * Mendukung geser (*swipe*) antar halaman secara langsung di area konten maupun klik langsung pada tab.
   * Indikator tab aktif menggunakan gaya *pill/chip* berwarna hijau lembut (Material 3 / Material You *filled indicator*).
3. **Banner Iklan & Monetasinya (Opsional):**
   * Terdapat kartu CTA permanen di `Dasbor` (*"Donasi / Hilangkan Iklan"*) dan *Native Ad* di tengah daftar pada tab `Baterai`, `Memori`, dan `Tes`.

---

### 2. Pohon Alur UI Lengkap (UI Navigation Tree)

Berikut adalah *tree* lengkap alur navigasi dari layar utama hingga sub-halaman, *expandable list*, dan *system intent* yang terlihat di video:

```text
MainActivity (App Shell)
├── TopAppBar
│   ├── [Global] Ikon Bintang (Favorit / Review / Pro)
│   ├── [Global] Menu Titik Tiga ──▶ Settings / Export Report / About
│   └── [Khusus Tab Aplikasi] Search Bar & Sort/Filter Dialog
│
└── Scrollable Tab Bar (15 Tab Utama)
    │
    ├── 1. Dasbor (Ringkasan & Navigasi Cepat)
    │   ├── Card RAM Live (Grafik Real-time + %)
    │   ├── Grid Status CPU (Core 0–7 Live MHz)
    │   ├── Banner Donasi ──▶ Halaman/Dialog Pembelian (Remove Ads)
    │   ├── Quick Card: Tes (0/16) ──▶ [Pindah ke Tab 15: Tes]
    │   ├── Quick Card: Tampilan ──▶ [Pindah ke Tab 8: Tampilan]
    │   ├── Action Row (3 Tombol)
    │   │   ├── Peralatan ──▶ Sub-menu Tools (Info/Shortcut)
    │   │   ├── Menganalisa ──▶ Halaman App Analyzer
    │   │   └── Bagikan ──▶ Android Share Sheet (Export Spec)
    │   ├── Card Penyimpanan Internal ──▶ [Pindah ke Tab 9: Memori]
    │   ├── Card Baterai ──▶ [Pindah ke Tab 5: Baterai]
    │   └── Bottom Grid: Sensor & Semua Aplikasi ──▶ [Pindah ke Tab 13 / Tab 14]
    │
    ├── 2. Perangkat (Identitas Hardware)
    │   ├── Hero Card (Foto + Model + Badge Terverifikasi)
    │   ├── Banner Info (Dismissible via tombol "Mengerti")
    │   ├── List Spesifikasi Dasar (Model, Board, Build Fingerprint, dll.)
    │   ├── Tombol CTA "Memberikan ijin" ──▶ Runtime Permission Dialog (Phone/Network)
    │   └── List Spesifikasi Jaringan/eSIM (Terbuka penuh setelah izin diberikan)
    │
    ├── 3. Sistem (OS & Keamanan)
    │   ├── Hero Card (Logo OS, Nama Versi, API Level)
    │   ├── List Info Sistem (MIUI/OS, Security Patch, Kernel, Uptime Live, dll.)
    │   │   └── Item "Ekstensi SDK (Lihat >>)" ──▶ Modal/Dialog Detail Ekstensi SDK
    │   └── Card DRM (Widevine CDM, L1, HDCP)
    │
    ├── 4. CPU (Prosesor & GPU)
    │   ├── Hero Card (Logo SoC, Arsitektur Core, Fabrikasi)
    │   └── List Detail (Governor, Rentang Frekuensi, GPU Renderer, Versi OpenGL)
    │
    ├── 5. Baterai (Telemetry Daya)
    │   ├── Hero Live Card (Grafik Arus mA, Daya W, Suhu °C)
    │   ├── List Detail Baterai (Kesehatan, Kapasitas Sistem vs Perkiraan, Voltase)
    │   └── Floating Action Button (FAB) ──▶ Shortcut Pengaturan Baterai / Info Charging
    │
    ├── 6. Jaringan (Wi-Fi / Seluler Aktif)
    │   ├── Hero Card (IP Lokal, Chip Wi-Fi, Frekuensi, Kecepatan Link)
    │   ├── Action Chips Row
    │   │   ├── Penggunaan ──▶ Sub-halaman / System Data Usage
    │   │   ├── IP Publik ──▶ Dialog/Fetch Public IP (API Call)
    │   │   └── Perangkat ──▶ Sub-halaman LAN Device Scanner
    │   └── List Detail Jaringan (IPv6, Gateway, DNS, Subnet, Ch)
    │
    ├── 7. Konektivitas (Kemampuan Hardware Koneksi)
    │   ├── Card Wi-Fi (Dukungan 5GHz/6GHz/Wi-Fi Direct)
    │   ├── Card Bluetooth ──▶ Tombol "Aktifkan Bluetooth" (System Intent/Toggle)
    │   ├── Card NFC (Status & NFC Aman)
    │   ├── Card Ultra Wide Band (UWB)
    │   └── Card USB (Host/OTG, Aksesori, USB Debugging)
    │
    ├── 8. Tampilan (Layar & Visual)
    │   ├── Hero Card (Resolusi, Ukuran Inci, Refresh Rate)
    │   └── List Detail (PPI/DPI, Skala Font, Daftar Refresh Rate, HDR/Dolby Vision)
    │
    ├── 9. Memori (RAM, Storage, ZRAM)
    │   ├── Card Memori/RAM (Progress Bar + Rincian Aplikasi/Cache/Sistem)
    │   ├── Card Penyimpanan Internal ──▶ [Klik di 00:38] System Intent (Pengaturan Ruang Penyimpanan Android)
    │   ├── Card Swap / Zram
    │   └── Card Penyimpanan Eksternal (SD Card)
    │
    ├── 10. Kamera (Kemampuan Sensor Kamera)
    │   ├── Selector Grid (Kamera Belakang 12 MP vs Depan 4 MP) ──▶ Switch Data Kamera di Bawahnya
    │   ├── Banner Catatan API ("Harap Baca Ini")
    │   └── List Parameter Camera2 API (Fokus, Bukaan/Aperture, ISO, Resolusi yang Didukung, dll.)
    │
    ├── 11. Codec (Media Decoder & Encoder)
    │   ├── Hero Card Hardware Support + Toggle Switch [Dekoder | Enkoder]
    │   ├── Chip Status Cepat (AV1, HEVC, VP9, H.264, DV, VVC)
    │   ├── Filter Chips [Semua | Video | Audio]
    │   └── List Codec (Nama Codec, Driver OMX/C2, Badge HW/SW)
    │
    ├── 12. Panas (Sensor Termal)
    │   ├── Hero Card (Suhu Utama + Jumlah Sensor)
    │   └── Accordion Cards per Kategori (CPU, GPU, Memori, Baterai, Kamera, Lainnya)
    │       └── Tombol "Tampilkan semua / lebih sedikit" ──▶ Expand/Collapse List Sensor
    │
    ├── 13. Sensor (Hardware Sensor)
    │   ├── Banner Total Sensor (42 Sensor)
    │   └── List Sensor Cards ──▶ [Klik Item] Sub-halaman Live Data & Grafik Sensor
    │
    ├── 14. Aplikasi (Manajer & Analyzer Aplikasi)
    │   ├── Sub-Header Controls
    │   │   ├── Filter Chips [Pengguna | Sistem | Semua] + Counter Badge (103)
    │   │   └── Tombol "Menganalisa" ──▶ Halaman Statistik Target SDK / Arsitektur APK
    │   └── List Aplikasi (Ikon, Nama, Package, Versi, Ukuran) ──▶ [Klik Item] Halaman Detail APK (Izin, Ekstrak APK, Buka Info Sistem)
    │
    └── 15. Tes (Diagnostik Hardware)
        ├── Bagian Otomatis ──▶ Alur Tes Otomatis Berurutan
        └── Bagian Interaktif (16 Item: Tampilan, Multisentuh, Senter, Speaker, Sidik Jari, dll.)
            └── [Klik Item] ──▶ Layar Tes Khusus (Fullscreen/Interactive) + Update Status Lulus/Gagal
```

---

### 3. Analisis Pola Desain Komponen (Agar Mudah Dibangun)

Meskipun ada 15 tab, Anda **tidak perlu mendesain 15 layout dari nol**. Jika dibedah secara teknis, seluruh aplikasi ini hanya memakai **4 template UI utama**:

1. **Template A: Dashboard & Live Telemetry (`Dasbor`, `Baterai`, `Panas`)**
   * Menggunakan kartu dengan **grafik real-time** (garis/area), progress bar melingkar/horizontal, dan grid angka yang berubah tiap detik (menggunakan `Flow` / `Handler` / *polling* tiap 1000ms).
   * Pada tab `Panas`, gunakan komponen *Expandable Card* (RecyclerView dengan *payload/state* `isExpanded`) agar daftar puluhan sensor tidak membuat halaman terlalu panjang di awal.

2. **Template B: Hero Card + Key-Value List (`Perangkat`, `Sistem`, `CPU`, `Jaringan`, `Konektivitas`, `Tampilan`)**
   * Bagian paling atas selalu berupa **Hero Card** berwarna aksen lembut (hijau pastel) berisi logo/ikon besar + 3–4 info kunci.
   * Di bawahnya hanya berupa **daftar `Label` (kiri/atas, warna redup) dan `Value` (bawah/kanan, warna terang)** yang dibungkus dalam *Card* berkelompok. Ini sangat mudah dibuat dengan satu komponen *reusable* bernama misalnya `SpecItemRow(label, value)`.

3. **Template C: Selector/Filter + Dynamic List (`Kamera`, `Codec`, `Aplikasi`)**
   * Ada **kontrol pemilih di atas** (seperti *segmented button* Dekoder/Enkoder di `Codec`, pilihan kamera Depan/Belakang di `Kamera`, atau tab Pengguna/Sistem di `Aplikasi`).
   * Saat pemilih diklik, daftar di bawahnya langsung di-filter atau di-render ulang tanpa pindah halaman.

4. **Template D: Actionable List / Master-Detail (`Sensor`, `Tes`, `Memori`)**
   * Setiap baris daftar bersifat **interaktif** (punya panah `>`, tanda `?`, atau merespons klik).
   * Contoh menarik di menit **00:38** pada tab `Memori`: mengklik kartu *Penyimpanan Internal* memicu Android *System Intent* (`Settings.ACTION_INTERNAL_STORAGE_SETTINGS`) untuk membuka pengaturan penyimpanan bawaan HP.

---

### 4. Saran Rencana Pengembangan (Jika Anda Mau Membuat APK-nya)

Jika Anda berencana membuat versi yang **sama atau lebih lengkap**:

1. **Gunakan Jetpack Compose atau ViewPager2:**
   * Jika memakai **Jetpack Compose**, kombinasi `Scaffold` + `ScrollableTabRow` + `HorizontalPager` adalah cara tercepat membuat navigasi 15 tab seperti ini.
   * Buat satu *Composable* serbaguna seperti `InfoCard` dan `KeyValueRow` sehingga tab `Perangkat`, `Sistem`, `CPU`, `Tampilan`, dan `Konektivitas` bisa selesai sangat cepat.
2. **Perhatikan Performa Loading (Lazy Loading):**
   * Terlihat di tab `Aplikasi` (menit 01:40–01:43), ada indikator *loading* animasi selama ~3 detik saat membuka tab. Hal ini disengaja agar `PackageManager` tidak membuat UI macet (*freeze*).
   * Gunakan `offscreenPageLimit` secukupnya dan muat data berat (seperti daftar 400+ aplikasi, daftar Codec, dan baca file `/sys/class/thermal`) secara **asinkron** di *background thread* (`Dispatchers.IO`) hanya ketika tab tersebut dibuka (*lazy initialization*).
3. **Ide Pengembangan Agar "Lebih Lengkap":**
   * Di tab **Dasbor**, Anda bisa menambahkan *shortcut* cepat ke tes sensor atau status *Root/SafetyNet/Play Integrity*.
   * Di tab **Aplikasi**, pada halaman detail tiap aplikasi, tambahkan fitur **Export/Backup APK**, **Manifest Viewer**, dan **Permission Analyzer** (mendeteksi aplikasi mana yang akses kamera/mikrofon).
   * Di tab **Tes**, Anda bisa menambahkan tes **Compass/Magnetometer**, **GPS Lock Test**, dan **Dead Pixel / Ghost Touch Test** yang lebih interaktif.

Apakah Anda berencana membuatnya menggunakan **Kotlin (Jetpack Compose / XML)** atau framework *cross-platform* (seperti Flutter)? Jika ingin, saya bisa buatkan kerangka kode *Navigation Shell* (AppBar + 15 Tab + Template Card)-nya.