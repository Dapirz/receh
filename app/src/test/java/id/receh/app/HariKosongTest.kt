package id.receh.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HariKosongTest {
    private val kini = LocalDate.of(2026, 12, 27)
    private fun c(lalu: Int, ulang: Long? = null) = Catatan(lalu.toLong(), Jenis.Keluar, kini.minusDays(lalu.toLong()), 100, 1, 1, null, "", "", ulang)
    private fun buku(vararg lalu: Int, libur: List<Libur> = emptyList(), ulang: List<Int> = emptyList()) =
        Buku(Akun(1, "A", 0), listOf(Dompet(1, "Cash")), emptyList(), (lalu.map { c(it) } + ulang.map { c(it, 1) }).sortedByDescending { it.tgl }, libur, emptyList())
    private fun lalu(b: Buku, dicek: Int? = null) = b.hariKosong(kini, dicek?.let { kini.minusDays(it.toLong()) })?.hari?.map { java.time.temporal.ChronoUnit.DAYS.between(it, kini).toInt() }

    @Test fun `hari ini belum dihitung, dan yang lengkap tidak ditanya`() {
        assertEquals(null, lalu(buku(1, 2, 3, 4, 5, 6, 7, 8))); assertEquals(null, lalu(buku())); assertEquals("baru mulai hari ini", null, lalu(buku(0)))
    }

    @Test fun `kemarin dan sela`() {
        assertEquals(listOf(1), lalu(buku(0, 2, 3, 4, 5, 6, 7, 8))); assertEquals(listOf(4, 1), lalu(buku(2, 3, 5, 6, 7, 8)))
        assertEquals("sela yang lama dibiarkan", null, lalu(buku(1, 2, 3, 4, 5, 6, 7, 20)))
    }

    @Test fun `lama tidak mencatat`() {
        val k = buku(20, 21).hariKosong(kini, null)!!
        assertEquals(19, k.hari.size); assertEquals(kini.minusDays(19), k.sejak); assertEquals(false, k.sudahMencatat)
        assertEquals(true, buku(0, 20).hariKosong(kini, null)!!.sudahMencatat); assertEquals("kemarin ada", null, buku(1, 3, 8).hariKosong(kini, null)!!.sejak)
    }

    @Test fun `sudah dipastikan, libur, dan catatan berulang`() {
        assertEquals(null, lalu(buku(2, 8), dicek = 1)); assertEquals(listOf(1), lalu(buku(8), dicek = 2))
        assertEquals("masih libur", null, lalu(buku(8, libur = listOf(Libur(1, kini.minusDays(5), null)))))
        assertEquals("libur yang selesai", listOf(1), lalu(buku(4, 5, 6, 7, 8, libur = listOf(Libur(1, kini.minusDays(3), kini.minusDays(2))))))
        val baru = c(1, 9)
        val b = Buku(Akun(1, "A", 0), listOf(Dompet(1, "Cash")), emptyList(), listOf(baru) + (2..8).map { c(it) }, emptyList(), emptyList(), listOf(Ulang(9, Pola.Bulan1, baru.tgl, baru.tgl, baru)))
        assertEquals("pengulangan yang dibuat hari itu ditulis pengguna sendiri", null, lalu(b))
        assertEquals("berulang bukan tanda mencatat", listOf(1), lalu(buku(2, 3, 4, 5, 6, 7, 8, ulang = listOf(1))))
    }
}
