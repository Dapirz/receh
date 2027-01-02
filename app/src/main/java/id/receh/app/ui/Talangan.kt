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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R

private val tombol = Modifier.padding(top = 14.dp).fillMaxWidth()

/** Siapa yang belum bayar. Tetap tampil setelah semuanya lunas, supaya riwayatnya bisa dibuka. */
@Composable
fun KartuTalangan(vm: Vm, b: Buku) {
    val u = b.belumBayar
    Row(
        Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.Naik)
            .clickable(onClickLabel = tr("Lihat talangan", "See who owes you"), role = Role.Button) { vm.lembar = Lembar.DaftarTalangan }.heightIn(min = 60.dp).padding(16.dp, 10.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Ik(R.drawable.ic_users)
        Column(Modifier.weight(1f)) {
            T(if (u.isEmpty()) tr("Talangan teman", "Lent to friends") else tr("Belum dibayar teman", "Owed to you"), teks(15.sp, 600), baris = 1)
            val nama = u.map { it[0].orang }
            T(if (nama.isEmpty()) tr("Semua sudah lunas", "All paid back") else nama.take(3).joinToString() + if (nama.size > 3) tr(", dan ${nama.size - 3} lagi", ", and ${nama.size - 3} more") else "", teks(13.sp, warna = W.Redup), baris = 1)
        }
        if (u.isNotEmpty()) T(rp(u.sumOf { o -> o.sumOf { it.sen } }), angka(16.sp, 600), baris = 1)
    }
}

/** Kolom rupiah hanya menyimpan angka bulat. Kalau tidak diubah, sen-nya tetap utuh. */
private fun keSen(isi: String, penuh: Long): Long = isi.toLongOrNull()?.let { if (it == penuh / 100) penuh else it * 100 } ?: 0

@Composable
fun IsiTeman(vm: Vm, b: Buku) {
    val f = vm.isian ?: return
    var orang by remember { mutableStateOf("") }
    var uang by remember { mutableStateOf("") }
    val sen = keSen(uang, f.milik)
    val bisa = orang.isNotBlank() && sen > 0 && sen <= f.milik
    fun tambah() {
        if (!bisa || vm.lembar != Lembar.IsiTeman) return
        val n = orang.trim()
        val lama = f.teman.firstOrNull { it.orang.equals(n, true) }
        vm.isian = f.copy(teman = if (lama == null) f.teman + BagianTeman(n, sen) else f.teman.map { if (it === lama) it.copy(sen = it.sen + sen) else it }).let { if (it.id == 0L) it.lanjut() else it }
        vm.lembar = null
    }
    T(tr("Kamu bayar ${rp(f.total)}. Bagian teman tidak dihitung sebagai pengeluaranmu.", "You paid ${rp(f.total)}. A friend's share doesn't count as your spending."), teks(warna = W.Redup))
    f.teman.forEach { t ->
        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).garisBawah(), verticalAlignment = Alignment.CenterVertically) {
            T(t.orang, teks(15.sp, 500), Modifier.weight(1f), 1); T(rp(t.sen), angka(), baris = 1)
            TombolIkon(R.drawable.ic_x, tr("Hapus ${t.orang}", "Remove ${t.orang}")) { vm.isian = f.copy(teman = f.teman - t) }
        }
    }
    val fotoHilang: @Composable () -> Unit = { T(tr("Fotonya tidak ikut tersimpan, karena tidak ada bagianmu.", "The photo won't be saved, because none of this is yours."), teks(13.sp, warna = W.Minus), Modifier.padding(top = 8.dp)) }
    if (f.milik == 0L && f.adaFoto) fotoHilang()
    if (f.milik <= 0L) return T(if (f.milik < 0) tr("Bagian teman melebihi jumlahnya. Hapus salah satu, atau ubah jumlahnya.", "Friends' share is more than the total. Remove one, or change the amount.") else tr("Semuanya untuk teman, jadi tidak ada yang masuk pengeluaranmu.", "All of it is for friends, so nothing goes into your spending."), teks(warna = if (f.milik < 0) W.Minus else W.Redup), Modifier.padding(top = 14.dp))
    Kotak(orang, tr("Nama teman", "Friend's name"), false) { orang = it.take(30) }
    // hanya nama yang pernah dicatat
    val kenal = remember(b, f.teman) { b.talangan.map { it.orang }.distinctBy { it.lowercase() }.filter { n -> f.teman.none { it.orang.equals(n, true) } }.take(6) }
    if (kenal.isNotEmpty()) FlowRow(Modifier.padding(top = 9.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { kenal.forEach { n -> Cip(n, n.equals(orang.trim(), true)) { orang = n } } }
    KotakUang(uang, tr("Bagiannya", "Their share"), ::tambah, false) { uang = it }
    FlowRow(Modifier.padding(top = 9.dp), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) {
        (2..4).forEach { n -> (f.total / 100 / n).takeIf { it in 1..f.milik / 100 }?.let { r -> Cip(tr("Bagi $n", "Split $n ways"), uang == "$r") { uang = "$r" } } }
        Cip(tr("Semuanya", "All of it"), sen == f.milik) { uang = "${f.milik / 100}" }
    }
    if (sen > f.milik) T(tr("Paling banyak ${rp(f.milik)}", "At most ${rp(f.milik)}"), teks(13.sp, warna = W.Minus), Modifier.padding(top = 8.dp))
    if (sen == f.milik && f.adaFoto) fotoHilang()
    Tombol(tr("Tambah", "Add"), tombol, aktif = bisa) { tambah() }
}

@Composable
fun IsiDaftarTalangan(vm: Vm, b: Buku) {
    val u = b.belumBayar
    if (u.isEmpty()) T(tr("Semua sudah lunas.", "Everyone has paid you back."), teks(warna = W.Redup))
    u.forEach { o ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.BayarTalangan(o[0].orang) },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                T(o[0].orang, teks(15.sp, 600), baris = 1)
                T(tr("Sejak ${o[0].tgl.teksTengah(vm.hariIni)}", "Since ${o[0].tgl.teksTengah(vm.hariIni)}") + if (o.size > 1) tr(", ${o.size} kali", ", ${o.size} times") else "", teks(13.sp, warna = W.Redup), baris = 1)
            }
            T(rp(o.sumOf { it.sen }), angka(), baris = 1); Ik(R.drawable.ic_caret_right, W.Redup, 18.dp)
        }
    }
    val lunas = remember(b) { b.talangan.filter { it.lunas != null }.sortedByDescending { it.lunas }.take(20) }
    if (lunas.isEmpty()) return
    T(tr("Sudah lunas", "Paid back"), teks(15.sp, 600), Modifier.padding(top = 22.dp))
    lunas.forEach { t -> BarisTalangan(t, tr("dibayar ${t.lunas!!.teksTengah(vm.hariIni)}", "paid ${t.lunas!!.teksTengah(vm.hariIni)}"), t.orang) { vm.lembar = Lembar.SatuTalangan(t) } }
}

