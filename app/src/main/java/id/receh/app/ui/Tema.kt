@file:OptIn(ExperimentalTextApi::class)

package id.receh.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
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
import id.receh.app.LEMBAR
import id.receh.app.R
import id.receh.app.lembarUntuk
import id.receh.app.tr

/** Warna tema. Dasar hitam AMOLED benar-benar #000000 supaya pikselnya mati. */
enum class Tema(
    private val id: String, private val en: String, val dasar: Color, val gelap: Color, val naik: Color, val atas: Color, val garis: Color,
    val redup: Color, val mati: Color, val sel: Color, val arsir: Color, val terang: Color,
) {
    Hitam("Hitam AMOLED", "AMOLED black", Color(0xFF000000), Color(0xFF0B0C0D), Color(0xFF1B1D1F), Color(0xFF2B2F32), Color(0xFF2A2E31), Color(0xFFA6AEB1), Color(0xFF676F73), Color(0xFF111314), Color(0xFF24282B), Color(0xFFDFF5E6)),
    Petrol("Petrol", "Teal", Color(0xFF07272C), Color(0xFF041C20), Color(0xFF0E363C), Color(0xFF174A51), Color(0xFF1C4A50), Color(0xFFA5C0BF), Color(0xFF5D7C7E), Color(0xFF0B2F35), Color(0xFF154850), Color(0xFFDFF5E6)),
    BiruMalam("Biru malam", "Midnight blue", Color(0xFF0A1430), Color(0xFF060D22), Color(0xFF152348), Color(0xFF203260), Color(0xFF26376A), Color(0xFFAAB5D6), Color(0xFF64719A), Color(0xFF101B3C), Color(0xFF22315C), Color(0xFFDCE6FF)),
    Anggur("Anggur", "Wine", Color(0xFF240B1C), Color(0xFF180612), Color(0xFF381530), Color(0xFF4C2042), Color(0xFF522848), Color(0xFFCFB0C4), Color(0xFF8C6680), Color(0xFF2D1024), Color(0xFF47203C), Color(0xFFFFE3F1));

    val judul get() = tr(id, en)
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
    val Tinta = Color(0xFFF1F7F4)
    val DiTerang = Color(0xFF0A1A1C)
    val Masuk = Color(0xFF8FE3B4)
    val Minus = Color(0xFFFFB4A6)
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
