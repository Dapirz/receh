# Receh

Pencatat uang pribadi untuk Android. Urutan mencatatnya mengikuti kebiasaan di Money Manager, tampilannya memakai warna lembaran rupiah. Semua data ada di HP, tanpa izin internet.

## Susunan

| File | Isi |
|---|---|
| `Model.kt` | Data dan semua hitungan (saldo, saran, rata-rata, format rupiah), tanpa Android |
| `Data.kt` | Database SQLite. Uang disimpan sebagai bilangan bulat sen |
| `Impor.kt` | Baca cadangan Money Manager (.sqlite), rapikan nama kategori, ekspor CSV |
| `Cadangan.kt` | Periksa dan pulihkan cadangan Receh |
| `Pengingat.kt` | Alarm harian dan notifikasi |
| `Vm.kt` | Keadaan aplikasi, isian form, simpan dan urungkan |
| `ui/` | Layar, form, lembar bawah, tema |
| `backdrop/` | Efek kaca dari AndroidLiquidGlass (Kyant, Apache 2.0) |

## Aturan yang gampang terlupa

- Saran catatan hanya dari yang pernah dicatat di akun itu. Tidak ada saran bawaan.
- Penyesuaian saldo mengubah saldo, tapi tidak dihitung sebagai pemasukan atau pengeluaran.
- Impor mengenali catatan dari `sumber_uid`, jadi aman diulang. Catatan yang dihapus hanya ditandai (`dihapus = 1`) supaya tidak muncul lagi saat impor ulang.
- Dari Money Manager hanya jenis 0 (masuk), 1 (keluar), dan 7 (penyesuaian) dalam rupiah yang dibaca. Sisanya dihitung dan dilaporkan, tidak ditebak.
- `contoh.sqlite` di `androidTest/assets` berisi data palsu. Jangan pernah memasukkan cadangan asli ke git.
- Pengingat memakai alarm persis, karena yang tidak persis boleh mundur sampai satu jam. Selama mode libur pengingat diam.
- Kalau skema berubah, naikkan `VERSI` di `Data.kt` dan tulis langkahnya di `onUpgrade`.
- `kunci/` berisi kunci tanda tangan dan tidak ikut git. Tanpa itu, versi baru tidak bisa dipasang di atas versi lama.
- Versi debug memakai ID `id.receh.app.uji`, jadi datanya terpisah dari aplikasi asli.

## Perintah

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleDebugAndroidTest   # lalu adb install dan am instrument, supaya data uji tidak terhapus
    ./gradlew :app:assembleRelease

Lisensi ikon dan huruf ada di `lisensi/`.
