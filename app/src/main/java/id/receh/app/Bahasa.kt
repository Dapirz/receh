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

    /** Harus dipanggil sebelum database dibuat, karena nama kategori awal ikut bahasanya. Pengguna lama tetap Indonesia. */
    fun muat(ctx: Context) {
        val s = setelan(ctx)
        val kode = s.getString("bahasa", null)
            ?: (if (ctx.getDatabasePath("receh.db").exists() || Locale.getDefault().language in listOf("id", "in")) "id" else "en")
                .also { s.edit().putString("bahasa", it).apply() }
        en = kode == "en"
    }

    fun pilih(ctx: Context, inggris: Boolean) {
        en = inggris
        setelan(ctx).edit().putString("bahasa", if (inggris) "en" else "id").apply()
    }

    /** Untuk jendela bawaan Android (tanggal dan jam), yang kalau tidak ikut bahasa HP. */
    fun konteks(ctx: Context, gaya: Int): Context = ContextThemeWrapper(ctx, gaya).apply {
        applyOverrideConfiguration(Configuration().apply { setLocale(Locale.forLanguageTag(if (en) "en-GB" else "id-ID")) })
    }
}

fun tr(id: String, en: String) = if (Bahasa.en) en else id

/** "1 entry", "2 entries"; di bahasa Indonesia sama saja. */
fun catatan(n: Int) = tr("${ribu(n)} catatan", "${ribu(n)} ${if (n == 1) "entry" else "entries"}")
