package id.receh.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

private val KATEGORI_AWAL = listOf(
    Triple("out", "Food", "makan"), Triple("out", "Social Life", "sosial"), Triple("out", "Pets", "hewan"),
    Triple("out", "Transport", "transport"), Triple("out", "Tak terduga", "terduga"),
    Triple("out", "Belanja bulanan", "belanja"), Triple("out", "Bayar bulanan", "bayar"),
    Triple("out", "Jajan", "jajan"), Triple("out", "Health", "sehat"), Triple("out", "Education", "belajar"),
    Triple("out", "Gift", "hadiah"), Triple("out", "Other", "lain"), Triple("out", "Biaya admin", "admin"),
    Triple("out", "Beli barang", "barang"),
    Triple("in", "Kiriman", "kiriman"), Triple("in", "Gaji", "gaji"), Triple("in", "Bonus", "bonus"), Triple("in", "Lainnya", "lain"),
)

/** Jumlah nol boleh, karena ada di data lama. Yang dihapus hanya ditandai supaya impor ulang tidak memunculkannya lagi. */
private const val TABEL_CATATAN = """CREATE TABLE catatan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id),
                jenis TEXT NOT NULL CHECK(jenis IN ('out','in','tf','adj')), tgl TEXT NOT NULL,
                sen INTEGER NOT NULL CHECK(sen >= 0 OR jenis = 'adj'),
                kategori INTEGER REFERENCES kategori(id), dompet INTEGER NOT NULL REFERENCES dompet(id), ke INTEGER REFERENCES dompet(id),
                nama TEXT NOT NULL, ket TEXT NOT NULL, dibuat INTEGER NOT NULL, sumber_uid TEXT, dihapus INTEGER NOT NULL DEFAULT 0,
                CHECK((jenis = 'tf') = (ke IS NOT NULL)), CHECK(ke IS NULL OR ke <> dompet), UNIQUE(akun, sumber_uid))"""

