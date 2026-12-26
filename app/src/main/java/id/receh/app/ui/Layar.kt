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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.time.LocalTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.YearMonth

@Composable
fun Statistik(vm: Vm, b: Buku) {
    vm.rincian?.let { id -> b.kategori(id)?.let { return Rincian(vm, b, it) } }
    val akhir = minOf(vm.bulan.atEndOfMonth(), vm.hariIni)
    val isi = remember(b, vm.bulan, vm.mingguan, vm.hariIni) {
        if (vm.mingguan) b.catatan.filter { it.jenis == Jenis.Keluar && it.tgl > akhir.minusDays(7) && it.tgl <= akhir }
        else b.bulan(vm.bulan).filter { it.jenis == Jenis.Keluar }
    }
    val semua = isi.sumOf { it.sen }
    val kelompok = remember(isi) { isi.groupBy { it.kategori }.mapNotNull { (k, c) -> b.kategori(k)?.let { it to c } }.sortedByDescending { it.second.sumOf { c -> c.sen } } }
    val maks = kelompok.firstOrNull()?.second?.sumOf { it.sen } ?: 1
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                PilihBulan(vm)
                Pilihan(listOf("Minggu" to vm.mingguan, "Bulan" to !vm.mingguan), Modifier.width(168.dp)) { vm.mingguan = it == 0 }
            }
            val atas = kelompok.firstOrNull()
            T(
                if (atas == null) "Belum ada pengeluaran" else "${atas.first.nama} paling besar, ${(maks * 100 + semua / 2) / semua}% dari pengeluaran",
                angka(27.sp, 700), Modifier.padding(top = 16.dp),
            )
            T(
                "Rp ${rp(semua)} " + when {
                    !vm.mingguan -> "di ${vm.bulan.teks(vm.hariIni)}"
                    akhir == vm.hariIni -> "dalam 7 hari terakhir"
                    else -> "di minggu terakhir ${vm.bulan.teks(vm.hariIni)}"
                },
                teks(warna = W.Redup), Modifier.padding(top = 6.dp),
            )
        }
        items(kelompok, key = { it.first.id }) { (k, c) ->
            val jumlah = c.sumOf { it.sen }
            Row(
                Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { vm.rincian = k.id }.padding(vertical = 4.dp),
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                GambarKategori(k.ikon, 36.dp)
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                            T(k.nama, teks(15.sp, 600), Modifier.weight(1f, false), 1)
                            T("${c.size} kali", teks(13.sp, warna = W.Redup), baris = 1)
                        }
                        T(rp(jumlah), angka(), baris = 1)
                    }
                    Row(Modifier.padding(top = 6.dp).fillMaxWidth((jumlah.toFloat() / maks).coerceAtLeast(.03f)).height(20.dp), Arrangement.spacedBy(2.dp)) {
                        c.groupBy { lembarUntuk(it.sen) }.toSortedMap().forEach { (w, a) ->
                            Box(Modifier.weight(a.sumOf { it.sen }.toFloat()).fillMaxHeight().uang(W.Lembar[w], RoundedCornerShape(3.dp), 60f))
                        }
                    }
                }
            }
        }
        item {
            if (isi.isNotEmpty()) {
                T("Warna batang menunjukkan besar tiap catatan", teks(13.sp, warna = W.Redup), Modifier.padding(top = 20.dp))
                FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(13.dp), Arrangement.spacedBy(6.dp)) {
                    LEMBAR.forEachIndexed { i, (v, _) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(15.dp, 9.dp).background(W.Lembar[i], RoundedCornerShape(2.dp))); T("${v / 1000} rb", teks(13.sp, warna = W.Redup))
                        }
                    }
                }
                val kecil = isi.filter { it.sen < 20_000_00 }
                if (kecil.isNotEmpty()) Column(Modifier.padding(top = 20.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp, 16.dp)) {
                    T("${kecil.size} dari ${isi.size} pengeluaran di bawah Rp\u00a020.000", teks(15.sp, 600))
                    T("Kalau dijumlah jadi Rp\u00a0${rp(kecil.sumOf { it.sen })}, atau ${kecil.sumOf { it.sen } * 100 / semua}% dari total.", teks(warna = W.Redup), Modifier.padding(top = 3.dp))
                }
            }
            Judul("Enam bulan terakhir")
            Bulanan(vm, b, null)
        }
    }
}

