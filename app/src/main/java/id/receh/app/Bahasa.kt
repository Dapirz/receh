package id.receh.app

import android.content.Context
import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Bahasa tampilan. Isi catatan, nama kategori, dan nama dompet milik pengguna tidak diterjemahkan. */
object Bahasa {
    var en by mutableStateOf(false); private set

    /** Pilihan pengguna: "id", "en", atau null kalau ikut bahasa HP. */
    var pilihan by mutableStateOf<String?>(null); private set

    /** Dipanggil sebelum database dibuat, karena nama kategori awal ikut bahasanya, dan tiap layar dibuat ulang karena bahasa HP bisa berganti. */
    fun muat(ctx: Context) {
        pilihan = setelan(ctx).getString("pilihan_bahasa", null)
        en = if (pilihan != null) pilihan == "en" else !hpIndonesia(ctx)
    }

    /** Kode lama bahasa Indonesia, "in", masih dipakai sebagian Android. */
    private fun hpIndonesia(ctx: Context) = ctx.resources.configuration.locales[0].language in listOf("id", "in")

    fun pilih(ctx: Context, kode: String?) {
        setelan(ctx).edit().putString("pilihan_bahasa", kode).apply()
        muat(ctx)
    }

    /** Untuk jendela bawaan Android (tanggal dan jam), yang kalau tidak ikut bahasa HP. */
    fun konteks(ctx: Context, gaya: Int): Context = ContextThemeWrapper(ctx, gaya).apply {
        applyOverrideConfiguration(Configuration().apply { setLocale(Locale.forLanguageTag(if (en) "en-GB" else "id-ID")) })
    }
}

fun tr(id: String, en: String) = if (Bahasa.en) en else id

/** "1 entry", "2 entries"; di bahasa Indonesia sama saja. */
fun catatan(n: Int) = tr("${ribu(n)} catatan", "${ribu(n)} ${if (n == 1) "entry" else "entries"}")
