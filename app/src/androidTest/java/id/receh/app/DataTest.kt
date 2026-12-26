package id.receh.app

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DataTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var d: Data
    private val kini = LocalDate.of(2026, 12, 26)

    @Before fun buka() { ctx.deleteDatabase("tes.db"); ctx.deleteDatabase("tes2.db"); d = Data(ctx, "tes.db") }
    @After fun tutup() { d.close(); ctx.deleteDatabase("tes.db") }

    private fun akun(i: Int) = d.akun()[i].first
    private fun c(b: Buku, sen: Long, nama: String = "Sarapan", j: Jenis = Jenis.Keluar, ke: Long? = null) =
        Catatan(0, j, kini, sen, if (j == Jenis.Keluar) b.kategori.first().id else null, b.dompet.first().id, ke, nama, "")

    @Test fun duaAkunTerpisah() {
        val a = d.buku(akun(0)); val b = d.buku(akun(1))
        d.tambah(a.akun.id, c(a, 15_000_00))
        assertEquals(1, d.buku(akun(0)).catatan.size)
        assertEquals(0, d.buku(akun(1)).catatan.size)
        assertEquals(1, saran(d.buku(akun(0)).catatan, Jenis.Keluar, "sar").size)
        assertEquals(0, saran(d.buku(akun(1)).catatan, Jenis.Keluar, "sar").size)
        assertEquals(14, b.kategori.count { it.jenis == Jenis.Keluar })
        assertEquals(listOf(1, 0), d.akun().map { it.second })
        assertThrows(IllegalStateException::class.java) { d.hapus(b.akun.id, d.buku(akun(0)).catatan.first().id) }
    }

    @Test fun ubahHapusKembalikanDanBukaUlang() {
        val a = d.buku(akun(0))
        val id = d.tambah(a.akun.id, c(a, 17_133_33))
        val lama = d.buku(akun(0)).catatan.single()
        d.ubah(a.akun.id, lama.copy(sen = 5_00, ket = "it's \"ok\" 🍜"))
        assertEquals("it's \"ok\" 🍜", d.buku(akun(0)).catatan.single().ket)
        val sebelumHapus = d.buku(akun(0)).catatan.single()
        assertEquals(5_00L, sebelumHapus.sen)
        d.hapus(a.akun.id, id)
        assertEquals(0, d.buku(akun(0)).catatan.size)
        d.hapus(a.akun.id, id, false)
        d.close(); d = Data(ctx, "tes.db")
        assertEquals(sebelumHapus, d.buku(akun(0)).catatan.single())
    }

    @Test fun databaseMenolakYangSalah() {
        val a = d.buku(akun(0)); val i = a.akun.id
        assertThrows(SQLiteConstraintException::class.java) { d.tambah(i, c(a, -1)) }
        assertThrows(SQLiteConstraintException::class.java) { d.tambah(i, c(a, 100, j = Jenis.Transfer, ke = a.dompet.first().id)) }
        assertThrows(SQLiteConstraintException::class.java) { d.tambah(i, c(a, 100).copy(dompet = 999)) }
        d.tambah(i, c(a, 100))
        assertThrows(SQLiteConstraintException::class.java) { d.hapusDompet(a.dompet.first().id) }
        assertThrows(SQLiteConstraintException::class.java) { d.tambahDompet(i, "cash") }
    }

    @Test fun libur() {
        val a = d.buku(akun(0)); val i = a.akun.id
        d.mulaiLibur(i, kini.minusDays(5))
        val aktif = d.buku(akun(0)).liburAktif!!
        // penyesuaian gagal: libur juga tidak boleh berakhir
        assertThrows(SQLiteConstraintException::class.java) { d.akhiriLibur(i, aktif, kini, c(a, 1, j = Jenis.Sesuai).copy(dompet = 999)) }
        assertEquals(aktif, d.buku(akun(0)).liburAktif)
        d.akhiriLibur(i, aktif, kini, c(a, -700_00, "Selesai libur", Jenis.Sesuai))
        val b = d.buku(akun(0))
        assertNull(b.liburAktif)
        assertEquals(kini.minusDays(1), b.libur.single().selesai)
        assertEquals(-700_00L, b.saldo[a.dompet.first().id])
        d.mulaiLibur(i, kini)
        d.akhiriLibur(i, d.buku(akun(0)).liburAktif!!, kini, null)
        assertEquals("mulai dan selesai di hari yang sama tidak meninggalkan jejak", 1, d.buku(akun(0)).libur.size)
    }

    @Test fun sepuluhRibuCatatanTetapCepat() {
        val a = d.buku(akun(0)); val db = d.writableDatabase
        db.beginTransaction()
        repeat(10_000) { n -> d.tambah(a.akun.id, c(a, 1_000_00L + n, "Nama ${n % 300}").copy(tgl = kini.minusDays(n / 8L))) }
        db.setTransactionSuccessful(); db.endTransaction()
        val t = System.nanoTime()
        val b = d.buku(akun(0))
        saran(b.catatan, Jenis.Keluar, "nama 1")
        val ms = (System.nanoTime() - t) / 1_000_000
        android.util.Log.i("Receh", "10.000 catatan: $ms ms")
        assertEquals(10_000, b.catatan.size)
        assert(ms < 3000) { "$ms ms" }
    }

    private fun contoh() = salinDatabase(ctx, InstrumentationRegistry.getInstrumentation().context.assets.open("contoh.sqlite"))

    @Test fun imporContohPersisDanTidakGanda() {
        val f = contoh(); val isi = bacaMoneyManager(f); hapusSementara(f)
        val a = akun(0)
        val h = d.impor(a, isi)
        assertEquals(10, h.baru); assertEquals(1, h.terhapus); assertEquals(1, h.takDikenal)
        assertEquals(1_250_000_00L, h.masuk); assertEquals(156_133_33L, h.keluar)
        val saldo = h.saldo.associate { it.first.nama.lowercase() to it.second }
        assertEquals(1_093_866_67L, saldo["cash"]); assertEquals(300_000_00L, saldo["simpanan"])
        assertEquals("akun lain tidak tersentuh", 0, d.buku(akun(1)).catatan.size)

        // yang dihapus dan diubah di Receh tidak kembali atau tertimpa saat diulang
        val c = d.buku(a).catatan.filter { it.jenis == Jenis.Keluar }
        d.hapus(a.id, c[0].id); d.ubah(a.id, c[1].copy(nama = "Diubah"))
        val ulang = d.impor(a, isi)
        assertEquals(0, ulang.baru); assertEquals(10, ulang.sudahAda)
        assertEquals(9, d.buku(a).catatan.size); assertEquals(1, d.buku(a).catatan.count { it.nama == "Diubah" })
        assertEquals("akun kedua boleh impor sendiri", 10, d.impor(akun(1), isi).baru)
    }

    @Test fun imporGagalTidakMenyisakanApaPun() {
        val f = contoh(); val isi = bacaMoneyManager(f); hapusSementara(f)
        val rusak = IsiLama(isi.catatan + isi.catatan.first().let { BarisLama("x", Jenis.Keluar, -5, it.tgl, 0, "", "", it.dompet, null) }, isi.dompet, isi.kategori, isi.tempel, 0, 0)
        assertThrows(SQLiteConstraintException::class.java) { d.impor(akun(0), rusak) }
        val b = d.buku(akun(0))
        assertEquals(0, b.catatan.size); assertEquals(1, b.dompet.size); assertEquals(18, b.kategori.size)
        assertThrows(GagalBaca::class.java) { salinDatabase(ctx, "PK bukan sqlite sama sekali".byteInputStream()) }
        assertThrows(GagalBaca::class.java) { salinDatabase(ctx, "".byteInputStream()) }
    }

    @Test fun cadangkanLaluPulihkan() {
        val a = d.buku(akun(0)); d.tambah(a.akun.id, c(a, 15_000_00)); d.namaiAkun(a.akun.id, "Kosan")
        val f = java.io.File(ctx.cacheDir, "uji-cadangan.db"); d.cadangkan(f)
        val asli = d.buku(akun(0)).catatan
        d.tambah(a.akun.id, c(a, 99_00, "Sesudah cadangan"))
        val isi = Cadangan.periksa(ctx, f.inputStream())
        assertEquals(1, isi.catatan); assertEquals("Kosan dan Akun 2", isi.akun)
        d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db")
        assertEquals(asli, d.buku(akun(0)).catatan); assertEquals("Kosan", akun(0).nama)
        // file Money Manager dan file rusak ditolak
        val mm = contoh(); assertThrows(GagalBaca::class.java) { Cadangan.periksa(ctx, mm.inputStream()) }; hapusSementara(mm)
        val potong = f.readBytes().let { it.copyOf(it.size / 2) }
        assertThrows(GagalBaca::class.java) { Cadangan.periksa(ctx, potong.inputStream()) }
        f.delete()
    }

    @Test fun naikVersiMenjagaData() {
        // database persis seperti buatan versi 0.1.0
        d.close(); ctx.deleteDatabase("tes.db")
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(ctx.getDatabasePath("tes.db"), null).use { v1 ->
            InstrumentationRegistry.getInstrumentation().context.assets.open("v1.sql").bufferedReader().readText().split(";;").filter { it.isNotBlank() }.forEach(v1::execSQL)
            v1.version = 1
        }
        d = Data(ctx, "tes.db")
        val b = d.buku(akun(0))
        assertEquals(listOf("Sarapan" to 15_000_00L), b.catatan.map { it.nama to it.sen })
        assertEquals(18, b.kategori.size); assertEquals("Food", b.kategori.first().nama)
        d.hapus(b.akun.id, b.catatan.single().id)
        assertEquals(0, d.buku(akun(0)).catatan.size)
    }

    @Test fun aturKategori() {
        val a = d.buku(akun(0)); val food = a.kategori.first()
        d.tambah(a.akun.id, c(a, 100))
        d.hapusKategori(food.id); d.hapusKategori(a.kategori[1].id)
        var b = d.buku(akun(0))
        assertEquals("yang dipakai disembunyikan", true, b.kategori(food.id)!!.arsip)
        assertNull("yang tidak dipakai dihapus", b.kategori(a.kategori[1].id))
        d.simpanKategori(a.akun.id, 0, Jenis.Keluar, "Kopi", "kopi")
        b = d.buku(akun(0)); assertEquals("Kopi", b.kategori.last().nama)
        d.urutkanKategori(b.kategori.map { it.id }.reversed())
        assertEquals("Kopi", d.buku(akun(0)).kategori.first().nama)
    }
}