@Composable
private fun Bulanan(vm: Vm, b: Buku, kategori: Long?) {
    val isi = remember(b, vm.bulan, kategori) {
        (5 downTo 0).map { vm.bulan.minusMonths(it.toLong()) }.map { m -> m to b.bulan(m).filter { it.jenis == Jenis.Keluar && (kategori == null || it.kategori == kategori) }.sumOf { it.sen } }
    }
    val maks = isi.maxOf { it.second }.coerceAtLeast(1)
    T("dalam ribuan rupiah", teks(13.sp, warna = W.Redup))
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(164.dp), Arrangement.spacedBy(10.dp), Alignment.Bottom) {
        isi.forEach { (m, v) ->
            val ya = m == vm.bulan
            Column(Modifier.weight(1f), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
                T(if (v == 0L && b.sedangLibur(m.atDay(15), vm.hariIni)) "libur" else ribuan(v), angka(13.sp, if (ya) 600 else 500, if (ya) W.Tinta else W.Redup), baris = 1)
                Box(Modifier.fillMaxWidth().height((108f * v / maks).coerceAtLeast(3f).dp).background(if (ya) W.Terang else W.Garis, RoundedCornerShape(6.dp)))
                T(m.bln(), teks(13.sp, if (ya) 600 else 400, if (ya) W.Tinta else W.Redup))
            }
        }
    }
}

@Composable
private fun Rincian(vm: Vm, b: Buku, k: Kategori) {
    BackHandler { vm.rincian = null }
    val isi = remember(b, vm.bulan, k) { b.bulan(vm.bulan).filter { it.jenis == Jenis.Keluar && it.kategori == k.id } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TombolIkon(R.drawable.ic_arrow_left, "Kembali", Modifier.offset(x = (-12).dp)) { vm.rincian = null }
                PilihBulan(vm)
            }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                GambarKategori(k.ikon, 48.dp)
                Column { T(k.nama, teks(17.sp, 600)); Besar(isi.sumOf { it.sen }, ukuran = 34) }
            }
            Spacer(Modifier.height(18.dp))
            Bulanan(vm, b, k.id)
            if (isi.isEmpty()) Kosong("Tidak ada di bulan ini", Modifier.padding(top = 20.dp))
        }
        isi.groupBy { it.tgl }.forEach { (tgl, c) ->
            item { T(tgl.teks(vm.hariIni), teks(15.sp, 600), Modifier.padding(top = 22.dp, bottom = 2.dp)) }
            items(c, key = { it.id }) { Baris(b, it) { vm.buka(it) } }
        }
    }
}

@Composable
fun Saldo(vm: Vm, b: Buku) = LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
    val total = b.saldo.values.sum()
    val sesuai = b.catatan.filter { it.jenis == Jenis.Sesuai }
    item {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { T("Saldo", teks(18.sp, 600)); TombolAkun(vm, b) }
        Besar(total, Modifier.padding(top = 14.dp), warna = if (total < 0) W.Minus else W.Tinta)
        T("uang ${b.akun.nama} sekarang", teks(warna = W.Redup), Modifier.padding(top = 4.dp))
        b.dompet.firstOrNull { (b.saldo[it.id] ?: 0) < 0 }?.let {
            Column(Modifier.padding(top = 18.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp, 16.dp)) {
                T("${it.nama} minus", teks(15.sp, 600, W.Minus))
                T("Biasanya ada pemasukan yang lupa dicatat. Hitung uangmu yang asli, lalu tekan Sesuaikan.", m = Modifier.padding(top = 3.dp))
            }
        }
    }
    items(b.dompet, key = { "d${it.id}" }) { d ->
        Column(
            Modifier.padding(top = 12.dp).fillMaxWidth().uang(W.DompetWarna[b.dompet.indexOf(d) % W.DompetWarna.size], RoundedCornerShape(20.dp), 120f)
                .clickable(onClickLabel = "Ubah dompet") { vm.lembar = Lembar.IsiDompet(d) }.padding(18.dp, 14.dp, 14.dp, 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                T(d.nama, teks(16.sp, 600), Modifier.weight(1f), 1)
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(15.dp)).background(Color.Black.copy(.28f)).clickable(role = Role.Button) { vm.lembar = Lembar.Sesuaikan(d) }.padding(horizontal = 16.dp),
                    Alignment.Center,
                ) { T("Sesuaikan", teks(15.sp, 600)) }
            }
            T(rp(b.saldo[d.id] ?: 0), angka(27.sp, 700), Modifier.padding(top = 8.dp), 1)
        }
    }
    item {
        TombolPutus("Tambah dompet") { vm.lembar = Lembar.IsiDompet(null) }
        Judul("Riwayat penyesuaian")
        if (sesuai.isEmpty()) T("Belum ada. Tekan Sesuaikan untuk mengisi saldo awal.", teks(warna = W.Redup))
    }
    items(sesuai, key = { it.id }) { c ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 58.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.Penyesuaian(c) },
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Column { T(c.nama); T("${c.tgl.teks(vm.hariIni)}, ${b.namaDompet(c.dompet)}", teks(13.sp, warna = W.Redup)) }
            T(plus(c.sen), angka(), baris = 1)
        }
    }
}

