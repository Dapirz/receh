package id.receh.app

import android.database.sqlite.SQLiteConstraintException
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import id.receh.app.ui.emojiDari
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
    private var bahasa: String? = null
    private val kini = LocalDate.of(2026, 12, 26)

    @Before fun buka() { bahasa = setelan(ctx).getString("pilihan_bahasa", null); Bahasa.pilih(ctx, "id"); ctx.deleteDatabase("tes.db"); ctx.deleteDatabase("tes2.db"); d = Data(ctx, "tes.db"); d.tambahAkun("Akun 2") }
    @After fun tutup() { Bahasa.pilih(ctx, bahasa); d.close(); ctx.deleteDatabase("tes.db") }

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
        assertEquals(11, b.kategori.count { it.jenis == Jenis.Keluar }); assertEquals("Makan", b.kategori.first().nama)
        assertEquals(listOf(1, 0), d.akun().map { it.second })
        assertThrows(IllegalStateException::class.java) { d.hapus(b.akun.id, d.buku(akun(0)).catatan.first().id) }
    }

    @Test fun simpanBanyakSemuaAtauTidakSamaSekali() {
        val a = d.buku(akun(0)); val i = a.akun.id
        val s = d.simpanBanyak(i, listOf(c(a, 18_000_00, "Kopi") to null, c(a, 2_000_00, "Parkir") to null))
        assertEquals(setOf("Kopi", "Parkir"), d.buku(akun(0)).catatan.map { it.nama }.toSet())
        assertEquals(-20_000_00L, d.buku(akun(0)).saldo[a.dompet.first().id])
        s.forEach { d.batalkan(it.id) }
        assertEquals(0, d.buku(akun(0)).catatan.size)
        assertThrows(SQLiteConstraintException::class.java) { d.simpanBanyak(i, listOf(c(a, 100) to null, c(a, -1) to null)) }
        assertEquals("yang pertama ikut batal", 0, d.buku(akun(0)).catatan.size)
    }

    @Test fun cadanganOtomatisSatuFileDanMenahanYangSusut() {
        val folder = "Download/RecehTes"
        val s = setelan(ctx); val lama = s.all.filterKeys { it.startsWith("otomatis") }
        fun kosongkan() = s.edit().apply { s.all.keys.filter { it.startsWith("otomatis") }.forEach(::remove) }.commit()
        fun hapusFile() = CadanganOtomatis.milik(ctx, folder).forEach { ctx.contentResolver.delete(android.content.ContentUris.withAppendedId(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, it), null, null) }
        fun jalan(paksa: Boolean = false) = CadanganOtomatis.jalankan(ctx, d, paksa, folder).let { CadanganOtomatis.milik(ctx, folder) }
        fun isi(id: Long) = ctx.contentResolver.openInputStream(android.content.ContentUris.withAppendedId(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, id))!!.use { Cadangan.periksa(ctx, it) }.let { hapusSementara(it.file); it.catatan }
        try {
            kosongkan(); hapusFile()
            val b = d.buku(akun(0)); val i = b.akun.id
            CadanganOtomatis.nyalakan(ctx, true)
            assertEquals("masih kosong", 0, jalan().size)
            // saldo awal dan talangan saja juga data yang harus aman
            d.sesuaikan(b.akun, b.dompet.first().id, 2_000_000_00, kini, "Saldo awal")
            val utang = d.simpanTalangan(i, null, null, null, listOf(Talangan(0, "Andi", "Makan", 300_000_00, kini, b.dompet.first().id)), null).second
            assertEquals(0, isi(jalan().single()))
            CadanganOtomatis.nyalakan(ctx, false); hapusFile()
            d.tambah(i, c(b, 100)); utang.forEach { d.hapusTalangan(it) }
            assertEquals("mati", 0, jalan().size)
            CadanganOtomatis.nyalakan(ctx, true)
            val satu = jalan().single(); assertEquals(1, isi(satu))
            assertEquals("tidak berubah, tidak ditulis ulang", satu, jalan().single())
            val id = (1..29).map { d.tambah(i, c(b, 100)) }
            val dua = jalan().single(); assertEquals("diganti, bukan ditambah", 30, isi(dua)); assertEquals(false, satu == dua)
            id.take(20).forEach { d.hapus(i, it) }
            assertEquals("yang lama ditahan", dua, jalan().single()); assertEquals(CadanganOtomatis.Masalah.Susut, CadanganOtomatis.keadaan(ctx).masalah)
            val tiga = jalan(true).single(); assertEquals(10, isi(tiga)); assertEquals(null, CadanganOtomatis.keadaan(ctx).masalah)
            hapusFile(); assertEquals("dibuat lagi kalau filenya hilang", 1, jalan().size)
        } finally {
            hapusFile(); kosongkan()
            s.edit().apply { lama.forEach { (k, v) -> when (v) { is Boolean -> putBoolean(k, v); is Int -> putInt(k, v); is String -> putString(k, v) } } }.commit()
        }
    }

    @Test fun talanganSatuMakanDanUrungkan() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        fun t(orang: String, sen: Long) = Talangan(0, orang, "Makan", sen, kini, cash)
        fun saldo() = d.buku(akun(0)).saldo[cash]
        // makan 50 ribu, 20 ribu di antaranya untuk Andi
        val (s, id) = d.simpanTalangan(a, null, c(b, 30_000_00, "Makan"), null, listOf(t("Andi", 20_000_00)), null)
        assertEquals(-50_000_00L, saldo()); assertEquals(30_000_00L, d.buku(akun(0)).catatan.single().sen)
        d.urungkanTalangan(a, null, s, id, null)
        assertEquals(0L, saldo()); assertEquals(0, d.buku(akun(0)).talangan.size)
        // catatan lama dibagi belakangan, lalu semuanya ternyata untuk teman
        val lama = c(b, 50_000_00, "Makan").let { it.copy(id = d.tambah(a, it)) }
        val bagi = d.simpanTalangan(a, lama, lama.copy(sen = 30_000_00), null, listOf(t("Andi", 20_000_00)), null)
        assertEquals(-50_000_00L, saldo()); assertEquals(1, d.buku(akun(0)).catatan.size)
        d.urungkanTalangan(a, lama, bagi.first, bagi.second, null); assertEquals(lama, d.buku(akun(0)).catatan.single())
        val semua = d.simpanTalangan(a, lama, null, null, listOf(t("Andi", 50_000_00)), null)
        assertEquals(-50_000_00L, saldo()); assertEquals(0, d.buku(akun(0)).catatan.size)
        val utang = d.buku(akun(0)).talangan.single()
        // ditraktir sebagian: sisanya tetap ditagih
        val separuh = d.simpanTalangan(a, null, c(b, 30_000_00, "Traktir"), null, emptyList(), utang)
        assertEquals(-50_000_00L, saldo()); assertEquals(20_000_00L, d.buku(akun(0)).belumBayar.single().single().sen)
        d.urungkanTalangan(a, null, separuh.first, separuh.second, utang); assertEquals(utang, d.buku(akun(0)).talangan.single())
        // tidak jadi dibayar: menjadi pengeluaran, saldonya tidak bergerak
        val jadi = d.simpanTalangan(a, null, c(b, 50_000_00, "Traktir"), null, emptyList(), utang)
        assertEquals(-50_000_00L, saldo()); assertEquals(0, d.buku(akun(0)).talangan.size)
        d.urungkanTalangan(a, null, jadi.first, jadi.second, utang); assertEquals(1, d.buku(akun(0)).belumBayar.size)
        d.urungkanTalangan(a, lama, null, semua.second, null); assertEquals(lama, d.buku(akun(0)).catatan.single()); assertEquals(-50_000_00L, saldo())
    }

    @Test fun nominalTalanganBisaDiubahSelamaBelumDibayar() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        fun buku() = d.buku(akun(0))
        d.simpanTalangan(a, null, null, null, listOf(Talangan(0, "Andi", "Makan", 10_000_00, kini, cash), Talangan(0, "Andi", "Kopi", 5_000_00, kini, cash)), null)
        val makan = buku().talangan.first { it.ket == "Makan" }
        d.ubahNominalTalangan(makan, 20_000_00)
        assertEquals(25_000_00L, buku().belumBayar.single().sumOf { it.sen }); assertEquals(-25_000_00L, buku().saldo[cash])
        assertEquals("yang lain tetap", makan.copy(sen = 20_000_00), buku().talangan.first { it.id == makan.id })
        d.ubahNominalTalangan(makan, makan.sen); assertEquals(makan, buku().talangan.first { it.id == makan.id }); assertEquals(-15_000_00L, buku().saldo[cash])
        assertThrows(IllegalArgumentException::class.java) { d.ubahNominalTalangan(makan, 0) }
        // dibayar sebagian: yang diubah hanya sisanya
        d.bayarTalangan(a, "Andi", 4_000_00, cash, kini)
        val sisa = buku().talangan.first { it.lunas == null && it.sen != 10_000_00L && it.sen != 5_000_00L }
        d.ubahNominalTalangan(sisa, 16_000_00); assertEquals(4_000_00L, buku().talangan.single { it.lunas != null }.sen)
        d.bayarTalangan(a, "Andi", buku().belumBayar.single().sumOf { it.sen }, cash, kini); assertEquals(0L, buku().saldo[cash])
        assertThrows("sudah lunas", IllegalStateException::class.java) { d.ubahNominalTalangan(sisa, 1_000_00) }
    }

    @Test fun talanganDibayarSebagianDanDompetnyaDigabung() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        d.tambahDompet(a, "GoPay"); val gopay = d.buku(akun(0)).dompet.last().id
        fun buku() = d.buku(akun(0))
        d.simpanTalangan(a, null, null, null, listOf(Talangan(0, "Andi", "Makan", 20_000_00, kini.minusDays(2), cash), Talangan(0, "andi", "Kopi", 15_000_00, kini, cash), Talangan(0, "Budi", "", 5_000_00, kini, cash)), null)
        assertEquals(listOf(35_000_00L, 5_000_00L), buku().belumBayar.map { o -> o.sumOf { it.sen } })
        val bayar = d.bayarTalangan(a, "ANDI", 25_000_00, gopay, kini)
        assertEquals(listOf(10_000_00L, 5_000_00L), buku().belumBayar.map { o -> o.sumOf { it.sen } }); assertEquals("yang tersisa yang terbaru", "Kopi", buku().belumBayar[0].single().ket)
        assertEquals(-40_000_00L, buku().saldo[cash]); assertEquals(25_000_00L, buku().saldo[gopay]); assertEquals("bukan pemasukan", 0, buku().catatan.size)
        d.urungkanBayar(bayar); assertEquals(3, buku().talangan.size); assertEquals(0L, buku().saldo[gopay]); assertEquals(35_000_00L, buku().belumBayar[0].sumOf { it.sen })
        assertThrows(IllegalArgumentException::class.java) { d.bayarTalangan(a, "Andi", 35_000_01, gopay, kini) }
        d.bayarTalangan(a, "Andi", 35_000_00, gopay, kini)
        assertThrows("masih dipakai talangan", SQLiteConstraintException::class.java) { d.hapusDompet(gopay) }
        assertEquals(35_000_00L, buku().saldo[gopay])
        val g = d.gabungkanDompet(gopay, cash); assertEquals(-5_000_00L, buku().saldo[cash]); assertEquals(setOf(cash), buku().talangan.flatMap { listOfNotNull(it.dompet, it.lunasKe) }.toSet())
        d.urungkanGabung(g); assertEquals(35_000_00L, buku().saldo[gopay]); assertEquals(-40_000_00L, buku().saldo[cash])
        val lunas = buku().talangan.first { it.ket == "Makan" }; d.belumLunas(lunas); assertEquals(15_000_00L, buku().saldo[gopay]); d.lunasLagi(lunas); assertEquals(35_000_00L, buku().saldo[gopay])
        d.kosongkanAkun(a); assertEquals(0, buku().talangan.size)
    }

    @Test fun titipanDipakaiDiubahDanDiurungkan() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        fun buku() = d.buku(akun(0))
        fun t(orang: String, j: JenisTitip, sen: Long, dompet: Long? = cash) = Titipan(0, orang, j, "", sen, kini, dompet)
        val masuk = d.simpanTitipan(a, t("Andi", JenisTitip.Masuk, 100_000_00))
        assertEquals(100_000_00L, buku().saldo[cash]); assertEquals("bukan pemasukan", 0, buku().catatan.size); assertEquals(1, d.jumlahHariIni(a, kini))
        // belanja 150 ribu: 20 ribu milik sendiri, 130 ribu untuk Andi, jadi kurang 30 ribu
        val g = buku().bagi(listOf(BagianTeman("andi", 130_000_00)), "Beras", kini, cash)
        val s = d.simpanTalangan(a, null, c(b, 20_000_00), null, g.talangan, null, g.titip)
        assertEquals(-50_000_00L, buku().saldo[cash]); assertEquals(0L, buku().sisaTitip("Andi")); assertEquals(30_000_00L, buku().belumBayar.single().single().sen)
        assertThrows("sudah terpakai", IllegalStateException::class.java) { d.hapusTitipan(a, masuk) }
        assertThrows(IllegalStateException::class.java) { d.ubahNominalTitipan(a, masuk, 99_999_99) }
        assertThrows(IllegalStateException::class.java) { d.simpanTitipan(a, t("Andi", JenisTitip.Kembali, 1)) }
        assertEquals("yang gagal tidak mengubah apa pun", 2, buku().titipan.size); assertEquals(-50_000_00L, buku().saldo[cash])
        d.urungkanTalangan(a, null, s.first, s.second, null, s.third)
        assertEquals(100_000_00L, buku().saldo[cash]); assertEquals(100_000_00L, buku().sisaTitip("Andi")); assertEquals(0, buku().talangan.size); assertEquals(0, buku().catatan.size)
        // dikembalikan, lalu nominalnya diperbaiki
        val balik = d.simpanTitipan(a, t("ANDI", JenisTitip.Kembali, 40_000_00)); assertEquals(60_000_00L, buku().sisaTitip("Andi")); assertEquals(60_000_00L, buku().saldo[cash])
        d.ubahNominalTitipan(a, balik, 100_000_00); assertEquals(0L, buku().saldo[cash]); d.hapusTitipan(a, balik); d.hapusTitipan(a, masuk); assertEquals(0, buku().titipan.size)
        d.hapusTitipan(a, masuk, false); assertEquals(100_000_00L, buku().totalTitip)
        // pemasukan yang ternyata titipan: saldonya tetap
        val lama = c(b, 70_000_00, "Dari Budi", Jenis.Masuk).let { it.copy(id = d.tambah(a, it)) }
        val ganti = d.simpanTitipan(a, t("Budi", JenisTitip.Masuk, 70_000_00), lama.id)
        assertEquals(170_000_00L, buku().saldo[cash]); assertEquals(0, buku().catatan.size); d.urungkanTitipan(a, ganti, lama.id); assertEquals(lama, buku().catatan.single()); assertEquals(0L, buku().sisaTitip("Budi"))
        d.simpanTitipan(a, t("Cici", JenisTitip.Masuk, 5_000_00, null)); assertEquals("sudah terhitung", 170_000_00L, buku().saldo[cash]); assertEquals(5_000_00L, buku().sisaTitip("Cici"))
    }

    @Test fun berhentiBerulangSaatJadiTitipanAtauTalangan() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        fun buku() = d.buku(akun(0))
        fun berulang(j: Jenis) = d.simpan(a, c(b, 50_000_00, "Bulanan", j), Pola.Bulan1, null)
        // tombolnya baru muncul setelah "Tidak berulang" dipilih, jadi aturannya harus ikut berhenti
        val masuk = berulang(Jenis.Masuk)
        val id = d.simpanTitipan(a, Titipan(0, "Andi", JenisTitip.Masuk, "", 50_000_00, kini, cash), masuk.id)
        assertEquals("titipan", 0, d.aturan(a).size); assertEquals(0, d.catatUlang(kini.plusMonths(1)).size)
        d.urungkanTitipan(a, id, masuk.id, masuk.ulang); assertEquals(masuk, buku().catatan.single()); assertEquals(masuk.ulang, d.aturan(a).single().id)
        d.batalkanAturan(masuk.ulang!!)
        // semuanya untuk teman
        val keluar = berulang(Jenis.Keluar)
        val utang = listOf(Talangan(0, "Andi", "Makan", 50_000_00, kini, cash))
        val s = d.simpanTalangan(a, keluar, null, null, utang, null)
        assertEquals("talangan", 0, d.aturan(a).size)
        d.urungkanTalangan(a, keluar, s.first, s.second, null, s.third, keluar.ulang); assertEquals(keluar, buku().catatan.single()); assertEquals(keluar.ulang, d.aturan(a).single().id)
        // sebagian untuk teman
        val t = d.simpanTalangan(a, keluar, keluar.copy(sen = 30_000_00), null, listOf(utang[0].copy(sen = 20_000_00)), null); assertEquals(0, d.aturan(a).size)
        d.urungkanTalangan(a, keluar, t.first, t.second, null, t.third, keluar.ulang); assertEquals(keluar.ulang, d.aturan(a).single().id)
    }

    @Test fun titipanIkutDompetCadanganDanVersiLama() {
        val b = d.buku(akun(0)); val a = b.akun.id; val cash = b.dompet.first().id
        fun buku() = d.buku(akun(0))
        d.tambahDompet(a, "GoPay"); val gopay = buku().dompet.last().id
        val id = d.simpanTitipan(a, Titipan(0, "Andi", JenisTitip.Masuk, "", 50_000_00, kini, gopay))
        assertThrows("masih dipakai titipan", SQLiteConstraintException::class.java) { d.hapusDompet(gopay) }
        val g = d.gabungkanDompet(gopay, cash); assertEquals(50_000_00L, buku().saldo[cash]); d.urungkanGabung(g); assertEquals(50_000_00L, buku().saldo[gopay])
        // titipan saja sudah data yang harus aman
        val f = java.io.File(ctx.cacheDir, "uji-titip.db"); d.cadangkan(f); val isi = Cadangan.periksa(ctx, f.inputStream()); assertEquals(false, isi.kosong)
        d.hapusTitipan(a, id); d.hapusDompet(gopay); assertEquals(1, buku().dompet.size)
        d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db"); assertEquals(50_000_00L, buku().sisaTitip("Andi"))
        // cadangan dari versi 9, yang belum mengenal titipan
        d.tambah(a, c(b, 100)); d.cadangkan(f); val catatan = buku().catatan
        android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { it.execSQL("DROP TABLE titipan"); it.version = 9 }
        val lama = Cadangan.periksa(ctx, f.inputStream()); d.close(); Cadangan.pulihkan(ctx, lama, "tes.db"); d = Data(ctx, "tes.db"); f.delete()
        assertEquals(catatan, buku().catatan); assertEquals(0, buku().titipan.size)
        d.simpanTitipan(a, Titipan(0, "Andi", JenisTitip.Masuk, "", 50_000_00, kini, cash)); assertEquals(50_000_00L, buku().totalTitip)
        d.kosongkanAkun(a); assertEquals(0, buku().titipan.size)
    }

    @Test fun tagDisimpanDigabungDanDiurungkan() {
        val a = d.buku(akun(0)); val i = a.akun.id; val lain = akun(1)
        fun tag() = d.buku(akun(0)).catatan.sortedBy { it.id }.map { it.tag }
        val satu = d.simpan(i, c(a, 100).copy(tag = listOf("Jogja", "Kuliner")), null, null)
        d.simpan(i, c(a, 200).copy(tag = listOf("Jogja 2")), null, null)
        val hapus = d.simpan(i, c(a, 300).copy(tag = listOf("Jogja")), null, null); d.hapus(i, hapus.id)
        d.tambah(lain.id, c(d.buku(lain), 400).copy(tag = listOf("Jogja")))
        assertEquals(listOf(listOf("Jogja", "Kuliner"), listOf("Jogja 2")), tag())
        // ulang ikut membawa tagnya
        d.buatAturan(i, c(a, 500).copy(tag = listOf("Jogja")), Pola.Harian, kini)
        val u = d.gantiTag(i, "Jogja", "Kuliner")
        assertEquals("tidak dobel, dan yang mirip tidak ikut", listOf(listOf("Kuliner"), listOf("Jogja 2")), tag())
        assertEquals(listOf("Kuliner"), d.catatUlang(kini.plusDays(1)).single().tag); d.batalkan(d.buku(akun(0)).catatan.first().id)
        assertEquals("akun lain tidak tersentuh", listOf("Jogja"), d.buku(lain).catatan.single().tag)
        d.hapus(i, hapus.id, false); assertEquals(listOf("Kuliner"), tag()[2])
        d.urungkanTag(u); assertEquals(listOf(listOf("Jogja", "Kuliner"), listOf("Jogja 2"), listOf("Jogja")), tag())
        d.gantiTag(i, "Jogja", null); assertEquals(listOf(listOf("Kuliner"), listOf("Jogja 2"), emptyList()), tag())
        d.ubah(i, satu); assertEquals(satu.tag, tag()[0])
        assertEquals("saldo tetap", -600L, d.buku(akun(0)).saldo.values.sum())
    }

    @Test fun daftarTagDiaturSendiri() {
        val a = d.buku(akun(0)); val i = a.akun.id; val lain = akun(1).id
        fun semua() = d.buku(akun(0)).semuaTag()
        d.simpan(i, c(a, 100).copy(tag = listOf("Jogja")), null, null)
        d.aturDaftarTag(i, semua() + "Lomba"); d.aturDaftarTag(lain, listOf("Lomba"))
        assertEquals("yang belum dipakai tetap ada", listOf("Jogja", "Lomba"), semua())
        d.aturDaftarTag(i, semua().reversed()); assertEquals(listOf("Lomba", "Jogja"), semua())
        val ganti = d.gantiTag(i, "Jogja", "Solo"); assertEquals(listOf("Lomba", "Solo"), semua()); d.urungkanTag(ganti); assertEquals(listOf("Lomba", "Jogja"), semua())
        val gabung = d.gantiTag(i, "Lomba", "Jogja"); assertEquals(listOf("Jogja"), semua()); d.urungkanTag(gabung); assertEquals(listOf("Lomba", "Jogja"), semua())
        val hapus = d.gantiTag(i, "Lomba", null); assertEquals(listOf("Jogja"), semua()); d.urungkanTag(hapus); assertEquals(listOf("Lomba", "Jogja"), semua())
        assertEquals("akun lain tidak tersentuh", listOf("Lomba"), d.buku(akun(1)).semuaTag())
        // ikut ke cadangan
        val f = java.io.File(ctx.cacheDir, "uji-tag.db"); d.cadangkan(f); val isi = Cadangan.periksa(ctx, f.inputStream())
        d.aturDaftarTag(i, emptyList()); d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db"); f.delete(); assertEquals(listOf("Lomba", "Jogja"), semua())
        d.kosongkanAkun(i); assertEquals(0, semua().size); d.hapusAkun(lain); assertEquals(1, d.akun().size)
        // dari 0.10.0, yang belum punya daftar ini
        d.tambah(i, c(d.buku(akun(0)), 100).copy(tag = listOf("Solo")))
        d.writableDatabase.run { execSQL("DROP TABLE tag"); version = 7 }; d.close(); d = Data(ctx, "tes.db")
        assertEquals(listOf("Solo"), semua()); d.aturDaftarTag(i, listOf("Baru", "Solo")); assertEquals(listOf("Baru", "Solo"), semua())
    }

    @Test fun naikDariVersiSebelumTag() {
        val a = d.buku(akun(0)); d.simpan(a.akun.id, c(a, 100), Pola.Harian, null); val asli = d.buku(akun(0)).catatan
        d.writableDatabase.run { execSQL("ALTER TABLE catatan DROP COLUMN tag"); execSQL("ALTER TABLE ulang DROP COLUMN tag"); version = 6 }
        d.close(); d = Data(ctx, "tes.db")
        assertEquals(asli, d.buku(akun(0)).catatan); assertEquals(1, d.aturan().size)
        d.ubah(a.akun.id, asli.single().copy(tag = listOf("Baru"))); assertEquals(listOf("Baru"), d.buku(akun(0)).catatan.single().tag)
    }

    @Test fun kunciPinDanJedanya() {
        val s = ctx.getSharedPreferences("tes_kunci", 0); s.edit().clear().commit()
        try {
            assertEquals(false, Kunci.nyala(s)); assertEquals("belum dipasang", false, Kunci.coba(s, "0000"))
            Kunci.pasang(s, "0123"); assertEquals(true, Kunci.nyala(s))
            assertEquals("PIN tidak tersimpan apa adanya", false, s.all.values.any { "0123" in it.toString() })
            val t = 1_000_000L
            repeat(4) { assertEquals(false, Kunci.coba(s, "9999", t)) }
            assertEquals("yang keempat belum dijeda", 0L, Kunci.sisa(s, t)); assertEquals(true, Kunci.coba(s, "0123", t))
            repeat(5) { Kunci.coba(s, "9999", t) }
            assertEquals("hitungan mulai lagi setelah benar", 30_000L, Kunci.sisa(s, t))
            assertEquals("yang benar pun ditolak selama jeda", false, Kunci.coba(s, "0123", t + 29_999))
            assertEquals("jam dimundurkan tidak memperpanjang", 30_000L, Kunci.sisa(s, 0))
            assertEquals(false, Kunci.coba(s, "9999", t + 30_000)); assertEquals(60_000L, Kunci.sisa(s, t + 30_000))
            assertEquals(true, Kunci.coba(s, "0123", t + 90_000)); assertEquals(0L, Kunci.sisa(s, t + 90_000))
            Kunci.pasang(s, "4567"); assertEquals(false, Kunci.coba(s, "0123", t)); assertEquals(true, Kunci.coba(s, "4567", t))
            Kunci.lepas(s); assertEquals(0, s.all.size)
            assertEquals(listOf(0L, 30_000L, 60_000L, 240_000L, 300_000L, 300_000L), listOf(4, 5, 6, 8, 9, 500).map(Kunci::jeda))
        } finally { ctx.deleteSharedPreferences("tes_kunci") }
    }

    @Test fun hariYangHanyaTalanganSudahTercatat() {
        val b = d.buku(akun(0)); val a = b.akun.id
        val (_, id) = d.simpanTalangan(a, null, null, null, listOf(Talangan(0, "Andi", "Makan", 20_000_00, kini, b.dompet.first().id)), null)
        assertEquals(1, d.jumlahHariIni(a, kini)); assertEquals("hari lain", 0, d.jumlahHariIni(a, kini.minusDays(1)))
        d.hapusTalangan(id.single()); assertEquals(0, d.jumlahHariIni(a, kini))
    }

    @Test fun cadanganSebelumAdaTalanganTetapBisaDipulihkan() {
        val b = d.buku(akun(0)); d.tambah(b.akun.id, c(b, 15_000_00)); val asli = d.buku(akun(0)).catatan
        val f = java.io.File(ctx.cacheDir, "uji-lama.db"); d.cadangkan(f)
        android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { it.execSQL("DROP TABLE talangan"); it.version = 5 }
        d.simpanTalangan(b.akun.id, null, null, null, listOf(Talangan(0, "Andi", "Makan", 20_000_00, kini, b.dompet.first().id)), null)
        val isi = Cadangan.periksa(ctx, f.inputStream()); assertEquals(1, isi.catatan)
        d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db"); f.delete()
        val pulih = d.buku(akun(0)); assertEquals(asli, pulih.catatan); assertEquals(0, pulih.talangan.size); assertEquals(-15_000_00L, pulih.saldo[b.dompet.first().id])
        d.simpanTalangan(b.akun.id, null, null, null, listOf(Talangan(0, "Budi", "", 5_000_00, kini, b.dompet.first().id)), null); assertEquals(1, d.buku(akun(0)).belumBayar.size)
    }

    @Test fun liburYangSudahLewat() {
        val i = akun(0).id
        val id = d.mulaiLibur(i, kini.minusDays(3), kini.minusDays(1))
        assertEquals(null, d.buku(akun(0)).liburAktif); assertEquals(true, d.buku(akun(0)).sedangLibur(kini.minusDays(2), kini))
        d.hapusLibur(id); assertEquals(0, d.buku(akun(0)).libur.size)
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
        assertThrows(SQLiteConstraintException::class.java) { d.akhiriLibur(a.akun, aktif, kini, 999, 1) }
        assertEquals(aktif, d.buku(akun(0)).liburAktif)
        d.akhiriLibur(a.akun, aktif, kini, a.dompet.first().id, -700_00)
        val b = d.buku(akun(0))
        assertNull(b.liburAktif)
        assertEquals(kini.minusDays(1), b.libur.single().selesai)
        assertEquals(-700_00L, b.saldo[a.dompet.first().id])
        d.mulaiLibur(i, kini)
        d.akhiriLibur(a.akun, d.buku(akun(0)).liburAktif!!, kini, a.dompet.first().id, null)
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
        assertEquals(0, b.catatan.size); assertEquals(1, b.dompet.size); assertEquals(15, b.kategori.size)
        assertThrows(GagalBaca::class.java) { salinDatabase(ctx, "PK bukan sqlite sama sekali".byteInputStream()) }
        assertThrows(GagalBaca::class.java) { salinDatabase(ctx, "".byteInputStream()) }
    }

    @Test fun cadangkanLaluPulihkan() {
        val a = d.buku(akun(0)); d.tambah(a.akun.id, c(a, 15_000_00)); d.namaiAkun(a.akun.id, "Kosan")
        val f = java.io.File(ctx.cacheDir, "uji-cadangan.db"); d.cadangkan(f)
        val asli = d.buku(akun(0)).catatan
        d.tambah(a.akun.id, c(a, 99_00, "Sesudah cadangan"))
        val isi = Cadangan.periksa(ctx, f.inputStream())
        assertEquals(1, isi.catatan); assertEquals("Kosan, Akun 2", isi.akun)
        d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db")
        assertEquals(asli, d.buku(akun(0)).catatan); assertEquals("Kosan", akun(0).nama)
        // file Money Manager dan file rusak ditolak
        val mm = contoh(); assertThrows(GagalBaca::class.java) { Cadangan.periksa(ctx, mm.inputStream()) }; hapusSementara(mm)
        val potong = f.readBytes().let { it.copyOf(it.size / 2) }
        assertThrows(GagalBaca::class.java) { Cadangan.periksa(ctx, potong.inputStream()) }
        f.delete()
    }

    @Test fun cadanganTanpaAkunAtauDompetDitolak() {
        val a = d.buku(akun(0)); d.tambah(a.akun.id, c(a, 100)); val asli = d.buku(akun(0)).catatan
        fun file(vararg sql: String) = java.io.File(ctx.cacheDir, "uji-kosong.db").also { f ->
            d.cadangkan(f)
            android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { x -> sql.forEach(x::execSQL) }
        }
        val kosong = file("DELETE FROM catatan", "DELETE FROM dompet", "DELETE FROM kategori", "DELETE FROM akun")
        assertThrows(GagalBaca::class.java) { Cadangan.periksa(ctx, kosong.inputStream()) }
        // cukup satu akun yang tidak punya dompet, atau semua dompetnya disembunyikan
        val i = akun(1).id
        listOf("DELETE FROM dompet WHERE akun = $i", "UPDATE dompet SET arsip = 1 WHERE akun = $i").forEach { sql ->
            assertThrows(sql, GagalBaca::class.java) { Cadangan.periksa(ctx, file(sql).inputStream()) }
        }
        // kalau tetap sampai ke pemulihan, datanya dikembalikan
        val isi = IsiCadangan(file("DELETE FROM catatan", "DELETE FROM dompet"), 0, "", null)
        d.close(); assertThrows(GagalBaca::class.java) { Cadangan.pulihkan(ctx, isi, "tes.db") }; d = Data(ctx, "tes.db")
        assertEquals("data yang sekarang kembali", asli, d.buku(akun(0)).catatan)
        kosong.delete()
    }

    @Test fun mengubahCatatanMenutupNotifikasinya() {
        val n = ctx.getSystemService(android.app.NotificationManager::class.java)
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val a = d.buku(akun(0)); val dua = listOf(c(a, 100_000_00, "Tagihan"), c(a, 50_000_00, "Air")).map { it.copy(id = d.tambah(a.akun.id, it)) }
        fun tampil(harus: Int): Int { repeat(20) { if (n.activeNotifications.count { it.id >= 1000 } == harus) return harus; Thread.sleep(100) }; return n.activeNotifications.count { it.id >= 1000 } }
        n.cancelAll(); CatatOtomatis.beriTahu(ctx, dua, d); assertEquals(2, tampil(2))
        CatatOtomatis.tutup(ctx, dua[0].id); assertEquals("hanya miliknya yang ditutup", 1, tampil(1))
        n.cancelAll()
        // akun lain tetap tercatat, tapi notifikasinya hanya untuk akun yang sedang dipakai
        val b = d.buku(akun(1)); val lain = c(b, 70_000_00, "Kos").let { it.copy(id = d.tambah(b.akun.id, it)) }
        val pilihan = setelan(ctx); val semula = pilihan.getLong("akun", 0)
        fun judul() = n.activeNotifications.filter { it.id >= 1000 }.map { it.notification.extras.getString("android.title")!!.substringBefore(" ") }.sorted()
        try {
            // 0: belum pernah memilih, jadi akun pertama yang terbuka
            for ((id, harus) in listOf(a.akun.id to listOf("Air", "Tagihan"), b.akun.id to listOf("Kos"), 0L to listOf("Air", "Tagihan"))) {
                pilihan.edit().putLong("akun", id).commit()
                n.cancelAll(); tampil(0); CatatOtomatis.beriTahu(ctx, dua + lain, d); tampil(harus.size); Thread.sleep(300)
                assertEquals(harus, judul())
            }
        } finally { pilihan.edit().putLong("akun", semula).commit(); n.cancelAll() }
    }

    @Test fun notifikasiYangSudahTampilIkutDisamarkan() {
        val n = ctx.getSystemService(android.app.NotificationManager::class.java)
        InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(ctx.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val a = d.buku(akun(0)); val dua = listOf(c(a, 850_000_00, "Tagihan"), c(a, 50_000_00, "")).map { it.copy(id = d.tambah(a.akun.id, it)) }
        val pilihan = setelan(ctx); val akunSemula = pilihan.getLong("akun", 0); val samarSemula = pilihan.getBoolean("sembunyi_nominal", false)
        fun milik() = n.activeNotifications.filter { it.id >= 1000 && it.tag == null }.map { it.notification }
        fun judul() = milik().map { it.extras.getCharSequence("android.title").toString() }.sorted()
        fun tunggu(harus: List<String>) { repeat(30) { if (judul() == harus) return; Thread.sleep(100) }; assertEquals(harus, judul()) }
        try {
            pilihan.edit().putLong("akun", a.akun.id).commit(); Nominal.pilih(ctx, false)
            n.cancelAll(); tunggu(emptyList()); CatatOtomatis.beriTahu(ctx, dua, d); tunggu(listOf("Makan 50.000 tercatat", "Tagihan 850.000 tercatat"))
            Nominal.pilih(ctx, true); tunggu(listOf("Makan tercatat", "Tagihan tercatat"))
            assertEquals("Batalkan tetap ada", listOf("Batalkan", "Batalkan"), milik().map { it.actions.single().title.toString() })
            n.cancelAll(); tunggu(emptyList()); CatatOtomatis.beriTahu(ctx, dua, d); tunggu(listOf("Makan tercatat", "Tagihan tercatat"))
        } finally { pilihan.edit().putLong("akun", akunSemula).commit(); Nominal.pilih(ctx, samarSemula); n.cancelAll() }
    }

    @Test fun pemulihanGagalTidakMenyentuhDataLama() {
        d.close()
        val asli = ctx.getDatabasePath("tes.db"); asli.setLastModified(1_000_000_000_000)
        // versi 4 dengan akun tanpa dompet lolos pemeriksaan awal dan baru gagal setelah dibuka
        Data(ctx, "tes2.db").use { x ->
            x.tambah(x.akun()[0].first.id, c(x.buku(x.akun()[0].first), 100))
            x.writableDatabase.run { execSQL("INSERT INTO akun(nama, warna) VALUES('Kosong', 0)"); execSQL("INSERT INTO tempel(akun, teks) SELECT max(id), 'x' FROM akun") }
        }
        val c = Cadangan.periksa(ctx, ctx.getDatabasePath("tes2.db").inputStream().let { i -> val f = java.io.File(ctx.cacheDir, "v4.db"); f.outputStream().use { o -> i.use { it.copyTo(o) } }
            android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, 0).use { it.execSQL("DROP TABLE tag"); it.execSQL("DROP TABLE talangan"); it.version = 4 }; f.inputStream() })
        assertThrows(GagalBaca::class.java) { Cadangan.pulihkan(ctx, c, "tes.db") }
        assertEquals("database lama tidak pernah diganti", 1_000_000_000_000, asli.lastModified())
        assertEquals("tidak ada sisa", emptyList<String>(), asli.parentFile!!.list()!!.filter { it.contains(".baru") })
        ctx.deleteDatabase("tes2.db"); d = Data(ctx, "tes.db"); assertEquals(2, d.akun().size)
    }

    @Test fun pemulihanMenungguAlarm() {
        val a = d.buku(akun(0)); d.tambah(a.akun.id, c(a, 100)); val asli = d.buku(akun(0)).catatan
        val f = java.io.File(ctx.cacheDir, "uji-alarm.db"); d.cadangkan(f); val isi = Cadangan.periksa(ctx, f.inputStream()); d.close()
        val pulih = java.util.concurrent.FutureTask { Cadangan.pulihkan(ctx, isi, "tes.db") }
        Data.sendiri(ctx, "tes.db") { x ->
            x.tambah(a.akun.id, c(a, 200))
            Thread(pulih).start(); Thread.sleep(400)
            assertEquals("pemulihan menunggu", false, pulih.isDone)
            x.tambah(a.akun.id, c(a, 300)); assertEquals(3, x.buku(a.akun).catatan.size)
        }
        pulih.get(10, java.util.concurrent.TimeUnit.SECONDS); d = Data(ctx, "tes.db"); f.delete()
        assertEquals("isinya persis cadangan", asli, d.buku(akun(0)).catatan)
        // data yang diganti disisakan utuh, termasuk yang dicatat alarm
        Data(ctx, "receh-sebelum-pulih.db").use { assertEquals(3, it.buku(a.akun).catatan.size) }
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
        assertEquals("Akun 2 yang belum disentuh dibuang", 1, d.akun().size)
        val s = d.simpan(b.akun.id, b.catatan.single(), Pola.Harian, byteArrayOf(1))
        assertEquals(s, d.buku(akun(0)).catatan.single())
        d.hapus(b.akun.id, s.id)
        assertEquals(0, d.buku(akun(0)).catatan.size)
    }

    @Test fun aturKategori() {
        val a = d.buku(akun(0)); val food = a.kategori.first()
        d.tambah(a.akun.id, c(a, 100))
        d.hapusKategori(food.id); d.hapusKategori(a.kategori[1].id)
        var b = d.buku(akun(0))
        assertEquals("yang dipakai disembunyikan", true, b.kategori(food.id)!!.arsip)
        assertNull("yang tidak dipakai dihapus", b.kategori(a.kategori[1].id))
        val kopi = d.simpanKategori(a.akun.id, 0, Jenis.Keluar, "Kopi", "kopi")
        assertEquals("Kopi", d.buku(akun(0)).kategori(kopi)?.nama)
        assertEquals("mengubah tetap id yang sama", kopi, d.simpanKategori(a.akun.id, kopi, Jenis.Keluar, "Kopi", "kopi"))
        b = d.buku(akun(0)); assertEquals("Kopi", b.kategori.last().nama)
        d.urutkanKategori(b.kategori.map { it.id }.reversed())
        assertEquals("Kopi", d.buku(akun(0)).kategori.first().nama)
    }

    @Test fun aturSubkategori() {
        val i = akun(0).id
        fun b() = d.buku(akun(0))
        val food = b().kategori.first()
        val minum = d.simpanSub(i, food.id, 0, "Minuman"); val jajan = d.simpanSub(i, food.id, 0, "Jajan")
        assertEquals(listOf("Minuman", "Jajan"), b().subDari(food.id).map { it.nama })
        d.simpanSub(i, food.id, minum, "Kopi"); d.urutkanSub(listOf(jajan, minum))
        assertEquals(listOf(jajan to "Jajan", minum to "Kopi"), b().subDari(food.id).map { it.id to it.nama })
        assertEquals("akun lain tidak ikut", 0, d.buku(akun(1)).sub.size)
        val satu = d.simpan(i, c(b(), 100).copy(sub = minum), Pola.Harian, null); val hapus = d.tambah(i, c(b(), 200).copy(sub = minum)); d.hapus(i, hapus); d.tambah(i, c(b(), 300).copy(sub = jajan))
        assertEquals(minum, d.aturan(i).single().isi.sub)
        d.catatUlang(kini.plusDays(1)); assertEquals("yang berulang ikut subnya", 2, b().catatan.count { it.sub == minum })
        val lama = b().catatan
        val h = d.hapusSub(minum)
        assertEquals(listOf(jajan), b().sub.map { it.id }); assertEquals("catatannya tetap di kategorinya", lama.map { it.id to food.id }, b().catatan.map { it.id to it.kategori })
        assertEquals(1, b().catatan.count { it.sub != null }); assertNull(d.aturan(i).single().isi.sub)
        d.urungkanSub(h)
        assertEquals(lama, b().catatan); assertEquals(listOf(jajan, minum), b().sub.map { it.id }); assertEquals(minum, d.aturan(i).single().isi.sub)
        d.hapus(i, hapus, false); assertEquals("yang sudah dihapus juga kembali subnya", minum, b().catatan.first { it.id == hapus }.sub)
        // kategorinya diganti sebelum Urungkan ditekan: subnya tidak ikut menempel di kategori lain
        val h2 = d.hapusSub(minum); val pindah = b().catatan.first { it.id == satu.id }.copy(kategori = b().kategori[1].id)
        d.ubah(i, pindah); d.urungkanSub(h2); assertEquals(pindah, b().catatan.first { it.id == satu.id }); d.ubah(i, lama.first { it.id == satu.id })
        // mengganti sub di satu catatan bersama polanya ikut ke aturannya
        d.simpan(i, b().catatan.first { it.id == satu.id }.copy(sub = jajan), Pola.Minggu1, null); assertEquals(jajan, d.aturan(i).single().isi.sub)
        // kategori yang tidak dipakai hilang bersama subnya
        val lain = b().kategori[1]; d.simpanSub(i, lain.id, 0, "X"); d.hapusKategori(lain.id); assertNull(b().kategori(lain.id)); assertEquals(2, b().sub.size)
        d.kosongkanAkun(i); assertEquals(0, b().sub.size)
        d.simpanSub(i, b().kategori.first().id, 0, "Y"); d.hapusAkun(i); assertEquals(1, d.akun().size)
    }

    @Test fun naikDariVersiSebelumSub() {
        fun tanpaSub(db: android.database.sqlite.SQLiteDatabase) { db.execSQL("ALTER TABLE catatan DROP COLUMN sub"); db.execSQL("ALTER TABLE ulang DROP COLUMN sub"); db.execSQL("DROP TABLE sub"); db.version = 8 }
        val a = d.buku(akun(0)); d.simpan(a.akun.id, c(a, 100), Pola.Harian, null); val asli = d.buku(akun(0)).catatan
        val f = java.io.File(ctx.cacheDir, "v8.receh"); d.cadangkan(f)
        android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use(::tanpaSub)
        tanpaSub(d.writableDatabase); d.close(); d = Data(ctx, "tes.db")
        assertEquals(asli, d.buku(akun(0)).catatan); assertEquals(1, d.aturan().size)
        val s = d.simpanSub(a.akun.id, a.kategori.first().id, 0, "Minuman"); d.ubah(a.akun.id, asli.single().copy(sub = s)); assertEquals(s, d.buku(akun(0)).catatan.single().sub)
        // cadangan dari 0.10.14
        d.close(); Cadangan.pulihkan(ctx, Cadangan.periksa(ctx, f.inputStream()), "tes.db"); f.delete(); d = Data(ctx, "tes.db")
        assertEquals(asli, d.buku(akun(0)).catatan); assertEquals(0, d.buku(akun(0)).sub.size)
    }

    @Test fun berulangTercatatSekaliDenganTanggalAsli() {
        val a = d.buku(akun(0)); val i = a.akun.id
        val s = d.simpan(i, c(a, 800_000_00, "Kos").copy(tgl = LocalDate.of(2026, 10, 31)), Pola.Bulan1, null)
        // HP mati dua bulan: yang terlewat dicatat dengan tanggal aslinya
        assertEquals(listOf(LocalDate.of(2026, 11, 30)), d.catatUlang(kini).map { it.tgl })
        assertEquals("tidak dobel", 0, d.catatUlang(kini).size)
        assertEquals(listOf(LocalDate.of(2026, 12, 31)), d.catatUlang(LocalDate.of(2027, 1, 1)).map { it.tgl })
        val u = d.buku(akun(0)).ulang.single()
        assertEquals(LocalDate.of(2027, 1, 31), u.berikut)
        // yang dibatalkan tidak muncul lagi
        d.batalkan(d.buku(akun(0)).catatan.first().id)
        assertEquals(0, d.catatUlang(LocalDate.of(2027, 1, 1)).size)
        assertEquals(2, d.buku(akun(0)).catatan.size)
        // jumlah baru hanya untuk yang berikutnya
        d.aturUlang(u.copy(isi = u.isi.copy(sen = 850_000_00)))
        assertEquals(850_000_00L, d.catatUlang(LocalDate.of(2027, 1, 31)).single().sen)
        assertEquals(800_000_00L, d.buku(akun(0)).catatan.last().sen)
        d.hentikan(u.id)
        assertEquals(0, d.catatUlang(LocalDate.of(2027, 12, 31)).size)
        assertEquals("akun lain tidak tersentuh", 0, d.buku(akun(1)).catatan.size)
        d.batalkanAturan(s.ulang!!)
        assertEquals(0, d.buku(akun(0)).catatan.size)
    }

    @Test fun ubahPolaDanDompetDipakaiAturan() {
        val a = d.buku(akun(0)); val i = a.akun.id
        val s = d.simpan(i, c(a, 100), Pola.Harian, null)
        d.simpan(i, s.copy(sen = 200), Pola.Bulan1, null)
        assertEquals(Pola.Bulan1, d.aturan(i).single().pola)
        assertEquals("jumlah yang ikut diubah dipakai berikutnya", 200L, d.aturan(i).single().isi.sen)
        // yang tidak disentuh di catatan ini tetap milik aturannya
        d.ubahJumlahAturan(s.ulang!!, 500)
        d.simpan(i, s.copy(sen = 200, nama = "Kos", tag = listOf("Rumah")), Pola.Minggu1, null)
        d.aturan(i).single().isi.let { assertEquals(listOf(500L, "Kos", listOf("Rumah")), listOf(it.sen, it.nama, it.tag)) }
        d.simpan(i, s, null, null)
        assertEquals(0, d.aturan(i).size)
        // dijadwalkan saja, belum ada catatan
        val dompet = d.run { tambahDompet(i, "Dana"); buku(akun(0)).dompet.last().id }
        val u = d.buatAturan(i, c(a, 300).copy(tgl = kini.plusDays(3), dompet = dompet), Pola.Minggu1, kini.plusDays(2))
        assertEquals(0, d.catatUlang(kini.plusDays(2)).size)
        assertThrows(SQLiteConstraintException::class.java) { d.hapusDompet(dompet) }
        d.hentikan(u); d.hapusDompet(dompet)
        assertEquals(1, d.buku(akun(0)).dompet.size)
    }

    @Test fun duaKoneksiBersamaanTidakDobel() {
        val a = d.buku(akun(0))
        d.simpan(a.akun.id, c(a, 100).copy(tgl = kini.minusDays(30)), Pola.Harian, null)
        val n = java.util.concurrent.atomic.AtomicInteger()
        (1..2).map { Thread { Data(ctx, "tes.db").use { n.addAndGet(it.catatUlang(kini).size) } }.apply { start() } }.forEach { it.join() }
        assertEquals(30, n.get()); assertEquals(31, d.buku(akun(0)).catatan.size)
    }

    @Test fun fotoIkutCadanganDanDibersihkan() {
        val a = d.buku(akun(0)); val i = a.akun.id
        val gambar = ByteArray(1_490_000) { (it % 251).toByte() }
        val s = d.simpan(i, c(a, 100), null, gambar)
        org.junit.Assert.assertArrayEquals(gambar, d.foto(s.foto!!))
        val f = java.io.File(ctx.cacheDir, "uji-foto.db"); d.cadangkan(f)
        // diganti: yang lama masih ada untuk Urungkan, lalu dibersihkan
        val baru = d.simpan(i, s, null, byteArrayOf(1, 2))
        assertEquals(gambar.size, d.foto(s.foto!!)!!.size)
        d.bersihkanFoto(); assertNull(d.foto(s.foto!!)); assertEquals(2, d.foto(baru.foto!!)!!.size)
        d.hapus(i, s.id); d.bersihkanFoto(); assertNull(d.foto(baru.foto!!))
        d.close(); Cadangan.pulihkan(ctx, Cadangan.periksa(ctx, f.inputStream()), "tes.db"); d = Data(ctx, "tes.db")
        org.junit.Assert.assertArrayEquals(gambar, d.foto(d.buku(akun(0)).catatan.single().foto!!))
        f.delete()
    }

    @Test fun fotoBesarDikecilkan() {
        val f = java.io.File(ctx.cacheDir, "uji.jpg")
        val b = android.graphics.Bitmap.createBitmap(4000, 3000, android.graphics.Bitmap.Config.ARGB_8888)
        val acak = java.util.Random(1); val titik = IntArray(4000 * 3000) { acak.nextInt() or (0xFF shl 24) }
        b.setPixels(titik, 0, 4000, 0, 0, 4000, 3000)
        f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }
        val h = kecilkanFoto(ctx, android.net.Uri.fromFile(f))
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(h, 0, h.size, o)
        assertEquals(1600, o.outWidth); assertEquals(1200, o.outHeight); assert(h.size < 1_500_000)
        f.writeText("bukan foto"); assertThrows(GagalBaca::class.java) { kecilkanFoto(ctx, android.net.Uri.fromFile(f)) }
        f.delete()
    }

    private fun mentah(): String {
        val s = StringBuilder()
        listOf("dompet", "catatan", "ulang").forEach { t -> d.readableDatabase.rawQuery("SELECT * FROM $t ORDER BY id", null).use { c -> while (c.moveToNext()) s.append(t).append((0 until c.columnCount).map { c.getString(it) }).append('\n') } }
        return s.toString()
    }

    @Test fun gabungkanDompetDanUrungkan() {
        val i = akun(0).id
        listOf("GoPay", "Dana").forEach { d.tambahDompet(i, it) }
        val (cash, gopay, dana) = d.buku(akun(0)).dompet
        val food = d.buku(akun(0)).kategori.first().id
        fun catat(j: Jenis, sen: Long, dari: Dompet, ke: Dompet? = null) = d.tambah(i, Catatan(0, j, kini, sen, if (j == Jenis.Keluar) food else null, dari.id, ke?.id, "x", ""))
        catat(Jenis.Sesuai, 500_00, cash); catat(Jenis.Sesuai, -20_00, gopay)
        catat(Jenis.Transfer, 200_00, cash, gopay); catat(Jenis.Transfer, 30_00, gopay, cash)
        catat(Jenis.Transfer, 50_00, gopay, dana); catat(Jenis.Transfer, 5_00, dana, gopay)
        catat(Jenis.Keluar, 40_00, gopay)
        d.hapus(i, catat(Jenis.Transfer, 7_00, cash, gopay)); d.hapus(i, catat(Jenis.Keluar, 9_00, gopay))
        val pindah = d.buatAturan(i, Catatan(0, Jenis.Keluar, kini, 10_00, food, gopay.id, null, "tiap", ""), Pola.Bulan1, kini)
        d.buatAturan(i, Catatan(0, Jenis.Transfer, kini, 11_00, null, cash.id, gopay.id, "isi", ""), Pola.Bulan1, kini)
        val asal = mentah(); val sebelum = d.buku(akun(0))

        val g = d.gabungkanDompet(gopay.id, cash.id)
        val b = d.buku(akun(0))
        assertEquals(listOf("Cash", "Dana"), b.dompet.map { it.nama })
        assertEquals(sebelum.saldo.getValue(cash.id) + sebelum.saldo.getValue(gopay.id), b.saldo[cash.id])
        assertEquals(sebelum.saldo[dana.id], b.saldo[dana.id])
        assertEquals("hanya dua transfer antara keduanya yang hilang", sebelum.catatan.size - 2, b.catatan.size)
        assertEquals(sebelum.catatan.jumlah(Jenis.Keluar), b.catatan.jumlah(Jenis.Keluar))
        assertEquals(listOf(pindah), b.ulang.map { it.id }); assertEquals(cash.id, b.ulang.single().isi.dompet)
        assertEquals(cash.id, d.catatUlang(kini.plusMonths(1)).single().dompet)
        d.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { assertEquals(0, it.count) }
        // namanya bisa dipakai lagi setelah digabung
        d.tambahDompet(i, "GoPay"); d.hapusDompet(d.buku(akun(0)).dompet.last().id)

        d.batalkan(d.buku(akun(0)).catatan.first().id); d.writableDatabase.execSQL("DELETE FROM catatan WHERE tgl > '$kini'"); d.writableDatabase.execSQL("UPDATE ulang SET terakhir = '$kini'")
        d.urungkanGabung(g)
        assertEquals("sama persis seperti sebelum digabung", asal, mentah())
        assertThrows(IllegalArgumentException::class.java) { d.gabungkanDompet(cash.id, d.buku(akun(1)).dompet.first().id) }
        assertEquals("yang ditolak tidak mengubah apa pun", asal, mentah())
    }

    @Test fun sembunyikanDompet() {
        val i = akun(0).id
        d.tambahDompet(i, "GoPay"); val gopay = d.buku(akun(0)).dompet.last()
        d.sembunyikanDompet(gopay.id, true)
        var b = d.buku(akun(0))
        assertEquals(listOf("Cash"), b.dompetAktif.map { it.nama }); assertEquals(listOf("GoPay"), b.dompetSembunyi.map { it.nama })
        // begitu berisi uang, misalnya dari impor, muncul lagi
        d.tambah(i, Catatan(0, Jenis.Sesuai, kini, 5_00, null, gopay.id, null, "x", ""))
        b = d.buku(akun(0))
        assertEquals(2, b.dompetAktif.size); assertEquals(0, b.dompetSembunyi.size); assertEquals("GoPay", b.namaDompet(gopay.id))
        // digabung ke yang tersembunyi tidak menyisakan akun tanpa dompet
        d.gabungkanDompet(b.dompet.first().id, gopay.id)
        assertEquals(listOf(false), d.buku(akun(0)).dompet.map { it.arsip })
    }

    @Test fun akunMulaiSatuSampaiLima() {
        d.close(); ctx.deleteDatabase("tes.db"); d = Data(ctx, "tes.db")
        assertEquals(listOf("Akun 1"), d.akun().map { it.first.nama })
        assertThrows(IllegalStateException::class.java) { d.hapusAkun(akun(0).id) }
        (2..5).forEach { d.tambahAkun("Akun $it") }
        assertThrows(IllegalStateException::class.java) { d.tambahAkun("Akun 6") }
        assertEquals(5, d.akun().map { it.first.warna }.toSet().size)
        assertEquals(15, d.buku(akun(4)).kategori.size); assertEquals("Cash", d.buku(akun(4)).dompet.single().nama)

        // hapus akun yang penuh isi, akun lain tetap utuh
        val a = d.buku(akun(0)); d.tambah(a.akun.id, c(a, 100)); val b = d.buku(akun(1)); val i = b.akun.id
        d.simpan(i, c(b, 200), Pola.Harian, byteArrayOf(1)); d.mulaiLibur(i, kini); d.simpanTempel(i, 0, "x"); d.hapus(i, d.tambah(i, c(b, 300)))
        d.hapusAkun(i); d.bersihkanFoto()
        assertEquals(4, d.akun().size); assertEquals(1, d.buku(akun(0)).catatan.size)
        listOf("catatan", "ulang", "dompet", "kategori", "libur", "tempel").forEach { t -> d.readableDatabase.rawQuery("SELECT id FROM $t WHERE akun = $i", null).use { assertEquals(t, 0, it.count) } }
        d.readableDatabase.rawQuery("SELECT id FROM foto", null).use { assertEquals(0, it.count) }
        d.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { assertEquals(0, it.count) }
        d.tambahAkun("Baru"); assertEquals(5, d.akun().map { it.first.warna }.toSet().size)
    }

    @Test fun naikVersiHanyaMembuangAkunYangBelumDisentuh() {
        fun naik(ubah: (Long) -> Unit): Int {
            d.close(); ctx.deleteDatabase("tes.db"); d = Data(ctx, "tes.db")
            val i = d.tambahAkun("Akun 2")
            // isi akun baru di versi 4, ditulis lepas dari kodenya supaya ketahuan kalau daftar lamanya berubah
            d.writableDatabase.delete("kategori", "akun = ?", arrayOf("$i"))
            listOf(
                "out:Food:makan", "out:Social Life:sosial", "out:Pets:hewan", "out:Transport:transport", "out:Tak terduga:terduga", "out:Belanja bulanan:belanja",
                "out:Bayar bulanan:bayar", "out:Jajan:jajan", "out:Health:sehat", "out:Education:belajar", "out:Gift:hadiah", "out:Other:lain", "out:Biaya admin:admin",
                "out:Beli barang:barang", "in:Kiriman:kiriman", "in:Gaji:gaji", "in:Bonus:bonus", "in:Lainnya:lain",
            ).forEachIndexed { u, k -> k.split(":").let { (j, n, ik) -> d.writableDatabase.execSQL("INSERT INTO kategori(akun, jenis, nama, ikon, urut) VALUES(?, ?, ?, ?, ?)", arrayOf<Any>(i, j, n, ik, u)) } }
            ubah(i)
            d.writableDatabase.version = 4; d.close(); d = Data(ctx, "tes.db")
            return d.akun().size
        }
        assertEquals(1, naik { })
        assertEquals("ada catatan", 2, naik { i -> d.tambah(i, c(d.buku(akun(1)), 100)) })
        assertEquals("ada catatan terhapus", 2, naik { i -> d.hapus(i, d.tambah(i, c(d.buku(akun(1)), 100))) })
        assertEquals("dompet ditambah", 2, naik { i -> d.tambahDompet(i, "GoPay") })
        assertEquals("kategori diganti nama", 2, naik { d.buku(akun(1)).let { b -> d.simpanKategori(b.akun.id, b.kategori[2].id, Jenis.Keluar, "Kucing", "hewan") } })
        assertEquals("nama akun diganti", 2, naik { i -> d.namaiAkun(i, "Rumah") })
        assertEquals("sedang libur", 2, naik { i -> d.mulaiLibur(i, kini) })
    }

    @Test fun semuaJalanDalamBahasaInggris() {
        Bahasa.muat(ctx); val semula = Bahasa.pilihan
        try {
            Bahasa.pilih(ctx, "en")
            d.close(); ctx.deleteDatabase("tes.db"); d = Data(ctx, "tes.db")
            val i = akun(0).id
            assertEquals("Account 1", akun(0).nama); assertEquals("Bills", d.buku(akun(0)).kategori[4].nama)
            assertEquals(d.buku(akun(0)).kategori.size, d.buku(akun(0)).kategori.map { it.jenis to it.nama }.toSet().size)
            d.simpan(i, c(d.buku(akun(0)), 200), Pola.Harian, byteArrayOf(1))
            d.mulaiLibur(i, kini.minusDays(3)); assertEquals(true, d.sedangLibur(i))
            d.akhiriLibur(akun(0), d.buku(akun(0)).liburAktif!!, kini, d.buku(akun(0)).dompet.first().id, null); assertEquals(false, d.sedangLibur(i))
            val f = contoh(); val isi = bacaMoneyManager(f); hapusSementara(f)
            assertEquals(10, d.impor(akun(0), isi).baru); assertEquals(0, d.impor(akun(0), isi).baru)
            val s = java.io.File(ctx.cacheDir, "uji-inggris.db"); d.cadangkan(s)
            val cad = Cadangan.periksa(ctx, s.inputStream()); val asli = d.buku(akun(0)).catatan
            d.close(); Cadangan.pulihkan(ctx, cad, "tes.db"); d = Data(ctx, "tes.db"); s.delete()
            assertEquals(asli, d.buku(akun(0)).catatan); assertEquals(1, d.buku(akun(0)).libur.size)
            d.hapusAkun(d.tambahAkun("Two")); assertEquals(1, d.akun().size)
            assertEquals("Today", kini.teks(kini)); assertEquals("Fri, 25 Dec", kini.minusDays(1).teks(kini.plusDays(5))); assertEquals("Every day", Pola.Harian.pendek); assertEquals("2 weeks", Pola.Minggu2.pendek)
        } finally { Bahasa.pilih(ctx, "id") }
        assertEquals(false, Bahasa.en)
        assertEquals("Hari ini", kini.teks(kini)); assertEquals("Tiap hari", Pola.Harian.pendek); assertEquals("2 minggu", Pola.Minggu2.pendek)
        Bahasa.pilih(ctx, null); assertEquals(ctx.resources.configuration.locales[0].language !in listOf("id", "in"), Bahasa.en)
        Bahasa.pilih(ctx, semula)
    }

    @Test fun imporMencocokkanKategoriBawaan() {
        val a = akun(0)
        fun baris(uid: String, k: String?, j: Jenis = Jenis.Keluar) = BarisLama(uid, j, 100, kini, 0, uid, "", "d", k)
        val isi = IsiLama(
            listOf(baris("1", "f"), baris("2", "p"), baris("3", null), baris("4", "s", Jenis.Masuk), baris("5", "b"), baris("6", "m"), baris("7", null, Jenis.Masuk)),
            mapOf("d" to "Cash"), mapOf("f" to "🍜 Food", "p" to "Pets", "s" to "Salary", "b" to "Shopping", "m" to "Beli barang"), emptyList(), 0, 0,
        )
        d.impor(a, isi)
        val b = d.buku(a)
        fun nama(uid: String) = b.kategori(b.catatan.single { it.nama == uid }.kategori)!!.nama
        assertEquals(listOf("Makan", "Pets", "Lainnya", "Gaji", "Belanja", "Beli barang", "Lainnya"), (1..7).map { nama("$it") })
        assertEquals("hanya yang tidak ada padanannya dibuat", 17, b.kategori.size)
        assertEquals("hewan", b.kategori.single { it.nama == "Pets" }.ikon)
        assertEquals(0, d.impor(a, isi).baru); assertEquals(17, d.buku(a).kategori.size)
    }

    @Test fun kosongkanSatuAkun() {
        val a = akun(0); val lain = akun(1)
        d.namaiAkun(a.id, "Kosan"); d.tambah(lain.id, c(d.buku(lain), 700))
        val sebelumLain = d.buku(lain)
        val f = contoh(); val isi = bacaMoneyManager(f); hapusSementara(f)
        val pertama = d.impor(a, isi)
        d.simpan(a.id, c(d.buku(a), 200), Pola.Harian, byteArrayOf(1)); d.mulaiLibur(a.id, kini); d.simpanTempel(a.id, 0, "x")

        d.kosongkanAkun(a.id); d.bersihkanFoto()
        val b = d.buku(akun(0))
        assertEquals("nama dan nomornya tetap", a.copy(nama = "Kosan"), b.akun)
        assertEquals(listOf("Cash"), b.dompet.map { it.nama }); assertEquals(15, b.kategori.size)
        assertEquals(0, b.catatan.size + b.ulang.size + b.libur.size + b.tempel.size); assertEquals(0L, b.saldo.values.sum())
        assertEquals(0, d.catatUlang(kini.plusDays(5)).size)
        d.readableDatabase.rawQuery("SELECT id FROM foto", null).use { assertEquals(0, it.count) }
        d.readableDatabase.rawQuery("PRAGMA foreign_key_check", null).use { assertEquals(0, it.count) }
        assertEquals(sebelumLain.catatan, d.buku(lain).catatan); assertEquals(sebelumLain.dompet, d.buku(lain).dompet)

        // file yang sama bisa diimpor lagi seluruhnya, tidak ada yang dilewati
        val lagi = d.impor(akun(0), isi)
        assertEquals(pertama.baru, lagi.baru); assertEquals(0, lagi.sudahAda)
        assertEquals(pertama.saldo.map { it.second }, lagi.saldo.map { it.second })
        assertThrows(IllegalStateException::class.java) { d.kosongkanAkun(999) }
    }

    @Test fun emojiJadiIkonKategori() {
        val e = ::emojiDari
        listOf("🍕", "❤️", "👨‍👩‍👧‍👦", "👍🏽", "🇮🇩", "1️⃣", "🅿️", "☕").forEach { assertEquals(it, e(it)) }
        assertEquals("yang terakhir menggantikan", "🐶", e("🍕🐶")); assertEquals("🍕", e("abc 🍕 x"))
        listOf("", "abc", "12#*", "©", " ").forEach { assertNull(it, e(it)) }
        val a = d.buku(akun(0))
        d.simpanKategori(a.akun.id, 0, Jenis.Keluar, "Keluarga", "👨‍👩‍👧‍👦")
        val f = java.io.File(ctx.cacheDir, "uji-emoji.db"); d.cadangkan(f); val isi = Cadangan.periksa(ctx, f.inputStream())
        d.close(); Cadangan.pulihkan(ctx, isi, "tes.db"); d = Data(ctx, "tes.db"); f.delete()
        assertEquals("👨‍👩‍👧‍👦", d.buku(akun(0)).kategori.last { it.jenis == Jenis.Keluar }.ikon)
    }

    /** Alarm mencatat lewat koneksi lain selagi layar masih menampilkan data lama. */
    @Test fun alarmDiTengahPemakaian() {
        val layar = d.buku(akun(0)); val a = layar.akun; val cash = layar.dompet.first().id
        d.simpan(a.id, c(layar, 50_000_00), Pola.Harian, null)
        val aturanLayar = d.buku(a).ulang.single()
        Data(ctx, "tes.db").use { assertEquals(1, it.catatUlang(kini.plusDays(1)).size) }

        d.sesuaikan(a, cash, 200_000_00, kini.plusDays(1), "Penyesuaian")
        assertEquals("saldo sama dengan yang diketik", 200_000_00L, d.buku(a).saldo[cash])
        assertNull("sudah cocok", d.sesuaikan(a, cash, 200_000_00, kini.plusDays(1), "Penyesuaian"))

        d.ubahJumlahAturan(aturanLayar.id, 60_000_00)
        d.hentikan(aturanLayar.id); d.lanjutkanAturan(aturanLayar.id)
        assertEquals("hari yang sama tidak dicatat dua kali", 0, d.catatUlang(kini.plusDays(1)).size)
        assertEquals(60_000_00L, d.catatUlang(kini.plusDays(2)).single().sen)
    }

    @Test fun hapusDompetTidakMemunculkanImporLama() {
        val f = contoh(); val isi = bacaMoneyManager(f); hapusSementara(f); val a = akun(0)
        assertEquals("uid kembar dalam satu file dilewati", 10, d.impor(a, IsiLama(isi.catatan + isi.catatan.first(), isi.dompet, isi.kategori, isi.tempel, 0, 0)).baru)
        val x = d.buku(a).dompet.first { it.nama.equals("simpanan", true) }
        assertThrows(SQLiteConstraintException::class.java) { d.hapusDompet(x.id) }
        d.buku(a).catatan.filter { it.dompet == x.id || it.ke == x.id }.forEach { d.hapus(a.id, it.id) }
        val sisa = d.buku(a).catatan
        d.hapusDompet(x.id)
        assertEquals(false, d.buku(a).dompet.any { it.id == x.id })
        assertEquals(0, d.impor(a, isi).baru); assertEquals(sisa, d.buku(a).catatan); assertEquals(false, d.buku(a).dompet.any { it.nama.equals("simpanan", true) })
        d.tambahDompet(a.id, x.nama)
    }

    @Test fun databaseRusakTidakDihapus() {
        d.tambah(akun(0).id, c(d.buku(akun(0)), 100)); d.close()
        val f = ctx.getDatabasePath("tes.db"); val rusak = f.readBytes().also { it.fill(7, 0, 4096) }; f.writeBytes(rusak)
        listOf("-wal", "-shm", "-journal").forEach { java.io.File(f.path + it).delete() }
        repeat(2) { assertThrows(android.database.sqlite.SQLiteException::class.java) { Data(ctx, "tes.db").use { x -> x.akun() } } }
        assertEquals("isinya persis sama", true, rusak.contentEquals(f.readBytes()))
        d = Data(ctx, "tes2.db")
    }
}