@Composable
private fun BarisTalangan(t: Talangan, ket: String, judul: String, klik: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).garisBawah().clickable(role = Role.Button, onClick = klik), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) { T(judul, teks(15.sp, 500), baris = 1); T(listOf(t.ket.takeIf { it != judul }.orEmpty(), ket).filter { it.isNotEmpty() }.joinToString(), teks(13.sp, warna = W.Redup), baris = 1) }
    T(rp(t.sen), angka(), baris = 1)
    // yang belum lunas bisa diperbaiki nominalnya
    if (t.lunas == null) Ik(R.drawable.ic_pencil, W.Redup, 18.dp, tr("Ubah", "Edit"))
}

@Composable
fun IsiBayarTalangan(vm: Vm, b: Buku, orang: String) {
    val isi = b.belumBayar.firstOrNull { it[0].orang.equals(orang, true) } ?: return T(tr("Sudah lunas.", "Already paid back."), teks(warna = W.Redup))
    val total = isi.sumOf { it.sen }
    var uang by remember(total) { mutableStateOf("${total / 100}") }
    // biasanya uangnya masuk ke dompet yang sama seperti sebelumnya
    var ke by remember { mutableStateOf((b.talangan.filter { it.lunas != null }.maxByOrNull { it.lunas!! }?.lunasKe ?: isi[0].dompet).let { d -> b.dompetAktif.firstOrNull { it.id == d } } ?: b.dompetAktif.first()) }
    val sen = keSen(uang, total)
    val bisa = sen in 1..total
    isi.forEach { t -> BarisTalangan(t, t.tgl.teks(vm.hariIni), t.ket.ifEmpty { tr("Talangan", "Lent") }) { vm.lembar = Lembar.SatuTalangan(t) } }
    T(tr("Dibayar berapa?", "How much was paid?"), teks(warna = W.Redup), Modifier.padding(top = 16.dp))
    KotakUang(uang, tr("Jumlah yang dibayar", "Amount paid"), { if (bisa) vm.bayarTalangan(isi[0].orang, sen, ke.id) }, false) { uang = it }
    if (sen > total) T(tr("Utangnya cuma ${rp(total)}. Lebihnya catat sebagai pemasukan.", "They only owe ${rp(total)}. Record the rest as income."), teks(13.sp, warna = W.Minus), Modifier.padding(top = 8.dp))
    if (b.dompetAktif.size > 1) {
        T(tr("Masuk ke mana?", "Where did it go?"), teks(warna = W.Redup), Modifier.padding(top = 16.dp, bottom = 8.dp))
        FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp), Arrangement.spacedBy(7.dp)) { b.dompetAktif.forEach { d -> Cip(d.nama, d.id == ke.id) { ke = d } } }
    }
    Tombol(if (bisa && sen < total) tr("Bayar sebagian", "Partly paid") else tr("Lunas", "Paid back"), tombol, aktif = bisa) { vm.bayarTalangan(isi[0].orang, sen, ke.id) }
}