/** Database di HP. Kalau skema berubah: naikkan VERSI dan tulis langkahnya di onUpgrade, jangan hapus tabel. */
class Data(ctx: Context, nama: String? = "receh.db") : SQLiteOpenHelper(ctx, nama, null, VERSI) {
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
        listOf("Akun 1" to 0xFF7748B3, "Akun 2" to 0xFFA35F22).forEach { (nama, warna) ->
            val a = db.insertOrThrow("akun", null, nilai("nama" to nama, "warna" to warna.toInt()))
            db.insertOrThrow("dompet", null, nilai("akun" to a, "nama" to "Cash"))
            KATEGORI_AWAL.forEachIndexed { u, (j, n, i) -> db.insertOrThrow("kategori", null, nilai("akun" to a, "jenis" to j, "nama" to n, "ikon" to i, "urut" to u)) }
        }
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
    }

    fun akun(): List<Pair<Akun, Int>> = baca(
        "SELECT id, nama, warna, (SELECT count(*) FROM catatan c WHERE c.akun = akun.id AND c.jenis <> 'adj' AND c.dihapus = 0) FROM akun ORDER BY id",
    ) { Akun(getLong(0), getString(1), getInt(2)) to getInt(3) }

    fun buku(akun: Akun): Buku {
        val id = akun.id.toString()
        return Buku(
            akun,
            baca("SELECT id, nama FROM dompet WHERE akun = ? ORDER BY id", id) { Dompet(getLong(0), getString(1)) },
            baca("SELECT id, jenis, nama, ikon, arsip FROM kategori WHERE akun = ? ORDER BY urut, id", id) { Kategori(getLong(0), Jenis.dari(getString(1)), getString(2), getString(3), getInt(4) == 1) },
            baca("SELECT id, jenis, tgl, sen, kategori, dompet, ke, nama, ket FROM catatan WHERE akun = ? AND dihapus = 0 ORDER BY tgl DESC, id DESC", id) {
                Catatan(
                    getLong(0), Jenis.dari(getString(1)), LocalDate.parse(getString(2)), getLong(3),
                    if (isNull(4)) null else getLong(4), getLong(5), if (isNull(6)) null else getLong(6), getString(7), getString(8),
                )
            },
            baca("SELECT id, mulai, selesai FROM libur WHERE akun = ? ORDER BY id", id) { Libur(getLong(0), LocalDate.parse(getString(1)), getString(2)?.let(LocalDate::parse)) },
            baca("SELECT id, teks FROM tempel WHERE akun = ? ORDER BY id", id) { Tempel(getLong(0), getString(1)) },
        )
    }

    private fun isi(c: Catatan) = nilai(
        "jenis" to c.jenis.kode, "tgl" to c.tgl.toString(), "sen" to c.sen, "kategori" to c.kategori,
        "dompet" to c.dompet, "ke" to c.ke, "nama" to c.nama, "ket" to c.ket,
    )

    fun tambah(akun: Long, c: Catatan): Long = writableDatabase.insertOrThrow(
        "catatan", null,
        isi(c).apply {
            put("akun", akun); put("dibuat", System.currentTimeMillis())
        },
    )

    fun ubah(akun: Long, c: Catatan) = check(writableDatabase.update("catatan", isi(c), "id = ? AND akun = ?", arrayOf("${c.id}", "$akun")) == 1)
    fun hapus(akun: Long, id: Long, ya: Boolean = true) = check(writableDatabase.update("catatan", nilai("dihapus" to if (ya) 1 else 0), "id = ? AND akun = ?", arrayOf("$id", "$akun")) == 1)

    fun namaiAkun(id: Long, nama: String) { writableDatabase.update("akun", nilai("nama" to nama), "id = ?", arrayOf("$id")) }
    fun tambahDompet(akun: Long, nama: String) { writableDatabase.insertOrThrow("dompet", null, nilai("akun" to akun, "nama" to nama)) }
    fun namaiDompet(id: Long, nama: String) { writableDatabase.update("dompet", nilai("nama" to nama), "id = ?", arrayOf("$id")) }

    /** Gagal kalau dompetnya masih dipakai catatan, dijaga oleh foreign key. Yang sudah dihapus ikut dibersihkan. */
    fun hapusDompet(id: Long) = writableDatabase.transaksi {
        delete("catatan", "dihapus = 1 AND (dompet = ? OR ke = ?)", arrayOf("$id", "$id"))
        delete("dompet", "id = ?", arrayOf("$id"))
    }

    fun simpanKategori(akun: Long, id: Long, jenis: Jenis, nama: String, ikon: String) {
        if (id != 0L) { writableDatabase.update("kategori", nilai("nama" to nama, "ikon" to ikon), "id = ?", arrayOf("$id")); return }
        val urut = 1 + (baca("SELECT coalesce(max(urut), 0) FROM kategori WHERE akun = ?", "$akun") { getInt(0) }.first())
        writableDatabase.insertOrThrow("kategori", null, nilai("akun" to akun, "jenis" to jenis.kode, "nama" to nama, "ikon" to ikon, "urut" to urut))
    }

    /** Yang pernah dipakai hanya disembunyikan dari pilihan, supaya riwayatnya tetap punya kategori. */
    fun hapusKategori(id: Long) = writableDatabase.transaksi {
        val dipakai = baca("SELECT count(*) FROM catatan WHERE kategori = ?", "$id") { getInt(0) }.first() > 0
        if (dipakai) update("kategori", nilai("arsip" to 1), "id = ?", arrayOf("$id")) else delete("kategori", "id = ?", arrayOf("$id"))
    }

    fun tampilkanKategori(id: Long) { writableDatabase.update("kategori", nilai("arsip" to 0), "id = ?", arrayOf("$id")) }
    fun urutkanKategori(id: List<Long>) = writableDatabase.transaksi { id.forEachIndexed { u, k -> update("kategori", nilai("urut" to u), "id = ?", arrayOf("$k")) } }

    fun sedangLibur(akun: Long) = baca("SELECT count(*) FROM libur WHERE selesai IS NULL AND akun = coalesce((SELECT id FROM akun WHERE id = ?), (SELECT min(id) FROM akun))", "$akun") { getInt(0) }.first() > 0
    fun jumlahHariIni(akun: Long, tgl: LocalDate) =
        baca("SELECT count(*) FROM catatan WHERE dihapus = 0 AND jenis <> 'adj' AND tgl = ? AND akun = coalesce((SELECT id FROM akun WHERE id = ?), (SELECT min(id) FROM akun))", "$tgl", "$akun") { getInt(0) }.first()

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
            var urut = baca("SELECT coalesce(max(urut), 0) FROM kategori WHERE akun = ?", "$a") { getInt(0) }.first()
            for (c in isi.catatan) {
                if (c.uid in punya) { ada++; continue }
                val nd = isi.dompet.getValue(c.dompet).ifEmpty { "Dompet" }
                val d = dompet.getOrPut(nd.lowercase()) { insertOrThrow("dompet", null, nilai("akun" to a, "nama" to nd)) }
                val k = if (c.jenis == Jenis.Sesuai) null else {
                    val nk = isi.kategori[c.kategori]?.let(::rapikanNama)?.ifEmpty { null } ?: if (c.jenis == Jenis.Masuk) "Lainnya" else "Other"
                    kategori.getOrPut(c.jenis.kode to kunciKategori(nk)) { insertOrThrow("kategori", null, nilai("akun" to a, "jenis" to c.jenis.kode, "nama" to nk, "ikon" to tebakIkon(nk), "urut" to ++urut)) }
                }
                insertOrThrow(
                    "catatan", null,
                    nilai(
                        "akun" to a, "jenis" to c.jenis.kode, "tgl" to c.tgl.toString(), "sen" to c.sen, "kategori" to k, "dompet" to d, "ke" to null,
                        "nama" to c.nama.ifEmpty { if (c.jenis == Jenis.Sesuai) "Penyesuaian" else "" }, "ket" to c.ket, "dibuat" to c.waktu, "sumber_uid" to c.uid,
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

    /** Salinan utuh seluruh database, termasuk kedua akun. */
    fun cadangkan(tujuan: java.io.File) {
        tujuan.delete()
        writableDatabase.execSQL("VACUUM INTO ?", arrayOf(tujuan.path))
    }
    fun simpanTempel(akun: Long, id: Long, teks: String) {
        if (id == 0L) writableDatabase.insertOrThrow("tempel", null, nilai("akun" to akun, "teks" to teks))
        else writableDatabase.update("tempel", nilai("teks" to teks), "id = ?", arrayOf("$id"))
    }
    fun hapusTempel(id: Long) { writableDatabase.delete("tempel", "id = ?", arrayOf("$id")) }
    fun mulaiLibur(akun: Long, tgl: LocalDate) { writableDatabase.insertOrThrow("libur", null, nilai("akun" to akun, "mulai" to tgl.toString())) }

    /** Hari ini sudah mencatat lagi, jadi libur berakhir kemarin. Uang asli dicocokkan dalam transaksi yang sama. */
    fun akhiriLibur(akun: Long, l: Libur, hariIni: LocalDate, sesuai: Catatan?) = writableDatabase.transaksi {
        if (l.mulai >= hariIni) delete("libur", "id = ?", arrayOf("${l.id}"))
        else update("libur", nilai("selesai" to hariIni.minusDays(1).toString()), "id = ?", arrayOf("${l.id}"))
        if (sesuai != null) tambah(akun, sesuai)
    }

    private fun <T> baca(sql: String, vararg arg: String, baris: Cursor.() -> T): List<T> =
        readableDatabase.rawQuery(sql, arg).use { c -> buildList(c.count) { while (c.moveToNext()) add(c.baris()) } }

    companion object { const val VERSI = 2 }
}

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
