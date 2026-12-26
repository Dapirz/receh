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

    @Before fun buka() { ctx.deleteDatabase("tes.db"); d = Data(ctx, "tes.db") }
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
        d.hapus(a.akun.id, id)
        assertEquals(0, d.buku(akun(0)).catatan.size)
        d.tambah(a.akun.id, lama)
        d.close(); d = Data(ctx, "tes.db")
        assertEquals(lama, d.buku(akun(0)).catatan.single())
    }

    @Test fun databaseMenolakYangSalah() {
        val a = d.buku(akun(0)); val i = a.akun.id
        assertThrows(SQLiteConstraintException::class.java) { d.tambah(i, c(a, 0)) }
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
}
