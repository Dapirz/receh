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

/** Database di HP. Kalau skema berubah: naikkan VERSI dan tulis langkahnya di onUpgrade, jangan hapus tabel. */
class Data(ctx: Context, nama: String? = "receh.db") : SQLiteOpenHelper(ctx, nama, null, VERSI) {
    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        listOf(
            "CREATE TABLE akun(id INTEGER PRIMARY KEY AUTOINCREMENT, nama TEXT NOT NULL, warna INTEGER NOT NULL)",
            "CREATE TABLE dompet(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), nama TEXT NOT NULL COLLATE NOCASE, UNIQUE(akun, nama))",
            "CREATE TABLE kategori(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), jenis TEXT NOT NULL, nama TEXT NOT NULL, ikon TEXT NOT NULL)",
            """CREATE TABLE catatan(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id),
                jenis TEXT NOT NULL CHECK(jenis IN ('out','in','tf','adj')), tgl TEXT NOT NULL,
                sen INTEGER NOT NULL CHECK(sen > 0 OR jenis = 'adj'),
                kategori INTEGER REFERENCES kategori(id), dompet INTEGER NOT NULL REFERENCES dompet(id), ke INTEGER REFERENCES dompet(id),
                nama TEXT NOT NULL, ket TEXT NOT NULL, dibuat INTEGER NOT NULL, sumber_uid TEXT,
                CHECK((jenis = 'tf') = (ke IS NOT NULL)), CHECK(ke IS NULL OR ke <> dompet), UNIQUE(akun, sumber_uid))""",
            "CREATE INDEX catatan_tgl ON catatan(akun, tgl)",
            "CREATE TABLE libur(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), mulai TEXT NOT NULL, selesai TEXT)",
            "CREATE TABLE tempel(id INTEGER PRIMARY KEY AUTOINCREMENT, akun INTEGER NOT NULL REFERENCES akun(id), teks TEXT NOT NULL)",
        ).forEach(db::execSQL)
        listOf("Akun 1" to 0xFF7748B3, "Akun 2" to 0xFFA35F22).forEach { (nama, warna) ->
            val a = db.insertOrThrow("akun", null, nilai("nama" to nama, "warna" to warna.toInt()))
            db.insertOrThrow("dompet", null, nilai("akun" to a, "nama" to "Cash"))
            KATEGORI_AWAL.forEach { (j, n, i) -> db.insertOrThrow("kategori", null, nilai("akun" to a, "jenis" to j, "nama" to n, "ikon" to i)) }
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, lama: Int, baru: Int) = Unit

    fun akun(): List<Pair<Akun, Int>> = baca(
        "SELECT id, nama, warna, (SELECT count(*) FROM catatan c WHERE c.akun = akun.id AND c.jenis <> 'adj') FROM akun ORDER BY id",
    ) { Akun(getLong(0), getString(1), getInt(2)) to getInt(3) }

    fun buku(akun: Akun): Buku {
        val id = akun.id.toString()
        return Buku(
            akun,
            baca("SELECT id, nama FROM dompet WHERE akun = ? ORDER BY id", id) { Dompet(getLong(0), getString(1)) },
            baca("SELECT id, jenis, nama, ikon FROM kategori WHERE akun = ? ORDER BY id", id) { Kategori(getLong(0), Jenis.dari(getString(1)), getString(2), getString(3)) },
            baca("SELECT id, jenis, tgl, sen, kategori, dompet, ke, nama, ket FROM catatan WHERE akun = ? ORDER BY tgl DESC, id DESC", id) {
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

    /** Tambah catatan. id 0 berarti baru; id lain dipakai saat mengembalikan yang dihapus. */
    fun tambah(akun: Long, c: Catatan): Long = writableDatabase.insertOrThrow(
        "catatan", null,
        isi(c).apply {
            put("akun", akun); put("dibuat", System.currentTimeMillis())
            if (c.id != 0L) put("id", c.id)
        },
    )

    fun ubah(akun: Long, c: Catatan) = check(writableDatabase.update("catatan", isi(c), "id = ? AND akun = ?", arrayOf("${c.id}", "$akun")) == 1)
    fun hapus(akun: Long, id: Long) = check(writableDatabase.delete("catatan", "id = ? AND akun = ?", arrayOf("$id", "$akun")) == 1)

    fun namaiAkun(id: Long, nama: String) { writableDatabase.update("akun", nilai("nama" to nama), "id = ?", arrayOf("$id")) }
    fun tambahDompet(akun: Long, nama: String) { writableDatabase.insertOrThrow("dompet", null, nilai("akun" to akun, "nama" to nama)) }
    fun namaiDompet(id: Long, nama: String) { writableDatabase.update("dompet", nilai("nama" to nama), "id = ?", arrayOf("$id")) }

    /** Gagal kalau dompetnya masih dipakai catatan, dijaga oleh foreign key. */
    fun hapusDompet(id: Long) { writableDatabase.delete("dompet", "id = ?", arrayOf("$id")) }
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

    companion object { const val VERSI = 1 }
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
