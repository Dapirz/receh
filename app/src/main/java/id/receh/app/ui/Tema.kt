@file:OptIn(ExperimentalTextApi::class)

package id.receh.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import id.receh.app.tr
import java.time.LocalDate
import id.receh.app.LEMBAR
import id.receh.app.R
import id.receh.app.lembarUntuk

/** Warna tema. Dasar hitam AMOLED benar-benar #000000 supaya pikselnya mati. */
class Tema(
    /** Yang disimpan di pengaturan, jangan diganti. */
    val nama: String, private val id: String, private val en: String, val dasar: Color, val gelap: Color, val naik: Color, val atas: Color, val garis: Color,
    val redup: Color, val mati: Color, val sel: Color, val arsir: Color, val terang: Color,
    /** Tema terang: tulisannya gelap dan ikon status bar ikut dibalik. */
    val cerah: Boolean = false,
) {
    val tinta = if (cerah) Color(0xFF0D1A17) else Color(0xFFF1F7F4)
    val diTerang = if (cerah) Color.White else Color(0xFF0A1A1C)
    val masuk = if (cerah) Color(0xFF0B6B47) else Color(0xFF8FE3B4)
    val minus = if (cerah) Color(0xFFB3261E) else Color(0xFFFFB4A6)
    val judul get() = tr(id, en)

    companion object {
        val Hitam = Tema("Hitam", "Hitam AMOLED", "AMOLED black", Color(0xFF000000), Color(0xFF0B0C0D), Color(0xFF1B1D1F), Color(0xFF2B2F32), Color(0xFF2A2E31), Color(0xFFA6AEB1), Color(0xFF676F73), Color(0xFF111314), Color(0xFF24282B), Color(0xFFDFF5E6))
        val Petrol = Tema("Petrol", "Petrol", "Teal", Color(0xFF07272C), Color(0xFF041C20), Color(0xFF0E363C), Color(0xFF174A51), Color(0xFF1C4A50), Color(0xFFA5C0BF), Color(0xFF5D7C7E), Color(0xFF0B2F35), Color(0xFF154850), Color(0xFFDFF5E6))
        val BiruMalam = Tema("BiruMalam", "Biru malam", "Midnight blue", Color(0xFF0A1430), Color(0xFF060D22), Color(0xFF152348), Color(0xFF203260), Color(0xFF26376A), Color(0xFFAAB5D6), Color(0xFF64719A), Color(0xFF101B3C), Color(0xFF22315C), Color(0xFFDCE6FF))
        val Anggur = Tema("Anggur", "Anggur", "Wine", Color(0xFF240B1C), Color(0xFF180612), Color(0xFF381530), Color(0xFF4C2042), Color(0xFF522848), Color(0xFFCFB0C4), Color(0xFF8C6680), Color(0xFF2D1024), Color(0xFF47203C), Color(0xFFFFE3F1))
        val Terang = WarnaSendiri(165f, .3f, Latar.Terang).tema("Terang", "Terang", "Light")
        val bawaan = listOf(Hitam, Petrol, BiruMalam, Anggur, Terang)
    }
}

enum class Latar(private val id: String, private val en: String) {
    Hitam("Hitam", "Black"), Gelap("Gelap", "Dark"), Terang("Terang", "Light");

    val judul get() = tr(id, en)
}

/** Warna pilihan pengguna. [rona] 0 sampai 360, [pekat] 0 sampai 1. */
data class WarnaSendiri(val rona: Float = 265f, val pekat: Float = .7f, val latar: Latar = Latar.Hitam, val acak: Boolean = false) {
    /** Kalau [acak], ronanya ditentukan tanggal: sama sepanjang hari, dan lompat 137,5 derajat tiap ganti hari supaya selalu beda jauh dari kemarin. */
    fun hari(tgl: LocalDate) = if (acak) copy(rona = (tgl.toEpochDay() * 137.508).mod(360.0).toFloat()) else this

