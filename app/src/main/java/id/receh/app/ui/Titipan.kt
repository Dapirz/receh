package id.receh.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R

private val tombol = Modifier.padding(top = 14.dp).fillMaxWidth()

@Composable
private fun Ket(s: String, atas: Dp = 8.dp, minus: Boolean = false) = T(s, teks(13.sp, warna = if (minus) W.Minus else W.Redup), Modifier.padding(top = atas))

/** Uang orang lain yang dipegang. Tetap tampil setelah habis, supaya riwayatnya bisa dibuka. */
@Composable
fun KartuTitipan(vm: Vm, b: Buku) = Row(
    Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.Naik)
        .clickable(onClickLabel = tr("Lihat titipan", "See deposits"), role = Role.Button) { vm.lembar = Lembar.DaftarTitipan }.heightIn(min = 60.dp).padding(16.dp, 10.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Ik(R.drawable.ic_wallet)
    val nama = b.titipPer.values.filter { o -> o.sumOf { it.arah } > 0 }.map { it[0].orang }
    Column(Modifier.weight(1f)) {
        T(tr("Uang titipan", "Held for others"), teks(15.sp, 600), baris = 1)
        T(if (nama.isEmpty()) tr("Semua sudah habis", "All used up") else nama.take(3).joinToString() + if (nama.size > 3) tr(", dan ${nama.size - 3} lagi", ", and ${nama.size - 3} more") else "", teks(13.sp, warna = W.Redup), baris = 1)
    }
    if (nama.isNotEmpty()) T(rp(b.totalTitip), angka(16.sp, 600), baris = 1)
}

/** Dari mana bagian teman dibayar, kalau dia punya titipan. */
@Composable
fun KetTitip(b: Buku, orang: String, sen: Long, atas: Dp) {
    val sisa = b.sisaTitip(orang)
    if (sisa <= 0 || sen <= 0) return
    Ket(if (sen <= sisa) tr("Dipotong dari titipannya, sisa ${rp(sisa - sen)}", "Taken from their deposit, ${rp(sisa - sen)} left") else tr("Titipannya cuma ${rp(sisa)}, jadi ${rp(sen - sisa)} dicatat sebagai talangan", "Their deposit only has ${rp(sisa)}, so ${rp(sen - sisa)} is recorded as lent"), atas)
}

@Composable
fun IsiDaftarTitipan(vm: Vm, b: Buku) {
    if (b.titipan.isEmpty()) T(tr("Belum ada yang menitip.", "Nobody has left money with you."), teks(warna = W.Redup))
    // yang masih ada uangnya lebih dulu
    b.titipPer.values.sortedBy { o -> o.sumOf { it.arah } == 0L }.forEach { o ->
        val sisa = o.sumOf { it.arah }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.OrangTitipan(o[0].orang) },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            T(o[0].orang, teks(15.sp, 600), Modifier.weight(1f), 1)
            T(if (sisa == 0L) tr("Habis", "Used up") else rp(sisa), if (sisa == 0L) teks(warna = W.Redup) else angka(), baris = 1); Ik(R.drawable.ic_caret_right, W.Redup, 18.dp)
        }
    }
    Tombol(tr("Terima titipan", "Receive a deposit"), tombol) { vm.lembar = Lembar.IsiTitipan(JenisTitip.Masuk) }
}

