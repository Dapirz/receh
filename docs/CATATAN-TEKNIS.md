# Catatan teknis Receh

## Susunan

| File | Isi |
|---|---|
| `Model.kt` | Data dan semua hitungan (saldo, saran, rata-rata, format rupiah), tanpa Android |
| `Data.kt` | Database SQLite. Uang disimpan sebagai bilangan bulat sen |
| `Ucapan.kt` | Mengubah ucapan atau ketikan jadi beberapa isian (nominal, tanggal, dompet, keterangan) |
| `ui/Suara.kt` | Buka suara (tahan tombol +), jendela suara Google, dan daftar "Catat cepat" |
| `Impor.kt` | Baca cadangan Money Manager (.sqlite), rapikan nama kategori, ekspor CSV |
| `Kalkulator.kt` | Hitungan kalkulator di form: urutan kali dan bagi, pembulatan ke rupiah. Tanpa Android |
| `Cadangan.kt` | Periksa dan pulihkan cadangan Receh |
| `CadanganOtomatis.kt` | Satu file di Download/Receh lewat MediaStore, ditulis saat aplikasi ditinggalkan. File lama dihapus setelah yang baru selesai; ditahan kalau catatannya susut lebih dari setengah. Setelah Receh dipasang ulang, file lama bukan milik Receh lagi, jadi tidak ikut dihapus |
| `Pengingat.kt` | Alarm harian dan notifikasi |
| `Ulang.kt` | Pola berulang, filter, dan pencarian, tanpa Android |
| `CatatOtomatis.kt` | Mencatat yang berulang di latar belakang dan notifikasinya |
| `Tag.kt` | Merapikan nama tag, mencari yang sudah ada, dan urutannya, tanpa Android |
| `Kunci.kt` | PIN aplikasi: menyimpan, memeriksa, dan jeda setelah salah berkali-kali |
| `Foto.kt` | Mengecilkan foto sebelum disimpan |
| `Bahasa.kt` | Pilihan bahasa (bawaannya ikut HP), `tr("teks", "text")` untuk semua teks di layar |
| `Nominal.kt` | Sembunyikan nominal. `rp()` dan `ribuan()` menyamarkan sendiri, `rpAsli()` hanya untuk angka yang sedang diketik, `ribu()` untuk banyaknya sesuatu. Di dalam `remember`, `Nominal.tutup` harus ikut jadi kunci. Pesan yang memuat nominal dikirim sebagai `beri({ ... })` supaya ikut tersamar, dan notifikasi yang sudah tampil diganti oleh `CatatOtomatis.samarkan` |
| `Vm.kt` | Keadaan aplikasi, isian form, simpan dan urungkan |
| `ui/` | Layar, form, lembar bawah, tema |
| `ui/Kunci.kt` | Layar kunci, lembar atur PIN, dan sidik jari atau wajah |
| `ui/Tag.kt`, `ui/Talangan.kt`, `ui/Titipan.kt` | Lembar dan rincian tag, talangan teman, dan uang titipan |
| `ui/Kaca.kt` | Menu bawah dan tombol tambah, dengan atau tanpa efek kaca |
| `ui/Grafik.kt` | Perjalanan saldo: grafik saldo harian dan sisa tiap bulan, dibuka dari layar Saldo |
| `ui/Hitung.kt` | Layar kalkulator di atas form. Terbuka selama `Isian.kalkulator` terisi |
| `backdrop/` | Efek kaca dari AndroidLiquidGlass (Kyant, Apache 2.0), disalin dari Artefact. Lihat `backdrop/NOTICE` |

## Aturan yang gampang terlupa

