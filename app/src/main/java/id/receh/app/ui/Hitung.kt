package id.receh.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.Kalkulator
import id.receh.app.R
import id.receh.app.Vm
import id.receh.app.rpAsli
import id.receh.app.tr

/** Kalkulator satu layar penuh di atas form. Susunan tombolnya sama dengan Money Manager. */
@Composable
fun LayarKalkulator(vm: Vm, k: Kalkulator) {
    // selalu dari isian terbaru, supaya ketikan cepat tidak ada yang hilang
    fun ubah(aksi: Kalkulator.() -> Kalkulator) { vm.isian = vm.isian?.let { f -> f.copy(kalkulator = f.kalkulator?.aksi()) } }
    fun tutup() { vm.isian = vm.isian?.copy(kalkulator = null) }
    BackHandler { tutup() }
    Column(Modifier.fillMaxSize().background(W.Dasar).clickable(interactionSource = null, indication = null) { }.statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp, top = 6.dp), Arrangement.End) { TombolIkon(R.drawable.ic_x, tr("Tutup kalkulator", "Close calculator"), klik = ::tutup) }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), Arrangement.Bottom, Alignment.End) {
            val sen = k.sen
            if (k.adaTanda) BasicText(k.tampil, style = teks(20.sp, warna = W.Redup).copy(textAlign = TextAlign.End), maxLines = 1, overflow = TextOverflow.StartEllipsis, autoSize = TextAutoSize.StepBased(15.sp, 20.sp))
            val hasil = when {
                !k.adaTanda -> k.tampil.ifEmpty { "0" }
                sen != null -> rpAsli(sen)
                k.hasil == null -> tr("Tidak bisa dibagi nol", "Can't divide by zero")
                else -> tr("Terlalu besar", "Too large")
            }
            val angkanya = !k.adaTanda || sen != null
            BasicText(
                hasil, Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                (if (angkanya) angka(56.sp, 700, if (sen != null && sen < 0) W.Minus else W.Tinta) else teks(22.sp, 600, W.Minus)).copy(textAlign = TextAlign.End),
                maxLines = 1, autoSize = if (angkanya) TextAutoSize.StepBased(24.sp, 56.sp) else null,
            )
        }
        Column(Modifier.weight(2.2f).fillMaxWidth().background(W.Gelap).navigationBarsPadding().padding(12.dp), Arrangement.spacedBy(7.dp)) {
            val baris = Modifier.weight(1f).fillMaxWidth()
            Row(baris, Arrangement.spacedBy(7.dp)) {
                Tuts("AC", tr("Hapus semua", "Clear all"), latar = W.Atas, tinta = W.Terang) { ubah { Kalkulator() } }
                Tuts(label = tr("Bagi", "Divide"), ikon = R.drawable.ic_divide, latar = W.Atas, tinta = W.Terang) { ubah { tanda('÷') } }
                Tuts(label = tr("Kali", "Multiply"), ikon = R.drawable.ic_x, latar = W.Atas, tinta = W.Terang) { ubah { tanda('×') } }
                Tuts(label = tr("Hapus angka", "Delete digit"), ikon = R.drawable.ic_backspace, latar = W.Atas, tinta = W.Terang, lama = { ubah { Kalkulator() } }) { ubah { hapus() } }
            }
            listOf("789", "456", "123").forEachIndexed { r, isi ->
                Row(baris, Arrangement.spacedBy(7.dp)) {
                    isi.forEach { n -> Tuts("$n") { ubah { angka("$n") } } }
                    when (r) {
                        0 -> Tuts(label = tr("Kurang", "Subtract"), ikon = R.drawable.ic_minus, latar = W.Atas, tinta = W.Terang) { ubah { tanda('−') } }
                        1 -> Tuts(label = tr("Tambah", "Add"), ikon = R.drawable.ic_plus, latar = W.Atas, tinta = W.Terang) { ubah { tanda('+') } }
                        else -> Tuts(label = tr("Sama dengan", "Equals"), ikon = R.drawable.ic_equals, latar = W.Atas, tinta = W.Terang) { ubah { samaDengan() } }
                    }
                }
            }
            Row(baris, Arrangement.spacedBy(7.dp)) {
                Tuts("00") { ubah { angka("00") } }
                Tuts("0") { ubah { angka("0") } }
                Tuts(",", tr("Koma", "Decimal comma")) { ubah { koma() } }
                Tuts(tr("Selesai", "Done"), utama = true) {
                    val f = vm.isian
                    val jadi = f?.pakaiHitungan()
                    if (jadi != null) vm.isian = jadi
                    else if (f != null) vm.kabari(tr("Hasilnya harus lebih dari nol dan paling banyak 999.999.999", "The result must be above zero and at most 999.999.999"))
                }
            }
        }
    }
}
