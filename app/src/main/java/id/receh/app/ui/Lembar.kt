package id.receh.app.ui

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    T(s, teks(19.sp, 600), Modifier.weight(1f)); TombolIkon(R.drawable.ic_x, tr("Tutup", "Close"), Modifier.offset(x = 12.dp)) { vm.lembar = null }
}

@Composable
private fun Penjelasan(s: String) = T(s, teks(warna = W.Redup))

/** Seberapa sering dan berapa biasanya, tanpa harus mencari sendiri. */
@Composable
private fun IsiSerupa(vm: Vm, b: Buku, l: Lembar.Serupa) {
    val isi = remember(b, l) { b.serupa(l.nama, l.jenis) }
    if (isi.isEmpty()) return Penjelasan(tr("Belum ada catatan.", "No entries yet."))
    val bulanIni = isi.filter { YearMonth.from(it.tgl) == YearMonth.from(vm.hariIni) }
    val semua = isi.sumOf { it.sen }
    fun kali(n: Int) = tr("${ribu(n)} kali", "${ribu(n)}x")
    listOf(
        tr("Bulan ini", "This month") to if (bulanIni.isEmpty()) tr("Belum ada", "None yet") else "${kali(bulanIni.size)}, ${rp(bulanIni.sumOf { it.sen })}",
        tr("Sejak awal", "All time") to "${kali(isi.size)}, ${rp(semua)}",
        tr("Rata-rata sekali", "Average each time") to rp(semua / isi.size / 100 * 100),
    ).forEach { (k, v) -> Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).garisBawah(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { T(k, m = Modifier.weight(1f)); T(v, angka(), baris = 1) } }
    T(tr("Terakhir dicatat", "Most recent"), teks(15.sp, 600), Modifier.padding(top = 20.dp))
    isi.take(5).forEach {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).garisBawah(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { T(it.tgl.teks(vm.hariIni), m = Modifier.weight(1f), baris = 1); T(rp(it.sen), angka(15.sp, 500), baris = 1) }
    }
}

