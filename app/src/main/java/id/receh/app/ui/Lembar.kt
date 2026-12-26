package id.receh.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import java.time.LocalDate
import java.time.YearMonth

/** Buka keyboard begitu lembarnya muncul. */
@Composable
private fun Modifier.langsungKetik(ya: Boolean): Modifier {
    val minta = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { if (ya) minta.requestFocus() }
    return focusRequester(minta)
}

@Composable
private fun Kotak(isi: String, label: String, langsung: Boolean = true, selesai: () -> Unit = {}, ubah: (String) -> Unit) = BasicTextField(
    isi, ubah,
    Modifier.padding(top = 12.dp).fillMaxWidth().background(W.Dasar, RoundedCornerShape(14.dp)).langsungKetik(langsung).padding(16.dp).semantics { contentDescription = label },
    textStyle = teks(17.sp), singleLine = true, cursorBrush = SolidColor(W.Terang),
    keyboardOptions = KeyboardOptions(androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { selesai() }),
    decorationBox = { dalam -> Box { if (isi.isEmpty()) T(label, teks(17.sp, warna = W.Redup), baris = 1); dalam() } },
)

/** Kolom uang: yang disimpan hanya angkanya, titiknya cuma tampilan. */
@Composable
private fun KotakUang(isi: String, label: String, selesai: () -> Unit, ubah: (String) -> Unit) = BasicTextField(
    isi, { t -> ubah(t.filter { it in '0'..'9' }.trimStart('0').take(9).ifEmpty { if (t.any { it == '0' }) "0" else "" }) },
    Modifier.padding(top = 14.dp).fillMaxWidth().background(W.Dasar, RoundedCornerShape(14.dp)).langsungKetik(true).padding(16.dp).semantics { contentDescription = label },
    textStyle = angka(26.sp, 600), singleLine = true, cursorBrush = SolidColor(W.Terang),
    keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { selesai() }),
    visualTransformation = Titik,
    decorationBox = { dalam -> Box { if (isi.isEmpty()) T(label, teks(17.sp, warna = W.Redup), baris = 1); dalam() } },
)

private object Titik : androidx.compose.ui.text.input.VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): androidx.compose.ui.text.input.TransformedText {
        val s = text.text
        val hasil = s.reversed().chunked(3).joinToString(".").reversed()
        return androidx.compose.ui.text.input.TransformedText(
            androidx.compose.ui.text.AnnotatedString(hasil),
            object : androidx.compose.ui.text.input.OffsetMapping {
                override fun originalToTransformed(offset: Int): Int {
                    val sisa = s.length - offset
                    return hasil.length - sisa - (if (sisa == 0) 0 else (sisa - 1) / 3)
                }
                override fun transformedToOriginal(offset: Int): Int = hasil.take(offset).count { it != '.' }
            },
        )
    }
}

@Composable
private fun Kepala(vm: Vm, s: String) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    T(s, teks(19.sp, 600), Modifier.weight(1f)); TombolIkon(R.drawable.ic_x, "Tutup", Modifier.offset(x = 12.dp)) { vm.lembar = null }
}

@Composable
private fun Penjelasan(s: String) = T(s, teks(warna = W.Redup))