@Composable
fun IsiOrangTitipan(vm: Vm, b: Buku, orang: String) {
    val isi = b.titipPer[orang.lowercase()] ?: return T(tr("Belum ada titipan.", "No deposit yet."), teks(warna = W.Redup))
    val sisa = b.sisaTitip(orang)
    T(if (sisa == 0L) tr("Uangnya sudah habis", "All used up") else tr("Sisa uangnya", "Money left"), teks(warna = W.Redup))
    Besar(sisa, Modifier.padding(top = 2.dp), ukuran = 34)
    if (sisa > 0) Tombol(tr("Belanja untuk $orang", "Buy for $orang"), tombol) { vm.lembar = Lembar.IsiTitipan(JenisTitip.Beli, orang) }
    Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        Tombol(tr("Tambah", "Add"), Modifier.weight(1f), false, latar = W.Dasar) { vm.lembar = Lembar.IsiTitipan(JenisTitip.Masuk, orang) }
        if (sisa > 0) Tombol(tr("Kembalikan", "Return"), Modifier.weight(1f), false, latar = W.Dasar) { vm.lembar = Lembar.IsiTitipan(JenisTitip.Kembali, orang) }
    }
    T(tr("Riwayat", "History"), teks(15.sp, 600), Modifier.padding(top = 22.dp))
    // semua baris di lembar digambar sekaligus, jadi yang panjang dibuka bertahap
    var tampil by remember { mutableIntStateOf(30) }
    isi.take(tampil).forEach { t ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.SatuTitipan(t) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                T(t.ket.ifEmpty { t.sebutan() }, teks(15.sp, 500), baris = 1)
                T(listOfNotNull(t.sebutan().takeIf { t.ket.isNotEmpty() }, t.tgl.teks(vm.hariIni), b.namaDompet(t.dompet).ifEmpty { null }).joinToString(), teks(13.sp, warna = W.Redup), baris = 1)
            }
            T(plus(t.arah), angka(), baris = 1)
        }
    }
    if (isi.size > tampil) Tombol(tr("Tampilkan lagi", "Show more"), tombol, false, latar = W.Dasar) { tampil += 30 }
}

private fun Titipan.sebutan() = when (jenis) {
    JenisTitip.Masuk -> tr("Dititipkan", "Received")
    JenisTitip.Beli -> tr("Belanja", "Bought")
    JenisTitip.Kembali -> tr("Dikembalikan", "Returned")
}

