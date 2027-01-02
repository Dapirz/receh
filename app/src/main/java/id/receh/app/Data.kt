package id.receh.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

/** Jenis, nama Indonesia dan Inggrisnya, lalu ikon. Hanya untuk akun baru atau yang dikosongkan. */
private val KATEGORI_AWAL = listOf(
    Triple("out", "Makan" to "Food", "makan"), Triple("out", "Jajan" to "Snacks", "jajan"), Triple("out", "Transport" to "Transport", "transport"),
    Triple("out", "Belanja bulanan" to "Groceries", "belanja"), Triple("out", "Tagihan" to "Bills", "bayar"), Triple("out", "Belanja" to "Shopping", "barang"),
    Triple("out", "Hiburan" to "Fun", "nonton"), Triple("out", "Kesehatan" to "Health", "sehat"), Triple("out", "Pendidikan" to "Education", "belajar"),
    Triple("out", "Hadiah" to "Gifts", "hadiah"), Triple("out", "Lainnya" to "Other", "lain"),
    Triple("in", "Kiriman" to "Allowance", "kiriman"), Triple("in", "Gaji" to "Salary", "gaji"), Triple("in", "Bonus" to "Bonus", "bonus"), Triple("in", "Lainnya" to "Other", "lain"),
)

/** Bawaan sampai 0.10.4. Masih dipakai [Data.versi5] untuk mengenali akun yang belum disentuh, jadi jangan diubah. */
private val KATEGORI_LAMA = listOf(
    Triple("out", "Food", "makan"), Triple("out", "Social Life", "sosial"), Triple("out", "Pets", "hewan"),
    Triple("out", "Transport", "transport"), Triple("out", "Tak terduga", "terduga"),
    Triple("out", "Belanja bulanan", "belanja"), Triple("out", "Bayar bulanan", "bayar"),
    Triple("out", "Jajan", "jajan"), Triple("out", "Health", "sehat"), Triple("out", "Education", "belajar"),
    Triple("out", "Gift", "hadiah"), Triple("out", "Other", "lain"), Triple("out", "Biaya admin", "admin"),
    Triple("out", "Beli barang", "barang"),
    Triple("in", "Kiriman", "kiriman"), Triple("in", "Gaji", "gaji"), Triple("in", "Bonus", "bonus"), Triple("in", "Lainnya", "lain"),
)

private val WARNA_AKUN = listOf(0xFF7748B3, 0xFFA35F22, 0xFF2A66C4, 0xFF1F7D4B, 0xFFC23342).map { it.toInt() }

/** Jumlah nol boleh, karena ada di data lama. Yang dihapus hanya ditandai supaya impor ulang tidak memunculkannya lagi. */
private const val TABEL_CATATAN = """CREATE TABLE catatan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id),
                jenis TEXT NOT NULL CHECK(jenis IN ('out','in','tf','adj')), tgl TEXT NOT NULL,
                sen INTEGER NOT NULL CHECK(sen >= 0 OR jenis = 'adj'),
                kategori INTEGER REFERENCES kategori(id), dompet INTEGER NOT NULL REFERENCES dompet(id), ke INTEGER REFERENCES dompet(id),
                nama TEXT NOT NULL, ket TEXT NOT NULL, dibuat INTEGER NOT NULL, sumber_uid TEXT, dihapus INTEGER NOT NULL DEFAULT 0,
                CHECK((jenis = 'tf') = (ke IS NOT NULL)), CHECK(ke IS NULL OR ke <> dompet), UNIQUE(akun, sumber_uid))"""

/** Yang diperlukan untuk mengurungkan penggabungan. [pindah]: tabel, kolom, dan id baris yang dipindahkan. */
class Gabungan(
    val dari: Long, val ke: Long, val nama: String, val arsip: Int, val arsipKe: Int,
    val transfer: List<Long>, val aturan: List<Long>, val pindah: List<Triple<String, String, List<Long>>>,
)