@Composable
fun DaftarAkun(vm: Vm, b: Buku, latar: Color) = vm.akun.forEach { (a, n) ->
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(latar)
            .clickable(role = Role.RadioButton) { if (a.id == b.akun.id) vm.lembar = null else vm.pilihAkun(a.id) }.padding(horizontal = 14.dp),
        Arrangement.spacedBy(13.dp), Alignment.CenterVertically,
    ) {
        Huruf(a, 40)
        Column(Modifier.weight(1f)) { T(a.nama, teks(15.sp, 600), baris = 1); T("$n catatan", teks(13.sp, warna = W.Redup)) }
        if (a.id == b.akun.id) Ik(R.drawable.ic_check, label = "Dipakai")
    }
}

/** Baris menu di Lainnya. */
@Composable
private fun Menu(ikon: Int, judul: String, isi: String, klik: () -> Unit) = Row(
    Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(W.Naik).clickable(role = Role.Button, onClick = klik).padding(16.dp, 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) { Ik(ikon); Column { T(judul, teks(15.sp, 600)); T(isi, teks(13.sp, warna = W.Redup)) } }

@Composable
fun Lain(vm: Vm, b: Buku) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 0.dp, 20.dp, BAWAH)) {
    Box(Modifier.height(48.dp), Alignment.CenterStart) { T("Lainnya", teks(18.sp, 600)) }
    Judul("Akun", Modifier.offset(y = (-12).dp))
    T("Catatan, saldo, dan saran tiap akun terpisah. Namanya bisa diganti lewat ikon akun di layar Catatan.", teks(warna = W.Redup), Modifier.offset(y = (-10).dp))
    DaftarAkun(vm, b, W.Naik)
    Judul("Kategori")
    Menu(R.drawable.ic_receipt, "Atur kategori", "Ganti nama, ikon, dan urutan") { vm.lembar = Lembar.AturKategori(Jenis.Keluar) }
    BagianPengingat(vm)
    Judul("Warna tema")
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        Tema.entries.forEach { t ->
            val ya = t == W.tema
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton) { vm.pilihTema(t) }.semantics(true) { selected = ya },
                Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().height(72.dp).background(t.dasar, RoundedCornerShape(16.dp)).border(if (ya) 2.dp else 1.dp, if (ya) W.Terang else W.Garis, RoundedCornerShape(16.dp)).padding(9.dp)) {
                    Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(20.dp).background(t.naik, RoundedCornerShape(7.dp)))
                    if (ya) Ik(R.drawable.ic_check, t.terang, 20.dp)
                }
                T(t.judul, teks(13.sp, if (ya) 600 else 400, if (ya) W.Tinta else W.Redup).copy(textAlign = TextAlign.Center))
            }
        }
    }
    Judul("Mode libur")
    T("Nyalakan saat pulang ke rumah atau libur semester. Pengingat berhenti dan hari libur tidak ikut dihitung ke rata-rata.", teks(warna = W.Redup), Modifier.padding(top = 2.dp, bottom = 12.dp))
    if (b.liburAktif == null) Tombol("Mulai libur hari ini", Modifier.fillMaxWidth(), false) { vm.mulaiLibur() }
    else Tombol("Akhiri libur", Modifier.fillMaxWidth()) { vm.lembar = Lembar.AkhiriLibur }
    Judul("Data")
    BagianData(vm, b)
    Judul("Dibuat dengan")
    T("Ikon Fluent Emoji dari Microsoft (MIT) dan Phosphor Icons (MIT). Huruf Anybody dan Onest (OFL). Efek kaca dari AndroidLiquidGlass oleh Kyant (Apache 2.0).", teks(13.sp, warna = W.Redup), Modifier.padding(top = 2.dp))
}

