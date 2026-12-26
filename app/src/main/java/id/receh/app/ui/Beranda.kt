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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import java.time.LocalDate
import java.time.YearMonth

/** Ruang di bawah daftar supaya baris terakhir tidak tertutup menu. */
val BAWAH = 190.dp

@Composable
fun PilihBulan(vm: Vm) = Row(verticalAlignment = Alignment.CenterVertically) {
    TombolIkon(R.drawable.ic_caret_left, "Bulan sebelumnya", Modifier.offset(x = (-12).dp)) { vm.geserBulan(-1) }
    // tahun lain disingkat supaya tombol di kanannya tetap muat
    T(if (vm.bulan.year == vm.hariIni.year) vm.bulan.teks(vm.hariIni) else "${vm.bulan.bln()} ${vm.bulan.year}", teks(sempit(18, 20.dp), 600), Modifier.offset(x = (-10).dp).semantics { contentDescription = vm.bulan.teks(vm.hariIni) }, 1)
    TombolIkon(R.drawable.ic_caret_right, "Bulan berikutnya", Modifier.offset(x = (-8).dp), vm.bulan < YearMonth.from(vm.hariIni)) { vm.geserBulan(1) }
}

@Composable
fun Huruf(a: Akun, ukuran: Int = 30) = Box(Modifier.size(ukuran.dp).background(Color(a.warna), RoundedCornerShape((ukuran * .32f).dp)), Alignment.Center) {
    T(a.nama.take(1).uppercase() + (a.nama.takeLast(1).takeIf { it.single().isDigit() && a.nama.length > 1 } ?: ""), angka((ukuran * .47f).sp, 700, Color.White), baris = 1)
}

@Composable
fun TombolAkun(vm: Vm, b: Buku) = Row(
    Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = "Ganti akun", role = Role.Button) { vm.lembar = Lembar.GantiAkun }
        .semantics { contentDescription = "Akun ${b.akun.nama}" }.padding(start = 8.dp),
    Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
) { Huruf(b.akun); Ik(R.drawable.ic_caret_up_down, ukuran = 20.dp) }

@Composable
fun Beranda(vm: Vm, asli: Buku) {
    val b = remember(asli, vm.saring) { asli.saring(vm.saring) }
    val isi = remember(b, vm.bulan) { b.bulan(vm.bulan).filter { it.jenis != Jenis.Sesuai } }
    val keluar = remember(isi) { isi.jumlah(Jenis.Keluar) }
    val masuk = remember(isi) { isi.jumlah(Jenis.Masuk) }
    BackHandler(vm.tampilan != Tampilan.Harian) { vm.tampilan = Tampilan.Harian }
    key(vm.bulan, vm.tampilan) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
            item {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    PilihBulan(vm)
                    Row {
                        TombolIkon(R.drawable.ic_magnifying_glass, "Cari") { vm.lembar = Lembar.Cari }
                        TombolIkon(if (vm.saring.aktif) R.drawable.ic_funnel_fill else R.drawable.ic_funnel, "Filter", Modifier.offset(x = (-6).dp)) { vm.lembar = Lembar.Filter }
                        TombolAkun(vm, b)
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Tampilan.entries.forEach { t ->
                        val ya = t == vm.tampilan
                        Box(
                            Modifier.height(46.dp).clickable(role = Role.Tab) { vm.tampilan = t }.garisBawah(if (ya) W.Terang else Color.Transparent, 2.5.dp),
                            Alignment.Center,
                        ) { T(t.name, teks(sempit(15, 16.dp), if (ya) 600 else 500, if (ya) W.Tinta else W.Redup), baris = 1) }
                    }
                }
                TandaFilter(vm, asli)
                if (b.liburAktif != null) Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).arsir().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    T("Lagi libur sejak ${b.liburAktif.mulai.dayOfMonth} ${b.liburAktif.mulai.bln()}", teks(tebal = 500), Modifier.weight(1f))
                    Tombol("Akhiri") { vm.lembar = Lembar.AkhiriLibur }
                }
                Besar(keluar, Modifier.padding(top = 18.dp))
                Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                    T("Masuk", teks(warna = W.Redup)); T(rp(masuk), angka(15.sp, 600, W.Masuk), baris = 1)
                    Spacer(Modifier.width(12.dp))
                    T("Selisih", teks(warna = W.Redup)); T(rp(masuk - keluar), angka(15.sp, 600, if (masuk < keluar) W.Minus else W.Tinta), baris = 1)
                }
            }
            when (vm.tampilan) {
                Tampilan.Harian -> harian(vm, b, isi)
                Tampilan.Kalender -> item { Kalender(vm, b, isi) }
                Tampilan.Bulanan -> bulanan(vm, b)
                Tampilan.Total -> item { Total(vm, b, isi, keluar) }
                Tampilan.Tempel -> tempel(vm, b)
            }
        }
    }
}

