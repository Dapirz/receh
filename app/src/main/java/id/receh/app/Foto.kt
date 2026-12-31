package id.receh.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

/** Tempat kamera menaruh hasil jepretan sebelum dikecilkan. */
fun fotoKamera(ctx: Context) = File(ctx.cacheDir, "foto/kamera.jpg").apply { parentFile!!.mkdirs() }

/** Salinan foto yang belum disimpan, supaya tidak hilang kalau Android menutup Receh. Tidak ikut cadangan, dan tidak terhapus oleh "Hapus cache". */
object FotoIsian {
    private fun folder(ctx: Context) = File(ctx.noBackupFilesDir, "foto-isian")

    /** Nama filenya, atau null kalau tidak bisa ditulis. Fotonya tetap terpakai, hanya tidak punya salinan. */
    fun simpan(ctx: Context, b: ByteArray): String? = try {
        val f = File(folder(ctx).apply { mkdirs() }, "${System.currentTimeMillis()}-${System.nanoTime()}.jpg")
        f.writeBytes(b)
        f.name
    } catch (e: java.io.IOException) {
        android.util.Log.e("Receh", "Salinan foto gagal ditulis", e)
        null
    }

    fun baca(ctx: Context, nama: String): ByteArray? = try { File(folder(ctx), nama).readBytes() } catch (e: java.io.IOException) { null }

    /** Buang yang tidak lagi [dipakai]. Yang dibuat setelah [sebelum] dibiarkan, karena bisa jadi baru saja dipilih. */
    fun bersihkan(ctx: Context, dipakai: Set<String>, sebelum: Long) {
        folder(ctx).listFiles { f -> f.name !in dipakai && f.lastModified() < sebelum }?.forEach { it.delete() }
    }
}

/** Kecilkan ke sisi terpanjang 1600 piksel: struk masih terbaca, ukurannya ratusan KB. Arah foto dibetulkan ImageDecoder. */
fun kecilkanFoto(ctx: Context, u: Uri): ByteArray {
    val b = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, u)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val s = 1600f / maxOf(info.size.width, info.size.height)
            if (s < 1) d.setTargetSize((info.size.width * s).toInt().coerceAtLeast(1), (info.size.height * s).toInt().coerceAtLeast(1))
        }
    } catch (e: java.io.IOException) {
        throw GagalBaca(tr("Foto itu tidak bisa dibuka.", "That photo can't be opened."))
    }
    // satu baris database harus di bawah 2 MB supaya bisa dibaca lagi
    for (mutu in listOf(78, 55, 30)) {
        val o = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, mutu, o)
        if (o.size() < 1_500_000) return o.toByteArray()
    }
    throw GagalBaca(tr("Foto itu terlalu besar.", "That photo is too large."))
}