@Composable
fun IsiLembar(vm: Vm, b: Buku, l: Lembar) = Column(Modifier.fillMaxWidth()) {
    val tombol = Modifier.padding(top = 14.dp).fillMaxWidth()
    when (l) {
        is Lembar.Hari -> {
            val isi = remember(b, l.tgl, vm.saring) { b.bulan(YearMonth.from(l.tgl)).filter { it.tgl == l.tgl && it.jenis != Jenis.Sesuai && (!vm.saring.aktif || vm.saring.cocok(it)) } }
            Kepala(vm, l.tgl.teks(vm.hariIni))
            Penjelasan(tr("Keluar ${rp(isi.jumlah(Jenis.Keluar))}", "Spent ${rp(isi.jumlah(Jenis.Keluar))}") + if (vm.saring.aktif) tr(", sesuai filter", ", filtered") else "")
            Spacer(Modifier.height(14.dp))
            if (isi.isEmpty()) Kosong(if (b.sedangLibur(l.tgl, vm.hariIni)) tr("Hari libur, tidak dicatat", "Holiday, not recorded") else tr("Tidak ada catatan", "No entries")) else Tumpukan(b, isi, vm::buka)
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                TombolIkon(R.drawable.ic_caret_left, tr("Hari sebelumnya", "Previous day")) { vm.lembar = Lembar.Hari(l.tgl.minusDays(1)) }
                TombolIkon(R.drawable.ic_caret_right, tr("Hari berikutnya", "Next day"), aktif = l.tgl < vm.hariIni) { vm.lembar = Lembar.Hari(l.tgl.plusDays(1)) }
                Tombol(tr("Catat di tanggal ini", "Add on this date"), Modifier.weight(1f)) { vm.baru(l.tgl) }
            }
        }
        is Lembar.HariKosong -> { Kepala(vm, l.isi.judul(vm.hariIni)); IsiHariKosong(vm, b, l.isi) }
        Lembar.GantiAkun -> { Kepala(vm, tr("Ganti akun", "Switch account")); DaftarAkun(vm, b, W.Dasar) }
        is Lembar.AturAkun -> {
            val a = l.akun
            var nama by remember(a.id) { mutableStateOf(a.nama) }
            Kepala(vm, tr("Atur ${a.nama}", "Edit ${a.nama}"))
            Kotak(nama, tr("Nama akun", "Account name"), false, selesai = { vm.namaiAkun(a, nama) }) { nama = it.take(20) }
            Tombol(tr("Simpan nama", "Save name"), tombol, aktif = nama.isNotBlank()) { vm.namaiAkun(a, nama) }
            Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Kosongkan", "Clear data"), Modifier.weight(1f), false, latar = W.Dasar) { vm.lembar = Lembar.HapusAkun(a, true) }
                if (vm.akun.size > 1) Tombol(tr("Hapus akun", "Delete account"), Modifier.weight(1f), false, latar = W.Dasar) { vm.lembar = Lembar.HapusAkun(a, false) }
            }
            T(tr("Kosongkan menghapus semua isinya, akunnya tetap ada.", "Clearing removes everything in it but keeps the account."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
        }
        is Lembar.HapusAkun -> {
            val nama = l.akun.nama
            val n = catatan(vm.akun.firstOrNull { it.first.id == l.akun.id }?.second ?: 0)
            Kepala(vm, if (l.kosongkan) tr("Kosongkan $nama?", "Clear $nama?") else tr("Hapus $nama?", "Delete $nama?"))
            T(
                if (l.kosongkan) tr("$n di akun ini, berikut saldo, talangan, titipan, foto, catatan berulang, dan memonya, akan hilang dan tidak bisa dikembalikan.", "$n in this account, along with balances, money owed to you, photos, recurring entries and pinned notes, will be gone for good.")
                else tr("$n, berikut dompet, talangan, titipan, kategori, dan fotonya, akan hilang dan tidak bisa dikembalikan.", "$n, along with the wallets, money owed to you, categories and photos, will be gone for good."),
                teks(tebal = 500, warna = W.Minus),
            )
            Spacer(Modifier.height(6.dp))
            Penjelasan(
                (if (l.kosongkan) tr("Dompet dan kategori kembali ke awal. ", "Wallets and categories go back to the defaults. ") else "") +
                    tr("Akun lain tidak tersentuh. Kalau ragu, simpan cadangan dulu di menu Lainnya.", "Other accounts aren't touched. If in doubt, save a backup first under More."),
            )
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.kosongkan) Tombol(tr("Kosongkan", "Clear data"), utama = false, latar = W.Dasar) { vm.kosongkanAkun(l.akun) }
                else Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusAkun(l.akun) }
                Tombol(tr("Batal", "Cancel"), Modifier.weight(1f)) { vm.lembar = Lembar.AturAkun(l.akun) }
            }
        }
        is Lembar.Cari -> {
            Kepala(vm, tr("Cari", "Search"))
            IsiCari(vm, b, l.awal)
        }
        Lembar.Filter -> { Kepala(vm, "Filter"); IsiFilter(vm, b) }
        Lembar.PilihPola -> { Kepala(vm, tr("Berulang", "Repeat")); IsiPola(vm) }
        Lembar.DaftarUlang -> { Kepala(vm, tr("Catatan berulang", "Recurring entries")); IsiDaftarUlang(vm, b) }
        Lembar.PilihFoto -> { Kepala(vm, tr("Foto", "Photo")); IsiFoto(vm) }
        is Lembar.AturUlang -> {
            val u = l.aturan
            var isi by remember { mutableStateOf("${u.isi.sen / 100}") }
            Kepala(vm, b.judul(u.isi))
            Penjelasan(tr("${u.pola.teks}, berikutnya ${u.berikut.teks(vm.hariIni)}. Mengubah jumlah tidak mengubah yang sudah tercatat.", "${u.pola.teks}, next ${u.berikut.teks(vm.hariIni)}. Changing the amount doesn't affect past entries."))
            val simpan = { isi.toLongOrNull()?.takeIf { it > 0 }?.let { vm.ubahAturan(u, it * 100) }; Unit }
            KotakUang(isi, tr("Jumlah", "Amount"), simpan, false) { isi = it }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Hentikan", "Stop"), utama = false, latar = W.Dasar) { vm.hentikan(u) }
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), aktif = (isi.toLongOrNull() ?: 0) > 0, klik = simpan)
            }
        }
        is Lembar.IsiTempel -> {
            var isi by remember { mutableStateOf(l.lama?.teks.orEmpty()) }
            Kepala(vm, tr("Memo", "Pinned note"))
            Kotak(isi, tr("Misalnya bayar kos tanggal 5", "For example: pay rent on the 5th"), sebaris = false) { isi = it.take(1000) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null) Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusTempel(l.lama) }
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanTempel(l.lama, isi) }
            }
        }
        is Lembar.IsiDompet -> {
            var isi by remember { mutableStateOf(l.lama?.nama.orEmpty()) }
            Kepala(vm, if (l.lama == null) tr("Dompet baru", "New wallet") else tr("Ubah dompet", "Edit wallet"))
            Kotak(isi, tr("Misalnya GoPay", "For example: GoPay"), l.lama == null, selesai = { vm.simpanDompet(l.lama, isi) }) { isi = it.take(20) }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                // dompet yang sudah punya catatan tidak bisa dihapus supaya riwayatnya utuh
                if (l.lama != null && b.dompet.any { it.id != l.lama.id && !it.arsip } && (b.catatan + b.ulang.map { it.isi }).none { it.dompet == l.lama.id || it.ke == l.lama.id } && b.talangan.none { it.dompet == l.lama.id || it.lunasKe == l.lama.id } && b.titipan.none { it.dompet == l.lama.id }) Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusDompet(l.lama) }
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), aktif = isi.isNotBlank()) { vm.simpanDompet(l.lama, isi) }
            }
            if (l.lama != null) {
                val d = l.lama
                if (b.catatan.any { it.jenis != Jenis.Sesuai && (it.dompet == d.id || it.ke == d.id) }) Tombol(tr("Lihat semua catatannya", "See all its entries"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, latar = W.Dasar) { vm.lembar = Lembar.Cari(Cari(dompet = setOf(d.id))) }
                val saldo = b.saldo[d.id] ?: 0
                val alasan = when {
                    b.dompet.none { it.id != d.id && !it.arsip } -> tr("Ini satu-satunya dompet, jadi tidak bisa disembunyikan atau digabung.", "This is the only wallet, so it can't be hidden or merged.")
                    saldo != 0L -> tr("Belum bisa disembunyikan karena masih berisi ${rp(saldo)}. Pindahkan dulu lewat Transfer, atau tekan Sesuaikan.", "Can't be hidden while it holds ${rp(saldo)}. Move the money with a Transfer, or tap Adjust.")
                    b.ulang.any { it.isi.dompet == d.id || it.isi.ke == d.id } -> tr("Belum bisa disembunyikan karena masih dipakai catatan berulang.", "Can't be hidden while a recurring entry uses it.")
                    else -> null
                }
                Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
                    Tombol(tr("Sembunyikan", "Hide"), Modifier.weight(1f), false, alasan == null, latar = W.Dasar) { vm.sembunyikanDompet(d, true) }
                    Tombol(tr("Gabungkan", "Merge"), Modifier.weight(1f), false, b.dompetAktif.any { it.id != d.id }, latar = W.Dasar) { vm.lembar = Lembar.GabungDompet(d) }
                }
                T(alasan ?: tr("Yang disembunyikan tidak muncul di pilihan, riwayatnya tetap ada.", "A hidden wallet isn't offered when you add entries. Its history stays."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
            }
        }
        is Lembar.GabungDompet -> {
            val d = l.dari
            var ke by remember(d) { mutableStateOf(b.dompetAktif.filter { it.id != d.id }.singleOrNull()) }
            Kepala(vm, tr("Gabungkan ${d.nama}", "Merge ${d.nama}"))
            Penjelasan(tr("Pilih dompet yang menerima semua catatan ${d.nama}.", "Choose the wallet that takes over all ${d.nama} entries."))
            FlowRow(Modifier.padding(top = 12.dp).fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
                b.dompetAktif.filter { it.id != d.id }.forEach { x -> Cip(x.nama, x == ke) { ke = x } }
            }
            ke?.let { x ->
                val punya = b.catatan.filter { it.dompet == d.id || it.ke == d.id }
                val antara = punya.count { it.jenis == Jenis.Transfer && (it.dompet == x.id || it.ke == x.id) }
                val a = b.saldo[x.id] ?: 0
                T(tr("Saldo ${x.nama} dari ${rp(a)} menjadi ${rp(a + (b.saldo[d.id] ?: 0))}", "${x.nama} goes from ${rp(a)} to ${rp(a + (b.saldo[d.id] ?: 0))}"), teks(15.sp, 600), Modifier.padding(top = 16.dp))
                T(
                    tr("${ribu(punya.size - antara)} catatan dipindahkan", "${catatan(punya.size - antara)} moved") + (if (antara > 0) tr(", dan ${ribu(antara)} transfer di antara keduanya dihapus karena uangnya tidak ke mana-mana", ", and ${ribu(antara)} between the two deleted because that money never left") else "") + tr(". Setelah itu ${d.nama} hilang dari daftar. Hanya bisa diurungkan sesaat setelahnya.", ". ${d.nama} then leaves the list. You can only undo this right afterwards."),
                    teks(warna = W.Redup), Modifier.padding(top = 4.dp),
                )
            }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Batal", "Cancel"), utama = false, latar = W.Dasar) { vm.lembar = Lembar.IsiDompet(d) }
                Tombol(tr("Gabungkan", "Merge"), Modifier.weight(1f), aktif = ke != null) { ke?.let { vm.gabungkanDompet(d, it) } }
            }
        }
        is Lembar.Sesuaikan -> {
            var isi by remember { mutableStateOf("") }
            Kepala(vm, tr("Uang asli di ${l.dompet.nama}", "Actual money in ${l.dompet.nama}"))
            Penjelasan(tr("Di aplikasi tercatat ${rp(b.saldo[l.dompet.id] ?: 0)}. Isi jumlah yang benar. Selisihnya dicatat sebagai penyesuaian, bukan pengeluaran.", "The app says ${rp(b.saldo[l.dompet.id] ?: 0)}. Enter the correct amount. The difference is recorded as an adjustment, not as spending."))
            val simpan = { isi.toLongOrNull()?.let { vm.sesuaikan(l.dompet, it * 100) }; Unit }
            KotakUang(isi, tr("Jumlah uang sekarang", "Amount you have now"), simpan) { isi = it }
            Tombol(tr("Sesuaikan", "Adjust"), tombol, aktif = isi.isNotEmpty(), klik = simpan)
        }
        is Lembar.Penyesuaian -> {
            Kepala(vm, l.catatan.nama)
            Penjelasan("${l.catatan.tgl.teks(vm.hariIni)}, ${b.namaDompet(l.catatan.dompet)}")
            T(plus(l.catatan.sen), angka(27.sp, 700), Modifier.padding(top = 10.dp))
            Tombol(tr("Hapus penyesuaian", "Delete adjustment"), tombol, false, latar = W.Dasar) { vm.hapus(l.catatan.id) }
        }
        is Lembar.AturKategori -> {
            Kepala(vm, tr("Atur kategori", "Manage categories"))
            Pilihan(listOf(tr("Pengeluaran", "Expenses") to (l.jenis == Jenis.Keluar), tr("Pemasukan", "Income") to (l.jenis == Jenis.Masuk)), Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp)) {
                vm.lembar = Lembar.AturKategori(if (it == 0) Jenis.Keluar else Jenis.Masuk)
            }
            val (sembunyi, tampil) = b.kategori.filter { it.jenis == l.jenis }.partition { it.arsip }
            tampil.forEachIndexed { i, k ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Ubah", "Edit"), role = Role.Button) { vm.lembar = Lembar.IsiKategori(l.jenis, k) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    GambarKategori(k.ikon, 30.dp)
                    val sub = b.subDari(k.id)
                    Column(Modifier.weight(1f)) {
                        T(if (sub.isEmpty()) k.nama else "${k.nama} (${sub.size})", teks(16.sp, 500), baris = 1)
                        if (sub.isNotEmpty()) T(sub.joinToString { it.nama }, teks(13.sp, warna = W.Redup), baris = 1)
                    }
                    Row {
                        TombolIkon(R.drawable.ic_arrow_up, tr("Naikkan ${k.nama}", "Move ${k.nama} up"), aktif = i > 0) { vm.geserKategori(k, -1) }
                        TombolIkon(R.drawable.ic_arrow_down, tr("Turunkan ${k.nama}", "Move ${k.nama} down"), aktif = i < tampil.lastIndex) { vm.geserKategori(k, 1) }
                    }
                }
            }
            TombolPutus(tr("Tambah kategori", "Add category")) { vm.lembar = Lembar.IsiKategori(l.jenis, null) }
            if (sembunyi.isNotEmpty()) {
                T(tr("Disembunyikan", "Hidden"), teks(15.sp, 600), Modifier.padding(top = 20.dp))
                Penjelasan(tr("Tekan untuk memunculkannya lagi. Riwayatnya tetap ada.", "Tap to bring it back. Its history stays."))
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
            val fokus = androidx.compose.ui.platform.LocalFocusManager.current
            Kepala(vm, if (l.lama == null) tr("Kategori baru", "New category") else tr("Ubah kategori", "Edit category"))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                GambarKategori(ikon, 48.dp)
                Box(Modifier.weight(1f)) { Kotak(nama, tr("Nama kategori", "Category name"), l.lama == null, selesai = { vm.simpanKategori(l.jenis, l.lama, nama, ikon, l.dariForm) }) { nama = it.take(24) } }
            }
            l.lama?.let { k ->
                val sub = b.subDari(k.id)
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).background(W.Dasar).clickable(role = Role.Button) {
                        // nama atau ikon yang sudah diubah ikut disimpan, supaya tidak hilang
                        val ke = Lembar.AturSub(k)
                        if (nama.isBlank() || nama.trim() == k.nama && ikon == k.ikon) vm.lembar = ke else vm.simpanKategori(l.jenis, k, nama, ikon, tujuan = ke)
                    }.padding(16.dp, 8.dp),
                    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                ) {
                    T(tr("Subkategori", "Subcategories"), teks(15.sp, 500))
                    T(if (sub.isEmpty()) tr("Belum ada", "None yet") else sub.joinToString { it.nama }, teks(14.sp, warna = W.Redup).copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), Modifier.weight(1f), 1)
                    Ik(R.drawable.ic_caret_right, W.Redup, 16.dp)
                }
            }
            // yang bukan emoji diabaikan, dan emoji baru menggantikan yang lama
            Kotak(if (ikon in IKON) "" else ikon, tr("Emoji lain dari keyboard", "Another emoji from the keyboard"), false, selesai = { fokus.clearFocus() }) { ikon = if (it.isEmpty()) "lain" else emojiDari(it) ?: ikon }
            Column(Modifier.padding(top = 14.dp).heightIn(max = 270.dp).clip(RoundedCornerShape(12.dp)).verticalScroll(rememberScrollState()), Arrangement.spacedBy(6.dp)) {
                IKON.keys.chunked(6).forEach { baris ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        baris.forEach { i ->
                            Box(
                                Modifier.weight(1f).height(50.dp).clip(RoundedCornerShape(12.dp)).background(W.Dasar).then(if (i == ikon) Modifier.border(2.dp, W.Terang, RoundedCornerShape(12.dp)) else Modifier)
                                    .clickable(onClickLabel = tr("Pilih ikon", "Choose icon"), role = Role.RadioButton) { fokus.clearFocus(); ikon = i }.semantics { contentDescription = tr("Ikon $i", "Icon $i") },
                                Alignment.Center,
                            ) { GambarKategori(i, 30.dp) }
                        }
                        repeat(6 - baris.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null && b.kategori.count { it.jenis == l.jenis && !it.arsip } > 1) Tombol(if (b.catatan.any { it.kategori == l.lama.id }) tr("Sembunyikan", "Hide") else tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusKategori(l.lama) }
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), aktif = nama.isNotBlank()) { vm.simpanKategori(l.jenis, l.lama, nama, ikon, l.dariForm) }
            }
        }
        is Lembar.AturSub -> {
            val k = b.kategori(l.kategori.id) ?: l.kategori
            val sub = b.subDari(k.id)
            Kepala(vm, tr("Sub ${k.nama}", "${k.nama} subcategories"))
            if (sub.isEmpty()) Penjelasan(tr("Untuk membagi ${k.nama} jadi lebih rinci, misalnya Minuman dan Belanja dapur di Makan. Saat mencatat boleh dikosongkan.", "Splits ${k.nama} into smaller parts, like Drinks and Groceries under Food. It's optional when you add an entry."))
            sub.forEachIndexed { i, s ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Ubah", "Edit"), role = Role.Button) { vm.lembar = Lembar.IsiSub(k, s) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    T(s.nama, teks(16.sp, 500), Modifier.weight(1f), 1)
                    Row {
                        TombolIkon(R.drawable.ic_arrow_up, tr("Naikkan ${s.nama}", "Move ${s.nama} up"), aktif = i > 0) { vm.geserSub(s, -1) }
                        TombolIkon(R.drawable.ic_arrow_down, tr("Turunkan ${s.nama}", "Move ${s.nama} down"), aktif = i < sub.lastIndex) { vm.geserSub(s, 1) }
                    }
                }
            }
            TombolPutus(tr("Tambah sub", "Add subcategory")) { vm.lembar = Lembar.IsiSub(k, null) }
            Tombol(tr("Kembali ke kategori", "Back to categories"), tombol, false, latar = W.Dasar) { vm.lembar = Lembar.AturKategori(k.jenis) }
        }
        is Lembar.IsiSub -> {
            var nama by remember { mutableStateOf(l.lama?.nama.orEmpty()) }
            val simpan = { vm.simpanSub(l.kategori, l.lama, nama, l.dariForm) }
            Kepala(vm, if (l.lama == null) tr("Sub baru di ${l.kategori.nama}", "New subcategory in ${l.kategori.nama}") else tr("Ubah sub", "Edit subcategory"))
            Kotak(nama, tr("Nama sub", "Subcategory name"), l.lama == null, selesai = simpan) { nama = it.take(24) }
            if (l.lama != null) T(tr("Menghapus sub tidak menghapus catatannya. Catatannya tetap di ${l.kategori.nama}.", "Deleting it keeps the entries. They stay in ${l.kategori.nama}."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                if (l.lama != null) Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.hapusSub(l.kategori, l.lama) }
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), aktif = nama.isNotBlank(), klik = simpan)
            }
        }
        Lembar.CatatCepat -> {
            Kepala(vm, tr("Catat cepat", "Quick add"))
            IsiCepat(vm, b)
        }
        Lembar.AturWarna -> {
            val w = vm.warnaSendiri
            Kepala(vm, tr("Warna sendiri", "Custom colour"))
            Column(Modifier.padding(top = 8.dp).fillMaxWidth().background(W.Dasar, RoundedCornerShape(16.dp)).border(1.dp, W.Garis, RoundedCornerShape(16.dp)).padding(14.dp).clearAndSetSemantics { }, Arrangement.spacedBy(10.dp)) {
                T(tr("Contoh tampilan", "Preview"), teks(13.sp, warna = W.Redup))
                Row(Modifier.fillMaxWidth().background(W.Naik, RoundedCornerShape(12.dp)).padding(12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    GambarKategori("kopi", 30.dp)
                    Column(Modifier.weight(1f)) { T(tr("Kopi susu", "Iced coffee"), teks(15.sp, 600), baris = 1); T("Cash", teks(13.sp, warna = W.Redup), baris = 1) }
                    T("18.000", angka(), baris = 1)
                }
            }
            Pilihan(listOf(tr("Tetap", "Fixed") to !w.acak, tr("Acak tiap hari", "Random daily") to w.acak), Modifier.padding(top = 14.dp).fillMaxWidth()) { vm.warnai(w.copy(acak = it == 1)); vm.simpanWarna() }
            T(if (w.acak) tr("Warnanya berganti sendiri tiap ganti tanggal.", "The colour changes by itself every day.") else tr("Warna", "Colour"), teks(warna = W.Redup), Modifier.padding(top = 14.dp))
            if (!w.acak) Geseran(w.rona / 360f, tr("Warna", "Colour"), Brush.horizontalGradient((0..12).map { warnaSeterang(it * 30f, .8f, .4f) }), vm::simpanWarna) { vm.warnai(vm.warnaSendiri.copy(rona = it * 360f)) }
            T(tr("Kepekatan", "Intensity"), teks(warna = W.Redup), Modifier.padding(top = 8.dp))
            Geseran(w.pekat, tr("Kepekatan", "Intensity"), Brush.horizontalGradient(listOf(warnaSeterang(0f, 0f, .4f), warnaSeterang(w.hari(vm.hariIni).rona, 1f, .4f))), vm::simpanWarna) { vm.warnai(vm.warnaSendiri.copy(pekat = it)) }
            T(tr("Latar", "Background"), teks(warna = W.Redup), Modifier.padding(top = 8.dp))
            Box(Modifier.padding(top = 8.dp)) { Pilihan(Latar.entries.map { it.judul to (it == w.latar) }, Modifier.fillMaxWidth()) { vm.warnai(w.copy(latar = Latar.entries[it])); vm.simpanWarna() } }
            Tombol(tr("Selesai", "Done"), tombol) { vm.lembar = null }
        }
        Lembar.MulaiImpor -> {
            val pilih = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { it?.let(vm::impor) }
            Kepala(vm, tr("Pindah dari Money Manager", "Move from Money Manager"))
            Penjelasan(tr("1. Di Money Manager, buka More, lalu Backup, dan simpan cadangannya ke HP.\n2. Pilih file .sqlite itu di sini. File Excel tidak bisa dipakai.", "1. In Money Manager, open More, then Backup, and save the backup to your phone.\n2. Choose that .sqlite file here. Excel files won't work."))
            T(tr("Semua masuk ke ${b.akun.nama}. Kalau diulang, yang sudah pernah masuk dilewati. Data di Money Manager tidak berubah.", "Everything goes into ${b.akun.nama}. If you repeat this, entries already imported are skipped. Your Money Manager data doesn't change."), teks(), Modifier.padding(top = 10.dp))
            Tombol(tr("Pilih file", "Choose file"), tombol) { pilih.launch(arrayOf("*/*")) }
        }
        is Lembar.SelesaiImpor -> {
            val h = l.hasil
            Kepala(vm, if (h.baru == 0) tr("Tidak ada yang baru", "Nothing new") else tr("Selesai dipindah", "All moved"))
            Penjelasan(tr("Cocokkan angka ini dengan Money Manager.", "Compare these numbers with Money Manager."))
            (listOf(tr("Catatan masuk ke ${h.akun}", "Entries added to ${h.akun}") to ribu(h.baru), tr("Total pemasukan", "Total income") to rp(h.masuk), tr("Total pengeluaran", "Total expenses") to rp(h.keluar)) +
                listOf(tr("Sudah ada, dilewati", "Already here, skipped") to h.sudahAda, tr("Sudah dihapus di sana, dilewati", "Deleted there, skipped") to h.terhapus, tr("Jenis tidak dikenal, dilewati", "Unknown type, skipped") to h.takDikenal).filter { it.second > 0 }.map { it.first to ribu(it.second) } +
                h.saldo.map { tr("Saldo ${it.first.nama}", "${it.first.nama} balance") to rp(it.second) }).forEach { (k, v) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 46.dp).garisBawah(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { T(k, m = Modifier.weight(1f)); T(v, angka(), baris = 1) }
            }
            T(tr("Kalau saldonya tidak sama dengan uang aslimu, isi yang benar sekarang.", "If the balance doesn't match your actual money, enter the right amount now."), teks(warna = W.Redup), Modifier.padding(top = 12.dp))
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Nanti", "Later"), utama = false, latar = W.Dasar) { vm.lembar = null }
                Tombol(tr("Isi uang di ${h.saldo.first().first.nama}", "Set ${h.saldo.first().first.nama} balance"), Modifier.weight(1f)) { vm.lembar = Lembar.Sesuaikan(h.saldo.first().first) }
            }
        }
        is Lembar.Pulihkan -> {
            Kepala(vm, tr("Pulihkan cadangan ini?", "Restore this backup?"))
            val akhir = l.isi.terakhir?.let { LocalDate.parse(it).teks(vm.hariIni) }
            Penjelasan(
                tr("Isinya ${catatan(l.isi.catatan)} dari ${l.isi.akun}", "It has ${catatan(l.isi.catatan)} from ${l.isi.akun}") +
                    (akhir?.let { tr(", terakhir ${it.replaceFirstChar(Char::lowercase)}", ", latest: $it") } ?: "") + ".",
            )
            T(tr("Semua isi Receh sekarang, ${ribu(vm.akun.sumOf { it.second })} catatan, akan diganti.", "Everything in Receh now, ${catatan(vm.akun.sumOf { it.second })}, will be replaced."), teks(tebal = 500, warna = W.Minus), Modifier.padding(top = 10.dp))
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Batal", "Cancel"), utama = false, latar = W.Dasar) { vm.lembar = null }
                Tombol(tr("Ganti dan pulihkan", "Replace and restore"), Modifier.weight(1f)) { vm.pulihkan(l.isi) }
            }
        }
        is Lembar.Serupa -> { Kepala(vm, l.nama); IsiSerupa(vm, b, l) }
        is Lembar.AturPin -> { Kepala(vm, if (l.lepas) tr("Matikan kunci", "Turn off lock") else if (vm.pakaiKunci) tr("Ganti PIN", "Change PIN") else tr("Pasang PIN", "Set a PIN")); IsiAturPin(vm, l.lepas) }
        Lembar.PilihTag -> { Kepala(vm, "Tag"); IsiPilihTag(vm, b) }
        Lembar.DaftarTag -> { Kepala(vm, tr("Atur tag", "Manage tags")); IsiDaftarTag(vm, b) }
        is Lembar.AturTag -> { Kepala(vm, if (l.nama == null) tr("Tag baru", "New tag") else tr("Ubah tag", "Edit tag")); IsiAturTag(vm, b, l.nama, l.kelola) }
        Lembar.IsiTeman -> { Kepala(vm, tr("Bayarin teman", "Paid for a friend")); IsiTeman(vm, b) }
        Lembar.DaftarTalangan -> { Kepala(vm, if (b.belumBayar.isEmpty()) tr("Talangan teman", "Lent to friends") else tr("Belum dibayar teman", "Owed to you")); IsiDaftarTalangan(vm, b) }
        is Lembar.BayarTalangan -> { Kepala(vm, tr("Talangan ${l.orang}", "${l.orang} owes you")); IsiBayarTalangan(vm, b, l.orang) }
        is Lembar.SatuTalangan -> { Kepala(vm, "${l.talangan.orang}, ${rp(l.talangan.sen)}"); IsiSatuTalangan(vm, b, l.talangan) }
        Lembar.DaftarTitipan -> { Kepala(vm, tr("Uang titipan", "Held for others")); IsiDaftarTitipan(vm, b) }
        is Lembar.OrangTitipan -> { Kepala(vm, tr("Titipan ${l.orang}", "${l.orang}'s deposit")); IsiOrangTitipan(vm, b, l.orang) }
        is Lembar.IsiTitipan -> {
            Kepala(vm, when (l.jenis) {
                JenisTitip.Masuk -> if (l.orang.isEmpty()) tr("Terima titipan", "Receive a deposit") else tr("Tambah titipan ${l.orang}", "Add to ${l.orang}'s deposit")
                JenisTitip.Beli -> tr("Belanja untuk ${l.orang}", "Buy for ${l.orang}")
                JenisTitip.Kembali -> tr("Kembalikan ke ${l.orang}", "Return to ${l.orang}")
            })
            IsiTitipan(vm, b, l.jenis, l.orang)
        }
        is Lembar.SatuTitipan -> { Kepala(vm, "${l.titipan.orang}, ${rp(l.titipan.sen)}"); IsiSatuTitipan(vm, b, l.titipan) }
        Lembar.AkhiriLibur -> {
            var isi by remember { mutableStateOf("") }
            val d = b.dompetAktif.first()
            Kepala(vm, tr("Selesai libur?", "Holiday over?"))
            Penjelasan(tr("Berapa uangmu di ${d.nama} sekarang? Pengeluaran selama libur tidak perlu diisi satu-satu.", "How much is in ${d.nama} now? No need to enter holiday spending one by one."))
            val simpan = { isi.toLongOrNull()?.let { vm.akhiriLibur(it * 100) }; Unit }
            KotakUang(isi, tr("Jumlah uang sekarang", "Amount you have now"), simpan) { isi = it }
            Row(tombol, Arrangement.spacedBy(9.dp)) {
                Tombol(tr("Lewati", "Skip"), utama = false, latar = W.Dasar) { vm.akhiriLibur(null) }
                Tombol(tr("Mulai mencatat", "Start recording"), Modifier.weight(1f), aktif = isi.isNotEmpty(), klik = simpan)
            }
        }
    }
}