@Composable
fun IsiLembar(vm: Vm, b: Buku, l: Lembar) = Column(Modifier.fillMaxWidth()) {
    val tombol = Modifier.padding(top = 14.dp).fillMaxWidth()
    when (l) {
        is Lembar.Hari -> {
            val isi = remember(b, l.tgl) { b.bulan(YearMonth.from(l.tgl)).filter { it.tgl == l.tgl && it.jenis != Jenis.Sesuai } }
            Kepala(vm, l.tgl.teks(vm.hariIni))
            Penjelasan("Keluar ${rp(isi.jumlah(Jenis.Keluar))}")
            Spacer(Modifier.height(14.dp))
            if (isi.isEmpty()) Kosong(if (b.sedangLibur(l.tgl, vm.hariIni)) "Hari libur, tidak dicatat" else "Tidak ada catatan") else Tumpukan(b, isi, vm::buka)
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                TombolIkon(R.drawable.ic_caret_left, "Hari sebelumnya") { vm.lembar = Lembar.Hari(l.tgl.minusDays(1)) }
                TombolIkon(R.drawable.ic_caret_right, "Hari berikutnya", aktif = l.tgl < vm.hariIni) { vm.lembar = Lembar.Hari(l.tgl.plusDays(1)) }
                Tombol("Catat di tanggal ini", Modifier.weight(1f)) { vm.baru(l.tgl) }
            }
        }
        Lembar.GantiAkun -> {
            var nama by remember(b.akun.id) { mutableStateOf(b.akun.nama) }
            Kepala(vm, "Ganti akun")
            DaftarAkun(vm, b, W.Dasar)
            T("Nama akun ini", teks(warna = W.Redup), Modifier.padding(top = 18.dp))
            Kotak(nama, "Nama akun", false, selesai = { vm.namaiAkun(nama) }) { nama = it.take(20) }
            Tombol("Simpan nama", tombol, aktif = nama.isNotBlank()) { vm.namaiAkun(nama) }
        }
        Lembar.Cari -> {
            var q by remember { mutableStateOf("") }
            val hasil = remember(b, q) {
                val k = q.trim()
                if (k.isEmpty()) emptyList() else b.catatan.filter { it.jenis != Jenis.Sesuai && "${b.judul(it)} ${it.ket} ${b.tempat(it)}".contains(k, true) }
            }
            Kepala(vm, "Cari")
            Kotak(q, "Catatan, keterangan, atau kategori") { q = it.take(60) }
            T(
                when {
                    q.isBlank() -> "Ketik untuk mencari di semua bulan."
                    hasil.isEmpty() -> "Tidak ditemukan"
                    else -> "${hasil.size} catatan, keluar ${rp(hasil.jumlah(Jenis.Keluar))}"
                },
                teks(warna = W.Redup), Modifier.padding(top = 12.dp, bottom = 4.dp),
            )
            LazyColumn(Modifier.height(320.dp)) { items(hasil, key = { it.id }) { c -> Baris(b, c, c.tgl.teks(vm.hariIni)) { vm.buka(c) } } }
        }
        is Lembar.IsiTempel -> {
            var isi by remember { mutableStateOf(l.lama?.teks.orEmpty()) }
            Kepala(vm, "Catatan tempel")
            Kotak(isi, "Misalnya bayar kos tanggal 5", selesai = { vm.simpanTempel(l.lama, isi) }) { isi = it.take(120) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null) Tombol("Hapus", utama = false, latar = W.Dasar) { vm.hapusTempel(l.lama) }
                Tombol("Simpan", Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanTempel(l.lama, isi) }
            }
        }
        is Lembar.IsiDompet -> {
            var isi by remember { mutableStateOf(l.lama?.nama.orEmpty()) }
            Kepala(vm, if (l.lama == null) "Dompet baru" else "Ubah dompet")
            Kotak(isi, "Misalnya GoPay", selesai = { vm.simpanDompet(l.lama, isi) }) { isi = it.take(20) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                // dompet yang sudah punya catatan tidak bisa dihapus supaya riwayatnya utuh
                if (l.lama != null && b.dompet.size > 1 && b.catatan.none { it.dompet == l.lama.id || it.ke == l.lama.id }) Tombol("Hapus", utama = false, latar = W.Dasar) { vm.hapusDompet(l.lama) }
                Tombol("Simpan", Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanDompet(l.lama, isi) }
            }
        }
        is Lembar.Sesuaikan -> {
            var isi by remember { mutableStateOf("") }
            Kepala(vm, "Uang asli di ${l.dompet.nama}")
            Penjelasan("Di aplikasi tercatat ${rp(b.saldo[l.dompet.id] ?: 0)}. Isi jumlah yang benar. Selisihnya dicatat sebagai penyesuaian, bukan pengeluaran.")
            val simpan = { isi.toLongOrNull()?.let { vm.sesuaikan(l.dompet, it * 100) }; Unit }
            KotakUang(isi, "Jumlah uang sekarang", simpan) { isi = it }
            Tombol("Sesuaikan", tombol, aktif = isi.isNotEmpty(), klik = simpan)
        }
        is Lembar.Penyesuaian -> {
            Kepala(vm, l.catatan.nama)
            Penjelasan("${l.catatan.tgl.teks(vm.hariIni)}, ${b.namaDompet(l.catatan.dompet)}")
            T(plus(l.catatan.sen), angka(27.sp, 700), Modifier.padding(top = 10.dp))
            Tombol("Hapus penyesuaian", tombol, false, latar = W.Dasar) { vm.hapus(l.catatan.id) }
        }
        Lembar.AkhiriLibur -> {
            var isi by remember { mutableStateOf("") }
            val d = b.dompet.first()
            Kepala(vm, "Selesai libur?")
            Penjelasan("Berapa uangmu di ${d.nama} sekarang? Pengeluaran selama libur tidak perlu diisi satu-satu.")
            val simpan = { isi.toLongOrNull()?.let { vm.akhiriLibur(it * 100) }; Unit }
            KotakUang(isi, "Jumlah uang sekarang", simpan) { isi = it }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol("Lewati", utama = false, latar = W.Dasar) { vm.akhiriLibur(null) }
                Tombol("Mulai mencatat", Modifier.weight(1f), aktif = isi.isNotEmpty(), klik = simpan)
            }
        }
    }
}