@Composable
private fun BagianPengingat(vm: Vm) {
    val ctx = LocalContext.current
    var ditolak by remember { mutableStateOf(false) }
    var boleh by remember { mutableStateOf(Pengingat.bolehNotifikasi(ctx)) }
    // bisa berubah di pengaturan HP selagi Receh terbuka
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { boleh = Pengingat.bolehNotifikasi(ctx) }
    fun pilihJam() {
        val j = vm.pengingat ?: LocalTime.of(20, 0)
        TimePickerDialog(ctx, R.style.Receh_Tanggal, { _, h, m -> vm.aturPengingat(LocalTime.of(h, m)) }, j.hour, j.minute, true).show()
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ditolak = !it; boleh = Pengingat.bolehNotifikasi(ctx); if (it) pilihJam() }
    Judul("Pengingat harian")
    val jam = vm.pengingat
    Menu(R.drawable.ic_bell, jam?.let { "Setiap hari pukul %02d.%02d".format(it.hour, it.minute) } ?: "Belum dinyalakan", if (jam == null) "Diingatkan mencatat sekali sehari" else "Tekan untuk ganti jam") {
        if (Pengingat.bolehNotifikasi(ctx)) pilihJam()
        else if (Build.VERSION.SDK_INT >= 33) izin.launch(Manifest.permission.POST_NOTIFICATIONS) else ditolak = true
    }
    if (!boleh && (ditolak || jam != null)) {
        T("Notifikasi Receh dimatikan di HP ini, jadi pengingatnya tidak akan muncul.", teks(13.sp, warna = W.Minus), Modifier.padding(top = 8.dp))
        Tombol("Buka pengaturan notifikasi", Modifier.padding(top = 8.dp).fillMaxWidth(), false) {
            ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
    }
    if (jam != null) Tombol("Matikan pengingat", Modifier.padding(top = 8.dp).fillMaxWidth(), false) { vm.aturPengingat(null) }
}

@Composable
private fun BagianData(vm: Vm, b: Buku) {
    val simpan = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(vm::cadangkan) }
    val buka = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::periksaCadangan) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::eksporCsv) }
    T("Semua catatan hanya ada di HP ini. Simpan cadangan sesekali, lalu taruh salinannya di luar HP.", teks(warna = W.Redup), Modifier.padding(top = 2.dp))
    Menu(R.drawable.ic_download_simple, "Simpan cadangan", vm.cadanganTerakhir?.let { "Terakhir: ${it.teks(vm.hariIni)}" } ?: "Belum pernah") { simpan.launch("receh-${vm.hariIni}.db") }
    Menu(R.drawable.ic_upload_simple, "Pulihkan cadangan", "Mengganti semua isi Receh") { buka.launch(arrayOf("*/*")) }
    Menu(R.drawable.ic_arrow_right, "Pindah dari Money Manager", "Masuk ke ${b.akun.nama}") { vm.lembar = Lembar.MulaiImpor }
    Menu(R.drawable.ic_file_csv, "Simpan untuk Excel", "Catatan ${b.akun.nama} dalam file CSV") { csv.launch("receh-${b.akun.nama.replace(Regex("[^\\p{L}\\p{N}]+"), "-")}-${vm.hariIni}.csv") }
}
