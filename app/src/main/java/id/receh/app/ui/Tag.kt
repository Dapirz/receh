package id.receh.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import java.time.LocalDate

/** Tag untuk isian yang sedang terbuka: pilih yang pernah dipakai, atau ketik yang baru. */
@Composable
fun IsiPilihTag(vm: Vm, b: Buku) {
    val f = vm.isian ?: return
    var ketikan by remember { mutableStateOf("") }
    val nama = b.cariTag(ketikan)
    // yang baru dibuat di form ini belum ada di buku
    val semua = (b.semuaTag() + f.tag).distinct()
    val cocok = semua.filter { nama == null || it.contains(nama, true) }
    fun pasang() { if (nama != null && f.tag.none { it.equals(nama, true) }) vm.balikTag(nama); ketikan = "" }
    if (semua.isEmpty()) T(tr("Untuk menjumlahkan catatan dari beberapa kategori, misalnya satu liburan. Totalnya ada di Statistik.", "Adds up entries from different categories, for example one trip. Totals are in Stats."), teks(warna = W.Redup))
    Kotak(ketikan, tr("Misalnya liburan jogja", "For example: jogja trip"), false, selesai = ::pasang) { ketikan = it.take(MAKS_TAG + 1) }
    FlowRow(Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        if (nama != null && semua.none { it.equals(nama, true) }) Cip(tr("Buat #$nama", "Create #$nama"), false) { pasang() }
        cocok.forEach { t -> Cip("#$t", t in f.tag) { vm.balikTag(t); ketikan = "" } }
    }
    Tombol(tr("Selesai", "Done"), Modifier.padding(top = 14.dp).fillMaxWidth()) { pasang(); vm.lembar = null }
}

/** Seperti Atur kategori: tambah, urutkan, atau tekan untuk mengubah. */
@Composable
fun IsiDaftarTag(vm: Vm, b: Buku) {
    val semua = remember(b) { b.semuaTag() }
    T(
        if (semua.isEmpty()) tr("Untuk menjumlahkan catatan dari beberapa kategori, misalnya satu liburan. Pasang lewat ikon tag di form catatan.", "Adds up entries from different categories, for example one trip. Attach one with the tag icon in the entry form.")
        else tr("Urutannya dipakai saat memilih tag di form.", "This order is used when you pick a tag in the form."),
        teks(warna = W.Redup), Modifier.padding(bottom = 6.dp),
    )
    semua.forEachIndexed { i, t ->
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Ubah", "Edit"), role = Role.Button) { vm.lembar = Lembar.AturTag(t, true) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Ik(R.drawable.ic_tag)
            Column(Modifier.weight(1f)) { T(t, teks(16.sp, 500), baris = 1); T(b.tag[t]?.let { catatan(it.size) } ?: tr("Belum dipakai", "Not used yet"), teks(13.sp, warna = W.Redup), baris = 1) }
            Row {
                TombolIkon(R.drawable.ic_arrow_up, tr("Naikkan $t", "Move $t up"), aktif = i > 0) { vm.geserTag(t, -1) }
                TombolIkon(R.drawable.ic_arrow_down, tr("Turunkan $t", "Move $t down"), aktif = i < semua.lastIndex) { vm.geserTag(t, 1) }
            }
        }
    }
    TombolPutus(tr("Tambah tag", "Add tag")) { vm.lembar = Lembar.AturTag(null, true) }
}