/** Saldo dompetnya ikut berubah, karena uang yang keluar untuk temannya juga berubah. */
@Composable
private fun UbahNominal(vm: Vm, b: Buku, t: Talangan) {
    var uang by remember { mutableStateOf("${t.sen / 100}") }
    val sen = keSen(uang, t.sen)
    val bisa = sen > 0 && sen != t.sen
    val simpan = { if (bisa) vm.ubahNominalTalangan(t, sen) }
    val dibayar = remember(b) { b.talangan.filter { it.lunas != null && it.orang.equals(t.orang, true) && it.ket == t.ket && it.tgl == t.tgl && it.dompet == t.dompet }.sumOf { it.sen } }
    T(if (dibayar > 0) tr("Sisa utangnya", "What's left to pay") else tr("Dia utang berapa?", "How much do they owe?"), teks(warna = W.Redup), Modifier.padding(top = 16.dp))
    KotakUang(uang, tr("Jumlah utang", "Amount owed"), simpan, false) { uang = it }
    val dompet = b.namaDompet(t.dompet)
    val ket = when {
        bisa && sen > t.sen -> tr("Saldo $dompet berkurang ${rp(sen - t.sen)}. Pengeluaranmu tidak berubah.", "Your $dompet balance goes down by ${rp(sen - t.sen)}. Your spending stays the same.")
        bisa -> tr("Saldo $dompet bertambah ${rp(t.sen - sen)}. Pengeluaranmu tidak berubah.", "Your $dompet balance goes up by ${rp(t.sen - sen)}. Your spending stays the same.")
        dibayar > 0 -> tr("${rp(dibayar)} sudah dibayar, jadi tidak termasuk di sini.", "${rp(dibayar)} is already paid, so it's not included here.")
        else -> tr("Ubah angkanya kalau salah catat.", "Change the number if it was entered wrong.")
    }
    T(ket, teks(13.sp, warna = W.Redup), Modifier.padding(top = 8.dp))
    Tombol(tr("Simpan", "Save"), tombol, aktif = bisa) { simpan() }
}

@Composable
fun IsiSatuTalangan(vm: Vm, b: Buku, t: Talangan) {
    T(listOf(t.ket, tr("dari ${b.namaDompet(t.dompet)}", "from ${b.namaDompet(t.dompet)}"), t.tgl.teksTengah(vm.hariIni)).filter { it.isNotEmpty() }.joinToString(), teks(warna = W.Redup))
    if (t.lunas != null) {
        T(tr("Dibayar ${t.lunas.teksTengah(vm.hariIni)}, masuk ke ${b.namaDompet(t.lunasKe)}", "Paid ${t.lunas.teksTengah(vm.hariIni)}, into ${b.namaDompet(t.lunasKe)}"), teks(warna = W.Redup), Modifier.padding(top = 4.dp))
        Tombol(tr("Ternyata belum bayar", "Not paid after all"), tombol, false, latar = W.Dasar) { vm.belumLunas(t) }
    } else {
        UbahNominal(vm, b, t)
        Tombol(tr("Jadikan pengeluaranku", "Make it my expense"), tombol, false, latar = W.Dasar) { vm.jadikanPengeluaran(t) }
        T(tr("Kalau dia tidak jadi bayar, atau kamu traktir.", "If they won't pay, or it was your treat."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 6.dp))
        Tombol(tr("Hapus, salah catat", "Delete, it was a mistake"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, latar = W.Dasar) { vm.hapusTalangan(t) }
        T(tr("Uangnya kembali ke saldo ${b.namaDompet(t.dompet)}.", "The money goes back to your ${b.namaDompet(t.dompet)} balance."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 6.dp))
    }
}
