package id.receh.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Sembunyikan nominal. Yang menyamarkan adalah [rp] sendiri, supaya tempat baru yang menampilkan uang ikut tersamar tanpa diingat-ingat.
 * Hanya angka yang sedang diketik pengguna yang memakai [rpAsli]. Ini bukan kunci: siapa pun yang memegang HP-nya bisa membukanya lagi.
 */
object Nominal {
    const val SAMAR = "•••••"

    var tutup by mutableStateOf(false); internal set

    /** Dipanggil sebelum ada teks yang dibuat, termasuk dari alarm saat aplikasinya tertutup. */
    fun muat(ctx: Context) { tutup = setelan(ctx).getBoolean("sembunyi_nominal", false) }

    fun pilih(ctx: Context, ya: Boolean) {
        setelan(ctx).edit().putBoolean("sembunyi_nominal", ya).apply()
        tutup = ya
        if (ya) CatatOtomatis.samarkan(ctx)
    }
}

/** Jumlah uang untuk ditampilkan. Tersamar selama [Nominal.tutup]. */
fun rp(sen: Long): String = if (Nominal.tutup) Nominal.SAMAR else rpAsli(sen)

/** Angka dalam ribuan untuk ruang sempit. */
fun ribuan(sen: Long): String = if (Nominal.tutup) "•••" else rpAsli((sen + 50_000) / 100_000 * 100)
