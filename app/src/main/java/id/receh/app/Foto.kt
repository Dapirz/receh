package id.receh.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File

/** Tempat kamera menaruh hasil jepretan sebelum dikecilkan. */
fun fotoKamera(ctx: Context) = File(ctx.cacheDir, "foto/kamera.jpg").apply { parentFile!!.mkdirs() }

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
