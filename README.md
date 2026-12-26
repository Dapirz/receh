# Receh

Pencatat uang pribadi untuk Android. Urutan mencatatnya mengikuti kebiasaan di Money Manager, tampilannya memakai warna lembaran rupiah. Semua data ada di HP, tanpa izin internet.

## Susunan

| File | Isi |
|---|---|
| `Model.kt` | Data dan semua hitungan (saldo, saran, rata-rata, format rupiah), tanpa Android |
| `Data.kt` | Database SQLite. Uang disimpan sebagai bilangan bulat sen |
| `Vm.kt` | Keadaan aplikasi, isian form, simpan dan urungkan |
| `ui/` | Layar, form, lembar bawah, tema |
| `backdrop/` | Efek kaca dari AndroidLiquidGlass (Kyant, Apache 2.0) |

## Aturan yang gampang terlupa

- Saran catatan hanya dari yang pernah dicatat di akun itu. Tidak ada saran bawaan.
- Penyesuaian saldo mengubah saldo, tapi tidak dihitung sebagai pemasukan atau pengeluaran.
- Kalau skema berubah, naikkan `VERSI` di `Data.kt` dan tulis langkahnya di `onUpgrade`.
- `kunci/` berisi kunci tanda tangan dan tidak ikut git. Tanpa itu, versi baru tidak bisa dipasang di atas versi lama.
- Versi debug memakai ID `id.receh.app.uji`, jadi datanya terpisah dari aplikasi asli.

## Perintah

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleRelease

Lisensi ikon dan huruf ada di `lisensi/`.