private fun LazyListScope.harian(vm: Vm, b: Buku, isi: List<Catatan>) {
    if (b.catatan.isEmpty() && !vm.saring.aktif) {
        item {
            Column(Modifier.padding(top = 24.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp)) {
                T("Isi uangmu sekarang dulu", teks(17.sp, 600))
                T("Biar saldonya benar dari awal dan tidak langsung minus.", teks(warna = W.Redup), Modifier.padding(top = 4.dp, bottom = 14.dp))
                Tombol("Isi uang di ${b.dompet.first().nama}", Modifier.fillMaxWidth()) { vm.lembar = Lembar.Sesuaikan(b.dompet.first()) }
                Tombol("Pindah dari Money Manager", Modifier.padding(top = 9.dp).fillMaxWidth(), false, latar = W.Dasar) { vm.lembar = Lembar.MulaiImpor }
            }
        }
        return
    }
    item { Batang(vm, isi) }
    if (isi.isEmpty()) {
        item { Kosong(if (vm.saring.aktif) "Tidak ada yang cocok dengan filter di ${vm.bulan.teks(vm.hariIni)}" else if (b.sedangLibur(vm.bulan.atDay(1), vm.hariIni) || b.sedangLibur(vm.bulan.atEndOfMonth(), vm.hariIni)) "Libur, tidak dicatat" else "Belum ada catatan di ${vm.bulan.teks(vm.hariIni)}. Tekan + untuk mulai.", Modifier.padding(top = 20.dp)) }
        return
    }
    val hari = isi.groupBy { it.tgl }
    hari.entries.forEachIndexed { i, (tgl, c) ->
        item(key = "h$tgl") {
            Row(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                T(tgl.teks(vm.hariIni), teks(15.sp, 600))
                T(rp(c.jumlah(Jenis.Keluar)), angka(14.sp, 500, W.Redup))
            }
        }
        if (i == 0) item(key = "t$tgl") { Tumpukan(b, c, vm::buka) }
        else items(c, key = { it.id }) { Baris(b, it) { vm.buka(it) } }
    }
}

/** Batang pengeluaran per hari. Warnanya lembaran untuk pengeluaran terbesar hari itu. */
@Composable
private fun Batang(vm: Vm, isi: List<Catatan>) {
    val n = vm.bulan.lengthOfMonth()
    val hari = remember(isi) { isi.filter { it.jenis == Jenis.Keluar }.groupBy { it.tgl.dayOfMonth } }
    val maks = hari.values.maxOfOrNull { a -> a.sumOf { it.sen } }?.coerceAtLeast(1) ?: 1
    Row(Modifier.padding(top = 18.dp).fillMaxWidth().height(64.dp)) {
        for (d in 1..n) {
            val tgl = vm.bulan.atDay(d)
            val a = hari[d].orEmpty()
            val jumlah = a.sumOf { it.sen }
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable(interactionSource = null, indication = null, enabled = tgl <= vm.hariIni) { vm.lembar = Lembar.Hari(tgl) }
                    .semantics { contentDescription = "${tgl.teks(vm.hariIni)}, ${rp(jumlah)}" },
                Alignment.BottomCenter,
            ) {
                Box(Modifier.width(7.dp).height((56f * jumlah / maks).coerceAtLeast(4f).dp).background(if (a.isEmpty()) W.Garis else W.untuk(a.maxOf { it.sen }), RoundedCornerShape(4.dp)))
            }
        }
    }
    Row(Modifier.padding(top = 5.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
        listOf(1, 10, 20, n).forEach { T("$it", angka(13.sp, 500, W.Redup)) }
    }
}