@Composable
fun IsiAturTag(vm: Vm, b: Buku, lama: String?, kelola: Boolean) {
    var ketikan by remember { mutableStateOf(lama.orEmpty()) }
    val rapi = rapikanTag(ketikan)
    val lain = b.semuaTag().firstOrNull { it != lama && it.equals(rapi, true) }
    val bisa = rapi.isNotEmpty() && rapi != lama && (lama != null || lain == null)
    val simpan = { if (bisa) { if (lama == null) vm.tambahTag(rapi) else vm.gantiTag(lama, lain ?: rapi, kelola) } }
    Kotak(ketikan, tr("Nama tag", "Tag name"), lama == null, selesai = simpan) { ketikan = it.take(MAKS_TAG + 1) }
    // tag lain dengan nama itu: keduanya menjadi satu
    val pesan = when {
        lain != null && lama == null -> tr("#$lain sudah ada.", "#$lain already exists.")
        lain != null -> tr("#$lain sudah ada, jadi keduanya digabung.", "#$lain already exists, so the two will be merged.")
        lama != null -> tr("Menghapus tag tidak menghapus catatannya.", "Removing a tag keeps its entries.")
        else -> null
    }
    if (pesan != null) T(pesan, teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        if (lama != null) Tombol(tr("Hapus", "Delete"), utama = false, latar = W.Dasar) { vm.gantiTag(lama, null, kelola) }
        Tombol(if (lama != null && lain != null) tr("Gabungkan", "Merge") else tr("Simpan", "Save"), Modifier.weight(1f), aktif = bisa, klik = simpan)
    }
    if (kelola && lama != null && lama in b.tag) Tombol(tr("Lihat semua catatannya", "See all its entries"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, latar = W.Dasar) { vm.lembar = Lembar.Cari(Cari(tag = setOf(lama))) }
}

private fun List<Catatan>.rentang(hariIni: LocalDate): String {
    val dari = last().tgl
    val sampai = first().tgl
    return if (dari == sampai) sampai.teksTengah(hariIni) else tr("${dari.teksTengah(hariIni)} sampai ${sampai.teksTengah(hariIni)}", "${dari.teksTengah(hariIni)} to ${sampai.teksTengah(hariIni)}")
}

/** Di Statistik. Totalnya sepanjang waktu, karena satu acara sering lewat dari satu bulan. */
@Composable
fun DaftarTag(vm: Vm, b: Buku) {
    var semua by rememberSaveable { mutableStateOf(false) }
    val isi = remember(b, vm.statistik) { b.tag.mapValues { (_, c) -> c.filter { it.jenis == vm.statistik } }.filterValues { it.isNotEmpty() }.toList() }
    if (isi.isEmpty()) return
    Judul("Tag")
    T(tr("Total sepanjang waktu", "All-time totals"), teks(13.sp, warna = W.Redup))
    (if (semua) isi else isi.take(5)).forEach { (nama, c) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).garisBawah().clickable(role = Role.Button) { vm.rincian = Rinci.Tag(nama) },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Ik(R.drawable.ic_tag)
            Column(Modifier.weight(1f)) { T(nama, teks(15.sp, 600), baris = 1); T("${catatan(c.size)}, ${c.rentang(vm.hariIni)}", teks(13.sp, warna = W.Redup), baris = 1) }
            T(rp(c.sumOf { it.sen }), angka(), baris = 1)
        }
    }
    if (isi.size > 5) Tombol(if (semua) tr("Tampilkan lebih sedikit", "Show fewer") else tr("Lihat semua tag (${isi.size})", "See all tags (${isi.size})"), Modifier.padding(top = 10.dp).fillMaxWidth(), false) { semua = !semua }
}

@Composable
fun RincianTag(vm: Vm, b: Buku, nama: String) {
    BackHandler { vm.rincian = null }
    val isi = b.tag[nama].orEmpty()
    val keluar = isi.jumlah(Jenis.Keluar)
    val masuk = isi.jumlah(Jenis.Masuk)
    val kelompok = remember(isi) { kelompokkan(b, isi.filter { it.jenis == Jenis.Keluar && it.sen > 0 }) }
    val naik = tumbuh()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TombolIkon(R.drawable.ic_arrow_left, tr("Kembali", "Back"), Modifier.offset(x = (-12).dp)) { vm.rincian = null }
                Tombol(tr("Ubah tag", "Edit tag"), utama = false) { vm.lembar = Lembar.AturTag(nama, false) }
            }
            T("#$nama", teks(17.sp, 600), Modifier.padding(top = 8.dp))
            Besar(if (keluar > 0) keluar else masuk, ukuran = 34)
            T("${catatan(isi.size)}, ${isi.rentang(vm.hariIni)}", teks(warna = W.Redup), Modifier.padding(top = 4.dp))
            if (masuk > 0) T(if (keluar > 0) tr("Masuk ${rp(masuk)}, jadi selisihnya ${rp(masuk - keluar)}", "Income ${rp(masuk)}, so the net is ${rp(masuk - keluar)}") else tr("Semuanya pemasukan", "All of it is income"), teks(warna = W.Redup), Modifier.padding(top = 2.dp))
        }
        items(kelompok, key = { "k${it.kategori.id}" }) { k -> BarisKelompok(k, kelompok[0].jumlah, keluar, naik, Modifier.animateItem()) { vm.lembar = Lembar.Cari(Cari(kategori = setOf(k.kategori.id), tag = setOf(nama))) } }
        isi.groupBy { it.tgl }.forEach { (tgl, c) ->
            item("h$tgl", "hari") { T(tgl.teks(vm.hariIni), teks(15.sp, 600), Modifier.animateItem().padding(top = 22.dp, bottom = 2.dp)) }
            items(c, key = { it.id }, contentType = { "catatan" }) { Box(Modifier.animateItem()) { Baris(b, it) { vm.buka(it) } } }
        }
    }
}
