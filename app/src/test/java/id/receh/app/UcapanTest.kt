package id.receh.app

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UcapanTest {
    private val kini = LocalDate.of(2026, 12, 27)
    private fun c(nama: String, kategori: Long, dompet: Long = 1, jenis: Jenis = Jenis.Keluar, ket: String = "") = Catatan(nama.hashCode().toLong(), jenis, kini.minusDays(3), 100, kategori, dompet, null, nama, ket)
    private val b = Buku(
        Akun(1, "A", 0), listOf(Dompet(1, "Cash"), Dompet(2, "GoPay"), Dompet(3, "Bank Jago")),
        listOf(Kategori(1, Jenis.Keluar, "Food", ""), Kategori(2, Jenis.Keluar, "Transport", ""), Kategori(3, Jenis.Keluar, "Jajan", ""), Kategori(4, Jenis.Masuk, "Gaji", "")),
        listOf(c("Kopi susu", 3), c("Kopi hitam", 3), c("Parkir", 2), c("Makan malam", 1, 2), c("Bensin", 2), c("Sarapan", 1, ket = "bubur"), c("Kiriman ibu", 4, 1, Jenis.Masuk)), emptyList(), emptyList(),
    )
    private fun Buku.copy(kategori: List<Kategori> = this.kategori, catatan: List<Catatan> = this.catatan) = Buku(akun, dompet, kategori, catatan, emptyList(), emptyList())
    private fun u(s: String) = uraikan(s, b, kini)
    private fun ringkas(s: String) = u(s).map { "${it.nama}=${it.sen / 100}" }

    @Test fun `satu ucapan menjadi beberapa catatan, dengan atau tanpa koma`() {
        val harap = listOf("Kopi susu=18000", "Parkir=2000", "Makan malam=25000")
        listOf(
            "Kopi susu 18 ribu, parkir 2 ribu, makan malam 25 ribu",
            "kopi susu 18 ribu parkir 2 ribu makan malam 25 ribu",
            "kopi susu Rp18.000 parkir Rp2.000 makan malam Rp25.000",
            "kopi susu delapan belas ribu parkir dua ribu makan malam dua puluh lima ribu",
            "beli kopi susu 18rb terus parkir 2k dan makan malam seharga 25.000 rupiah",
            "kopi susu 18 ribu. Parkir 2 ribu. Makan malam 25 ribu.",
        ).forEach { assertEquals(it, harap, ringkas(it)) }
        val h = u(harap.joinToString { it.replace("=", " ") })
        assertEquals(listOf(3L, 2L, 1L), h.map { it.kategori }); assertEquals(listOf(1L, 1L, 2L), h.map { it.dompet })
        assertTrue(h.all { it.siap && it.tgl == kini && it.jenis == Jenis.Keluar })
    }

    @Test fun `bentuk nominal`() {
        mapOf(
            "seribu" to 1_000, "sepuluh ribu" to 10_000, "sebelas ribu" to 11_000, "seratus ribu" to 100_000, "seratus lima puluh ribu" to 150_000,
            "dua ratus tiga puluh empat ribu" to 234_000, "dua ribu lima ratus" to 2_500, "lima ratus" to 500, "2.500" to 2_500, "1,5 juta" to 1_500_000,
            "1.5jt" to 1_500_000, "satu juta dua ratus ribu" to 1_200_000, "1 juta 200" to 1_200_000, "sejuta" to 1_000_000, "setengah juta" to 500_000,
            "dua setengah juta" to 2_500_000, "2 puluh ribu" to 20_000, "goceng" to 5_000, "Rp 50" to 50, "18,000" to 18_000, "twenty five thousand" to 25_000, "18.000,00" to 18_000,
        ).forEach { (s, n) -> assertEquals(s, listOf("Bensin=$n"), ringkas("bensin $s")) }
    }

    @Test fun `angka yang bukan uang tetap jadi nama`() {
        assertEquals(listOf("2 kopi susu=36000"), ringkas("2 kopi susu 36 ribu"))
        assertEquals(listOf("Kopi dua=36000"), ringkas("kopi dua 36 ribu"))
        assertEquals(listOf("Gula 500 gram=9000"), ringkas("gula 500 gram 9 ribu"))
        assertEquals(listOf("Parkir=2000", "3 roti=15000"), ringkas("parkir 2 ribu 3 roti 15 ribu"))
    }

    @Test fun `tanggal`() {
        assertEquals(listOf(kini.minusDays(1), kini.minusDays(1)), u("kemarin bensin 50 ribu, parkir 2 ribu").map { it.tgl })
        assertEquals(listOf(kini, kini.minusDays(1)), u("parkir 2 ribu, kemarin bensin 50 ribu").map { it.tgl })
        assertEquals(listOf(kini.minusDays(1), kini), u("bensin 50 ribu kemarin, parkir 2 ribu").map { it.tgl })
        assertEquals(kini.minusDays(2), u("bensin 50 ribu kemarin lusa").single().tgl)
        assertEquals(kini.minusDays(3), u("3 hari yang lalu bensin 50 ribu").single().tgl)
        assertEquals(LocalDate.of(2026, 12, 5), u("tanggal 5 bensin 50 ribu").single().tgl)
        assertEquals("tidak pernah di masa depan", LocalDate.of(2026, 11, 30), u("tanggal 30 bensin 50 ribu").single().tgl)
        assertEquals(LocalDate.of(2026, 8, 17), u("tanggal 17 agustus bensin 50 ribu").single().tgl)
        assertEquals(listOf("Bensin=50000"), ringkas("tanggal 5 bensin 50 ribu"))
    }

    @Test fun `dompet`() {
        assertEquals(listOf(2L, 1L), u("kopi susu 18 ribu pakai gopay parkir 2 ribu").map { it.dompet })
        assertEquals(listOf(1L, 2L), u("kopi susu 18 ribu, parkir pake go pay 2 ribu").map { it.dompet })
        assertEquals(listOf("Kopi susu=18000", "Parkir=2000"), ringkas("kopi susu 18 ribu, parkir pake go pay 2 ribu"))
        assertEquals(listOf(3L, 3L), u("bensin 50 ribu, parkir 2 ribu, semua pakai bank jago").map { it.dompet })
        assertEquals(listOf("Bensin=50000", "Parkir=2000"), ringkas("bensin 50 ribu, parkir 2 ribu, semua pakai bank jago"))
    }

    @Test fun `pemasukan`() {
        val h = u("dapat kiriman ibu 500 ribu, gaji 2 juta, kopi susu 18 ribu")
        assertEquals(listOf(Jenis.Masuk, Jenis.Masuk, Jenis.Keluar), h.map { it.jenis }); assertEquals(listOf("Kiriman ibu", "Gaji", "Kopi susu"), h.map { it.nama })
        assertEquals("dikenali dari catatan lama", Jenis.Masuk, u("kiriman ibu 500 ribu").single().jenis)
        assertEquals(4L, h[1].kategori)
    }

    @Test fun `keterangan dari kebiasaan atau disebut`() {
        fun isi(s: String) = u(s).map { "${it.nama}|${it.ket}|${it.sen / 100}|${it.kategori}|${it.dompet}" }
        assertEquals(listOf("Sarapan|nasi uduk|15000|1|1", "Parkir||2000|2|1"), isi("sarapan nasi uduk 15 ribu pakai cash, parkir 2 ribu"))
        assertEquals(listOf("Sarapan|nasi uduk telur|15000|1|1"), isi("sarapan detailnya nasi uduk telur 15 ribu"))
        assertEquals(listOf("Ngopi|es kopi susu|18000|null|1"), isi("ngopi detailnya es kopi susu 18 ribu"))
        assertEquals("belum pernah pakai keterangan", listOf("Parkir motor||2000|2|1"), isi("parkir motor 2 ribu"))
        assertEquals(listOf("Sarapan|nasi uduk|15000|1|1"), isi("sarapan 15 ribu nasi uduk"))
    }

    @Test fun `singkatan umum`() {
        val m = b.copy(catatan = listOf(c("Maksi", 1, 2, ket = "soto")) + b.catatan)
        fun isi(s: String, x: Buku = m) = uraikan(s, x, kini).single().let { "${it.nama}|${it.ket}|${it.kategori}|${it.dompet}" }
        listOf("maksi", "makan siang", "maxi", "lunch").forEach {
            assertEquals(it, "Maksi|ayam geprek|1|2", isi("$it ayam geprek 20 ribu")); assertEquals(it, "Maksi||1|2", isi("$it 20 ribu"))
        }
        assertEquals("malam tetap makan malam", "Makan malam||1|2", isi("makan malam 20 ribu"))
        assertEquals("Maksi tidak pernah dicatat", "Makan siang", uraikan("makan siang 20 ribu", b, kini).single().nama)
        // hanya ada sebagai kategori
        val k = b.copy(kategori = b.kategori + Kategori(9, Jenis.Keluar, "Maksi", ""))
        assertEquals("Makan siang ayam geprek||9", isi("makan siang ayam geprek 20 ribu", k).substringBeforeLast("|"))
        // pernah dicatat tapi tanpa keterangan: namanya utuh, kategorinya ikut
        val t = b.copy(catatan = listOf(c("Maksi", 1, 2)) + b.catatan)
        assertEquals("Makan siang ayam geprek||1|2", isi("makan siang ayam geprek 20 ribu", t))
    }

    @Test fun `belajar dari koreksi`() {
        assertEquals("makan siang" to "Maksi", pelajari("Makan siang ayam geprek", "Maksi", "ayam geprek"))
        assertEquals("nyemil" to "Jajan sore", pelajari("nyemil", "Jajan sore ", ""))
        assertEquals("hanya menambah kata", null, pelajari("roti", "Roti bakar", ""))
        assertEquals("kosong", null, pelajari("", "Roti", "")); assertEquals(null, pelajari("roti", "", ""))
        assertEquals("dikembalikan", "makan siang" to "Makan siang", pelajari("makan siang ayam", "Makan siang", "ayam"))
        val m = b.copy(catatan = listOf(c("Maksi", 1, 2, ket = "soto"), c("Nyemil", 3)) + b.catatan)
        fun isi(s: String, i: Map<String, String>) = uraikan(s, m, kini, i).single().let { "${it.nama}|${it.ket}|${it.ucap}" }
        assertEquals("Maksi|ayam geprek|makmur siang ayam geprek", isi("makmur siang ayam geprek 20 ribu", mapOf("makmur siang" to "Maksi")))
        assertEquals("koreksi mengalahkan nama lama", "Maksi||nyemil", isi("nyemil 5 ribu", mapOf("nyemil" to "Maksi")))
        assertEquals("nama yang diingat sudah tidak ada", "Nyemil||nyemil", isi("nyemil 5 ribu", mapOf("nyemil" to "Entah")))
        assertEquals("koreksi mengalahkan singkatan", "Makan siang||makan siang", isi("makan siang 5 ribu", mapOf("makan siang" to "Makan siang")))
    }

    @Test fun `gaji disebut pertama`() {
        assertEquals(listOf("Gaji=2000000", "Kopi susu=18000"), ringkas("gaji 2 juta, kopi susu 18 ribu"))
        assertEquals(listOf("=500000", "Kopi susu=18000"), ringkas("dapat 500 ribu, kopi susu 18 ribu").map { it.replace("Dapat", "") })
        assertEquals(listOf("Kiriman ibu=500000"), ringkas("dapat 500 ribu kiriman ibu"))
    }

    @Test fun `gaji yang biasanya pengeluaran`() {
        val m = b.copy(catatan = listOf(c("Gaji ART", 1)) + b.catatan)
        assertEquals(Jenis.Keluar, uraikan("gaji art 500 ribu", m, kini).single().jenis)
    }

    @Test fun `dompet atau tanggal setelah koma`() {
        assertEquals(2L, u("bensin 50 ribu, pakai gopay").single().dompet)
        assertEquals(2L, u("bensin 50 ribu penuh pakai gopay").single().dompet); assertEquals("penuh", u("bensin 50 ribu penuh pakai gopay").single().ket)
        assertEquals(listOf(2L, 1L), u("bensin 50 ribu, pakai gopay, parkir 2 ribu").map { it.dompet })
        assertEquals(kini.minusDays(1), u("bensin 50 ribu, kemarin").single().tgl)
        assertEquals(listOf("Bensin=50000", "Roti=0"), ringkas("bensin 50 ribu pakai cash, roti"))
    }

    @Test fun `angka lain di dekat nominal`() {
        assertEquals(50_000L, u("kuota 50 ribu 500 mb").single().sen / 100)
        assertEquals(listOf("Tahun baru 2026=50000"), ringkas("tahun baru 2026 50 ribu"))
        assertEquals(listOf("Mayonaise=10000"), ringkas("tanggal 5 mayonaise 10 ribu"))
    }

    @Test fun `nama panjang tidak terpotong`() {
        val i = u("martabak manis cokelat keju kacang wijen susu ekstra besar 45 ribu").single()
        assertTrue(i.nama.length <= 40); assertEquals("Martabak manis cokelat keju kacang wijen susu ekstra besar", "${i.nama} ${i.ket}")
    }

    @Test fun `sebagian nominal di depan`() = assertEquals(listOf("Kopi susu=18000", "Parkir=2000"), ringkas("18 ribu kopi susu, parkir 2 ribu"))

    @Test fun `nominal di depan`() {
        assertEquals(listOf("Kopi susu=18000", "Parkir=2000"), ringkas("18 ribu kopi susu, 2 ribu parkir"))
        assertEquals(listOf("Coffee=18000"), ringkas("spent 18,000 on coffee"))
    }

    @Test fun `yang tidak jelas tidak hilang`() {
        assertEquals(listOf("Kopi susu=18000", "Roti=0", "Parkir=2000"), ringkas("kopi susu 18 ribu, roti, parkir 2 ribu"))
        assertEquals(listOf("Kopi susu=18000", "Roti=0"), ringkas("kopi susu 18 ribu, roti"))
        assertEquals("enak banget", u("kopi susu 18 ribu enak banget").single().ket)
        assertEquals(listOf("Seblak=12000"), ringkas("seblak 12 ribu")); assertEquals(null, u("seblak 12 ribu").single().kategori)
        assertEquals("kata yang sama", 3L, u("kopi tubruk 5 ribu").single().kategori); assertEquals("waktu bukan petunjuk", null, u("nonton malam 50 ribu").single().kategori)
        assertEquals(1L, u("food 5 ribu").single().kategori)
        assertTrue(u("").isEmpty()); assertTrue(u("  , . ;").isEmpty()); assertEquals(listOf("=18000"), ringkas("18 ribu"))
        assertEquals("terlalu besar", 1, u("kopi 99999999999999999999999 ribu").size)
    }

    @Test fun `contoh di README`() {
        assertEquals(listOf("Sarapan=15000", "Parkir=2000"), ringkas("sarapan nasi uduk 15 ribu pakai cash, parkir 2 ribu"))
        assertEquals(listOf("Coffee=18000", "Parking=2000"), ringkas("coffee 18 thousand with cash, parking 2 thousand"))
    }

    @Test fun `sub ikut dari catatan terakhir dengan nama itu`() {
        val s = Buku(b.akun, b.dompet, b.kategori, listOf(c("Kopi susu", 3).copy(sub = 7), c("Kopi hitam", 3)), emptyList(), emptyList(), sub = listOf(Sub(7, 3, "Minuman")))
        assertEquals(listOf(7L, null), uraikan("kopi susu 18 ribu, kopi hitam 10 ribu", s, kini).map { it.sub })
    }
}