@Composable
private fun Kalender(vm: Vm, b: Buku, isi: List<Catatan>) {
    val hari = remember(isi) { isi.filter { it.jenis == Jenis.Keluar }.groupBy({ it.tgl.dayOfMonth }, { it.sen }).mapValues { it.value.sum() } }
    val geser = vm.bulan.atDay(1).dayOfWeek.value - 1
    val n = vm.bulan.lengthOfMonth()
    Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(5.dp)) {
        Row { listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { T(it, teks(13.sp, warna = W.Redup).copy(textAlign = TextAlign.Center), Modifier.weight(1f)) } }
        for (w in 0 until (geser + n + 6) / 7) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (k in 0..6) {
                val d = w * 7 + k - geser + 1
                if (d !in 1..n) { Spacer(Modifier.weight(1f)); continue }
                val tgl = vm.bulan.atDay(d)
                val v = hari[d] ?: 0
                val lewat = tgl <= vm.hariIni
                val bentuk = RoundedCornerShape(9.dp)
                Column(
                    Modifier.weight(1f).height(62.dp)
                        .then(
                            when {
                                v > 0 -> Modifier.uang(W.untuk(v), bentuk, 62f)
                                !lewat -> Modifier.clip(bentuk)
                                b.sedangLibur(tgl, vm.hariIni) -> Modifier.clip(bentuk).arsir()
                                else -> Modifier.clip(bentuk).background(W.Sel)
                            },
                        )
                        .then(if (tgl == vm.hariIni) Modifier.border(2.dp, W.Terang, bentuk) else Modifier)
                        .clickable(lewat) { vm.lembar = Lembar.Hari(tgl) }.semantics(true) { contentDescription = "${tgl.teks(vm.hariIni)}, ${rp(v)}" }.padding(vertical = 6.dp),
                    Arrangement.SpaceBetween, Alignment.CenterHorizontally,
                ) {
                    T("$d", angka(13.sp, 500, if (lewat) W.Tinta else W.Mati))
                    if (v > 0) T(ribuan(v), angka(15.sp, 600), baris = 1)
                }
            }
        }
        T("Pengeluaran per hari dalam ribuan. Arsiran berarti libur.", teks(warna = W.Redup), Modifier.padding(top = 10.dp))
    }
}

private fun LazyListScope.bulanan(vm: Vm, b: Buku) {
    val awal = b.pertama?.let(YearMonth::from) ?: return item { Kosong("Belum ada catatan", Modifier.padding(top = 20.dp)) }
    val kini = YearMonth.from(vm.hariIni)
    items(generateSequence(kini) { it.minusMonths(1) }.takeWhile { it >= awal }.toList()) { m ->
        val c = b.bulan(m).filter { it.jenis != Jenis.Sesuai }
        val o = c.jumlah(Jenis.Keluar)
        val i = c.jumlah(Jenis.Masuk)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).garisBawah().clickable(role = Role.Button) { vm.bulan = m; vm.tampilan = Tampilan.Harian },
            Arrangement.spacedBy(18.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                T(m.bln() + if (m.year == kini.year) "" else " ${m.year}", teks(15.sp, 600))
                if (c.isEmpty()) T(if (b.sedangLibur(m.atDay(15), vm.hariIni)) "Libur, tidak dicatat" else "Tidak ada catatan", teks(13.sp, warna = W.Redup))
            }
            if (c.isNotEmpty()) {
                T(plus(i), angka(15.sp, 500, W.Masuk), baris = 1)
                Column(horizontalAlignment = Alignment.End) {
                    T(rp(o), angka(16.sp, 600), baris = 1)
                    T(rp(i - o), angka(13.sp, 500, if (i < o) W.Minus else W.Redup), baris = 1)
                }
            }
        }
    }
}

@Composable
private fun Total(vm: Vm, b: Buku, isi: List<Catatan>, keluar: Long) = Column(Modifier.padding(top = 10.dp)) {
    val r = remember(b, vm.bulan, vm.hariIni) { ringkas(b, vm.bulan, vm.hariIni) }
    val lalu = b.bulan(vm.bulan.minusMonths(1)).jumlah(Jenis.Keluar)
    listOf(
        "Rata-rata per hari" to rp(r.rata / 100 * 100),
        "Hari libur, tidak dihitung" to "${r.hariLibur} hari",
        "Dibanding bulan lalu" to if (lalu > 0) "${keluar * 100 / lalu}%" else "Tidak ada data",
        "Dipindah antar dompet" to rp(isi.jumlah(Jenis.Transfer)),
        "Jumlah catatan" to "${isi.size}",
    ).forEach { (k, v) ->
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).garisBawah(), Arrangement.SpaceBetween, Alignment.CenterVertically) { T(k); T(v, angka()) }
    }
}

private fun LazyListScope.tempel(vm: Vm, b: Buku) {
    items(b.tempel, key = { it.id }) { t ->
        Row(
            Modifier.padding(top = 10.dp).fillMaxWidth().uang(if (b.tempel.indexOf(t) % 2 == 0) W.Lembar[0] else W.Lembar[4], RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { vm.lembar = Lembar.IsiTempel(t) }.padding(16.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) { Ik(R.drawable.ic_push_pin, ukuran = 20.dp); T(t.teks, teks(15.sp, 500)) }
    }
    item { TombolPutus("Tambah catatan tempel") { vm.lembar = Lembar.IsiTempel(null) } }
}

@Composable
fun TombolPutus(s: String, klik: () -> Unit) = Row(
    Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).putus().clickable(role = Role.Button, onClick = klik).padding(16.dp),
    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) { Ik(R.drawable.ic_plus, ukuran = 18.dp); T(s, teks(15.sp, 500)) }
