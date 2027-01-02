package id.receh.app.ui

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun gayaTanggal() = if (W.tema.cerah) R.style.Receh_Tanggal_Terang else R.style.Receh_Tanggal

fun pilihTanggal(ctx: Context, awal: LocalDate, maks: LocalDate, min: LocalDate? = null, hasil: (LocalDate) -> Unit) {
    fun LocalDate.ms() = atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    DatePickerDialog(Bahasa.konteks(ctx, gayaTanggal()), gayaTanggal(), { _, y, m, d -> hasil(LocalDate.of(y, m + 1, d)) }, awal.year, awal.monthValue - 1, awal.dayOfMonth).apply {
        datePicker.maxDate = maks.ms()
        if (min != null) datePicker.minDate = min.ms()
        datePicker.firstDayOfWeek = java.util.Calendar.MONDAY
    }.show()
}

/** Pilihan kecil yang bisa berjajar. */
@Composable
fun Cip(s: String, aktif: Boolean, m: Modifier = Modifier, ikon: String? = null, klik: () -> Unit) = Row(
    m.heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(if (aktif) W.Terang else W.Dasar).clickable(role = Role.Button, onClick = klik)
        .semantics { selected = aktif }.padding(horizontal = 14.dp),
    Arrangement.spacedBy(7.dp), Alignment.CenterVertically,
) {
    if (ikon != null) GambarKategori(ikon, 22.dp)
    T(s, teks(15.sp, 500, if (aktif) W.DiTerang else W.Tinta), baris = 2)
}

@Composable
fun gambarFoto(vm: Vm, id: Long?, baru: ByteArray?): ImageBitmap? {
    val hasil by produceState<ImageBitmap?>(null, id, baru) {
        value = withContext(Dispatchers.Default) { (baru ?: id?.let { vm.foto(it) })?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap() }
    }
    return hasil
}

/** Foto di form: ketuk untuk melihat, cubit untuk memperbesar. */
@Composable
fun ColumnScope.IsiFoto(vm: Vm) {
    val f = vm.isian
    if (f?.adaFoto != true) {
        Tombol(tr("Ambil dengan kamera", "Take a photo"), Modifier.padding(top = 10.dp).fillMaxWidth(), ikon = R.drawable.ic_camera, klik = { vm.ambilDari(true) })
        Tombol(tr("Pilih dari galeri", "Choose from gallery"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, ikon = R.drawable.ic_image, latar = W.Dasar, klik = { vm.ambilDari(false) })
        return
    }
    var besar by remember { mutableFloatStateOf(1f) }
    var geser by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().weight(1f, false).height(460.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black).pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                besar = (besar * zoom).coerceIn(1f, 6f)
                val x = size.width * (besar - 1) / 2
                val y = size.height * (besar - 1) / 2
                geser = Offset((geser.x + pan.x).coerceIn(-x, x), (geser.y + pan.y).coerceIn(-y, y))
            }
        },
        Alignment.Center,
    ) {
        gambarFoto(vm, f.foto, f.fotoBaru)?.let {
            Image(it, tr("Foto catatan", "Entry photo"), Modifier.fillMaxSize().graphicsLayer { scaleX = besar; scaleY = besar; translationX = geser.x; translationY = geser.y }, contentScale = ContentScale.Fit)
        }
    }
    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusFoto() }
        Tombol("", utama = false, ikon = R.drawable.ic_image, latar = W.Dasar, keterangan = tr("Ganti dari galeri", "Replace from gallery"), klik = { vm.ambilDari(false) })
        Tombol(tr("Foto ulang", "Retake"), Modifier.weight(1f), ikon = R.drawable.ic_camera, klik = { vm.ambilDari(true) })
    }
}