    /** Terang tiap bagian dikunci, jadi keterbacaannya sama untuk warna apa pun. */
    fun tema(nama: String = NAMA, id: String = "Warna sendiri", en: String = "Custom colour"): Tema {
        fun w(terang: Float, jenuh: Float = .85f) = warnaSeterang(rona, pekat * jenuh, terang)
        if (latar == Latar.Terang) return Tema(
            nama, id, en, dasar = w(.90f), gelap = w(.80f), naik = w(.975f), atas = Color.White, garis = w(.70f),
            redup = w(.10f, .35f), mati = w(.33f, .3f), sel = w(.83f), arsir = w(.72f), terang = w(.09f, 1f), cerah = true,
        )
        val hitam = latar == Latar.Hitam
        return Tema(
            nama, id, en,
            dasar = if (hitam) Color.Black else w(.011f), gelap = w(if (hitam) .0035f else .006f), naik = w(if (hitam) .013f else .024f), atas = w(if (hitam) .03f else .045f),
            garis = w(if (hitam) .029f else .05f), redup = w(.45f, .35f), mati = w(.17f, .3f), sel = w(if (hitam) .006f else .016f), arsir = w(if (hitam) .022f else .042f), terang = w(.72f, 1f),
        )
    }

    fun simpan() = "$rona;$pekat;${latar.name};$acak"

    companion object {
        const val NAMA = "Sendiri"
        fun baca(s: String?): WarnaSendiri {
            val p = s?.split(";") ?: return WarnaSendiri()
            val r = p.getOrNull(0)?.toFloatOrNull()?.takeIf { it in 0f..360f }
            val k = p.getOrNull(1)?.toFloatOrNull()?.takeIf { it in 0f..1f }
            return if (r == null || k == null) WarnaSendiri() else WarnaSendiri(r, k, Latar.entries.firstOrNull { it.name == p.getOrNull(2) } ?: Latar.Hitam, p.getOrNull(3) == "true")
        }
    }
}

/** Warna dengan rona dan kepekatan ini yang terangnya, menurut mata, tepat [terang]. Kuning dan biru yang sama HSL-nya beda jauh terangnya. */
fun warnaSeterang(rona: Float, jenuh: Float, terang: Float): Color {
    var a = 0f
    var b = 1f
    repeat(14) { val m = (a + b) / 2; if (Color.hsl(rona, jenuh, m).luminance() < terang) a = m else b = m }
    return Color.hsl(rona, jenuh, (a + b) / 2)
}

object W {
    var tema by mutableStateOf(Tema.Hitam)
    val Dasar get() = tema.dasar
    val Gelap get() = tema.gelap
    val Naik get() = tema.naik
    val Atas get() = tema.atas
    val Garis get() = tema.garis
    val Redup get() = tema.redup
    val Mati get() = tema.mati
    val Sel get() = tema.sel
    val Arsir get() = tema.arsir
    val Terang get() = tema.terang
    val Tinta get() = tema.tinta
    /** Tulisan di atas [Terang]. */
    val DiTerang get() = tema.diTerang
    val Masuk get() = tema.masuk
    val Minus get() = tema.minus
    /** Tulisan di atas lembaran uang, yang warnanya sama di semua tema. */
    val DiUang = Color(0xFFF1F7F4)
    /** Kartu pemasukan. Satu-satunya yang terang, supaya tidak tertukar dengan hijaunya lembaran 20 ribu. */
    val Pemasukan = Color(0xFF8FE3B4)
    val DiPemasukan = Color(0xFF0A2419)
    val Lembar = LEMBAR.map { Color(it.second) }
    val DompetWarna = listOf(Color(0xFF1D6F5C), Color(0xFF2A66C4), Color(0xFF7748B3), Color(0xFFA35F22))
    fun untuk(sen: Long) = Lembar[lembarUntuk(sen)]
}

private fun onest(w: Int) = Font(R.font.onest, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
private fun anybody(w: Int) = Font(R.font.anybody, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w), FontVariation.width(90f)))

val Onest = FontFamily(listOf(400, 500, 600, 700).map(::onest))
private val Anybody = FontFamily(listOf(500, 600, 700).map(::anybody))

fun teks(ukuran: TextUnit = 15.sp, tebal: Int = 400, warna: Color = W.Tinta) =
    TextStyle(color = warna, fontSize = ukuran, fontWeight = FontWeight(tebal), fontFamily = Onest, lineHeight = 1.35.em)

fun angka(ukuran: TextUnit = 16.sp, tebal: Int = 600, warna: Color = W.Tinta) =
    TextStyle(color = warna, fontSize = ukuran, fontWeight = FontWeight(tebal), fontFamily = Anybody, fontFeatureSettings = "tnum", lineHeight = 1.15.em)
