package id.receh.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream

/** Cadangan yang sudah diperiksa dan siap dipulihkan. */
class IsiCadangan(val file: File, val catatan: Int, val akun: String, val terakhir: String?)

object Cadangan {
    fun periksa(ctx: Context, sumber: InputStream): IsiCadangan {
        val f = salinDatabase(ctx, sumber)
        try {
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                fun satu(sql: String) = db.rawQuery(sql, null).use { it.moveToFirst(); it.getString(0) }
                if (!db.punyaTabel("akun", "dompet", "kategori", "catatan", "libur", "tempel")) throw GagalBaca(tr("Ini bukan cadangan Receh.", "This isn't a Receh backup."))
                if (db.version > Data.VERSI) throw GagalBaca(tr("Cadangan ini dari Receh yang lebih baru. Perbarui aplikasinya dulu.", "This backup is from a newer Receh. Update the app first."))
                if (satu("PRAGMA integrity_check") != "ok") throw GagalBaca(tr("File cadangannya rusak.", "The backup file is damaged."))
                if (satu("SELECT count(*) FROM akun") == "0") throw GagalBaca(tr("Cadangan ini kosong, tidak ada akunnya.", "This backup is empty, it has no accounts."))
                val ada = if (db.version >= 2) "WHERE dihapus = 0 AND" else "WHERE"
                return IsiCadangan(f, satu("SELECT count(*) FROM catatan $ada jenis <> 'adj'").toInt(), satu("SELECT group_concat(nama, ', ') FROM akun"), satu("SELECT max(tgl) FROM catatan $ada 1"))
            }
        } catch (e: Exception) {
            hapusSementara(f)
            throw if (e is android.database.sqlite.SQLiteException) GagalBaca(tr("File cadangannya rusak.", "The backup file is damaged.")) else e
        }
    }

    /**
     * Ganti database dengan cadangan. [data] harus sudah ditutup. Isi yang sekarang disisakan sebagai
     * receh-sebelum-pulih.db sampai pemulihan berikutnya, dan dikembalikan kalau cadangannya gagal dibuka.
     */
    fun pulihkan(ctx: Context, c: IsiCadangan, nama: String = "receh.db") {
        val asli = ctx.getDatabasePath(nama)
        val lama = File(asli.parentFile, "receh-sebelum-pulih.db")
        listOf("-journal", "-wal", "-shm").forEach { File(asli.path + it).delete() }
        asli.copyTo(lama, overwrite = true)
        val baru = File(asli.path + ".baru")
        c.file.copyTo(baru, overwrite = true)
        check(baru.renameTo(asli)) { "Gagal mengganti database" }
        try {
            // semua layar butuh paling sedikit satu akun, dan satu dompet di tiap akun
            Data(ctx, nama).use { d -> check(d.akun().onEach { check(d.buku(it.first).dompetAktif.isNotEmpty()) }.isNotEmpty()) }
        } catch (e: Exception) {
            lama.copyTo(asli, overwrite = true)
            throw GagalBaca(tr("Cadangan itu tidak bisa dibuka. Datamu yang sekarang tidak berubah.", "That backup can't be opened. Your current data is unchanged."))
        } finally {
            hapusSementara(c.file)
        }
    }
}