@Composable
fun IsiPola(vm: Vm) {
    val kini = vm.isian?.pola
    T(tr("Tercatat sendiri di tanggalnya. Kalau baru mulai nanti, pilih polanya dulu lalu ganti tanggalnya.", "Added automatically on the date. To start later, pick a pattern first, then change the date."), teks(warna = W.Redup))
    Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(7.dp)) {
        Cip(tr("Tidak berulang", "Doesn't repeat"), kini == null, Modifier.fillMaxWidth()) { vm.pilihPola(null) }
        Pola.entries.chunked(2).forEach { baris ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                baris.forEach { p -> Cip(p.teks, p == kini, Modifier.weight(1f)) { vm.pilihPola(p) } }
                if (baris.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun IsiDaftarUlang(vm: Vm, b: Buku) {
    val ctx = LocalContext.current
    var boleh by remember { mutableStateOf(Pengingat.bolehNotifikasi(ctx)) }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { boleh = Pengingat.bolehNotifikasi(ctx) }
    if (b.ulang.isEmpty()) return Kosong(tr("Belum ada. Saat mencatat, tekan ikon berulang di baris Tanggal.", "None yet. When adding an entry, tap the repeat icon in the Date row."), Modifier.padding(top = 8.dp))
    b.ulang.forEach { u ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.AturUlang(u) },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            if (u.isi.jenis == Jenis.Transfer) Ik(R.drawable.ic_arrows_left_right, ukuran = 28.dp) else GambarKategori(b.kategori(u.isi.kategori)?.ikon.orEmpty(), 30.dp)
            Column(Modifier.weight(1f)) {
                T(b.judul(u.isi), teks(15.sp, 600), baris = 1)
                T(tr("${u.pola.teks}, berikutnya ${u.berikut.teks(vm.hariIni)}", "${u.pola.teks}, next ${u.berikut.teks(vm.hariIni)}"), teks(13.sp, warna = W.Redup), baris = 2)
            }
            T(if (u.isi.jenis == Jenis.Masuk) plus(u.isi.sen) else androidx.compose.ui.text.AnnotatedString(rp(u.isi.sen)), angka(warna = if (u.isi.jenis == Jenis.Masuk) W.Masuk else W.Tinta), baris = 1)
        }
    }
    if (!boleh) {
        T(tr("Tetap tercatat otomatis, cuma tanpa pemberitahuan karena notifikasi Receh mati.", "Still added automatically, just without a notification because Receh's are off."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 14.dp))
        if (Build.VERSION.SDK_INT >= 33) Tombol(tr("Nyalakan notifikasi", "Turn on notifications"), Modifier.padding(top = 8.dp).fillMaxWidth(), false, latar = W.Dasar) { izin.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
}

/** Pilih dompet, tag, atau kategori, lalu lihat di bulan ini atau di semua bulan. Layar di belakangnya langsung ikut berubah. */
@Composable
fun IsiFilter(vm: Vm, b: Buku) {
    val s = vm.saring
    val kena = remember(b, s) { b.catatan.filter { it.jenis != Jenis.Sesuai && s.cocok(it) } }
    val sebulan = kena.count { YearMonth.from(it.tgl) == vm.bulan }
    val terpakai = remember(b) { b.catatan.mapTo(HashSet()) { it.kategori } }
    T(tr("Boleh pilih lebih dari satu.", "You can choose more than one."), teks(warna = W.Redup))
    Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
        Kelompok(tr("Dompet", "Wallet")) { b.dompet.forEach { d -> Cip(d.nama, d.id in s.dompet) { vm.saring = s.copy(dompet = s.dompet.balik(d.id)) } } }
        if (b.tag.isNotEmpty()) Kelompok("Tag") { b.semuaTag().filter { it in b.tag }.forEach { t -> Cip("#$t", t in s.tag) { vm.saring = s.copy(tag = s.tag.balik(t)) } } }
        listOf(Jenis.Keluar to tr("Kategori pengeluaran", "Expense categories"), Jenis.Masuk to tr("Kategori pemasukan", "Income categories")).forEach { (jenis, judul) ->
            Kelompok(judul) {
                // yang disembunyikan tetap muncul kalau pernah dipakai
                b.kategori.filter { it.jenis == jenis && (!it.arsip || it.id in terpakai) }.forEach { k ->
                    Cip(k.nama, k.id in s.kategori, ikon = k.ikon) { vm.saring = s.copy(kategori = s.kategori.balik(k.id)) }
                }
            }
        }
    }
    if (!s.aktif) return T(tr("Pilih salah satu untuk mulai.", "Choose one to start."), teks(warna = W.Redup), Modifier.padding(top = 14.dp))
    T(ringkas(kena), teks(warna = W.Redup), Modifier.padding(top = 14.dp))
    Tombol(tr("Lihat di semua bulan", "See across all months"), Modifier.padding(top = 10.dp).fillMaxWidth()) { vm.saring = Saring(); vm.lembar = Lembar.Cari(Cari(dompet = s.dompet, kategori = s.kategori, tag = s.tag)) }
    Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        Tombol(tr("Hapus filter", "Clear filter"), utama = false, latar = W.Dasar) { vm.saring = Saring() }
        Tombol(tr("${vm.bulan.bln()} saja ($sebulan)", "Only ${vm.bulan.bln()} ($sebulan)"), Modifier.weight(1f), false, latar = W.Dasar) { vm.lembar = null }
    }
}

@Composable
private fun Kelompok(judul: String, isi: @Composable () -> Unit) {
    T(judul, teks(15.sp, 600), Modifier.padding(top = 16.dp, bottom = 9.dp))
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { isi() }
}

/** "12 catatan, keluar 50.000, masuk 20.000" */
private fun ringkas(c: List<Catatan>) = listOfNotNull(
    catatan(c.size), c.jumlah(Jenis.Keluar).takeIf { it > 0 }?.let { tr("keluar ${rp(it)}", "spent ${rp(it)}") }, c.jumlah(Jenis.Masuk).takeIf { it > 0 }?.let { tr("masuk ${rp(it)}", "income ${rp(it)}") },
).joinToString(", ")

private fun <A> Set<A>.balik(id: A) = if (id in this) this - id else this + id

/** Penanda di atas daftar selama filter menyala. */
@Composable
fun TandaFilter(vm: Vm, b: Buku) {
    val s = vm.saring
    if (!s.aktif) return
    val nama = s.kategori.mapNotNull { b.kategori(it)?.nama } + b.dompet.filter { it.id in s.dompet }.map { it.nama } + s.tag.map { "#$it" }
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.Naik).clickable(role = Role.Button) { vm.lembar = Lembar.Filter }.padding(start = 16.dp, end = 4.dp),
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Ik(R.drawable.ic_funnel_fill, ukuran = 18.dp)
        T(nama.joinToString(", "), teks(15.sp, 500), Modifier.weight(1f), 1)
        TombolIkon(R.drawable.ic_x, tr("Hapus filter", "Clear filter")) { vm.saring = Saring() }
    }
}

