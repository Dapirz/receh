package id.receh.app

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Menyimpan satu file cadangan di Download/Receh setiap kali Receh ditinggalkan dan isinya berubah.
 * Lewat MediaStore, jadi tidak perlu izin penyimpanan. Dipanggil di luar thread utama.
 */
object CadanganOtomatis {
    const val FOLDER = "Download/Receh"
    enum class Masalah { Gagal, Susut }
    data class Keadaan(val nyala: Boolean, val terakhir: LocalDateTime?, val masalah: Masalah?)

    private const val BESAR = 5_000_000L
    private val JAM = DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")
    private val tempat = MediaStore.Downloads.EXTERNAL_CONTENT_URI

    fun keadaan(ctx: Context) = setelan(ctx).run {
        Keadaan(getBoolean("otomatis", false), getString("otomatis_kapan", null)?.let(LocalDateTime::parse), getString("otomatis_masalah", null)?.let { n -> Masalah.entries.firstOrNull { it.name == n } })
    }

    fun nyalakan(ctx: Context, ya: Boolean) = setelan(ctx).edit().putBoolean("otomatis", ya).remove("otomatis_masalah").apply()

    /** Berubah kalau databasenya ditulis. */
    private fun jejak(db: File) = listOf("", "-wal", "-journal").joinToString("/") { File(db.path + it).run { "${lastModified()}:${length()}" } }

    /** [paksa]: atas permintaan pengguna, jadi pengaman isi yang menyusut dilewati. */
    fun jalankan(ctx: Context, d: Data, paksa: Boolean = false, folder: String = FOLDER) {
        val s = setelan(ctx)
        val k = keadaan(ctx)
        if (!k.nyala) return
        val db = ctx.getDatabasePath(d.databaseName)
        val tanda = jejak(db)
        val salinan = File(ctx.cacheDir, "cadangan-otomatis.db")
        try {
            val ada = milik(ctx, folder)
            if (!paksa && ada.isNotEmpty() && s.getString("otomatis_jejak", null) == tanda) return
            // yang besar karena foto cukup sekali sehari
            if (!paksa && ada.isNotEmpty() && db.length() > BESAR && k.masalah == null && k.terakhir?.toLocalDate() == LocalDate.now()) return
            d.cadangkan(salinan)
            val isi = salinan.inputStream().use { Cadangan.periksa(ctx, it) }
            hapusSementara(isi.file)
            // tanpa ingatan, anggap cadangan yang sudah ada berisi catatan
            val dulu = s.getInt("otomatis_isi", 1)
            val paling = if (dulu >= 20) dulu / 2 else minOf(dulu, 1)
            if (!paksa && (isi.kosong || ada.isNotEmpty() && isi.catatan < paling)) {
                if (ada.isNotEmpty()) s.edit().putString("otomatis_masalah", Masalah.Susut.name).apply()
                return
            }
            val kini = LocalDateTime.now().withNano(0)
            val baru = tulis(ctx, salinan, "receh-${kini.format(JAM)}.db", folder)
            // yang lama baru dihapus setelah yang baru selesai
            ada.filter { it != baru }.forEach { ctx.contentResolver.delete(ContentUris.withAppendedId(tempat, it), null, null) }
            s.edit().putString("otomatis_kapan", kini.toString()).putInt("otomatis_isi", isi.catatan).putString("otomatis_jejak", tanda).remove("otomatis_masalah").apply()
        } catch (e: Exception) {
            Log.e("Receh", "Cadangan otomatis gagal", e)
            s.edit().putString("otomatis_masalah", Masalah.Gagal.name).apply()
        } finally {
            salinan.delete()
        }
    }

    /** Hanya file buatan pemasangan Receh ini. File lain di folder itu tidak terlihat dan tidak disentuh. */
    fun milik(ctx: Context, folder: String = FOLDER): List<Long> = ctx.contentResolver.query(
        tempat, arrayOf(MediaStore.MediaColumns._ID),
        "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE 'receh-%' AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?",
        arrayOf("$folder/", ctx.packageName), null,
    )?.use { c -> buildList { while (c.moveToNext()) add(c.getLong(0)) } } ?: error("MediaStore tidak menjawab")

    private fun tulis(ctx: Context, f: File, nama: String, folder: String): Long {
        val r = ctx.contentResolver
        val uri = r.insert(tempat, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, nama)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }) ?: error("Tidak bisa membuat file")
        try {
            val n = (r.openFileDescriptor(uri, "w") ?: error("Tidak bisa menulis")).use { p ->
                FileOutputStream(p.fileDescriptor).use { o -> f.inputStream().use { it.copyTo(o) }.also { o.fd.sync() } }
            }
            check(n == f.length()) { "File tidak lengkap" }
            check(r.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1) { "File tidak jadi" }
        } catch (e: Exception) {
            r.delete(uri, null, null)
            throw e
        }
        return ContentUris.parseId(uri)
    }
}
