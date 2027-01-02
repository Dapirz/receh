package id.receh.app

import id.receh.app.ui.WarnaSendiri
import id.receh.app.ui.Latar
import id.receh.app.ui.Tema
import id.receh.app.ui.Sembunyi
import id.receh.app.ui.hariDi
import id.receh.app.ui.labelBulan
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.graphics.luminance
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HitunganTest {
    private val kini = LocalDate.of(2026, 12, 26)
    private val cash = Dompet(1, "Cash")
    private val simpan = Dompet(2, "Simpanan")
    private var no = 0L
    private fun c(j: Jenis, rupiah: Long, nama: String = "", tgl: LocalDate = kini, ke: Long? = null, kat: Long? = 1) = Catatan(++no, j, tgl, rupiah * 100, kat, 1, ke, nama, "")
    private fun buku(isi: List<Catatan>, libur: List<Libur> = emptyList()) =
        Buku(Akun(1, "A", 0), listOf(cash, simpan), listOf(Kategori(1, Jenis.Keluar, "Food", "makan")), isi.sortedWith(compareByDescending<Catatan> { it.tgl }.thenByDescending { it.id }), libur, emptyList())

    @Test fun `saldo menghitung semua jenis`() {
        val b = buku(listOf(c(Jenis.Sesuai, 100_000), c(Jenis.Masuk, 500_000), c(Jenis.Keluar, 75_000), c(Jenis.Transfer, 200_000, ke = 2), c(Jenis.Sesuai, -5_000)))
        assertEquals(320_000_00L, b.saldo[1])
        assertEquals(200_000_00L, b.saldo[2])
    }

    @Test fun `tanpa data tidak ada saran`() {
        assertTrue(saran(emptyList(), Jenis.Keluar, "sar").isEmpty())
        assertTrue(saran(listOf(c(Jenis.Keluar, 1, "Sarapan")), Jenis.Keluar, "  ").isEmpty())
    }

    @Test fun `saran dari jenis yang sama, depan dulu lalu tersering`() {
        val isi = buku(listOf(c(Jenis.Keluar, 1, "Makan malam"), c(Jenis.Keluar, 2, "Makan siang"), c(Jenis.Keluar, 3, "makan siang"), c(Jenis.Keluar, 4, "Uang makan"), c(Jenis.Keluar, 5, "Uang makan"), c(Jenis.Keluar, 6, "Uang makan"), c(Jenis.Masuk, 7, "Makanan dijual"))).catatan
        assertEquals(listOf("makan siang", "Makan malam", "Uang makan"), saran(isi, Jenis.Keluar, "MAK").map { it.nama })
        assertEquals("nominal dari yang terbaru", 300L, saran(isi, Jenis.Keluar, "mak").first().sen)
        assertEquals("sudah persis sama", listOf("Makan malam"), saran(isi, Jenis.Keluar, "Makan malam").map { it.nama })
    }

    @Test fun `nama yang persis sama tetap disarankan, paling atas`() {
        val isi = buku(listOf(c(Jenis.Keluar, 1, "AI"), c(Jenis.Keluar, 2, "dubai"), c(Jenis.Keluar, 3, "dubai"), c(Jenis.Keluar, 4, "Air"), c(Jenis.Keluar, 5, "Air"), c(Jenis.Keluar, 6, "👍"), c(Jenis.Keluar, 7, "Kopi 👍"), c(Jenis.Keluar, 8, "Kopi 👍"))).catatan
        for (q in listOf("AI", "ai", "AI ")) assertEquals(listOf("AI", "Air", "dubai"), saran(isi, Jenis.Keluar, q).map { it.nama })
        assertEquals(listOf("👍", "Kopi 👍"), saran(isi, Jenis.Keluar, "👍").map { it.nama })
        assertEquals(listOf("Kopi 👍"), saran(isi, Jenis.Keluar, "kopi 👍").map { it.nama })
    }

    @Test fun `rata-rata melewati libur yang kosong`() {
        val libur = listOf(Libur(1, LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 20)))
        val b = buku(listOf(c(Jenis.Keluar, 100_000, tgl = LocalDate.of(2026, 12, 1)), c(Jenis.Keluar, 70_000, tgl = LocalDate.of(2026, 12, 15))), libur)
        val r = ringkas(b, YearMonth.of(2026, 12), kini)
        assertEquals(9, r.hariLibur)
        assertEquals(10_000_00L, r.rata) // 170.000 dibagi 17 hari
    }

    @Test fun `bulan berjalan dibandingkan sampai tanggal yang sama`() {
        fun h(b: Int, t: Int) = LocalDate.of(2026, b, t)
        val b = buku(listOf(c(Jenis.Keluar, 100_000, tgl = h(11, 5)), c(Jenis.Keluar, 900_000, tgl = h(11, 28)), c(Jenis.Masuk, 1_000_000, tgl = h(11, 3)), c(Jenis.Keluar, 139_000, tgl = h(12, 4))))
        val des = YearMonth.of(2026, 12)
        banding(b, des, h(12, 5)).let { assertEquals(39, it.persen); assertEquals(5, it.sampai) }
        assertEquals("sebelum ada pembanding", null, banding(b, des, h(12, 4)).persen)
        // bulannya sudah lengkap, atau tanggalnya melewati akhir bulan lalu
        banding(b, des, h(12, 31)).let { assertEquals(-86, it.persen); assertEquals(null, it.sampai) }
        assertEquals(null, banding(b, des, h(12, 30)).sampai)
        assertEquals("bulan lama selalu penuh", null, banding(b, YearMonth.of(2026, 11), h(12, 5)).let { it.sampai ?: it.persen })
        assertEquals(0, banding(buku(listOf(c(Jenis.Keluar, 50_000, tgl = h(11, 1)), c(Jenis.Keluar, 50_000, tgl = h(12, 1)))), des, h(12, 1)).persen)
    }

    @Test fun `rata-rata mulai dari catatan pertama dan libur berjalan ikut`() {
        val b = buku(listOf(c(Jenis.Keluar, 50_000, tgl = LocalDate.of(2026, 12, 20))), listOf(Libur(1, LocalDate.of(2026, 12, 25), null)))
        val r = ringkas(b, YearMonth.of(2026, 12), kini)
        assertEquals(2, r.hariLibur)
        assertEquals(10_000_00L, r.rata)
        assertEquals(0L, ringkas(buku(emptyList()), YearMonth.of(2026, 11), kini).rata)
    }

    @Test fun `riwayat serupa hanya nama dan jenis yang sama, terbaru dulu`() {
        val b = buku(listOf(
            c(Jenis.Keluar, 15_000, "Kopi susu", LocalDate.of(2026, 11, 2)), c(Jenis.Keluar, 18_000, " kopi SUSU ", LocalDate.of(2026, 12, 20)), c(Jenis.Keluar, 20_000, "Kopi"),
            c(Jenis.Masuk, 9_000, "Kopi susu"), c(Jenis.Keluar, 1_000, ""), c(Jenis.Transfer, 5_000, "Kopi susu", ke = 2),
        ))
        assertEquals(listOf(18_000_00L, 15_000_00L), b.serupa("kopi susu", Jenis.Keluar).map { it.sen })
        assertEquals(1, b.serupa("Kopi susu", Jenis.Masuk).size)
        assertTrue(b.serupa(" ", Jenis.Keluar).isEmpty()); assertTrue(b.serupa("Kopi susu", Jenis.Transfer).isEmpty())
    }

    @Test fun `nominal yang disembunyikan tersamar, hitungan dan ketikan tidak`() {
        Nominal.tutup = true
        try {
            listOf(rp(0), rp(1_500_00), rp(-12_345_678_50), ribuan(75_000_00)).forEach { s -> assertTrue(s, s.none { it.isDigit() || it == '-' }) }
            assertEquals("1.500", ribu(1500)); assertEquals("1.500", rpAsli(1_500_00)); assertEquals("1.000+500", Kalkulator.mulai(1_000_00).tanda('+').angka("500").tampil.replace(" ", ""))
        } finally { Nominal.tutup = false }
    }

    @Test fun `persen kecil tidak ditulis nol`() {
        assertEquals("<1%", teksPersen(1, 1000)); assertEquals("0%", teksPersen(0, 1000)); assertEquals("20%", teksPersen(200, 1000)); assertEquals("100%", teksPersen(1000, 1000))
    }

    @Test fun `angka bergulir bertemu nilai tempat yang sama`() {
        fun pasangan(baru: String, lama: String) = baru.indices.map { lama.getOrNull(setempat(baru, lama, it)) ?: '_' }.joinToString("")
        assertEquals("1.000", pasangan("2.000", "1.000,50")); assertEquals("1.000___", pasangan("2.000,50", "1.000"))
        assertEquals("_9.500", pasangan("10.000", "9.500")); assertEquals("1.000,25", pasangan("1.000,50", "1.000,25"))
    }

    @Test fun `format rupiah`() {
        assertEquals("0", rp(0)); assertEquals("999", rp(999_00)); assertEquals("1.000", rp(1_000_00))
        assertEquals("-12.345.678", rp(-12_345_678_00)); assertEquals("17.133,33", rp(17_133_33)); assertEquals("0,05", rp(5))
        assertEquals("15", ribuan(15_400_00)); assertEquals("16", ribuan(15_500_00)); assertEquals("1.481", ribuan(1_480_600_00))
    }

    @Test fun `pecah jadi lembaran`() {
        assertEquals(listOf(1, 2, 3, 4, 5), pecah(87_000_00))
        assertEquals(11, pecah(9_000_000_00).size)
        assertTrue(pecah(500_00).isEmpty())
        assertEquals(1, lembarUntuk(50_000_00)); assertEquals(2, lembarUntuk(49_999_00)); assertEquals(6, lembarUntuk(100_00))
    }

    @Test fun `papan angka`() {
        var f = Isian(tgl = kini).angka("1").angka("5").angka("000")
        assertEquals(15_000_00L, f.total)
        assertEquals(1_500_00L, f.hapusAngka().total)
        f = f.angka("000")
        val besar = f; assertEquals(15_000_000_00L, besar.total)
        assertEquals("melebihi batas ditolak", besar, besar.angka("000"))
        assertEquals(0L, Isian(tgl = kini).angka("000").total)
    }

    private fun ketik(s: String, awal: Kalkulator = Kalkulator()) = s.fold(awal) { k, c ->
        when (c) { in Kalkulator.TANDA -> k.tanda(c); ',' -> k.koma(); '=' -> k.samaDengan(); '<' -> k.hapus(); else -> k.angka("$c") }
    }

    @Test fun `kalkulator menghitung`() {
        fun h(s: String) = ketik(s).sen?.div(100)
        assertEquals("kali didahulukan", 41_000L, h("5000+12000×3")); assertEquals(8_000L, h("20000−4000×3")); assertEquals(7L, h("1+12÷4×2"))
        assertEquals(55_000L, h("50000×1,1")); assertEquals("dibulatkan", 33_333L, h("100000÷3")); assertEquals(16_667L, h("50000÷3"))
        assertEquals("bagi lalu kali kembali utuh", 100_000L, h("100000÷3×3")); assertEquals(-3_000L, h("5000−8000")); assertEquals(-1L, h("5−8+2"))
        assertEquals("tanda di ujung belum dihitung", 5_000L, h("5000×")); assertEquals("tanda terakhir yang dipakai", 15L, h("5+−×3"))
        assertEquals(null, h("5000÷0")); assertEquals("belum selesai diketik", 10_000L, h("5000÷0,5")); assertEquals("terlalu besar", null, h("999999999×2")); assertEquals(null, h("999999999×999999999×999999999"))
        assertEquals(0L, h("")); assertEquals(0L, h("+")); assertEquals(5L, h("005")); assertEquals("0", ketik("000").rumus); assertEquals("5+0", ketik("5+000").rumus)
        assertEquals("paling banyak 9 angka", "123456789", ketik("1234567890").rumus); assertEquals("1.2", ketik("1,,2").rumus); assertEquals("5+3", ketik("5,+3").rumus)
        assertEquals("5+1", ketik("5+12<").rumus); assertEquals("5", ketik("5+<").rumus); assertEquals("", ketik("<").rumus)
        assertEquals("5.000 + 12.000 × 1,1", ketik("5000+12000×1,1").tampil); assertEquals("0,", ketik(",").tampil); assertEquals("7 −", ketik("7−").tampil)
    }

    @Test fun `sama dengan dan angka berikutnya`() {
        assertEquals("tanda meneruskan hasilnya", 60L * 100, ketik("10+20=×2").sen); assertEquals("angka memulai yang baru", 7L * 100, ketik("10+20=7").sen)
        assertEquals("0.5", ketik("10=,5").rumus); assertEquals("30 jadi 3", "3", ketik("10+20=<").rumus)
        assertEquals("yang tidak bisa dihitung dibiarkan", "5÷0", ketik("5÷0=").rumus); assertEquals("5−8", ketik("5−8=").rumus); assertEquals("", ketik("5−5=").rumus)
    }

    @Test fun `hasil kalkulator masuk ke isian`() {
        val f = Isian(tgl = kini, sen = 12_000_00).bukaKalkulator()
        assertEquals(12_000_00L, f.kalkulator!!.sen)
        val jadi = f.copy(kalkulator = ketik("×3", f.kalkulator!!)).pakaiHitungan()!!
        assertEquals(36_000_00L, jadi.total); assertEquals(null, jadi.kalkulator); assertEquals(Langkah.Kategori, jadi.langkah)
        assertEquals("yang diedit tidak lompat", Langkah.Tidak, f.copy(id = 9).pakaiHitungan()!!.langkah)
        assertEquals("nol", null, f.copy(kalkulator = Kalkulator()).pakaiHitungan()); assertEquals("minus", null, f.copy(kalkulator = ketik("5−8")).pakaiHitungan())
        assertEquals("bagi nol", null, f.copy(kalkulator = ketik("5÷0")).pakaiHitungan())
        val pecahan = Isian(tgl = kini, sen = 17_133_33).bukaKalkulator()
        assertEquals("tidak disentuh, tidak dibulatkan", 17_133_33L, pecahan.pakaiHitungan()!!.total)
        assertEquals(34_267_00L, pecahan.copy(kalkulator = ketik("×2", pecahan.kalkulator!!)).pakaiHitungan()!!.total)
        assertEquals("17.133,33", pecahan.kalkulator!!.tampil)
    }

    @Test fun `urutan isi sama dengan aplikasi lama`() {
        var f = Isian(tgl = kini)
        assertEquals(Langkah.Jumlah, f.lanjut().langkah)
        f = f.angka("5").lanjut(); assertEquals(Langkah.Kategori, f.langkah); assertFalse(f.siap)
        f = f.copy(kategori = 1).lanjut(); assertEquals(Langkah.Dompet, f.langkah)
        f = f.copy(dompet = 1).lanjut(); assertEquals(Langkah.Nama, f.langkah); assertTrue(f.siap)
        val t = f.copy(jenis = Jenis.Transfer, kategori = null)
        assertEquals(Langkah.Ke, t.lanjut().langkah)
        assertFalse(t.copy(ke = 1).siap); assertTrue(t.copy(ke = 2).siap)
    }

    @Test fun `yang kurang ditunjukkan sampai isian siap`() {
        val f = Isian(tgl = kini)
        assertEquals(Langkah.Jumlah, f.kurang)
        assertEquals(Langkah.Kategori, f.copy(sen = 5_00).kurang)
        assertEquals(Langkah.Dompet, f.copy(sen = 5_00, kategori = 1).kurang)
        assertEquals(null, f.copy(sen = 5_00, kategori = 1, dompet = 1).kurang)
        val t = f.copy(sen = 5_00, jenis = Jenis.Transfer, dompet = 1)
        assertEquals(Langkah.Ke, t.kurang)
        assertEquals("dompet yang sama", Langkah.Ke, t.copy(ke = 1).kurang)
        assertEquals(null, t.copy(ke = 2).kurang)
        assertEquals("bagian teman melebihi jumlah", Langkah.Tidak, f.copy(sen = 5_00, kategori = 1, dompet = 1, teman = listOf(BagianTeman("Andi", 9_00))).kurang)
    }

    @Test fun `hari di grafik mengikuti jari dan tidak melewati hari ini`() {
        assertEquals(1, hariDi(-20f, 310, 31, 31)); assertEquals(1, hariDi(9.9f, 310, 31, 31)); assertEquals(2, hariDi(10f, 310, 31, 31))
        assertEquals(31, hariDi(400f, 310, 31, 31)); assertEquals(26, hariDi(305f, 310, 31, 26))
        assertEquals(1, hariDi(0f, 0, 31, 31))
    }

    @Test fun `tombol tambah menyingkir saat turun dan kembali saat naik atau mentok`() {
        val s = Sembunyi(24f, 8f)
        fun gulir(pakai: Float, sisa: Float = 0f) = s.onPostScroll(Offset(0f, pakai), Offset(0f, sisa), NestedScrollSource.UserInput)
        gulir(-20f); assertFalse(s.ya)
        gulir(-5f); assertTrue(s.ya)
        gulir(5f); assertTrue(s.ya)
        gulir(4f); assertFalse(s.ya)
        gulir(-30f); assertTrue(s.ya)
        s.onPostScroll(Offset(-40f, 0f), Offset(-9f, 0f), NestedScrollSource.UserInput); assertTrue("geseran mendatar diabaikan", s.ya)
        gulir(0f, -12f); assertFalse("sudah mentok", s.ya)
        gulir(-30f); s.tampil(); assertFalse(s.ya)
    }

    @Test fun `saran hanya mengisi yang kosong`() {
        val s = c(Jenis.Keluar, 15_000, "Sarapan", kat = 7)
        val kosong = Isian(tgl = kini).pakai(s)
        assertEquals(15_000_00L, kosong.total); assertEquals(7L, kosong.kategori); assertEquals(1L, kosong.dompet)
        val isi = Isian(tgl = kini, sen = 9_00, kategori = 3, dompet = 2).pakai(s)
        assertEquals("Sarapan", isi.nama); assertEquals(9_00L, isi.total); assertEquals(3L, isi.kategori); assertEquals(2L, isi.dompet)
    }

    @Test fun `jumlah dari Money Manager`() {
        assertEquals(17_133_33L, keSen("17133.33")); assertEquals(1_000_000_000L, keSen("1.0E7")); assertEquals(0L, keSen("0.0")); assertEquals(17_000_00L, keSen(" 17000.0 "))
        org.junit.Assert.assertThrows(GagalBaca::class.java) { keSen("abc") }
        org.junit.Assert.assertThrows(GagalBaca::class.java) { keSen("9e99") }
        // dua baris sebesar ini membuat saldonya melewati batas Long dan berbalik minus
        org.junit.Assert.assertThrows(GagalBaca::class.java) { keSen("50000000000000000") }
        assertEquals(100_000_000_000_000L, keSen("1000000000000"))
    }

    @Test fun `nama kategori tanpa emoji`() {
        assertEquals("bayar bulanan", rapikanNama("🔥bayar bulanan")); assertEquals("Social Life", rapikanNama("👬🏻 Social Life"))
        assertEquals("Makan & minum", rapikanNama("Makan & minum")); assertEquals("🎁", rapikanNama("🎁"))
        assertEquals("hal tak terduga", kunciKategori("🖼 hal tak terduga"))
        fun cocok(punya: String, masuk: String) = cocokkanKategori(punya.split(","), masuk.split(","))
        assertEquals(mapOf("food" to "makan", "gift" to "hadiah"), cocok("makan,jajan,hadiah", "food,gift,pets,jajan"))
        assertEquals("akun lama dan nama baru", mapOf("makan" to "food"), cocok("food,other", "makan,other"))
        assertEquals("dua-duanya ada di file, jadi tetap terpisah", emptyMap<String, String>(), cocok("makan", "food,makan"))
        assertEquals("satu kategori hanya untuk satu nama", mapOf("shopping" to "belanja"), cocok("belanja", "shopping,beli barang"))
        assertEquals("impor ulang hasilnya sama", mapOf("shopping" to "belanja"), cocok("belanja,beli barang", "shopping,beli barang"))
    }

    @Test fun `jam pengingat berikutnya`() {
        val jam = java.time.LocalTime.of(20, 0)
        assertEquals(kini.atTime(20, 0), berikutnya(kini.atTime(19, 59), jam))
        assertEquals(kini.plusDays(1).atTime(20, 0), berikutnya(kini.atTime(20, 0), jam))
    }

    @Test fun `csv untuk Excel`() {
        val b = buku(listOf(c(Jenis.Keluar, 15_000, "Sate; \"pedas\""), c(Jenis.Masuk, 1, "=1+1", kat = null).copy(sen = 17_133_33)))
        val baris = keCsv(b).lines()
        assertTrue(baris[0].startsWith("\uFEFFTanggal;"))
        assertEquals("2026-12-26;Keluar;\"Food\";\"Cash\";\"\";\"Sate; \"\"pedas\"\"\";\"\";15000;\"\";\"\"", baris[1])
        assertTrue(baris[2].endsWith("\"'=1+1\";\"\";17133,33;\"\";\"\""))
    }

    private fun d(s: String) = LocalDate.parse(s)
    private fun deret(p: Pola, mulai: String, n: Int): List<String> {
        val m = d(mulai)
        return generateSequence(p.berikut(m, m)) { p.berikut(m, it) }.take(n).map { "$it" }.toList()
    }

    @Test fun `berulang bulanan tanggal 31 jatuh di hari terakhir lalu kembali ke 31`() {
        assertEquals(listOf("2027-02-28", "2027-03-31", "2027-04-30", "2027-05-31"), deret(Pola.Bulan1, "2027-01-31", 4))
        assertEquals(listOf("2028-02-29", "2028-03-30"), deret(Pola.Bulan1, "2028-01-30", 2))
        assertEquals(listOf("2027-02-28", "2027-03-31"), deret(Pola.AkhirBulan, "2027-01-31", 2))
        assertEquals("mulai di tengah bulan", listOf("2027-01-31"), deret(Pola.AkhirBulan, "2027-01-10", 1))
        assertEquals(listOf("2029-02-28", "2030-02-28", "2031-02-28", "2032-02-29"), deret(Pola.Tahunan, "2028-02-29", 4))
        assertEquals(listOf("2027-03-15", "2027-05-15"), deret(Pola.Bulan2, "2027-01-15", 2))
    }

    @Test fun `berulang harian dan mingguan`() {
        // 2026-12-25 Jumat
        assertEquals(listOf("2026-12-28", "2026-12-29"), deret(Pola.Kerja, "2026-12-25", 2))
        assertEquals(listOf("2026-12-26", "2026-12-27", "2027-01-02"), deret(Pola.Pekan, "2026-12-25", 3))
        assertEquals(listOf("2027-01-08", "2027-01-22"), deret(Pola.Minggu2, "2026-12-25", 2))
        assertEquals(listOf("2026-12-26"), deret(Pola.Harian, "2026-12-25", 1))
    }

    @Test fun `semua pola selalu maju dan mulai bisa di masa depan`() {
        for (p in Pola.entries) {
            var t = d("2027-01-31")
            repeat(60) { val n = p.berikut(d("2027-01-31"), t); assertTrue("$p $t $n", n > t); t = n }
            if (p !in setOf(Pola.Kerja, Pola.Pekan)) assertEquals("$p", d("2027-01-31"), p.berikut(d("2027-01-31"), d("2027-01-30")))
            assertEquals(p, Pola.dari(p.kode))
        }
    }

    @Test fun `filter tidak mengubah saldo buku asli dan awal catatan`() {
        val b = buku(listOf(c(Jenis.Keluar, 10, tgl = d("2026-01-01"), kat = 9), c(Jenis.Keluar, 20), c(Jenis.Transfer, 30, ke = 2, kat = null)))
        val s = b.saring(Saring(kategori = setOf(1)))
        assertEquals(1, s.catatan.size)
        assertEquals(d("2026-01-01"), s.pertama)
        assertEquals("transfer ikut dompet tujuannya", 1, b.saring(Saring(dompet = setOf(2))).catatan.size)
        assertEquals(3, b.saring(Saring()).catatan.size)
    }

    @Test fun `cari di beberapa dompet sekaligus`() {
        fun d(id: Long, dompet: Long, j: Jenis = Jenis.Keluar, ke: Long? = null) = c(j, 10, "x").copy(id = id, dompet = dompet, ke = ke)
        val b = Buku(Akun(1, "a", 0), listOf(Dompet(1, "Cash"), Dompet(2, "Simpanan"), Dompet(3, "Account")), emptyList(),
            listOf(d(1, 1), d(2, 2), d(3, 3), d(4, 1, Jenis.Transfer, 3), d(5, 2, Jenis.Sesuai)), emptyList(), emptyList())
        assertEquals("transfer masuk ikut, penyesuaian tidak", listOf(2L, 3L, 4L), Cari(dompet = setOf(2, 3)).hasil(b).map { it.id })
        assertEquals(listOf(1L, 4L), Cari(dompet = setOf(1)).hasil(b).map { it.id })
    }

    @Test fun `saran tidak memilih dompet tersembunyi`() {
        val lama = c(Jenis.Keluar, 10, "Kopi")
        assertEquals(1L, Isian(tgl = kini).pakai(lama).dompet)
        assertEquals(null, Isian(tgl = kini).pakai(lama) { it != 1L }.dompet)
    }

    @Test fun `pencarian dengan periode dompet kategori dan jumlah`() {
        val b = buku(listOf(c(Jenis.Keluar, 10_000, "Nasi", d("2026-11-01")), c(Jenis.Keluar, 25_000, "Nasi"), c(Jenis.Keluar, 90_000, "Sepatu", kat = 7), c(Jenis.Sesuai, 25_000, "Nasi")))
        assertTrue(Cari(q = "  ").hasil(b).isEmpty())
        assertEquals(2, Cari(q = "nasi").hasil(b).size)
        assertEquals(1, Cari(q = "nasi", dari = d("2026-12-01")).hasil(b).size)
        assertEquals("batas ikut dihitung", 2, Cari(min = 10_000_00, maks = 25_000_00).hasil(b).size)
        assertEquals(1, Cari(kategori = setOf(7)).hasil(b).size)
        assertEquals(0, Cari(dompet = setOf(2)).hasil(b).size)
    }

    @Test fun `pilihan kaca dari versi lama terbawa`() {
        assertEquals(id.receh.app.ui.Kaca.Bening, id.receh.app.ui.Kaca.baca(null, true)); assertEquals(id.receh.app.ui.Kaca.Mati, id.receh.app.ui.Kaca.baca(null, false))
        assertEquals(id.receh.app.ui.Kaca.Buram, id.receh.app.ui.Kaca.baca("Buram", false)); assertEquals(id.receh.app.ui.Kaca.Bening, id.receh.app.ui.Kaca.baca("ngaco", true))
    }

    private fun kontras(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Float {
        val x = a.luminance(); val y = b.luminance()
        return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
    }

    @Test fun `kartu pemasukan tidak mirip lembaran mana pun`() {
        val masuk = id.receh.app.ui.W.Pemasukan
        id.receh.app.ui.W.Lembar.forEach { assertTrue("$it", kontras(masuk, it) >= 3f) }
        assertTrue("tulisannya", kontras(masuk, id.receh.app.ui.W.DiPemasukan) >= 7f)
    }

    @Test fun `warna sendiri selalu terbaca`() {
        for (rona in 0..360 step 5) for (pekat in listOf(0f, .3f, .7f, 1f)) for (latar in Latar.entries) {
            val w = WarnaSendiri(rona.toFloat(), pekat, latar); val t = w.tema()
            listOf(t.dasar, t.gelap, t.naik, t.atas, t.sel, t.arsir).forEach { l ->
                assertTrue("$w tulisan", kontras(t.tinta, l) >= 7f)
                assertTrue("$w tulisan redup", kontras(t.redup, l) >= 4.5f)
                assertTrue("$w tombol", kontras(t.terang, l) >= 4.5f)
                assertTrue("$w pemasukan dan minus", minOf(kontras(t.masuk, l), kontras(t.minus, l)) >= 4.5f)
            }
            assertTrue("$w tulisan tombol", kontras(t.diTerang, t.terang) >= 7f)
            if (latar == Latar.Hitam) assertEquals(androidx.compose.ui.graphics.Color.Black, t.dasar)
            assertEquals(w, WarnaSendiri.baca(w.simpan()))
        }
        listOf(null, "", "abc", "999;2;Hitam", "NaN;1;Hitam").forEach { assertEquals(WarnaSendiri(), WarnaSendiri.baca(it)) }
        val acak = WarnaSendiri(10f, .5f, Latar.Terang, true)
        assertEquals(acak, WarnaSendiri.baca(acak.simpan()))
        for (i in 0L..800L) {
            val a = acak.hari(kini.plusDays(i)); val b = acak.hari(kini.plusDays(i + 1))
            val beda = kotlin.math.abs(a.rona - b.rona).let { minOf(it, 360 - it) }
            assertTrue("hari $i terlalu mirip besoknya", a.rona in 0f..360f && beda > 90f)
            assertEquals(a, acak.hari(kini.plusDays(i))); assertEquals(Latar.Terang, a.latar); assertEquals(.5f, a.pekat)
        }
        assertEquals("tanpa acak tidak berubah", WarnaSendiri(), WarnaSendiri().hari(kini))
        assertTrue("tanggal HP yang ngaco", acak.hari(LocalDate.of(1960, 5, 5)).rona in 0f..360f)
        assertEquals("nama tema lama tetap dikenali", listOf("Hitam", "Petrol", "BiruMalam", "Anggur", "Terang"), Tema.bawaan.map { it.nama })
    }

    private fun utang(id: Long, orang: String, rupiah: Long, tgl: LocalDate = kini, lunas: LocalDate? = null) = Talangan(id, orang, "Makan", rupiah * 100, tgl, 1, lunas, if (lunas == null) null else 2)
    private fun bukuTalangan(isi: List<Catatan>, t: List<Talangan>) = Buku(Akun(1, "A", 0), listOf(cash, simpan), listOf(Kategori(1, Jenis.Keluar, "Food", "makan")), isi, emptyList(), emptyList(), talangan = t)

    @Test fun `talangan mengurangi saldo tapi bukan pengeluaran`() {
        val b = bukuTalangan(listOf(c(Jenis.Keluar, 30_000)), listOf(utang(1, "Andi", 20_000), utang(2, "Budi", 10_000, lunas = kini), utang(3, "andi", 5_000, kini.minusDays(3))))
        assertEquals(-65_000_00L, b.saldo[1]); assertEquals(10_000_00L, b.saldo[2])
        assertEquals(30_000_00L, b.catatan.jumlah(Jenis.Keluar))
        assertEquals("satu orang, yang lama dulu", listOf(listOf(3L, 1L)), b.belumBayar.map { o -> o.map { it.id } })
        assertEquals("filter tidak mengubahnya", 1, b.saring(Saring(dompet = setOf(2))).belumBayar.size)
    }

    @Test fun `isian dengan bagian teman`() {
        val f = Isian(tgl = kini, sen = 50_000_00, dompet = 1, kategori = 1, teman = listOf(BagianTeman("Andi", 20_000_00)))
        assertEquals(true, f.siap); assertEquals(30_000_00L, f.catatan().sen)
        assertEquals("semuanya untuk teman tidak perlu kategori", true, f.copy(sen = 20_000_00, kategori = null).siap)
        assertEquals("kategori tetap wajib untuk bagian sendiri", false, f.copy(kategori = null).siap)
        assertEquals("bagian teman melebihi jumlahnya", false, f.copy(sen = 10_000_00).siap)
    }

    private fun titip(id: Long, orang: String, j: JenisTitip, rupiah: Long, tgl: LocalDate = kini, dompet: Long? = 1) = Titipan(id, orang, j, "", rupiah * 100, tgl, dompet)
    private fun bukuTitipan(isi: List<Catatan>, t: List<Titipan>) = Buku(Akun(1, "A", 0), listOf(cash, simpan), emptyList(), isi, emptyList(), emptyList(), titipan = t)

    @Test fun `titipan ikut di saldo tapi bukan pemasukan atau pengeluaran`() {
        val t = listOf(titip(5, "andi", JenisTitip.Kembali, 10_000, dompet = 2), titip(4, "Andi", JenisTitip.Beli, 30_000), titip(3, "Budi", JenisTitip.Masuk, 50_000, dompet = null), titip(2, "Andi", JenisTitip.Masuk, 100_000, kini.minusDays(3)))
        val b = bukuTitipan(listOf(c(Jenis.Masuk, 200_000)), t)
        assertEquals(270_000_00L, b.saldo[1]); assertEquals(-10_000_00L, b.saldo[2])
        assertEquals(60_000_00L, b.sisaTitip(" ANDI ")); assertEquals("sudah terhitung di saldo", 50_000_00L, b.sisaTitip("Budi")); assertEquals(0L, b.sisaTitip("Cici"))
        assertEquals(110_000_00L, b.totalTitip); assertEquals(200_000_00L, b.bulan(YearMonth.from(kini)).jumlah(Jenis.Masuk))
        assertEquals("titipannya tidak hilang saat disaring", b.totalTitip, b.saring(Saring(dompet = setOf(2))).totalTitip)
        val h = saldoHarian(b, kini)!!; assertEquals(kini.minusDays(3), h.mulai); assertEquals(100_000_00L, h.sen.first()); assertEquals(b.saldo.values.sum(), h.sen.last())
        // yang tidak mengubah saldo juga tidak memanjangkan grafiknya
        assertEquals(null, saldoHarian(bukuTitipan(emptyList(), listOf(titip(1, "Budi", JenisTitip.Masuk, 5, dompet = null))), kini))
    }

    @Test fun `bagian teman dipotong dari titipan dulu, kurangnya jadi talangan`() {
        val b = bukuTitipan(emptyList(), listOf(titip(1, "Andi", JenisTitip.Masuk, 50_000)))
        val cukup = b.bagi(listOf(BagianTeman("andi", 50_000_00), BagianTeman("Budi", 20_000_00)), "Beras", kini, 2)
        assertEquals(listOf(Titipan(0, "andi", JenisTitip.Beli, "Beras", 50_000_00, kini, 2)), cukup.titip); assertEquals(listOf("Budi" to 20_000_00L), cukup.talangan.map { it.orang to it.sen })
        val kurang = b.bagi(listOf(BagianTeman("Andi", 70_000_00)), "Beras", kini, 2)
        assertEquals(50_000_00L, kurang.titip.single().sen); assertEquals(20_000_00L, kurang.talangan.single().sen)
    }

    @Test fun `pemasukan di dompet tersembunyi tetap di dompetnya saat jadi titipan`() {
        val gopay = Dompet(2, "GoPay", arsip = true)
        val b = Buku(Akun(1, "A", 0), listOf(cash, gopay), emptyList(), emptyList(), emptyList(), emptyList())
        assertEquals("yang dipilih paling depan", listOf(gopay, cash), b.dompetTitip(2, true))
        assertEquals("yang baru tidak ditawari dompet tersembunyi", listOf(cash), b.dompetTitip(2, false))
        assertEquals(listOf(cash), b.dompetTitip(1, true)); assertEquals(listOf(cash), b.dompetTitip(null, false))
    }

    @Test fun `tanggal ekstrem dari data lama tidak mematikan grafik`() {
        val b = buku(listOf(c(Jenis.Masuk, 50_000, tgl = LocalDate.of(-6_000_000, 1, 1)), c(Jenis.Keluar, 20_000)))
        val h = saldoHarian(b, kini)!!; assertEquals(50_000_00L, h.sen.first()); assertEquals(b.saldo.values.sum(), h.sen.last())
    }

    @Test fun `csv memuat titipan dengan dompet asal dan tujuannya`() {
        val baris = keCsv(bukuTitipan(emptyList(), listOf(titip(2, "Andi", JenisTitip.Beli, 30_000), titip(1, "Andi", JenisTitip.Masuk, 100_000, kini.minusDays(1), 2)))).trim().lines()
        assertEquals("2026-12-25;Titipan masuk;\"\";\"\";\"Simpanan\";\"Andi\";\"\";100000;\"\";\"\"", baris[1])
        assertEquals("2026-12-26;Belanja titipan;\"\";\"Cash\";\"\";\"Andi\";\"\";30000;\"\";\"\"", baris[2])
    }

    @Test fun `csv memuat talangan di kedua tanggalnya`() {
        val baris = keCsv(bukuTalangan(listOf(c(Jenis.Keluar, 30_000, "Makan")), listOf(utang(1, "Andi", 20_000, kini.minusDays(2), kini.plusDays(1))))).trim().lines()
        assertEquals(4, baris.size)
        assertEquals("2026-12-24;Talangan;\"\";\"Cash\";\"\";\"Andi\";\"Makan\";20000;\"\";\"\"", baris[1])
        assertEquals("2026-12-27;Talangan dibayar;\"\";\"\";\"Simpanan\";\"Andi\";\"Makan\";20000;\"\";\"\"", baris[3])
    }

    @Test fun `tag dihitung disaring dan dicari`() {
        val b = buku(listOf(c(Jenis.Keluar, 10, "Bensin", d("2026-11-30")).copy(tag = listOf("Jogja")), c(Jenis.Keluar, 20, "Gudeg").copy(tag = listOf("Jogja", "Kuliner")), c(Jenis.Keluar, 5, "Kopi")))
        assertEquals(mapOf("Jogja" to 30_00L, "Kuliner" to 20_00L), b.tag.mapValues { it.value.jumlah(Jenis.Keluar) })
        assertEquals(2, b.saring(Saring(tag = setOf("Jogja"))).catatan.size)
        assertEquals("saldo tidak ikut tersaring", setOf("Jogja", "Kuliner"), b.saring(Saring(tag = setOf("Kuliner"))).tag.keys)
        assertEquals(listOf("Gudeg"), Cari(tag = setOf("Jogja"), dari = d("2026-12-01")).hasil(b).map { it.nama })
        assertEquals(2, Cari(q = "#jogja").hasil(b).size); assertFalse(Cari(tag = setOf("Jogja")).kosong)
        assertTrue(keCsv(b).lines()[2].endsWith(";20;\"Jogja, Kuliner\";\"\""))
    }

    @Test fun `nama tag dirapikan dan tidak dobel`() {
        assertEquals("Liburan Jogja", rapikanTag("  #Liburan   Jogja, ")); assertEquals("", rapikanTag(" # ")); assertEquals("a b", rapikanTag("a\nb"))
        assertEquals(MAKS_TAG, rapikanTag("x".repeat(50)).length)
        val b = buku(listOf(c(Jenis.Keluar, 10).copy(tag = listOf("Jogja"))))
        assertEquals("Jogja", b.cariTag("#jogja ")); assertEquals("Solo", b.cariTag("Solo")); assertEquals(null, b.cariTag(" "))
        val f = Isian(tgl = kini, sen = 100, dompet = 1, kategori = 1, tag = listOf("Jogja"))
        assertEquals(listOf("Jogja"), f.catatan().tag); assertEquals("transfer tanpa tag", emptyList<String>(), f.copy(jenis = Jenis.Transfer, ke = 2).catatan().tag)
    }

    private val minuman = Sub(1, 1, "Minuman")
    private val belanja = Sub(2, 1, "Belanja dapur")
    private fun bukuSub(isi: List<Catatan>) = buku(isi).let { Buku(it.akun, it.dompet, it.kategori, it.catatan, emptyList(), emptyList(), sub = listOf(minuman, belanja)) }

    @Test fun `sub tampil bersama kategorinya dan bisa dicari`() {
        val b = bukuSub(listOf(c(Jenis.Keluar, 18_000, "Kopi").copy(sub = 1), c(Jenis.Keluar, 15_000, "Sate")))
        assertEquals(listOf("Food", "Food / Minuman"), b.catatan.map(b::tempat))
        assertEquals(listOf("Kopi"), Cari(q = "minuman").hasil(b).map { it.nama })
        assertEquals("tanpa nama tetap memakai kategorinya", "Food", b.judul(b.catatan.last().copy(nama = "")))
        assertEquals(listOf(minuman, belanja), b.subDari(1)); assertEquals(emptyList<Sub>(), b.subDari(null))
        assertEquals("filter tidak membuang daftar subnya", 2, b.saring(Saring(kategori = setOf(1))).subDari(1).size)
        val csv = keCsv(b).lines()
        assertTrue("kolom barunya di ujung supaya kolom lama tidak bergeser", csv[0].endsWith(";Tag;Subkategori")); assertTrue(csv[1].endsWith(";\"Minuman\"")); assertTrue(csv[2].endsWith(";\"\""))
    }

    @Test fun `saran mengisi sub hanya kalau kategorinya sama`() {
        val dulu = c(Jenis.Keluar, 18_000, "Kopi").copy(sub = 1)
        val f = Isian(tgl = kini, nama = "kop")
        assertEquals(1L to 1L, f.pakai(dulu).let { it.kategori to it.sub })
        assertEquals("kategorinya sudah dipilih, subnya belum", 1L, f.copy(kategori = 1).pakai(dulu).sub)
        assertEquals("yang sudah dipilih tidak ditimpa", 2L, f.copy(kategori = 1, sub = 2).pakai(dulu).sub)
        assertEquals("kategori lain tidak ikut mendapat sub Food", null, f.copy(kategori = 9).pakai(dulu).sub)
        assertEquals(1L, f.copy(kategori = 1, sub = 1, dompet = 1).catatan().sub)
        assertEquals(null, f.copy(jenis = Jenis.Transfer, sub = 1, dompet = 1, ke = 2).catatan().sub)
    }

    @Test fun `pembagian per sub`() {
        val b = bukuSub(listOf(c(Jenis.Keluar, 10).copy(sub = 1), c(Jenis.Keluar, 50).copy(sub = 2), c(Jenis.Keluar, 20).copy(sub = 1), c(Jenis.Keluar, 20)))
        assertEquals(listOf(Triple("Belanja dapur", 1, 50_00L), Triple("Minuman", 2, 30_00L), Triple(null, 1, 20_00L)), perSub(b, b.catatan).map { Triple(it.sub?.nama, it.n, it.jumlah) })
        assertEquals("tanpa sub selalu paling bawah", null, perSub(b, listOf(c(Jenis.Keluar, 99), c(Jenis.Keluar, 1).copy(sub = 1))).last().sub)
        assertEquals(listOf(30, 50, 20), listOf(30L, 50L, 20L).map { persen(it, 100) }); assertEquals(0, persen(5, 0))
    }

    @Test fun `persen nominal besar tidak berbalik minus`() {
        val total = 100_000_000_000_000_000L
        assertEquals(listOf(100, 50, 33), listOf(total, total / 2, total / 3).map { persen(it, total) })
        assertEquals("setengah dibulatkan ke atas", 13, persen(125, 1000))
    }

    @Test fun `tanggal impor yang tidak masuk akal ditolak`() {
        assertEquals(d("2026-12-20"), keTanggal("2026-12-20"))
        for (t in listOf("-6000000-01-01", "0001-01-01", "+12026-01-01", "2026-02-30", "")) org.junit.Assert.assertThrows(t, GagalBaca::class.java) { keTanggal(t) }
    }

    @Test fun `saldo harian berakhir di saldo sekarang`() {
        val isi = listOf(
            c(Jenis.Sesuai, 100_000, tgl = d("2026-12-20")), c(Jenis.Keluar, 150_000, tgl = d("2026-12-22")), c(Jenis.Transfer, 5_000, tgl = d("2026-12-23"), ke = 2),
            c(Jenis.Masuk, 80_000, tgl = d("2026-12-25")), c(Jenis.Keluar, 1_000, tgl = d("2026-12-25")),
        )
        val b = bukuTalangan(isi, listOf(utang(1, "Andi", 20_000, d("2026-12-21"), d("2026-12-26")), utang(2, "Budi", 3_000, d("2026-12-24"))))
        val g = saldoHarian(b, kini)!!
        assertEquals(d("2026-12-20"), g.mulai)
        assertEquals(listOf(100L, 80, -70, -70, -73, 6, 26).map { it * 1000_00 }, g.sen.toList())
        assertEquals(b.saldo.values.sum(), g.sen.last()); assertEquals(d("2026-12-22"), g.tgl(2))
        assertEquals(null, saldoHarian(buku(emptyList()), kini))
        // tanggal HP pernah salah: yang sudah terlewat tetap ikut saldo hari ini
        assertEquals(listOf(-10_00L), saldoHarian(buku(listOf(c(Jenis.Keluar, 10, tgl = kini.plusDays(3)))), kini)!!.sen.toList())
    }

    @Test fun `grafik saldo diringkas tanpa kehilangan puncak dan dasar`() {
        val g = SaldoHarian(d("2025-01-01"), LongArray(700) { if (it == 333) -5_00 else if (it == 444) 900_00 else 100_00 })
        val t = g.titik(600, 90)
        assertTrue(t.size in 2..200); assertEquals(100, t.first()); assertEquals(699, t.last()); assertEquals(t.sorted().distinct(), t)
        assertTrue(333 in t && 444 in t)
        assertEquals("yang pendek apa adanya", (690..699).toList(), g.titik(10, 90))
        assertEquals("rentang yang lebih panjang dari datanya", 0, g.titik(5000, 90).first())
    }

    @Test fun `hemat atau tekor per bulan`() {
        val b = buku(listOf(c(Jenis.Masuk, 100, tgl = d("2026-10-05")), c(Jenis.Keluar, 30, tgl = d("2026-10-06")), c(Jenis.Keluar, 40, tgl = d("2026-12-01")), c(Jenis.Sesuai, 999, tgl = d("2026-12-02"))))
        assertEquals(listOf("2026-12" to -40_00L, "2026-11" to 0L, "2026-10" to 70_00L), sisaBulanan(b, kini, 12).map { "${it.first}" to it.second })
        assertEquals(2, sisaBulanan(b, kini, 2).size)
    }

    @Test fun `nama bulan di bawah grafik saldo`() {
        fun l(a: String, b: String) = labelBulan(d(a), d(b)).map { it.second }
        assertEquals(listOf("Agu", "Sep", "Okt", "Nov", "Des", "2027"), l("2026-07-05", "2027-01-05"))
        assertEquals(listOf("Mar", "Mei", "Jul", "Sep", "Nov", "2027"), l("2026-01-05", "2027-01-05"))
        assertEquals(listOf("2025", "Jul", "2026", "Jul"), l("2024-10-01", "2026-12-26").filter { it != "Okt" })
        assertTrue(l("1990-01-01", "2026-12-26").size in 3..6); assertEquals(emptyList<String>(), l("2026-12-26", "2026-12-26"))
        labelBulan(d("2026-07-05"), d("2027-01-05")).forEach { assertTrue(it.first in 0f..1f) }
    }

    @Test fun `grafik enam bulan diam selama bulannya masih kelihatan`() {
        val kini = YearMonth.of(2027, 1)
        fun akhir(lama: YearMonth?, bulan: YearMonth) = akhirGrafik(lama, bulan, kini)
        assertEquals("bulan ini paling kanan", kini, akhir(null, kini))
        assertEquals(kini, akhir(null, YearMonth.of(2026, 12)))
        assertEquals("batang paling kiri", kini, akhir(kini, YearMonth.of(2026, 8)))
        val juli = YearMonth.of(2026, 7)
        assertEquals("mundur melewati tepi kiri", juli, akhir(kini, juli))
        assertEquals("menekan bulan lain tidak menggesernya", juli, akhir(juli, YearMonth.of(2026, 3)))
        assertEquals("maju melewati tepi kanan", YearMonth.of(2026, 8), akhir(juli, YearMonth.of(2026, 8)))
    }
}