- Saran catatan hanya dari yang pernah dicatat di akun itu. Tidak ada saran bawaan.
- Talangan teman ada di tabel `talangan`, terpisah dari `catatan`. Mengurangi saldo dompet yang membayar, dan menambah saldo dompet penerima (`lunas_ke`) saat dibayar, tapi tidak dihitung sebagai pengeluaran atau pemasukan. Bayar sebagian memecah barisnya jadi dua.
- Uang titipan ada di tabel `titipan`: diterima (`in`), dibelanjakan (`out`), dan dikembalikan (`back`). Ikut di saldo dompetnya, tapi bukan pemasukan atau pengeluaran. `dompet` kosong berarti uangnya sudah terhitung di saldo sebelum dicatat. Bagian teman yang punya titipan dipotong dari situ dulu lewat `Buku.bagi`, dan kurangnya jadi talangan. Sisa per orang tidak boleh minus, dijaga oleh `cekTitipan` di `Data`. Catatan berulang yang diganti menjadi titipan atau talangan ikut berhenti berulang (`hapusDiganti`).
- Tag disimpan di kolom `tag` pada `catatan` dan `ulang`, namanya dipisah baris baru. Tabel `tag` hanya menyimpan urutan dan tag yang belum dipakai, jadi daftar lengkapnya selalu dari `semuaTag()`. Transfer tidak punya tag.
- Subkategori ada di tabel `sub`, dan catatannya menunjuk lewat kolom `sub` pada `catatan` dan `ulang`. Kolom `kategori` tetap terisi kategori utamanya, jadi hitungan per kategori tidak perlu tahu soal sub. `sub` harus selalu milik `kategori` yang sama: di form, ganti keduanya lewat `Isian.pilihKategori`. Menghapus sub hanya mengosongkan kolom itu, dan bisa diurungkan.
- `saldoHarian` baru dihitung setelah Perjalanan saldo dibuka (`Rinci.Saldo`), jangan ditaruh di `Buku`. Hari terakhirnya harus sama dengan jumlah `Buku.saldo`, dijaga oleh tes. Grafik yang panjang diringkas oleh `titik` tanpa membuang puncak dan dasarnya.
- PIN disimpan sebagai hash PBKDF2 dengan garam di setelan, bukan di database, jadi tidak ikut cadangan. Kunci hanya menutup layar: isi layarnya baru dibuat setelah dibuka pertama kali, dan terkunci lagi setelah ditinggal 30 detik (`TENGGANG`).
- Penyesuaian saldo mengubah saldo, tapi tidak dihitung sebagai pemasukan atau pengeluaran.
- Impor mengenali catatan dari `sumber_uid`, jadi aman diulang. Catatan yang dihapus hanya ditandai (`dihapus = 1`) supaya tidak muncul lagi saat impor ulang.
- Dari Money Manager hanya jenis 0 (masuk), 1 (keluar), dan 7 (penyesuaian) dalam rupiah yang dibaca. Sisanya dihitung dan dilaporkan, tidak ditebak.
- `contoh.sqlite` di `androidTest/assets` berisi data palsu. Jangan pernah memasukkan cadangan asli ke git.
- Pengingat memakai alarm persis, karena yang tidak persis boleh mundur sampai satu jam. Selama mode libur pengingat diam.
- Catatan berulang dicatat oleh alarm pukul 07.00 atau saat aplikasi dibuka, mana yang lebih dulu, dengan tanggal aslinya. Tidak bergantung pada notifikasi atau mode libur.
- Tanggal berulang selalu dihitung dari `mulai`, bukan dari catatan terakhir, supaya tanggal 31 tidak bergeser permanen ke 28.
- Mengubah pola lewat sebuah catatan ikut membawa isian yang diubah di catatan itu. Tanpa mengubah pola, aturannya tidak tersentuh.
- Foto disimpan di tabel `foto` di database yang sama, jadi ikut ke cadangan. Ukurannya harus di bawah 2 MB karena batas baca SQLite di Android.
- Semua gerakan memakai kurva `Halus` dan indikasi tekan di `ui/Gerak.kt`. Durasinya dikali 0,75 oleh `Tempo`, lalu ikut skala animasi di pengaturan HP. Angka di `tween` ditulis dalam durasi penuh. Batang dan angka dianimasikan saat menata atau menggambar (`tumbuh`, `memanjang`, `selebar`), bukan dengan menyusun ulang isinya tiap bingkai.
- Tombol tambah menyingkir saat daftar digulir turun (`Sembunyi` di `ui/Gerak.kt`). Dengan TalkBack tombolnya tetap di tempat.
- Simpan di form selalu bisa ditekan. `Isian.kurang` menentukan bagian mana yang dibuka kalau belum lengkap.
- Geseran mendatar yang dimulai di grafik harian memilih hari. Di luar grafik, geseran mengganti bulan.
- Ganti tampilan di layar Catatan harus mengembalikan gulirannya sebelum daftar ditata (`requestScrollToItem`). Dengan `scrollToItem`, baris yang sedang menghilang tertinggal dan menumpuk.
- Perbandingan dengan bulan lalu (`banding`) hanya sampai tanggal yang sama selama bulannya masih berjalan.
- `baseline-prof.txt` membuat kode dikompilasi lebih awal. Setelah `adb install`, profilnya baru terpakai saat Android mengoptimalkan aplikasi, atau lewat `adb shell cmd package compile -m speed-profile -f id.receh.app` setelah aplikasi sekali dibuka.
- Dompet yang digabung tidak dihapus barisnya (`arsip = 2`), supaya bisa diurungkan. Dompet tersembunyi (`arsip = 1`) muncul lagi sendiri kalau saldonya tidak nol. Untuk pilihan di layar pakai `dompetAktif`, bukan `dompet`.
- Koreksi nama di daftar catat cepat disimpan di setelan, kunci `ingatan_<id akun>`, bukan di database. Jadi tidak ikut cadangan, dan dihapus kalau akunnya dikosongkan.
- `kategori.ikon` berisi kunci dari `IKON`, atau langsung emoji pilihan pengguna. Emoji digambar oleh huruf di HP, jadi tampilannya beda tiap merek.
- Warna baru ditulis lewat `W`, dan harus cocok di tema terang juga. Tulisan di atas lembaran uang pakai `W.DiUang`. Keterbacaan semua warna sendiri dijaga oleh tes.
- Database yang rusak tidak pernah dihapus otomatis: layar gagal buka menawarkan coba lagi atau pulihkan cadangan.
- Cadangan tanpa akun, atau dengan akun tanpa dompet aktif, ditolak oleh `periksa` sebelum ada yang diganti. Kalau baru ketahuan di `pulihkan`, data yang sekarang dikembalikan.
- Koneksi di luar layar, misalnya alarm, dibuka lewat `Data.sendiri`, supaya bergiliran dengan pemulihan cadangan.
- Yang bergantung pada saldo atau aturan berulang dihitung di `Data`, bukan dari isi layar, karena alarm bisa mencatat selagi aplikasi terbuka.
- Yang mencocokkan saldo memakai `jalankan(ulangDulu = true)`, supaya catatan berulang yang jatuh tempo masuk sebelum selisihnya dihitung.
- Semua teks yang dilihat pengguna ditulis lewat `tr(...)`. Nama tabel, kunci setelan, dan nilai di database tidak boleh lewat `tr`. Nama kategori awal ikut bahasa saat akun dibuat, sesudah itu milik pengguna. Saat impor, `cocokkanKategori` memasangkan nama yang maksudnya sama (Food dan Makan), tapi dua nama berbeda di satu file tidak pernah digabung.
- Akun mulai dari satu, paling banyak lima (`MAKS_AKUN`). Menghapus atau mengosongkan akun membuang isinya dan tidak bisa diurungkan. Akun yang dikosongkan kembali ke dompet dan kategori awal, dan boleh diimpori file yang sama lagi.
- Kalau skema berubah, naikkan `VERSI` di `Data.kt` dan tulis langkahnya di `onUpgrade`.
- `kunci/kunci.properties` tidak ikut git. Isinya `sandi` dan, kalau kuncinya ditaruh di luar proyek, `berkas` (lokasi file `.p12`; bawaannya `kunci/receh.p12`). Tanpa itu, versi baru tidak bisa dipasang di atas versi lama.
- Versi debug memakai ID `id.receh.app.uji`, jadi datanya terpisah dari aplikasi asli.

## Perintah

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleDebugAndroidTest   # lalu adb install dan am instrument, supaya data uji tidak terhapus
    ./gradlew :app:assembleRelease

