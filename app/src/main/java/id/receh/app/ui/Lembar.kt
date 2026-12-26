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
fun Kotak(isi: String, label: String, langsung: Boolean = true, sebaris: Boolean = true, selesai: () -> Unit = {}, ubah: (String) -> Unit) = BasicTextField(
    isi, ubah,
    Modifier.padding(top = 12.dp).fillMaxWidth().background(W.Dasar, RoundedCornerShape(14.dp)).langsungKetik(langsung).padding(16.dp).semantics { contentDescription = label },
    textStyle = teks(17.sp), singleLine = sebaris, cursorBrush = SolidColor(W.Terang),
    keyboardOptions = KeyboardOptions(androidx.compose.ui.text.input.KeyboardCapitalization.Sentences, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
    keyboardActions = KeyboardActions(onDone = { selesai() }),
    decorationBox = { dalam -> Box { if (isi.isEmpty()) T(label, teks(17.sp, warna = W.Redup), baris = 1); dalam() } },
)

/** Kolom uang: yang disimpan hanya angkanya, titiknya cuma tampilan. */
@Composable
fun KotakUang(isi: String, label: String, selesai: () -> Unit, langsung: Boolean = true, ubah: (String) -> Unit) = BasicTextField(
    isi, { t -> ubah(t.filter { it in '0'..'9' }.trimStart('0').take(9).ifEmpty { if (t.any { it == '0' }) "0" else "" }) },
    Modifier.padding(top = 14.dp).fillMaxWidth().background(W.Dasar, RoundedCornerShape(14.dp)).langsungKetik(langsung).padding(16.dp).semantics { contentDescription = label },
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
            Kepala(vm, "Cari")
            IsiCari(vm, b)
        }
        Lembar.Filter -> { Kepala(vm, "Filter"); IsiFilter(vm, b) }
        Lembar.PilihPola -> { Kepala(vm, "Berulang"); IsiPola(vm) }
        Lembar.DaftarUlang -> { Kepala(vm, "Catatan berulang"); IsiDaftarUlang(vm, b) }
        is Lembar.PilihFoto -> { Kepala(vm, "Foto"); IsiFoto(vm, l) }
        is Lembar.AturUlang -> {
            val u = l.aturan
            var isi by remember { mutableStateOf("${u.isi.sen / 100}") }
            Kepala(vm, b.judul(u.isi))
            Penjelasan("${u.pola.teks}, berikutnya ${u.berikut.teks(vm.hariIni)}. Mengubah jumlah tidak mengubah yang sudah tercatat.")
            val simpan = { isi.toLongOrNull()?.takeIf { it > 0 }?.let { vm.ubahAturan(u, it * 100) }; Unit }
            KotakUang(isi, "Jumlah", simpan, false) { isi = it }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol("Hentikan", utama = false, latar = W.Dasar) { vm.hentikan(u) }
                Tombol("Simpan", Modifier.weight(1f), aktif = (isi.toLongOrNull() ?: 0) > 0, klik = simpan)
            }
        }
        is Lembar.IsiTempel -> {
            var isi by remember { mutableStateOf(l.lama?.teks.orEmpty()) }
            Kepala(vm, "Catatan tempel")
            Kotak(isi, "Misalnya bayar kos tanggal 5", sebaris = false) { isi = it.take(1000) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null) Tombol("Hapus", utama = false, latar = W.Dasar) { vm.hapusTempel(l.lama) }
                Tombol("Simpan", Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanTempel(l.lama, isi) }
            }
        }
        is Lembar.IsiDompet -> {
            var isi by remember { mutableStateOf(l.lama?.nama.orEmpty()) }
            Kepala(vm, if (l.lama == null) "Dompet baru" else "Ubah dompet")
            Kotak(isi, "Misalnya GoPay", l.lama == null, selesai = { vm.simpanDompet(l.lama, isi) }) { isi = it.take(20) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                // dompet yang sudah punya catatan tidak bisa dihapus supaya riwayatnya utuh
                if (l.lama != null && b.dompet.any { it.id != l.lama.id && !it.arsip } && (b.catatan + b.ulang.map { it.isi }).none { it.dompet == l.lama.id || it.ke == l.lama.id }) Tombol("Hapus", utama = false, latar = W.Dasar) { vm.hapusDompet(l.lama) }
                Tombol("Simpan", Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanDompet(l.lama, isi) }
            }
            if (l.lama != null) {
                val d = l.lama
                val saldo = b.saldo[d.id] ?: 0
                val alasan = when {
                    b.dompet.none { it.id != d.id && !it.arsip } -> "Ini satu-satunya dompet, jadi tidak bisa disembunyikan atau digabung."
                    saldo != 0L -> "Belum bisa disembunyikan karena masih berisi ${rp(saldo)}. Pindahkan dulu lewat Transfer, atau tekan Sesuaikan."
                    b.ulang.any { it.isi.dompet == d.id || it.isi.ke == d.id } -> "Belum bisa disembunyikan karena masih dipakai catatan berulang."
                    else -> null
                }
                Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
                    Tombol("Sembunyikan", Modifier.weight(1f), false, alasan == null, latar = W.Dasar) { vm.sembunyikanDompet(d, true) }
                    Tombol("Gabungkan", Modifier.weight(1f), false, b.dompetAktif.any { it.id != d.id }, latar = W.Dasar) { vm.lembar = Lembar.GabungDompet(d) }
                }
                T(alasan ?: "Yang disembunyikan tidak muncul di pilihan, riwayatnya tetap ada.", teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
            }
        }
        is Lembar.GabungDompet -> {
            val d = l.dari
            var ke by remember(d) { mutableStateOf(b.dompetAktif.filter { it.id != d.id }.singleOrNull()) }
            Kepala(vm, "Gabungkan ${d.nama}")
            Penjelasan("Pilih dompet yang menerima semua catatan ${d.nama}.")
            FlowRow(Modifier.padding(top = 12.dp).fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
                b.dompetAktif.filter { it.id != d.id }.forEach { x -> Cip(x.nama, x == ke) { ke = x } }
            }
            ke?.let { x ->
                val punya = b.catatan.filter { it.dompet == d.id || it.ke == d.id }
                val antara = punya.count { it.jenis == Jenis.Transfer && (it.dompet == x.id || it.ke == x.id) }
                val a = b.saldo[x.id] ?: 0
                T("Saldo ${x.nama} dari ${rp(a)} menjadi ${rp(a + (b.saldo[d.id] ?: 0))}", teks(15.sp, 600), Modifier.padding(top = 16.dp))
                T(
                    "${ribu(punya.size - antara)} catatan dipindahkan" + (if (antara > 0) ", dan ${ribu(antara)} transfer di antara keduanya dihapus karena uangnya tidak ke mana-mana" else "") + ". Setelah itu ${d.nama} hilang dari daftar. Hanya bisa diurungkan sesaat setelahnya.",
                    teks(warna = W.Redup), Modifier.padding(top = 4.dp),
                )
            }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol("Batal", utama = false, latar = W.Dasar) { vm.lembar = Lembar.IsiDompet(d) }
                Tombol("Gabungkan", Modifier.weight(1f), aktif = ke != null) { ke?.let { vm.gabungkanDompet(d, it) } }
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
        is Lembar.AturKategori -> {
            Kepala(vm, "Atur kategori")
            Pilihan(listOf("Pengeluaran" to (l.jenis == Jenis.Keluar), "Pemasukan" to (l.jenis == Jenis.Masuk)), Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                vm.lembar = Lembar.AturKategori(if (it == 0) Jenis.Keluar else Jenis.Masuk)
            }
            val (sembunyi, tampil) = b.kategori.filter { it.jenis == l.jenis }.partition { it.arsip }
            tampil.forEachIndexed { i, k ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = "Ubah", role = Role.Button) { vm.lembar = Lembar.IsiKategori(l.jenis, k) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    GambarKategori(k.ikon, 30.dp)
                    T(k.nama, teks(16.sp, 500), Modifier.weight(1f), 1)
                    Row {
                        TombolIkon(R.drawable.ic_arrow_up, "Naikkan ${k.nama}", aktif = i > 0) { vm.geserKategori(k, -1) }
                        TombolIkon(R.drawable.ic_arrow_down, "Turunkan ${k.nama}", aktif = i < tampil.lastIndex) { vm.geserKategori(k, 1) }
                    }
                }
            }
            TombolPutus("Tambah kategori") { vm.lembar = Lembar.IsiKategori(l.jenis, null) }
            if (sembunyi.isNotEmpty()) {
                T("Disembunyikan", teks(15.sp, 600), Modifier.padding(top = 20.dp))
                Penjelasan("Tekan untuk memunculkannya lagi. Riwayatnya tetap ada.")
                sembunyi.forEach { k ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { vm.tampilkanKategori(k) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        GambarKategori(k.ikon, 26.dp); T(k.nama, teks(warna = W.Redup), baris = 1)
                    }
                }
            }
        }
        is Lembar.IsiKategori -> {
            var nama by remember { mutableStateOf(l.lama?.nama.orEmpty()) }
            var ikon by remember { mutableStateOf(l.lama?.ikon ?: "lain") }
            Kepala(vm, if (l.lama == null) "Kategori baru" else "Ubah kategori")
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                GambarKategori(ikon, 48.dp)
                Box(Modifier.weight(1f)) { Kotak(nama, "Nama kategori", l.lama == null, selesai = { vm.simpanKategori(l.jenis, l.lama, nama, ikon) }) { nama = it.take(24) } }
            }
            Column(Modifier.padding(top = 14.dp).heightIn(max = 270.dp).clip(RoundedCornerShape(12.dp)).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                IKON.keys.chunked(6).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        baris.forEach { i ->
                            Box(
                                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp)).background(W.Dasar).then(if (i == ikon) Modifier.border(2.dp, W.Terang, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable(onClickLabel = "Pilih ikon", role = Role.RadioButton) { ikon = i }.semantics { contentDescription = "Ikon $i" },
                                Alignment.Center,
                            ) { GambarKategori(i, 30.dp) }
                        }
                        repeat(6 - baris.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null && b.kategori.count { it.jenis == l.jenis && !it.arsip } > 1) Tombol(if (b.catatan.any { it.kategori == l.lama.id }) "Sembunyikan" else "Hapus", utama = false, latar = W.Dasar) { vm.hapusKategori(l.lama) }
                Tombol("Simpan", Modifier.weight(1f), aktif = nama.isNotBlank()) { vm.simpanKategori(l.jenis, l.lama, nama, ikon) }
            }
        }
        Lembar.MulaiImpor -> {
            val pilih = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { it?.let(vm::impor) }
            Kepala(vm, "Pindah dari Money Manager")
            Penjelasan("1. Di Money Manager, buka More, lalu Backup, dan simpan cadangannya ke HP.\n2. Pilih file .sqlite itu di sini. File Excel tidak bisa dipakai.")
            T("Semua masuk ke ${b.akun.nama}. Kalau diulang, yang sudah pernah masuk dilewati. Data di Money Manager tidak berubah.", teks(), Modifier.padding(top = 10.dp))
            Tombol("Pilih file", tombol) { pilih.launch(arrayOf("*/*")) }
        }
        is Lembar.SelesaiImpor -> {
            val h = l.hasil
            Kepala(vm, if (h.baru == 0) "Tidak ada yang baru" else "Selesai dipindah")
            Penjelasan("Cocokkan angka ini dengan Money Manager.")
            (listOf("Catatan masuk ke ${h.akun}" to ribu(h.baru), "Total pemasukan" to rp(h.masuk), "Total pengeluaran" to rp(h.keluar)) +
                listOf("Sudah ada, dilewati" to h.sudahAda, "Sudah dihapus di sana, dilewati" to h.terhapus, "Jenis tidak dikenal, dilewati" to h.takDikenal).filter { it.second > 0 }.map { it.first to ribu(it.second) } +
                h.saldo.map { "Saldo ${it.first.nama}" to rp(it.second) }).forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).garisBawah(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { T(k, m = Modifier.weight(1f)); T(v, angka(), baris = 1) }
            }
            T("Kalau saldonya tidak sama dengan uang aslimu, isi yang benar sekarang.", teks(warna = W.Redup), Modifier.padding(top = 12.dp))
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol("Nanti", utama = false, latar = W.Dasar) { vm.lembar = null }
                Tombol("Isi uang di ${h.saldo.first().first.nama}", Modifier.weight(1f)) { vm.lembar = Lembar.Sesuaikan(h.saldo.first().first) }
            }
        }
        is Lembar.Pulihkan -> {
            Kepala(vm, "Pulihkan cadangan ini?")
            Penjelasan("Isinya ${ribu(l.isi.catatan)} catatan dari ${l.isi.akun}" + (l.isi.terakhir?.let { ", terakhir ${LocalDate.parse(it).teks(vm.hariIni).replaceFirstChar(Char::lowercase)}" } ?: "") + ".")
            T("Semua isi Receh sekarang, ${ribu(vm.akun.sumOf { it.second })} catatan, akan diganti.", teks(tebal = 500, warna = W.Minus), Modifier.padding(top = 10.dp))
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol("Batal", utama = false, latar = W.Dasar) { vm.lembar = null }
                Tombol("Ganti dan pulihkan", Modifier.weight(1f)) { vm.pulihkan(l.isi) }
            }
        }
        Lembar.AkhiriLibur -> {
            var isi by remember { mutableStateOf("") }
            val d = b.dompetAktif.first()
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