@Composable
fun IsiTitipan(vm: Vm, b: Buku, jenis: JenisTitip, awal: String) {
    val f = remember { vm.isian }
    val terima = jenis == JenisTitip.Masuk
    // belanja dan pengembalian biasanya dari dompet tempat uangnya disimpan
    val asal = remember { f?.dompet ?: b.titipPer[awal.lowercase()].orEmpty().firstNotNullOfOrNull { it.dompet } }
    val mengubah = f != null && f.id != 0L
    val pilihan = remember(b) { b.dompetTitip(asal, mengubah) }
    var orang by remember { mutableStateOf(awal) }
    var uang by remember { mutableStateOf(f?.sen?.takeIf { it > 0 }?.let { "${it / 100}" }.orEmpty()) }
    var ket by remember { mutableStateOf(f?.run { nama.ifBlank { ket } }?.trim().orEmpty()) }
    var dompet by remember { mutableStateOf<Long?>((pilihan.firstOrNull { it.id == asal } ?: pilihan.first()).id) }
    val sisa = b.sisaTitip(orang)
    val sen = keSen(uang, if (jenis == JenisTitip.Kembali) sisa else f?.sen ?: 0)
    val bisa = orang.isNotBlank() && sen > 0 && (jenis != JenisTitip.Kembali || sen <= sisa)
    val simpan = { if (bisa) vm.simpanTitipan(jenis, orang, sen, ket, dompet) }
    if (terima) T(tr("Uang orang lain yang kamu pegang. Tidak dihitung sebagai pemasukanmu.", "Someone else's money that you hold. It doesn't count as your income."), teks(warna = W.Redup))
    else T(tr("Sisa titipannya ${rp(sisa)}", "${rp(sisa)} left in their deposit"), teks(warna = W.Redup))
    if (f?.adaFoto == true) Ket(tr("Foto di catatannya tidak ikut ke titipan.", "The photo on the entry won't be kept with the deposit."), minus = true)
    if (awal.isEmpty()) {
        Kotak(orang, tr("Nama orangnya", "Their name"), false) { orang = it.take(30) }
        // hanya nama yang pernah dicatat
        val kenal = remember(b) { (b.titipan.map { it.orang } + b.talangan.map { it.orang }).distinctBy { it.lowercase() }.take(6) }
        if (kenal.isNotEmpty()) FlowRow(Modifier.padding(top = 9.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { kenal.forEach { n -> Cip(n, n.equals(orang.trim(), true)) { orang = n } } }
    }
    KotakUang(uang, tr("Jumlahnya", "Amount"), simpan, false) { uang = it }
    when (jenis) {
        JenisTitip.Masuk -> Unit
        JenisTitip.Beli -> KetTitip(b, orang, sen, 8.dp)
        JenisTitip.Kembali -> if (sen > sisa) Ket(tr("Paling banyak ${rp(sisa)}", "At most ${rp(sisa)}"), minus = true)
            else FlowRow(Modifier.padding(top = 9.dp)) { Cip(tr("Semuanya", "All of it"), sen == sisa) { uang = "${sisa / 100}" } }
    }
    if (jenis != JenisTitip.Kembali) Kotak(ket, if (terima) tr("Untuk apa (boleh kosong)", "What for (optional)") else tr("Beli apa (boleh kosong)", "What you bought (optional)"), false) { ket = it.take(40) }
    // pemasukan yang sedang diubah sudah punya dompet, dan uangnya memang masuk ke situ
    val bisaSudah = terima && !mengubah
    if (pilihan.size > 1 || bisaSudah) {
        T(if (terima) tr("Masuk ke mana?", "Where did it go?") else tr("Dari mana?", "From which wallet?"), teks(warna = W.Redup), Modifier.padding(top = 16.dp, bottom = 8.dp))
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
            pilihan.forEach { d -> Cip(d.nama, d.id == dompet) { dompet = d.id } }
            if (bisaSudah) Cip(tr("Sudah terhitung di saldo", "Already in my balance"), dompet == null) { dompet = null }
        }
        if (dompet == null) Ket(tr("Saldomu tidak berubah, hanya ditandai sebagai titipan.", "Your balance stays the same, this part is just marked as theirs."))
    }
    Tombol(tr("Simpan", "Save"), tombol, aktif = bisa) { simpan() }
}

@Composable
fun IsiSatuTitipan(vm: Vm, b: Buku, t: Titipan) {
    val sisa = b.sisaTitip(t.orang)
    val masuk = t.jenis == JenisTitip.Masuk
    T(listOf(t.sebutan(), t.ket, t.tgl.teksTengah(vm.hariIni), t.dompet?.let(b::namaDompet) ?: tr("sudah terhitung di saldo", "already in your balance")).filter { it.isNotEmpty() }.joinToString(), teks(warna = W.Redup))
    var uang by remember { mutableStateOf("${t.sen / 100}") }
    val sen = keSen(uang, t.sen)
    // yang terpakai tidak boleh melebihi yang dititipkan
    val boleh = if (masuk) sen >= t.sen - sisa else sen <= t.sen + sisa
    val bisa = sen > 0 && sen != t.sen && boleh
    val simpan = { if (bisa) vm.ubahNominalTitipan(t, sen) }
    KotakUang(uang, tr("Jumlahnya", "Amount"), simpan, false) { uang = it }
    if (sen > 0 && !boleh) Ket(if (masuk) tr("Paling sedikit ${rp(t.sen - sisa)}, karena sudah terpakai sebanyak itu.", "At least ${rp(t.sen - sisa)}, because that much is already used.") else tr("Paling banyak ${rp(t.sen + sisa)}, sebanyak titipannya.", "At most ${rp(t.sen + sisa)}, which is all they left."), minus = true)
    Tombol(tr("Simpan", "Save"), tombol, aktif = bisa) { simpan() }
    val hapus = !masuk || sisa >= t.sen
    Tombol(tr("Hapus, salah catat", "Delete, it was a mistake"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, hapus, latar = W.Dasar) { vm.hapusTitipan(t) }
    if (!hapus) Ket(tr("Belum bisa dihapus karena uangnya sudah terpakai.", "Can't be deleted because the money is already used."), 6.dp)
}