/** Database di HP. Kalau skema berubah: naikkan VERSI dan tulis langkahnya di onUpgrade, jangan hapus tabel. */
class Data(ctx: Context, nama: String? = "receh.db") : SQLiteOpenHelper(
    ctx, nama, null, VERSI,
    // bawaan Android menghapus file yang rusak lalu membuat yang kosong. Di sini filenya dibiarkan, dan kesalahannya sampai ke layar.
    { android.util.Log.e("Receh", "Database rusak, filenya tidak dihapus") },
) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        listOf(
            "CREATE TABLE akun(id INTEGER PRIMARY KEY AUTOINCREMENT, nama TEXT NOT NULL, warna INTEGER NOT NULL)",
            "CREATE TABLE dompet(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), nama TEXT NOT NULL COLLATE NOCASE, UNIQUE(akun, nama))",
            "CREATE TABLE kategori(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), jenis TEXT NOT NULL, nama TEXT NOT NULL, ikon TEXT NOT NULL, urut INTEGER NOT NULL DEFAULT 0, arsip INTEGER NOT NULL DEFAULT 0)",
            TABEL_CATATAN,
            "CREATE INDEX catatan_tgl ON catatan(akun, tgl)",
            "CREATE TABLE libur(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), mulai TEXT NOT NULL, selesai TEXT)",
            "CREATE TABLE tempel(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), teks TEXT NOT NULL)",
        ).forEach(db::execSQL)
        versi3(db)
        versi4(db)
        versi6(db)
        versi7(db)
        versi8(db)
        versi9(db)
        versi10(db)
        buatAkun(db, tr("Akun 1", "Account 1"), WARNA_AKUN[0])
    }

    private fun buatAkun(db: SQLiteDatabase, nama: String, warna: Int): Long {
        val a = db.insertOrThrow("akun", null, nilai("nama" to nama, "warna" to warna))
        isiAwal(db, a)
        return a
    }

    private fun isiAwal(db: SQLiteDatabase, a: Long) {
        db.insertOrThrow("dompet", null, nilai("akun" to a, "nama" to "Cash"))
        KATEGORI_AWAL.forEachIndexed { u, (j, n, i) -> db.insertOrThrow("kategori", null, nilai("akun" to a, "jenis" to j, "nama" to tr(n.first, n.second), "ikon" to i, "urut" to u)) }
    }

    /** Dulu selalu ada dua akun. Akun 2 dibuang hanya kalau benar-benar belum pernah disentuh. */
    private fun versi5(db: SQLiteDatabase) {
        fun daftar(sql: String, vararg a: String) = db.rawQuery(sql, a).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        daftar("SELECT id FROM akun WHERE nama = 'Akun 2' AND id > (SELECT min(id) FROM akun)").forEach { id ->
            val kosong = listOf("catatan", "ulang", "libur", "tempel").all { daftar("SELECT id FROM $it WHERE akun = ? LIMIT 1", id).isEmpty() }
            val bawaan = daftar("SELECT nama || arsip FROM dompet WHERE akun = ?", id) == listOf("Cash0") &&
                daftar("SELECT jenis || nama || ikon || arsip FROM kategori WHERE akun = ? ORDER BY urut, id", id) == KATEGORI_LAMA.map { (j, n, i) -> "$j$n${i}0" }
            if (kosong && bawaan) buangAkun(db, id)
        }
    }

    private fun buangIsi(db: SQLiteDatabase, id: String) =
        listOf("tag", "titipan", "talangan", "catatan", "ulang", "sub", "kategori", "dompet", "libur", "tempel").forEach { db.delete(it, "akun = ?", arrayOf(id)) }

    private fun buangAkun(db: SQLiteDatabase, id: String) {
        buangIsi(db, id)
        db.delete("akun", "id = ?", arrayOf(id))
    }

    override fun onUpgrade(db: SQLiteDatabase, lama: Int, baru: Int) {
        if (lama < 2) {
            db.execSQL("ALTER TABLE catatan RENAME TO catatan_lama")
            db.execSQL("DROP INDEX catatan_tgl")
            db.execSQL(TABEL_CATATAN)
            db.execSQL("INSERT INTO catatan(id, akun, jenis, tgl, sen, kategori, dompet, ke, nama, ket, dibuat, sumber_uid) SELECT id, akun, jenis, tgl, sen, kategori, dompet, ke, nama, ket, dibuat, sumber_uid FROM catatan_lama")
            db.execSQL("DROP TABLE catatan_lama")
            db.execSQL("CREATE INDEX catatan_tgl ON catatan(akun, tgl)")
            db.execSQL("ALTER TABLE kategori ADD COLUMN urut INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE kategori ADD COLUMN arsip INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE kategori SET urut = id")
        }
        if (lama < 3) versi3(db)
        if (lama < 4) versi4(db)
        // lebih dulu, karena membuang akun juga membuang talangan, titipan, tag, dan subnya
        if (lama < 6) versi6(db)
        if (lama < 8) versi8(db)
        if (lama < 9) versi9(db)
        if (lama < 10) versi10(db)
        if (lama < 5) versi5(db)
        if (lama < 7) versi7(db)
    }

    /** Uang orang lain yang dipegang. dompet kosong: sudah terhitung di saldo sebelum dicatat. */
    private fun versi10(db: SQLiteDatabase) = db.execSQL(
        """CREATE TABLE IF NOT EXISTS titipan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), orang TEXT NOT NULL,
            jenis TEXT NOT NULL CHECK(jenis IN ('in', 'out', 'back')), ket TEXT NOT NULL, sen INTEGER NOT NULL CHECK(sen > 0), tgl TEXT NOT NULL,
            dompet INTEGER REFERENCES dompet(id), dihapus INTEGER NOT NULL DEFAULT 0, CHECK(dompet IS NOT NULL OR jenis = 'in'))""",
    )

    /** Subkategori. Catatan tetap menyimpan kategorinya, jadi yang tanpa sub tidak berubah sama sekali. */
    private fun versi9(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sub(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), kategori INTEGER NOT NULL REFERENCES kategori(id), nama TEXT NOT NULL, urut INTEGER NOT NULL DEFAULT 0)")
        listOf("catatan", "ulang").forEach { t ->
            val ada = db.rawQuery("SELECT 1 FROM pragma_table_info('$t') WHERE name = 'sub'", null).use { it.count > 0 }
            if (!ada) db.execSQL("ALTER TABLE $t ADD COLUMN sub INTEGER REFERENCES sub(id)")
        }
    }

    /** Tag yang ditambah atau diurutkan lewat Atur tag. Yang cuma dipakai di catatan tidak harus ada di sini. */
    private fun versi8(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE IF NOT EXISTS tag(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), nama TEXT NOT NULL, UNIQUE(akun, nama))",
    )

    /** Tag satu catatan, dipisah baris baru. */
    private fun versi7(db: SQLiteDatabase) = listOf("catatan", "ulang").forEach { t ->
        val ada = db.rawQuery("SELECT 1 FROM pragma_table_info('$t') WHERE name = 'tag'", null).use { it.count > 0 }
        if (!ada) db.execSQL("ALTER TABLE $t ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
    }

    private fun versi6(db: SQLiteDatabase) = db.execSQL(
        """CREATE TABLE IF NOT EXISTS talangan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), orang TEXT NOT NULL, ket TEXT NOT NULL,
            sen INTEGER NOT NULL CHECK(sen > 0), tgl TEXT NOT NULL, dompet INTEGER NOT NULL REFERENCES dompet(id),
            lunas TEXT, lunas_ke INTEGER REFERENCES dompet(id), dihapus INTEGER NOT NULL DEFAULT 0, CHECK((lunas IS NULL) = (lunas_ke IS NULL)))""",
    )

    /** 0 dipakai, 1 disembunyikan, 2 sudah digabung ke dompet lain dan tidak pernah tampil. */
    private fun versi4(db: SQLiteDatabase) = db.execSQL("ALTER TABLE dompet ADD COLUMN arsip INTEGER NOT NULL DEFAULT 0")

    /**
     * Catatan berulang dan foto. Aturan yang dihentikan hanya dimatikan, supaya bisa diurungkan. Foto disimpan di
     * tabel sendiri: ikut ke cadangan tanpa diurus terpisah, dan tidak terbaca saat memuat daftar catatan.
     */
    private fun versi3(db: SQLiteDatabase) = listOf(
        """CREATE TABLE ulang(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), aktif INTEGER NOT NULL DEFAULT 1,
            pola TEXT NOT NULL, mulai TEXT NOT NULL, terakhir TEXT NOT NULL, jenis TEXT NOT NULL, sen INTEGER NOT NULL CHECK(sen > 0),
            kategori INTEGER REFERENCES kategori(id), dompet INTEGER NOT NULL REFERENCES dompet(id), ke INTEGER REFERENCES dompet(id),
            nama TEXT NOT NULL, ket TEXT NOT NULL)""",
        "CREATE TABLE foto(id INTEGER PRIMARY KEY AUTOINCREMENT, data BLOB NOT NULL)",
        "ALTER TABLE catatan ADD COLUMN ulang INTEGER REFERENCES ulang(id) ON DELETE SET NULL",
        "ALTER TABLE catatan ADD COLUMN foto INTEGER REFERENCES foto(id)",
    ).forEach(db::execSQL)

    fun akun(): List<Pair<Akun, Int>> = baca(
        "SELECT id, nama, warna, (SELECT count(*) FROM catatan c WHERE c.akun = akun.id AND c.jenis <> 'adj' AND c.dihapus = 0) FROM akun ORDER BY id",
    ) { Akun(getLong(0), getString(1), getInt(2)) to getInt(3) }

    fun buku(akun: Akun): Buku {
        val id = akun.id.toString()
        return Buku(
            akun,
            baca("SELECT id, nama, arsip FROM dompet WHERE akun = ? AND arsip < 2 ORDER BY id", id) { Dompet(getLong(0), getString(1), getInt(2) == 1) },
            baca("SELECT id, jenis, nama, ikon, arsip FROM kategori WHERE akun = ? ORDER BY urut, id", id) { Kategori(getLong(0), Jenis.dari(getString(1)), getString(2), getString(3), getInt(4) == 1) },
            baca("SELECT id, jenis, tgl, sen, kategori, dompet, ke, nama, ket, ulang, foto, tag, sub FROM catatan WHERE akun = ? AND dihapus = 0 ORDER BY tgl DESC, id DESC", id) {
                Catatan(getLong(0), Jenis.dari(getString(1)), LocalDate.parse(getString(2)), getLong(3), angka(4), getLong(5), angka(6), getString(7), getString(8), angka(9), angka(10), bacaTag(getString(11)), angka(12))
            },
            baca("SELECT id, mulai, selesai FROM libur WHERE akun = ? ORDER BY id", id) { Libur(getLong(0), LocalDate.parse(getString(1)), getString(2)?.let(LocalDate::parse)) },
            baca("SELECT id, teks FROM tempel WHERE akun = ? ORDER BY id", id) { Tempel(getLong(0), getString(1)) },
            aturan(akun.id),
            talangan = talangan(akun.id),
            daftarTag = daftarTag(akun.id),
            sub = baca("SELECT id, kategori, nama FROM sub WHERE akun = ? ORDER BY urut, id", id) { Sub(getLong(0), getLong(1), getString(2)) },
            titipan = titipan(akun.id),
        )
    }

    private fun titipan(akun: Long) = baca("SELECT id, orang, jenis, ket, sen, tgl, dompet FROM titipan WHERE akun = ? AND dihapus = 0 ORDER BY tgl DESC, id DESC", "$akun") {
        Titipan(getLong(0), getString(1), JenisTitip.dari(getString(2)), getString(3), getLong(4), LocalDate.parse(getString(5)), angka(6))
    }

    private fun tambahTitipan(akun: Long, t: Titipan): Long = writableDatabase.insertOrThrow(
        "titipan", null, nilai("akun" to akun, "orang" to t.orang, "jenis" to t.jenis.kode, "ket" to t.ket, "sen" to t.sen, "tgl" to t.tgl.toString(), "dompet" to t.dompet),
    )

    /** Yang terpakai tidak boleh melebihi yang dititipkan. Dipanggil di dalam transaksi, jadi perubahannya batal kalau gagal. */
    private fun cekTitipan(akun: Long) = check(titipan(akun).groupBy { it.orang.lowercase() }.values.all { o -> o.sumOf { it.arah } >= 0 })

    /** Hapus catatan yang diganti menjadi titipan atau talangan. Pengulangannya ikut berhenti, karena form hanya mengizinkannya setelah "Tidak berulang" dipilih. */
    private fun hapusDiganti(akun: Long, id: Long) {
        hapus(akun, id)
        writableDatabase.update("ulang", nilai("aktif" to 0), "id = (SELECT ulang FROM catatan WHERE id = ?)", arrayOf("$id"))
    }

    /** [ganti]: pemasukan yang ternyata uang titipan, jadi catatannya dihapus. */
    fun simpanTitipan(akun: Long, t: Titipan, ganti: Long? = null): Long {
        var id = 0L
        writableDatabase.transaksi { if (ganti != null) hapusDiganti(akun, ganti); id = tambahTitipan(akun, t); cekTitipan(akun) }
        return id
    }

    /** [aturan]: pengulangan yang ikut dihentikan, kalau ada. */
    fun urungkanTitipan(akun: Long, id: Long, ganti: Long?, aturan: Long? = null) = writableDatabase.transaksi {
        buangTitipan(id, true)
        if (ganti != null) hapus(akun, ganti, false)
        aturan?.let(::lanjutkanAturan)
        cekTitipan(akun)
    }

    private fun buangTitipan(id: Long, ya: Boolean) = check(writableDatabase.update("titipan", nilai("dihapus" to if (ya) 1 else 0), "id = ?", arrayOf("$id")) == 1)
    fun hapusTitipan(akun: Long, id: Long, ya: Boolean = true) = writableDatabase.transaksi { buangTitipan(id, ya); cekTitipan(akun) }

    fun ubahNominalTitipan(akun: Long, id: Long, sen: Long) = writableDatabase.transaksi {
        require(sen > 0)
        check(update("titipan", nilai("sen" to sen), "id = ? AND dihapus = 0", arrayOf("$id")) == 1)
        cekTitipan(akun)
    }

    private fun talangan(akun: Long) = baca("SELECT id, orang, ket, sen, tgl, dompet, lunas, lunas_ke FROM talangan WHERE akun = ? AND dihapus = 0 ORDER BY tgl DESC, id DESC", "$akun") {
        Talangan(getLong(0), getString(1), getString(2), getLong(3), LocalDate.parse(getString(4)), getLong(5), getString(6)?.let(LocalDate::parse), angka(7))
    }

    private fun tambahTalangan(akun: Long, t: Talangan): Long = writableDatabase.insertOrThrow(
        "talangan", null,
        nilai("akun" to akun, "orang" to t.orang, "ket" to t.ket, "sen" to t.sen, "tgl" to t.tgl.toString(), "dompet" to t.dompet, "lunas" to t.lunas?.toString(), "lunas_ke" to t.lunasKe),
    )

    private fun ubahTalangan(t: Talangan) =
        check(writableDatabase.update("talangan", nilai("sen" to t.sen, "lunas" to t.lunas?.toString(), "lunas_ke" to t.lunasKe), "id = ? AND dihapus = 0", arrayOf("${t.id}")) == 1)

    fun hapusTalangan(id: Long, ya: Boolean = true) = check(writableDatabase.update("talangan", nilai("dihapus" to if (ya) 1 else 0), "id = ?", arrayOf("$id")) == 1)

    /**
     * Simpan bagian sendiri [c] bersama bagian teman [isi]. [c] null kalau semuanya untuk teman; catatan [lama] yang
     * sedang diedit lalu dihapus. [ganti]: talangan yang akhirnya menjadi pengeluaran sendiri, seluruhnya atau sebagian.
     * [titip]: yang dipotong dari titipan temannya. Hasilnya catatan, id talangan, dan id titipannya.
     */
    fun simpanTalangan(akun: Long, lama: Catatan?, c: Catatan?, foto: ByteArray?, isi: List<Talangan>, ganti: Talangan?, titip: List<Titipan> = emptyList()): Triple<Catatan?, List<Long>, List<Long>> {
        var s: Catatan? = null
        var id = emptyList<Long>()
        var idTitip = emptyList<Long>()
        writableDatabase.transaksi {
            if (c != null) s = this@Data.simpan(akun, c, null, foto) else if (lama != null) hapusDiganti(akun, lama.id)
            id = isi.map { tambahTalangan(akun, it) }
            idTitip = titip.map { tambahTitipan(akun, it) }
            if (titip.isNotEmpty()) cekTitipan(akun)
            // yang diambil alih hanya sebagian: sisanya tetap ditagih
            if (ganti != null) { if (c != null && c.sen < ganti.sen) ubahTalangan(ganti.copy(sen = ganti.sen - c.sen)) else hapusTalangan(ganti.id) }
        }
        return Triple(s, id, idTitip)
    }

    /** [aturan]: pengulangan yang ikut dihentikan, kalau ada. */
    fun urungkanTalangan(akun: Long, lama: Catatan?, s: Catatan?, id: List<Long>, ganti: Talangan?, titip: List<Long> = emptyList(), aturan: Long? = null) = writableDatabase.transaksi {
        if (lama != null) { ubah(akun, lama); hapus(akun, lama.id, false) } else if (s != null) hapus(akun, s.id)
        id.forEach { hapusTalangan(it) }
        titip.forEach { buangTitipan(it, true) }
        aturan?.let(::lanjutkanAturan)
        if (ganti != null) { hapusTalangan(ganti.id, false); ubahTalangan(ganti) }
    }

    /** [semula]: talangan sebelum dibayar. [baru]: potongan yang lunas kalau yang terakhir hanya dibayar sebagian. */
    class Bayaran(val semula: List<Talangan>, val baru: Long?)

    /** Bayaran [sen] dari satu orang melunasi yang paling lama dulu. Sisanya tetap belum lunas. */
    fun bayarTalangan(akun: Long, orang: String, sen: Long, ke: Long, tgl: LocalDate): Bayaran {
        val semula = ArrayList<Talangan>()
        var baru: Long? = null
        writableDatabase.transaksi {
            val utang = talangan(akun).filter { it.lunas == null && it.orang.equals(orang, true) }.reversed()
            require(sen > 0 && sen <= utang.sumOf { it.sen })
            var sisa = sen
            for (t in utang) {
                if (sisa == 0L) break
                semula += t
                if (sisa >= t.sen) { ubahTalangan(t.copy(lunas = tgl, lunasKe = ke)); sisa -= t.sen }
                else { ubahTalangan(t.copy(sen = t.sen - sisa)); baru = tambahTalangan(akun, t.copy(sen = sisa, lunas = tgl, lunasKe = ke)); sisa = 0 }
            }
        }
        return Bayaran(semula, baru)
    }

    fun urungkanBayar(b: Bayaran) = writableDatabase.transaksi { b.baru?.let { hapusTalangan(it) }; b.semula.forEach(::ubahTalangan) }

    /** Nominalnya salah catat. Hanya untuk yang belum dibayar, supaya yang sudah masuk ke dompet lain tidak ikut berubah. */
    fun ubahNominalTalangan(t: Talangan, sen: Long) {
        require(sen > 0)
        check(writableDatabase.update("talangan", nilai("sen" to sen), "id = ? AND dihapus = 0 AND lunas IS NULL", arrayOf("${t.id}")) == 1)
    }

    fun belumLunas(t: Talangan) = ubahTalangan(t.copy(lunas = null, lunasKe = null))
    fun lunasLagi(t: Talangan) = ubahTalangan(t)

    private fun isi(c: Catatan) = nilai(
        "jenis" to c.jenis.kode, "tgl" to c.tgl.toString(), "sen" to c.sen, "kategori" to c.kategori,
        "dompet" to c.dompet, "ke" to c.ke, "nama" to c.nama, "ket" to c.ket, "ulang" to c.ulang, "foto" to c.foto, "tag" to c.tag.joinToString("\n"), "sub" to c.sub,
    )

    fun tambah(akun: Long, c: Catatan): Long = writableDatabase.insertOrThrow(
        "catatan", null,
        isi(c).apply {
            put("akun", akun); put("dibuat", System.currentTimeMillis())
        },
    )

    fun ubah(akun: Long, c: Catatan) = check(writableDatabase.update("catatan", isi(c), "id = ? AND akun = ?", arrayOf("${c.id}", "$akun")) == 1)
    fun hapus(akun: Long, id: Long, ya: Boolean = true) = check(writableDatabase.update("catatan", nilai("dihapus" to if (ya) 1 else 0), "id = ? AND akun = ?", arrayOf("$id", "$akun")) == 1)

    /** Simpan catatan baru (id 0) atau perubahan, berikut foto dan aturan berulangnya. Mengembalikan catatan seperti yang tersimpan. */
    fun simpan(akun: Long, c: Catatan, pola: Pola?, fotoBaru: ByteArray?): Catatan {
        var s = c
        writableDatabase.transaksi {
            if (fotoBaru != null) s = s.copy(foto = insertOrThrow("foto", null, ContentValues().apply { put("data", fotoBaru) }))
            val lama = c.ulang?.let { u -> aturan(akun).firstOrNull { it.id == u } }
            when {
                pola == lama?.pola -> Unit
                pola == null -> hentikan(lama!!.id)
                lama == null -> s = s.copy(ulang = buatAturan(akun, s, pola, s.tgl))
                else -> aturUlang(lama.copy(pola = pola, mulai = s.tgl, terakhir = maxOf(lama.terakhir, s.tgl), isi = ikutiUbahan(lama.isi, s)))
            }
            if (s.id == 0L) s = s.copy(id = tambah(akun, s)) else ubah(akun, s)
        }
        return s
    }

    /** Isi aturan setelah catatannya diubah menjadi [s]. Yang tidak diubah di catatan itu tetap milik aturannya, misalnya jumlah yang sudah diganti untuk berikutnya. */
    private fun ikutiUbahan(aturan: Catatan, s: Catatan): Catatan {
        val asal = baca("SELECT jenis, sen, kategori, dompet, ke, nama, ket, tag, sub FROM catatan WHERE id = ?", "${s.id}") {
            s.copy(jenis = Jenis.dari(getString(0)), sen = getLong(1), kategori = angka(2), dompet = getLong(3), ke = angka(4), nama = getString(5), ket = getString(6), tag = bacaTag(getString(7)), sub = angka(8))
        }.firstOrNull()
        if (asal == null || asal.jenis != s.jenis) return s
        fun <T> pilih(ambil: (Catatan) -> T) = ambil(if (ambil(s) != ambil(asal)) s else aturan)
        // sub tidak pernah lepas dari kategorinya
        val (kategori, sub) = pilih { it.kategori to it.sub }
        return aturan.copy(sen = pilih { it.sen }, kategori = kategori, sub = sub, dompet = pilih { it.dompet }, ke = pilih { it.ke }, nama = pilih { it.nama }, ket = pilih { it.ket }, tag = pilih { it.tag })
    }

    /** Semua atau tidak sama sekali. */
    fun simpanBanyak(akun: Long, isi: List<Pair<Catatan, ByteArray?>>): List<Catatan> {
        val hasil = ArrayList<Catatan>()
        writableDatabase.transaksi { isi.forEach { (c, foto) -> hasil += this@Data.simpan(akun, c, null, foto) } }
        return hasil
    }

    /** [terakhir] sehari sebelum mulai berarti belum ada yang dicatat. */
    fun buatAturan(akun: Long, c: Catatan, pola: Pola, terakhir: LocalDate): Long = writableDatabase.insertOrThrow(
        "ulang", null,
        nilai(
            "akun" to akun, "pola" to pola.kode, "mulai" to c.tgl.toString(), "terakhir" to terakhir.toString(), "jenis" to c.jenis.kode, "sen" to c.sen,
            "kategori" to c.kategori, "dompet" to c.dompet, "ke" to c.ke, "nama" to c.nama, "ket" to c.ket, "tag" to c.tag.joinToString("\n"), "sub" to c.sub,
        ),
    )

    /** Aturan yang masih jalan, di satu akun atau di semua akun. */
    fun aturan(akun: Long? = null): List<Ulang> =
        baca("SELECT id, pola, mulai, terakhir, jenis, sen, kategori, dompet, ke, nama, ket, tag, sub FROM ulang WHERE aktif = 1 AND (? = '' OR akun = ?) ORDER BY id", "${akun ?: ""}", "${akun ?: 0}") {
            val mulai = LocalDate.parse(getString(2))
            Ulang(
                getLong(0), Pola.dari(getString(1)), mulai, LocalDate.parse(getString(3)),
                Catatan(0, Jenis.dari(getString(4)), mulai, getLong(5), angka(6), getLong(7), angka(8), getString(9), getString(10), getLong(0), tag = bacaTag(getString(11)), sub = angka(12)),
            )
        }

    /** Ubah pola, tanggal, atau isi aturan, dan nyalakan lagi kalau tadinya dihentikan. */
    fun aturUlang(u: Ulang) {
        writableDatabase.update(
            "ulang",
            nilai(
                "aktif" to 1, "pola" to u.pola.kode, "mulai" to u.mulai.toString(), "terakhir" to u.terakhir.toString(), "jenis" to u.isi.jenis.kode, "sen" to u.isi.sen,
                "kategori" to u.isi.kategori, "dompet" to u.isi.dompet, "ke" to u.isi.ke, "nama" to u.isi.nama, "ket" to u.isi.ket, "tag" to u.isi.tag.joinToString("\n"), "sub" to u.isi.sub,
            ),
            "id = ?", arrayOf("${u.id}"),
        )
    }

    /** Jumlahnya saja, supaya tanggal terakhir yang mungkin baru dimajukan alarm tidak ikut mundur. */
    fun ubahJumlahAturan(id: Long, sen: Long) { writableDatabase.update("ulang", nilai("sen" to sen), "id = ?", arrayOf("$id")) }
    fun lanjutkanAturan(id: Long) { writableDatabase.update("ulang", nilai("aktif" to 1), "id = ?", arrayOf("$id")) }

    fun hentikan(id: Long) { writableDatabase.update("ulang", nilai("aktif" to 0), "id = ?", arrayOf("$id")) }

    /** Urungkan aturan yang baru dibuat, berikut yang sudah telanjur dicatatnya. */
    fun batalkanAturan(id: Long, kecuali: Long = 0) = writableDatabase.transaksi {
        hentikan(id)
        update("catatan", nilai("dihapus" to 1), "ulang = ? AND id <> ?", arrayOf("$id", "$kecuali"))
    }

    /** Yang ada di [akun] saja. Akun yang tidak ada berarti akun pertama, sama seperti saat Receh dibuka. */
    fun milikAkun(akun: Long, isi: List<Catatan>): List<Catatan> {
        val ada = baca("SELECT id FROM catatan WHERE akun = coalesce((SELECT id FROM akun WHERE id = ?), (SELECT min(id) FROM akun))", "$akun") { getLong(0) }.toSet()
        return isi.filter { it.id in ada }
    }

    fun batalkan(id: Long) { writableDatabase.update("catatan", nilai("dihapus" to 1), "id = ?", arrayOf("$id")) }

    /**
     * Catat semua pengulangan yang sudah jatuh tempo sampai [hariIni], di semua akun. Aturannya dibaca di dalam
     * transaksi, jadi alarm dan aplikasi yang jalan bersamaan tidak mencatat dua kali.
     */
    fun catatUlang(hariIni: LocalDate): List<Catatan> {
        if (aturan().none { it.berikut <= hariIni }) return emptyList()
        val hasil = ArrayList<Catatan>()
        writableDatabase.transaksi {
            val pemilik = baca("SELECT id, akun FROM ulang") { getLong(0) to getLong(1) }.toMap()
            for (u in aturan()) {
                var t = u.terakhir
                // batas ini hanya tercapai kalau tanggal HP salah jauh
                for (n in 1..400) {
                    val b = u.pola.berikut(u.mulai, t)
                    if (b > hariIni) break
                    val c = u.isi.copy(tgl = b)
                    hasil += c.copy(id = tambah(pemilik.getValue(u.id), c))
                    t = b
                }
                if (t != u.terakhir) update("ulang", nilai("terakhir" to t.toString()), "id = ?", arrayOf("${u.id}"))
            }
        }
        return hasil
    }

    private fun daftarTag(akun: Long) = baca("SELECT nama FROM tag WHERE akun = ? ORDER BY id", "$akun") { getString(0) }

    /** Ganti seluruh daftarnya. Urutannya mengikuti [isi]. */
    fun aturDaftarTag(akun: Long, isi: List<String>) = writableDatabase.transaksi {
        delete("tag", "akun = ?", arrayOf("$akun"))
        isi.distinct().forEach { insertOrThrow("tag", null, nilai("akun" to akun, "nama" to it)) }
    }

    /** Baris yang diubah [gantiTag], dengan tag sebelumnya. */
    class TagLama(val tabel: String, val id: Long, val tag: String)
    class GantiTag(val akun: Long, val daftar: List<String>, val baris: List<TagLama>)

    /**
     * Ganti nama tag di semua catatan dan aturan berulang, atau lepaskan kalau [baru] null. Catatannya sendiri tetap.
     * Yang sudah dihapus ikut diubah, supaya nama lamanya tidak muncul lagi kalau penghapusannya diurungkan.
     */
    fun gantiTag(akun: Long, lama: String, baru: String?): GantiTag {
        val kena = ArrayList<TagLama>()
        val daftar = daftarTag(akun)
        writableDatabase.transaksi {
            if (lama in daftar) aturDaftarTag(akun, daftar.mapNotNull { if (it == lama) baru else it })
            for (t in listOf("catatan", "ulang")) baca("SELECT id, tag FROM $t WHERE akun = ? AND tag <> ''", "$akun") { TagLama(t, getLong(0), getString(1)) }.forEach { x ->
                val isi = bacaTag(x.tag)
                if (lama !in isi) return@forEach
                kena += x
                update(t, nilai("tag" to isi.mapNotNull { if (it == lama) baru else it }.distinct().joinToString("\n")), "id = ?", arrayOf("${x.id}"))
            }
        }
        return GantiTag(akun, daftar, kena)
    }

    fun urungkanTag(g: GantiTag) = writableDatabase.transaksi { aturDaftarTag(g.akun, g.daftar); g.baris.forEach { update(it.tabel, nilai("tag" to it.tag), "id = ?", arrayOf("${it.id}")) } }

    fun namaKategori(id: Long?): String? = baca("SELECT nama FROM kategori WHERE id = ?", "${id ?: 0}") { getString(0) }.firstOrNull()

    fun foto(id: Long): ByteArray? = baca("SELECT data FROM foto WHERE id = ?", "$id") { getBlob(0) }.firstOrNull()

    /** Buang foto yang catatannya sudah dihapus atau diganti. Dipanggil saat aplikasi dibuka, waktu Urungkan sudah tidak ada. */
    fun bersihkanFoto() = writableDatabase.transaksi {
        execSQL("UPDATE catatan SET foto = NULL WHERE dihapus = 1 AND foto IS NOT NULL")
        execSQL("DELETE FROM foto WHERE id NOT IN (SELECT foto FROM catatan WHERE foto IS NOT NULL)")
    }

    fun namaiAkun(id: Long, nama: String) { writableDatabase.update("akun", nilai("nama" to nama), "id = ?", arrayOf("$id")) }
    fun tambahAkun(nama: String): Long {
        var id = 0L
        writableDatabase.transaksi {
            val warna = baca("SELECT warna FROM akun") { getInt(0) }
            check(warna.size < MAKS_AKUN)
            id = buatAkun(this, nama, WARNA_AKUN.firstOrNull { it !in warna } ?: WARNA_AKUN[0])
        }
        return id
    }

    /** Berikut semua isinya, tidak bisa diurungkan. Akun terakhir tidak boleh dihapus. */
    fun hapusAkun(id: Long) = writableDatabase.transaksi {
        check(baca("SELECT id FROM akun") { getLong(0) }.let { it.size > 1 && id in it })
        buangAkun(this, "$id")
    }

    /** Kembali seperti akun baru: satu dompet dan kategori awal. Nama dan warnanya tetap. Tidak bisa diurungkan. */
    fun kosongkanAkun(id: Long) = writableDatabase.transaksi {
        check(id in baca("SELECT id FROM akun") { getLong(0) })
        buangIsi(this, "$id")
        isiAwal(this, id)
    }

    fun tambahDompet(akun: Long, nama: String) { writableDatabase.insertOrThrow("dompet", null, nilai("akun" to akun, "nama" to nama)) }
    fun namaiDompet(id: Long, nama: String) { writableDatabase.update("dompet", nilai("nama" to nama), "id = ?", arrayOf("$id")) }

    fun sembunyikanDompet(id: Long, ya: Boolean) { writableDatabase.update("dompet", nilai("arsip" to if (ya) 1 else 0), "id = ?", arrayOf("$id")) }

    /**
     * Pindahkan semua catatan dan aturan berulang dari [dari] ke [ke]. Transfer di antara keduanya dihapus karena
     * uangnya tidak ke mana-mana, jadi jumlah saldo keduanya tetap. Barisnya tetap ada supaya bisa diurungkan.
     */
    fun gabungkanDompet(dari: Long, ke: Long): Gabungan {
        require(dari != ke)
        val s = arrayOf("$dari", "$ke")
        lateinit var g: Gabungan
        writableDatabase.transaksi {
            fun id(sql: String, vararg a: String) = baca(sql, *a) { getLong(0) }
            val akun = id("SELECT akun FROM dompet WHERE id IN (?, ?) AND arsip < 2", *s)
            require(akun.size == 2 && akun[0] == akun[1])
            val antara = "((dompet = ?1 AND ke = ?2) OR (dompet = ?2 AND ke = ?1))"
            val (nama, arsip) = baca("SELECT nama, arsip FROM dompet WHERE id = ?", "$dari") { getString(0) to getInt(1) }.first()
            g = Gabungan(
                dari, ke, nama, arsip, baca("SELECT arsip FROM dompet WHERE id = ?", "$ke") { getInt(0) }.first(),
                id("SELECT id FROM catatan WHERE dihapus = 0 AND $antara", *s), id("SELECT id FROM ulang WHERE aktif = 1 AND $antara", *s),
                listOf("catatan", "ulang").flatMap { t ->
                    listOf(
                        Triple(t, "dompet", id("SELECT id FROM $t WHERE dompet = ?1 AND ke IS NOT ?2", *s)),
                        Triple(t, "ke", id("SELECT id FROM $t WHERE ke = ?1 AND dompet <> ?2", *s)),
                    )
                } + listOf("dompet", "lunas_ke").map { Triple("talangan", it, id("SELECT id FROM talangan WHERE $it = ?", "$dari")) } + Triple("titipan", "dompet", id("SELECT id FROM titipan WHERE dompet = ?", "$dari")),
            )
            update("catatan", nilai("dihapus" to 1), "id IN (${g.transfer.joinToString()})", null)
            update("ulang", nilai("aktif" to 0), "id IN (${g.aturan.joinToString()})", null)
            g.pindah.forEach { (t, kolom, isi) -> update(t, nilai(kolom to ke), "id IN (${isi.joinToString()})", null) }
            // namanya dilepas supaya bisa dipakai lagi
            update("dompet", nilai("arsip" to 2, "nama" to "#gabung$dari"), "id = ?", arrayOf("$dari"))
            sembunyikanDompet(ke, false)
        }
        return g
    }

    fun urungkanGabung(g: Gabungan) = writableDatabase.transaksi {
        update("dompet", nilai("arsip" to g.arsip, "nama" to g.nama), "id = ?", arrayOf("${g.dari}"))
        update("dompet", nilai("arsip" to g.arsipKe), "id = ?", arrayOf("${g.ke}"))
        g.pindah.forEach { (t, kolom, isi) -> update(t, nilai(kolom to g.dari), "id IN (${isi.joinToString()})", null) }
        update("catatan", nilai("dihapus" to 0), "id IN (${g.transfer.joinToString()})", null)
        update("ulang", nilai("aktif" to 1), "id IN (${g.aturan.joinToString()})", null)
    }

    /**
     * Gagal kalau dompetnya masih dipakai catatan, dijaga oleh foreign key. Yang sudah dihapus ikut dibersihkan,
     * kecuali yang dari impor: tandanya tetap disimpan supaya impor ulang tidak memunculkannya lagi.
     */
    fun hapusDompet(id: Long) = writableDatabase.transaksi {
        fun ada(syarat: String) = baca("SELECT count(*) FROM catatan WHERE (dompet = ?1 OR ke = ?1) AND $syarat", "$id") { getInt(0) }.first() > 0
        delete("talangan", "dihapus = 1 AND (dompet = ? OR lunas_ke = ?)", arrayOf("$id", "$id"))
        delete("titipan", "dihapus = 1 AND dompet = ?", arrayOf("$id"))
        val dipakai = baca("SELECT (SELECT count(*) FROM talangan WHERE dompet = ?1 OR lunas_ke = ?1) + (SELECT count(*) FROM titipan WHERE dompet = ?1)", "$id") { getInt(0) }.first() > 0
        if (!dipakai && ada("dihapus = 1 AND sumber_uid IS NOT NULL") && !ada("dihapus = 0") && aturan().none { it.isi.dompet == id || it.isi.ke == id }) {
            update("dompet", nilai("arsip" to 2, "nama" to "#hapus$id"), "id = ?", arrayOf("$id"))
            return@transaksi
        }
        delete("catatan", "dihapus = 1 AND (dompet = ? OR ke = ?)", arrayOf("$id", "$id"))
        delete("ulang", "aktif = 0 AND (dompet = ? OR ke = ?)", arrayOf("$id", "$id"))
        delete("dompet", "id = ?", arrayOf("$id"))
    }

    fun simpanKategori(akun: Long, id: Long, jenis: Jenis, nama: String, ikon: String): Long {
        if (id != 0L) { writableDatabase.update("kategori", nilai("nama" to nama, "ikon" to ikon), "id = ?", arrayOf("$id")); return id }
        val urut = 1 + (baca("SELECT coalesce(max(urut), 0) FROM kategori WHERE akun = ?", "$akun") { getInt(0) }.first())
        return writableDatabase.insertOrThrow("kategori", null, nilai("akun" to akun, "jenis" to jenis.kode, "nama" to nama, "ikon" to ikon, "urut" to urut))
    }

    /** Yang pernah dipakai hanya disembunyikan dari pilihan, supaya riwayatnya tetap punya kategori. */
    fun hapusKategori(id: Long) = writableDatabase.transaksi {
        val dipakai = baca("SELECT (SELECT count(*) FROM catatan WHERE kategori = ?) + (SELECT count(*) FROM ulang WHERE kategori = ?)", "$id", "$id") { getInt(0) }.first() > 0
        if (dipakai) update("kategori", nilai("arsip" to 1), "id = ?", arrayOf("$id"))
        else { delete("sub", "kategori = ?", arrayOf("$id")); delete("kategori", "id = ?", arrayOf("$id")) }
    }

    /** [id] 0 berarti baru, ditaruh paling bawah. Kategorinya tidak bisa diganti. */
    fun simpanSub(akun: Long, kategori: Long, id: Long, nama: String): Long {
        if (id != 0L) { writableDatabase.update("sub", nilai("nama" to nama), "id = ?", arrayOf("$id")); return id }
        val urut = 1 + baca("SELECT coalesce(max(urut), 0) FROM sub WHERE kategori = ?", "$kategori") { getInt(0) }.first()
        return writableDatabase.insertOrThrow("sub", null, nilai("akun" to akun, "kategori" to kategori, "nama" to nama, "urut" to urut))
    }

    fun urutkanSub(id: List<Long>) = writableDatabase.transaksi { id.forEachIndexed { u, s -> update("sub", nilai("urut" to u), "id = ?", arrayOf("$s")) } }

    /** Yang diperlukan untuk mengurungkan [hapusSub]. */
    class SubLama(val id: Long, val akun: Long, val kategori: Long, val nama: String, val urut: Int, val catatan: List<Long>, val ulang: List<Long>)

    /** Catatan dan aturan berulangnya tetap di kategorinya, hanya tanpa sub. Yang sudah dihapus ikut, karena masih bisa dikembalikan. */
    fun hapusSub(id: Long): SubLama {
        lateinit var s: SubLama
        writableDatabase.transaksi {
            fun pemakai(t: String) = baca("SELECT id FROM $t WHERE sub = ?", "$id") { getLong(0) }
            s = baca("SELECT akun, kategori, nama, urut FROM sub WHERE id = ?", "$id") { SubLama(id, getLong(0), getLong(1), getString(2), getInt(3), pemakai("catatan"), pemakai("ulang")) }.first()
            for (t in listOf("catatan", "ulang")) update(t, nilai("sub" to null), "sub = ?", arrayOf("$id"))
            delete("sub", "id = ?", arrayOf("$id"))
        }
        return s
    }

    /** Yang kategorinya sudah diganti sejak itu dibiarkan tanpa sub. */
    fun urungkanSub(s: SubLama) = writableDatabase.transaksi {
        insertOrThrow("sub", null, nilai("id" to s.id, "akun" to s.akun, "kategori" to s.kategori, "nama" to s.nama, "urut" to s.urut))
        for ((t, isi) in listOf("catatan" to s.catatan, "ulang" to s.ulang)) update(t, nilai("sub" to s.id), "id IN (${isi.joinToString()}) AND kategori = ?", arrayOf("${s.kategori}"))
    }

    fun tampilkanKategori(id: Long) { writableDatabase.update("kategori", nilai("arsip" to 0), "id = ?", arrayOf("$id")) }
    fun urutkanKategori(id: List<Long>) = writableDatabase.transaksi { id.forEachIndexed { u, k -> update("kategori", nilai("urut" to u), "id = ?", arrayOf("$k")) } }

    fun sedangLibur(akun: Long) = baca("SELECT count(*) FROM libur WHERE selesai IS NULL AND akun = coalesce((SELECT id FROM akun WHERE id = ?), (SELECT min(id) FROM akun))", "$akun") { getInt(0) }.first() > 0
    /** Untuk pengingat harian. Hari yang isinya cuma talangan atau titipan juga sudah tercatat, sama seperti di [hariKosong]. */
    fun jumlahHariIni(akun: Long, tgl: LocalDate): Int {
        fun hitung(tabel: String, syarat: String) =
            baca("SELECT count(*) FROM $tabel WHERE dihapus = 0 $syarat AND tgl = ? AND akun = coalesce((SELECT id FROM akun WHERE id = ?), (SELECT min(id) FROM akun))", "$tgl", "$akun") { getInt(0) }.first()
        return hitung("catatan", "AND jenis <> 'adj'").takeIf { it > 0 } ?: (hitung("talangan", "") + hitung("titipan", ""))
    }

    /** Masukkan data lama ke [akun]. Yang uid-nya sudah ada dilewati, jadi aman diulang. Gagal di tengah berarti tidak ada yang masuk. */
    fun impor(akun: Akun, isi: IsiLama): HasilImpor {
        var baru = 0
        var ada = 0
        var masuk = 0L
        var keluar = 0L
        writableDatabase.transaksi {
            val a = akun.id
            val punya = baca("SELECT sumber_uid FROM catatan WHERE akun = ? AND sumber_uid IS NOT NULL", "$a") { getString(0) }.toHashSet()
            val dompet = baca("SELECT id, nama FROM dompet WHERE akun = ?", "$a") { getString(1).lowercase() to getLong(0) }.toMap(HashMap())
            val kategori = baca("SELECT id, jenis, nama FROM kategori WHERE akun = ?", "$a") { (getString(1) to kunciKategori(getString(2))) to getLong(0) }.toMap(HashMap())
            fun nama(c: BarisLama) = isi.kategori[c.kategori]?.let(::rapikanNama)?.ifEmpty { null }
            // dari seluruh isi file, termasuk yang sudah pernah masuk, supaya impor ulang hasilnya sama
            val cocok = listOf(Jenis.Keluar, Jenis.Masuk).associateWith { j ->
                cocokkanKategori(kategori.keys.filter { it.first == j.kode }.map { it.second }, isi.catatan.filter { it.jenis == j }.mapNotNull { c -> nama(c)?.let(::kunciKategori) })
            }
            var urut = baca("SELECT coalesce(max(urut), 0) FROM kategori WHERE akun = ?", "$a") { getInt(0) }.first()
            for (c in isi.catatan) {
                if (!punya.add(c.uid)) { ada++; continue }
                val nd = isi.dompet.getValue(c.dompet).ifEmpty { tr("Dompet", "Wallet") }
                val d = dompet.getOrPut(nd.lowercase()) { insertOrThrow("dompet", null, nilai("akun" to a, "nama" to nd)) }
                val k = if (c.jenis == Jenis.Sesuai) null else {
                    val asli = nama(c)
                    val nk = asli ?: tr("Lainnya", "Other")
                    val kunci = if (asli != null) kunciKategori(asli).let { cocok.getValue(c.jenis)[it] ?: it }
                        else listOf("lainnya", "other").firstOrNull { c.jenis.kode to it in kategori } ?: kunciKategori(nk)
                    kategori.getOrPut(c.jenis.kode to kunci) { insertOrThrow("kategori", null, nilai("akun" to a, "jenis" to c.jenis.kode, "nama" to nk, "ikon" to tebakIkon(nk), "urut" to ++urut)) }
                }
                insertOrThrow(
                    "catatan", null,
                    nilai(
                        "akun" to a, "jenis" to c.jenis.kode, "tgl" to c.tgl.toString(), "sen" to c.sen, "kategori" to k, "dompet" to d, "ke" to null,
                        "nama" to c.nama.ifEmpty { if (c.jenis == Jenis.Sesuai) tr("Penyesuaian", "Adjustment") else "" }, "ket" to c.ket, "dibuat" to c.waktu, "sumber_uid" to c.uid,
                    ),
                )
                baru++
                if (c.jenis == Jenis.Masuk) masuk += c.sen
                if (c.jenis == Jenis.Keluar) keluar += c.sen
            }
            val tempel = baca("SELECT teks FROM tempel WHERE akun = ?", "$a") { getString(0) }.toHashSet()
            isi.tempel.forEach { if (tempel.add(it)) insertOrThrow("tempel", null, nilai("akun" to a, "teks" to it)) }
        }
        val b = buku(akun)
        return HasilImpor(akun.nama, baru, ada, masuk, keluar, isi.terhapus, isi.takDikenal, b.dompet.map { it to (b.saldo[it.id] ?: 0) })
    }

    /** Salinan utuh seluruh database, termasuk semua akun. */
    fun cadangkan(tujuan: java.io.File) {
        tujuan.delete()
        writableDatabase.execSQL("VACUUM INTO ?", arrayOf(tujuan.path))
    }
    fun simpanTempel(akun: Long, id: Long, teks: String) {
        if (id == 0L) writableDatabase.insertOrThrow("tempel", null, nilai("akun" to akun, "teks" to teks))
        else writableDatabase.update("tempel", nilai("teks" to teks), "id = ?", arrayOf("$id"))
    }
    fun hapusTempel(id: Long) { writableDatabase.delete("tempel", "id = ?", arrayOf("$id")) }
    fun mulaiLibur(akun: Long, tgl: LocalDate, selesai: LocalDate? = null): Long = writableDatabase.insertOrThrow("libur", null, nilai("akun" to akun, "mulai" to tgl.toString(), "selesai" to selesai?.toString()))
    fun hapusLibur(id: Long) { writableDatabase.delete("libur", "id = ?", arrayOf("$id")) }

    /**
     * Samakan saldo dompet dengan uang aslinya. Selisihnya dihitung di sini, bukan dari yang tampil di layar, karena
     * alarm bisa baru saja mencatat sesuatu. Null kalau sudah cocok.
     */
    fun sesuaikan(akun: Akun, dompet: Long, asli: Long, tgl: LocalDate, nama: String): Long? {
        var id: Long? = null
        writableDatabase.transaksi {
            val n = asli - (buku(akun).saldo[dompet] ?: 0)
            if (n != 0L) id = tambah(akun.id, Catatan(0, Jenis.Sesuai, tgl, n, null, dompet, null, nama, ""))
        }
        return id
    }

    /** Hari ini sudah mencatat lagi, jadi libur berakhir kemarin. Uang asli, kalau diisi, dicocokkan dalam transaksi yang sama. */
    fun akhiriLibur(akun: Akun, l: Libur, hariIni: LocalDate, dompet: Long, asli: Long?) = writableDatabase.transaksi {
        if (l.mulai >= hariIni) delete("libur", "id = ?", arrayOf("${l.id}"))
        else update("libur", nilai("selesai" to hariIni.minusDays(1).toString()), "id = ?", arrayOf("${l.id}"))
        if (asli != null) sesuaikan(akun, dompet, asli, hariIni, tr("Selesai libur", "End of holiday"))
    }

    private fun <T> baca(sql: String, vararg arg: String, baris: Cursor.() -> T): List<T> =
        readableDatabase.rawQuery(sql, arg).use { c -> buildList(c.count) { while (c.moveToNext()) add(c.baris()) } }

    companion object {
        const val VERSI = 10
        const val MAKS_AKUN = 5

        /** Dipegang selama file databasenya diganti, atau dipakai lewat koneksi selain milik layar. */
        val giliran = Any()

        /** Koneksi sendiri untuk alarm, bergiliran dengan pemulihan cadangan. */
        fun sendiri(ctx: Context, nama: String = "receh.db", pakai: (Data) -> Unit) = synchronized(giliran) { Data(ctx, nama).use(pakai) }
    }
}

private fun bacaTag(s: String): List<String> = if (s.isEmpty()) emptyList() else s.split('\n')

private fun Cursor.angka(i: Int): Long? = if (isNull(i)) null else getLong(i)

private inline fun SQLiteDatabase.transaksi(isi: SQLiteDatabase.() -> Unit) {
    beginTransaction()
    try { isi(); setTransactionSuccessful() } finally { endTransaction() }
}

private fun nilai(vararg p: Pair<String, Any?>) = ContentValues().apply {
    for ((k, v) in p) when (v) {
        null -> putNull(k)
        is String -> put(k, v)
        is Long -> put(k, v)
        is Int -> put(k, v)
        else -> error("Tipe tidak dikenal untuk $k")
    }
}