@Composable
fun ColumnScope.IsiCari(vm: Vm, b: Buku, awal: Cari) {
    val ctx = LocalContext.current
    val fokus = LocalFocusManager.current
    var c by remember { mutableStateOf(awal) }
    var buka by remember { mutableIntStateOf(-1) }
    val temuan by produceState<List<Catatan>?>(null, b, c) { value = withContext(Dispatchers.Default) { c.hasil(b) } }
    val hasil = temuan.orEmpty()
    val kini = vm.hariIni
    val bln = YearMonth.from(kini)
    val periode = listOf(
        tr("Bulan ini", "This month") to (bln.atDay(1) to bln.atEndOfMonth()), tr("Bulan lalu", "Last month") to bln.minusMonths(1).let { it.atDay(1) to it.atEndOfMonth() },
        tr("Tahun ini", "This year") to (LocalDate.of(kini.year, 1, 1) to LocalDate.of(kini.year, 12, 31)),
    )
    Kotak(c.q, tr("Catatan, keterangan, kategori, atau tag", "Note, details, category or tag"), awal.kosong) { c = c.copy(q = it.take(60)) }
    Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp)) {
        val waktu = periode.firstOrNull { it.second == c.dari to c.sampai }?.first
            ?: if (c.dari == null && c.sampai == null) tr("Periode", "Period") else tr("${c.dari?.teks(kini) ?: "Awal"} sampai ${c.sampai?.teks(kini) ?: "hari ini"}", "${c.dari?.teks(kini) ?: "Start"} to ${c.sampai?.teks(kini) ?: "today"}")
        val harga = if (c.min == null && c.maks == null) tr("Jumlah", "Amount") else if (c.maks == null) tr("Dari ${rpAsli(c.min!!)}", "From ${rpAsli(c.min!!)}") else if (c.min == null) tr("Sampai ${rpAsli(c.maks!!)}", "Up to ${rpAsli(c.maks!!)}") else tr("${rpAsli(c.min!!)} sampai ${rpAsli(c.maks!!)}", "${rpAsli(c.min!!)} to ${rpAsli(c.maks!!)}")
        listOf(
            waktu to (c.dari != null || c.sampai != null), b.dompet.filter { it.id in c.dompet }.joinToString(", ") { it.nama }.ifEmpty { tr("Dompet", "Wallet") } to c.dompet.isNotEmpty(),
            b.kategori.filter { it.id in c.kategori }.joinToString(", ") { it.nama }.ifEmpty { tr("Kategori", "Category") } to c.kategori.isNotEmpty(), harga to (c.min != null || c.maks != null),
        ).plus(if (b.tag.isEmpty() && c.tag.isEmpty()) emptyList() else listOf(c.tag.joinToString { "#$it" }.ifEmpty { "Tag" } to c.tag.isNotEmpty())).forEachIndexed { i, (s, ya) -> Cip(s, ya, if (buka == i) Modifier.border(1.5.dp, W.Redup, RoundedCornerShape(14.dp)) else Modifier) { fokus.clearFocus(); buka = if (buka == i) -1 else i } }
    }
    if (buka >= 0) FlowRow(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(max = 170.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        when (buka) {
            0 -> {
                periode.forEach { (s, r) -> val ya = r == c.dari to c.sampai; Cip(s, ya) { c = if (ya) c.copy(dari = null, sampai = null) else c.copy(dari = r.first, sampai = r.second) } }
                Cip(tr("Dari tanggal", "From date"), false) { pilihTanggal(ctx, c.dari ?: kini, minOf(c.sampai ?: kini, kini)) { c = c.copy(dari = it) } }
                Cip(tr("Sampai tanggal", "To date"), false) { pilihTanggal(ctx, minOf(c.sampai ?: kini, kini), kini, c.dari) { c = c.copy(sampai = it) } }
                if (c.dari != null || c.sampai != null) Cip(tr("Semua waktu", "All time"), false) { c = c.copy(dari = null, sampai = null) }
            }
            1 -> b.dompet.forEach { d -> Cip(d.nama, d.id in c.dompet) { c = c.copy(dompet = c.dompet.balik(d.id)) } }
            2 -> b.kategori.forEach { k -> Cip(k.nama, k.id in c.kategori, ikon = k.ikon) { c = c.copy(kategori = c.kategori.balik(k.id)) } }
            4 -> b.semuaTag().filter { it in b.tag }.forEach { t -> Cip("#$t", t in c.tag) { c = c.copy(tag = c.tag.balik(t)) } }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                fun teks(n: Long?) = n?.let { "${it / 100}" }.orEmpty()
                Box(Modifier.weight(1f)) { KotakUang(teks(c.min), tr("Paling kecil", "Smallest"), {}, false) { c = c.copy(min = it.toLongOrNull()?.times(100)) } }
                Box(Modifier.weight(1f)) { KotakUang(teks(c.maks), tr("Paling besar", "Largest"), {}, false) { c = c.copy(maks = it.toLongOrNull()?.times(100)) } }
            }
        }
    }
    T(
        when {
            c.kosong -> tr("Ketik atau pilih filter untuk mencari di semua bulan.", "Type or pick a filter to search all months.")
            temuan == null -> ""
            hasil.isEmpty() -> if (c.q.isBlank()) tr("Tidak ada yang cocok dengan filter ini.", "Nothing matches these filters.")
                else if (c.copy(q = "").kosong) tr("Tidak ditemukan. Coba kata yang lebih pendek.", "Nothing found. Try a shorter word.")
                else tr("Tidak ditemukan. Coba kata lain, atau hapus filternya.", "Nothing found. Try another word, or clear the filters.")
            else -> ringkas(hasil)
        },
        teks(warna = W.Redup), Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
    if (temuan?.isEmpty() == true && !c.copy(q = "").kosong) Tombol(tr("Hapus filter", "Clear filters"), Modifier.padding(top = 6.dp), false, latar = W.Dasar) { c = Cari(q = c.q); buka = -1 }
    LazyColumn(Modifier.weight(1f, false).height(320.dp)) { items(hasil, key = { it.id }) { x -> Baris(b, x, x.tgl.teks(kini)) { vm.buka(x) } } }
}
