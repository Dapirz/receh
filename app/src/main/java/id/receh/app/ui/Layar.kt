package id.receh.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import java.time.LocalDate
import java.time.LocalTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.YearMonth

/** Judul waktu di Statistik: bulan, tahun, atau dua tanggal yang bisa diganti. */
@Composable
private fun PilihWaktu(vm: Vm, m: Modifier = Modifier) = when (vm.jangka) {
    Jangka.Tahun -> Panah("${vm.bulan.year}", "${vm.bulan.year}", tr("Tahun sebelumnya", "Previous year"), tr("Tahun berikutnya", "Next year"), vm.bulan.year < vm.hariIni.year, m, vm::geserTahun)
    Jangka.Bebas -> T(tr("Rentang bebas", "Custom range"), teks(sempit(18, 20.dp), 600), m, 1)
    else -> PilihBulan(vm, m)
}

private fun Vm.sebutWaktu() = when (jangka) {
    Jangka.Bulan -> tr("di ${bulan.teks(hariIni)}", "in ${bulan.teks(hariIni)}")
    Jangka.Tahun -> tr("sepanjang ${bulan.year}", "in ${bulan.year}")
    Jangka.Bebas -> (java.time.temporal.ChronoUnit.DAYS.between(dari, sampai).toInt() + 1).let { tr("dalam ${ribu(it)} hari", "in ${ribu(it)} ${if (it == 1) "day" else "days"}") }
    Jangka.Minggu -> if (rentang.second == hariIni) tr("dalam 7 hari terakhir", "in the last 7 days") else tr("di minggu terakhir ${bulan.teks(hariIni)}", "in the last week of ${bulan.teks(hariIni)}")
}

/** Catatan bernilai di rentang yang dipilih. Yang nol dibuang karena tidak punya bagian di grafik. */
@Composable
private fun isiRentang(vm: Vm, b: Buku, jenis: Jenis, kategori: Long? = null): List<Catatan> {
    val (dari, sampai) = vm.rentang
    return remember(b, dari, sampai, jenis, kategori) { b.catatan.filter { it.jenis == jenis && it.sen > 0 && it.tgl in dari..sampai && (kategori == null || it.kategori == kategori) } }
}

/** Rincian datang dari kanan, dan keluar ke arah yang sama. */
private fun masukRincian(ya: Boolean): ContentTransform {
    val arah = if (ya) 1 else -1
    return fadeIn(tween(200, 40)) + slideInHorizontally(tween(320, easing = Halus)) { arah * it / 8 } togetherWith fadeOut(tween(90)) + slideOutHorizontally(tween(320, easing = Halus)) { -arah * it / 16 }
}

@Composable
fun Statistik(vm: Vm, b: Buku) {
    // posisi gulir daftar tetap ada saat kembali dari rincian
    val daftar = rememberLazyListState()
    AnimatedContent(
        vm.rincian,
        transitionSpec = { masukRincian(targetState != null) },
        label = "rincian",
        // memilih sub hanya menyaring isinya, bukan pindah layar
        contentKey = { if (it is Rinci.Kategori) it.id else it },
    ) { r ->
        val k = (r as? Rinci.Kategori)?.let { b.kategori(it.id) }
        val tag = (r as? Rinci.Tag)?.nama?.takeIf { it in b.tag }
        if (k != null) Rincian(vm, b, k, r.sub) else if (tag != null) RincianTag(vm, b, tag) else RingkasanStatistik(vm, b, daftar)
    }
}

/** Dihitung sekali per rentang, bukan tiap bingkai animasi. [pita]: warna lembaran dan jumlahnya. */
internal data class Kelompok(val kategori: Kategori, val n: Int, val jumlah: Long, val pita: List<Pair<Int, Float>>)

internal fun kelompokkan(b: Buku, isi: List<Catatan>) = isi.groupBy { it.kategori }.mapNotNull { (k, c) ->
    b.kategori(k)?.let { Kelompok(it, c.size, c.sumOf { it.sen }, pita(c)) }
}.sortedByDescending { it.jumlah }

private fun pita(c: List<Catatan>) = c.groupBy { lembarUntuk(it.sen) }.toSortedMap().map { (w, a) -> w to a.sumOf { it.sen }.toFloat() }

/** Lembaran mana untuk jumlah sebesar apa. */
@Composable
internal fun ArtiWarna() = FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(13.dp), Arrangement.spacedBy(6.dp)) {
    LEMBAR.forEachIndexed { i, (v, _) ->
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(15.dp, 9.dp).background(W.Lembar[i], RoundedCornerShape(2.dp))); T(tr("${v / 1000} rb", "${v / 1000}k"), teks(13.sp, warna = W.Redup))
        }
    }
}

@Composable
internal fun BarisKelompok(isi: Kelompok, maks: Long, semua: Long, naik: State<Float>, m: Modifier = Modifier, klik: () -> Unit) {
    val (k, n, jumlah, pita) = isi
    val lebar = animateFloatAsState((jumlah.toFloat() / maks).coerceIn(.03f, 1f), tween(420, easing = Halus), label = "lebar")
    Row(
        m.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = klik).padding(vertical = 4.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        GambarKategori(k.ikon, 36.dp)
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    T(k.nama, teks(15.sp, 600), Modifier.weight(1f, false), 1)
                    T(tr("$n kali", "${n}x") + ", ${teksPersen(jumlah, semua)}", teks(13.sp, warna = W.Redup), baris = 1)
                }
                T(rp(jumlah), angka(), baris = 1)
            }
            Row(Modifier.padding(top = 6.dp).selebar(lebar).memanjang(naik).height(20.dp), Arrangement.spacedBy(2.dp)) {
                pita.forEach { (w, a) -> Box(Modifier.weight(a).fillMaxHeight().uang(W.Lembar[w], RoundedCornerShape(3.dp), 60f)) }
            }
        }
    }
}

@Composable
private fun RingkasanStatistik(vm: Vm, b: Buku, daftar: LazyListState) {
    val ctx = LocalContext.current
    val masuk = vm.statistik == Jenis.Masuk
    val sebutan = if (masuk) tr("pemasukan", "income") else tr("pengeluaran", "spending")
    val isi = isiRentang(vm, b, vm.statistik)
    val semua = isi.sumOf { it.sen }
    val kelompok = remember(isi) {
        kelompokkan(b, isi)
    }
    val maks = kelompok.firstOrNull()?.jumlah ?: 1
    val naik = tumbuh()
    LazyColumn(Modifier.fillMaxSize(), daftar, PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item("atas") {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                PilihWaktu(vm, Modifier.weight(1f))
                Pilihan(listOf(tr("Keluar", "Expense") to !masuk, tr("Masuk", "Income") to masuk), Modifier.width(168.dp)) { vm.statistik = if (it == 0) Jenis.Keluar else Jenis.Masuk }
            }
            Pilihan(Jangka.entries.map { it.judul to (it == vm.jangka) }, Modifier.padding(top = 8.dp).fillMaxWidth()) { vm.jangka = Jangka.entries[it] }
            if (vm.jangka == Jangka.Bebas) Row(Modifier.padding(top = 8.dp).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                TombolTanggal(tr("Dari", "From"), vm.dari, vm, Modifier.weight(1f)) { pilihTanggal(ctx, vm.dari, vm.sampai) { vm.dari = it } }
                TombolTanggal(tr("Sampai", "To"), vm.sampai, vm, Modifier.weight(1f)) { pilihTanggal(ctx, vm.sampai, vm.hariIni, vm.dari) { vm.sampai = it } }
            }
            val atas = kelompok.firstOrNull()
            Berganti(
                if (atas == null) tr("Belum ada $sebutan", "No $sebutan yet") else tr("${atas.kategori.nama} paling besar, ${persen(maks, semua)}% dari $sebutan", "${atas.kategori.nama} is the largest, ${persen(maks, semua)}% of $sebutan"),
                angka(27.sp, 700), Modifier.padding(top = 16.dp),
            )
            Berganti("Rp ${rp(semua)} ${vm.sebutWaktu()}", teks(warna = W.Redup), Modifier.padding(top = 6.dp))
        }
        items(kelompok, key = { it.kategori.id }) { k -> BarisKelompok(k, maks, semua, naik, Modifier.animateItem()) { vm.rincian = Rinci.Kategori(k.kategori.id) } }
        item("bawah") {
          Column(Modifier.animateItem()) {
            if (isi.isNotEmpty()) {
                T(tr("Warna batang menunjukkan besar tiap catatan", "Bar colours show the size of each entry"), teks(13.sp, warna = W.Redup), Modifier.padding(top = 20.dp))
                ArtiWarna()
                val kecil = isi.filter { it.sen < 20_000_00 }
                if (kecil.isNotEmpty() && !masuk) Column(Modifier.padding(top = 20.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp, 16.dp)) {
                    T(tr("${kecil.size} dari ${isi.size} pengeluaran di bawah Rp\u00a020.000", "${kecil.size} of ${isi.size} expenses are under Rp\u00a020.000"), teks(15.sp, 600))
                    T(tr("Kalau dijumlah jadi Rp\u00a0${rp(kecil.sumOf { it.sen })}, atau ${kecil.sumOf { it.sen } * 100 / semua}% dari total.", "Together they make Rp\u00a0${rp(kecil.sumOf { it.sen })}, or ${kecil.sumOf { it.sen } * 100 / semua}% of the total."), teks(warna = W.Redup), Modifier.padding(top = 3.dp))
                }
            }
            DaftarTag(vm, b)
            if (vm.jangka != Jangka.Bebas) Judul(if (vm.jangka == Jangka.Tahun) tr("Per bulan di ${vm.bulan.year}", "By month in ${vm.bulan.year}") else tr("Enam bulan terakhir", "Last six months"))
            Bulanan(vm, b, vm.statistik, null)
          }
        }
    }
}

@Composable
private fun Bulanan(vm: Vm, b: Buku, jenis: Jenis, kategori: Long?, sub: Long? = null) {
    if (vm.jangka == Jangka.Bebas) return
    val setahun = vm.jangka == Jangka.Tahun
    val kini = YearMonth.from(vm.hariIni)
    val akhir = akhirGrafik(vm.akhirGrafik, vm.bulan, kini)
    SideEffect { vm.akhirGrafik = akhir }
    val isi = remember(b, if (setahun) vm.bulan.year else akhir, jenis, kategori, sub, setahun) {
        val bulan = if (setahun) (1..12).map { YearMonth.of(vm.bulan.year, it) } else (5 downTo 0).map { akhir.minusMonths(it.toLong()) }
        bulan.map { m -> m to b.bulan(m).filter { it.jenis == jenis && (kategori == null || it.kategori == kategori) && it.milikSub(sub) }.sumOf { it.sen } }
    }
    val maks = isi.maxOf { it.second }.coerceAtLeast(1)
    // posisi batangnya tetap supaya bulan lain tetap bisa ditekan, jadi ganti bulan ditandai semua batang turun lalu naik lagi
    val naik = remember { Animatable(0f) }
    LaunchedEffect(vm.bulan, jenis) {
        if (naik.value > .5f) naik.animateTo(.5f, tween(110))
        naik.animateTo(1f, tween(460, easing = Halus))
    }
    T(if (setahun) tr("Ketuk bulannya untuk melihat isinya", "Tap a month to see what's in it") else tr("dalam ribuan rupiah", "in thousands of rupiah"), teks(13.sp, warna = W.Redup))
    Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(164.dp), Arrangement.spacedBy(if (setahun) 5.dp else 10.dp), Alignment.Bottom) {
        isi.forEach { (m, v) ->
            val ya = m == vm.bulan && !setahun
            val tinggi = animateFloatAsState(((if (setahun) 130f else 108f) * v / maks).coerceAtLeast(3f), tween(420, easing = Halus), label = "tinggi")
            val warna = animateColorAsState(if (ya || setahun && v == maks) W.Terang else W.Garis, tween(260), label = "warna")
            val libur = tr("libur", "off").takeIf { v == 0L && b.sedangLibur(m.atDay(15), vm.hariIni) }
            // dua belas kolom terlalu sempit untuk angka, jadi angkanya dibacakan dan muncul setelah diketuk.
            // setinggi grafiknya, supaya batang yang pendek juga gampang ditekan
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp)).clickable(m <= kini, role = Role.Button) { vm.bulan = m; if (setahun) vm.jangka = Jangka.Bulan }
                    .semantics(true) { contentDescription = "${m.teks(vm.hariIni)}, ${libur ?: rp(v)}"; if (!setahun) selected = ya },
                Arrangement.spacedBy(5.dp, Alignment.Bottom), Alignment.CenterHorizontally,
            ) {
                if (!setahun) T(libur ?: ribuan(v), angka(13.sp, if (ya) 600 else 500, if (ya) W.Tinta else W.Redup), baris = 1)
                // tingginya dibaca saat menata, supaya isinya tidak disusun ulang tiap bingkai
                Box(
                    Modifier.fillMaxWidth().layout { m, k -> val t = (tinggi.value * naik.value).coerceAtLeast(3f).dp.roundToPx(); m.measure(k.copy(minHeight = t, maxHeight = t)).let { layout(it.width, t) { it.place(0, 0) } } }
                        .drawBehind { drawRoundRect(warna.value, cornerRadius = CornerRadius(6.dp.toPx())) },
                )
                T(if (setahun) m.bln().take(1) else m.bln(), teks(13.sp, if (ya) 600 else 400, if (ya) W.Tinta else W.Redup))
            }
        }
    }
}

@Composable
private fun TombolTanggal(label: String, tgl: LocalDate, vm: Vm, m: Modifier, klik: () -> Unit) = Column(
    m.heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(W.Naik).clickable(role = Role.Button, onClick = klik).padding(14.dp, 8.dp),
) { T(label, teks(13.sp, warna = W.Redup)); T(tgl.teks(vm.hariIni), teks(15.sp, 600), baris = 1) }

private fun Catatan.milikSub(s: Long?) = s == null || (sub ?: TANPA_SUB) == s

/** Satu sub dengan bagiannya dari [total]. Warna batangnya sama artinya dengan di halaman depan Statistik. */
@Composable
private fun BarisSub(nama: String, isi: List<Catatan>, total: Long, naik: State<Float>, dipilih: Boolean, jelas: Boolean, klik: () -> Unit) {
    val jumlah = isi.sumOf { it.sen }
    val pita = remember(isi) { pita(isi) }
    val lebar = animateFloatAsState((jumlah.toFloat() / total.coerceAtLeast(1)).coerceIn(.02f, 1f), tween(420, easing = Halus), label = "lebar")
    val terang = animateFloatAsState(if (jelas) 1f else .4f, tween(260, easing = Halus), label = "terang")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.RadioButton, onClick = klik).semantics { selected = dipilih }.padding(vertical = 8.dp),
        Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                T(nama, teks(15.sp, if (dipilih) 700 else 500), Modifier.weight(1f, false), 1)
                T(teksPersen(jumlah, total), teks(13.sp, warna = W.Redup), baris = 1)
            }
            T(rp(jumlah), angka(15.sp), baris = 1)
        }
        Row(Modifier.selebar(lebar).memanjang(naik).height(14.dp).graphicsLayer { alpha = terang.value }, Arrangement.spacedBy(2.dp)) {
            pita.forEach { (w, a) -> Box(Modifier.weight(a).fillMaxHeight().uang(W.Lembar[w], RoundedCornerShape(3.dp), 60f)) }
        }
    }
}

@Composable
private fun Rincian(vm: Vm, b: Buku, k: Kategori, pilihan: Long?) {
    BackHandler { vm.rincian = null }
    val semua = isiRentang(vm, b, k.jenis, k.id)
    // kategori tanpa sub tampil seperti biasa
    val bagian = remember(b, semua) { if (b.subDari(k.id).isEmpty()) emptyList() else perSub(b, semua) }
    // sub yang dipilih bisa saja tidak ada isinya di bulan lain
    val sub = pilihan?.takeIf { p -> bagian.any { (it.sub?.id ?: TANPA_SUB) == p } }
    val isi = remember(semua, sub) { semua.filter { it.milikSub(sub) } }
    val jumlah = remember(isi) { isi.sumOf { it.sen } }
    val naik = tumbuh()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                TombolIkon(R.drawable.ic_arrow_left, tr("Kembali", "Back"), Modifier.offset(x = (-12).dp)) { vm.rincian = null }
                PilihWaktu(vm)
            }
            Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                GambarKategori(k.ikon, 48.dp)
                Column { T(if (sub == TANPA_SUB) tr("${k.nama}, tanpa sub", "${k.nama}, no subcategory") else b.namaKategori(k.id, sub), teks(17.sp, 600)); BesarBergulir(jumlah, sebelum(jumlah), ukuran = 34) }
            }
            Spacer(Modifier.height(18.dp))
            Bulanan(vm, b, k.jenis, k.id, sub)
            if (bagian.isNotEmpty()) Column(Modifier.padding(top = 20.dp)) {
                val total = semua.sumOf { it.sen }
                fun buka(s: Long?) { vm.rincian = Rinci.Kategori(k.id, s) }
                BarisSub(tr("Semua", "All"), semua, total, naik, sub == null, sub == null) { buka(null) }
                bagian.forEach { g ->
                    val id = g.sub?.id ?: TANPA_SUB
                    BarisSub(g.sub?.nama ?: tr("Tanpa sub", "No subcategory"), semua.filter { it.milikSub(id) }, total, naik, sub == id, sub == null || sub == id) { buka(if (sub == id) null else id) }
                }
            }
            if (isi.isEmpty()) Kosong(tr("Tidak ada ${vm.sebutWaktu()}", "Nothing ${vm.sebutWaktu()}"), Modifier.padding(top = 20.dp))
        }
        isi.groupBy { it.tgl }.forEach { (tgl, c) ->
            item("h$tgl", "hari") { T(tgl.teks(vm.hariIni), teks(15.sp, 600), Modifier.animateItem().padding(top = 22.dp, bottom = 2.dp)) }
            items(c, key = { it.id }, contentType = { "catatan" }) { Box(Modifier.animateItem()) { Baris(b, it) { vm.buka(it) } } }
        }
    }
}

@Composable
fun Saldo(vm: Vm, b: Buku) {
    val daftar = rememberLazyListState()
    AnimatedContent(vm.rincian == Rinci.Saldo, transitionSpec = { masukRincian(targetState) }, label = "saldo") { grafik ->
        if (grafik) GrafikSaldo(vm, b) else DaftarDompet(vm, b, daftar)
    }
}

@Composable
private fun DaftarDompet(vm: Vm, b: Buku, daftar: LazyListState) = LazyColumn(Modifier.fillMaxSize(), daftar, contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
    val total = b.saldo.values.sum()
    val sesuai = b.catatan.filter { it.jenis == Jenis.Sesuai }
    item {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            T(tr("Saldo", "Balance"), teks(18.sp, 600), Modifier.weight(1f), 1)
            TombolIkon(R.drawable.ic_trend_up, tr("Perjalanan saldo", "Balance trend")) { vm.rincian = Rinci.Saldo }
            val tutup = Nominal.tutup
            TombolIkon(if (tutup) R.drawable.ic_eye_slash else R.drawable.ic_eye, if (tutup) tr("Tampilkan nominal", "Show amounts") else tr("Sembunyikan nominal", "Hide amounts")) { vm.sembunyikanNominal(!tutup) }
            TombolAkun(vm, b)
        }
        val dari = remember(b.akun.id, total) { vm.saldoTerlihat[b.akun.id] }
        LaunchedEffect(b.akun.id, total) { vm.saldoTerlihat[b.akun.id] = total }
        BesarBergulir(total, dari, Modifier.padding(top = 14.dp), warna = if (total < 0) W.Minus else W.Tinta)
        T(tr("uang ${b.akun.nama} sekarang", "in ${b.akun.nama} now"), teks(warna = W.Redup), Modifier.padding(top = 4.dp))
        if (b.totalTitip > 0) T(tr("${rp(total - b.totalTitip)} uangmu, ${rp(b.totalTitip)} titipan", "${rp(total - b.totalTitip)} yours, ${rp(b.totalTitip)} held for others"), teks(tebal = 500), Modifier.padding(top = 4.dp))
        b.dompetAktif.firstOrNull { (b.saldo[it.id] ?: 0) < 0 }?.let {
            Column(Modifier.padding(top = 18.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp, 16.dp)) {
                T(tr("${it.nama} minus", "${it.nama} is negative"), teks(15.sp, 600, W.Minus))
                T(tr("Biasanya ada pemasukan yang lupa dicatat. Hitung uangmu yang asli, lalu tekan Sesuaikan.", "Usually some income wasn't recorded. Count your actual money, then tap Adjust."), m = Modifier.padding(top = 3.dp))
            }
        }
    }
    items(b.dompetAktif, key = { "d${it.id}" }) { d ->
        Column(
            Modifier.animateItem().padding(top = 12.dp).fillMaxWidth().uang(W.DompetWarna[b.dompet.indexOf(d) % W.DompetWarna.size], RoundedCornerShape(20.dp), 120f)
                .clickable(onClickLabel = tr("Ubah dompet", "Edit wallet")) { vm.lembar = Lembar.IsiDompet(d) }.padding(18.dp, 14.dp, 14.dp, 16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                T(d.nama, teks(16.sp, 600, W.DiUang), Modifier.weight(1f), 1)
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(15.dp)).background(Color.Black.copy(.28f)).clickable(role = Role.Button) { vm.lembar = Lembar.Sesuaikan(d) }.padding(horizontal = 16.dp),
                    Alignment.Center,
                ) { T(tr("Sesuaikan", "Adjust"), teks(15.sp, 600, W.DiUang)) }
            }
            T(rp(b.saldo[d.id] ?: 0), angka(27.sp, 700, W.DiUang), Modifier.padding(top = 8.dp), 1)
        }
    }
    item("bawah") {
      Column(Modifier.animateItem()) {
        if (b.talangan.isNotEmpty()) KartuTalangan(vm, b)
        if (b.titipan.isNotEmpty()) KartuTitipan(vm, b)
        TombolPutus(tr("Tambah dompet", "Add wallet")) { vm.lembar = Lembar.IsiDompet(null) }
        if (b.titipan.isEmpty()) TombolPutus(tr("Catat uang titipan", "Record money held for someone")) { vm.lembar = Lembar.IsiTitipan(JenisTitip.Masuk) }
        if (b.dompetSembunyi.isNotEmpty()) {
            Judul(tr("Disembunyikan", "Hidden"))
            T(tr("Tekan untuk memunculkannya lagi. Riwayatnya tetap ada.", "Tap to bring it back. Its history stays."), teks(warna = W.Redup), Modifier.padding(top = 2.dp, bottom = 4.dp))
            b.dompetSembunyi.forEach { d ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = tr("Munculkan", "Bring back"), role = Role.Button) { vm.sembunyikanDompet(d, false) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Ik(R.drawable.ic_wallet, W.Redup); T(d.nama, teks(warna = W.Redup), baris = 1)
                }
            }
        }
        Judul(tr("Riwayat penyesuaian", "Adjustment history"))
        if (sesuai.isEmpty()) T(tr("Belum ada. Tekan Sesuaikan untuk mengisi saldo awal.", "None yet. Tap Adjust to set an opening balance."), teks(warna = W.Redup))
      }
    }
    items(sesuai, key = { it.id }) { c ->
        Row(
            Modifier.animateItem().fillMaxWidth().heightIn(min = 58.dp).garisBawah().clickable(role = Role.Button) { vm.lembar = Lembar.Penyesuaian(c) },
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            Column { T(c.nama); T("${c.tgl.teks(vm.hariIni)}, ${b.namaDompet(c.dompet)}", teks(13.sp, warna = W.Redup)) }
            T(plus(c.sen), angka(), baris = 1)
        }
    }
}

@Composable
fun DaftarAkun(vm: Vm, b: Buku, latar: Color) {
  vm.akun.forEach { (a, n) ->
    Row(
        Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(latar)
            .clickable(role = Role.RadioButton) { if (a.id == b.akun.id) vm.lembar = null else vm.pilihAkun(a.id) }.semantics { selected = a.id == b.akun.id }.padding(start = 14.dp, end = 4.dp),
        Arrangement.spacedBy(13.dp), Alignment.CenterVertically,
    ) {
        Huruf(a, 40)
        Column(Modifier.weight(1f)) { T(a.nama, teks(15.sp, 600), baris = 1); T(catatan(n), teks(13.sp, warna = W.Redup)) }
        if (a.id == b.akun.id) Ik(R.drawable.ic_check, label = tr("Dipakai", "In use"))
        TombolIkon(R.drawable.ic_pencil, tr("Atur ${a.nama}", "Edit ${a.nama}")) { vm.lembar = Lembar.AturAkun(a) }
    }
  }
  if (vm.akun.size < Data.MAKS_AKUN) TombolPutus(tr("Tambah akun", "Add account")) { vm.tambahAkun() }
}

/** Baris menu di Lainnya. */
@Composable
internal fun Menu(ikon: Int, judul: String, isi: String, klik: () -> Unit) = Row(
    Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(16.dp)).background(W.Naik).clickable(role = Role.Button, onClick = klik).padding(16.dp, 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) { Ik(ikon); Column { T(judul, teks(15.sp, 600)); T(isi, teks(13.sp, warna = W.Redup)) } }

@Composable
fun Lain(vm: Vm, b: Buku) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 0.dp, 20.dp, BAWAH)) {
    Box(Modifier.height(48.dp), Alignment.CenterStart) { T(tr("Lainnya", "More"), teks(18.sp, 600)) }
    Judul(tr("Akun", "Accounts"), Modifier.offset(y = (-12).dp))
    T(tr("Catatan, saldo, dan saran tiap akun terpisah, paling banyak ${Data.MAKS_AKUN}. Tekan pensil untuk ganti nama, mengosongkan, atau menghapus.", "Each account has its own entries, balance and suggestions, up to ${Data.MAKS_AKUN}. Tap the pencil to rename, clear or delete one."), teks(warna = W.Redup), Modifier.offset(y = (-10).dp))
    DaftarAkun(vm, b, W.Naik)
    Judul(tr("Pencatatan", "Recording"))
    Menu(R.drawable.ic_receipt, tr("Atur kategori", "Manage categories"), tr("Ganti nama, ikon, dan urutan", "Change names, icons and order")) { vm.lembar = Lembar.AturKategori(Jenis.Keluar) }
    Menu(R.drawable.ic_tag, tr("Atur tag", "Manage tags"), b.semuaTag().size.let { if (it == 0) tr("Belum ada", "None yet") else tr("$it tag", if (it == 1) "1 tag" else "$it tags") }) { vm.lembar = Lembar.DaftarTag }
    Menu(R.drawable.ic_repeat, tr("Catatan berulang", "Recurring entries"), if (b.ulang.isEmpty()) tr("Belum ada", "None yet") else tr("${b.ulang.size} berjalan", "${b.ulang.size} active")) { vm.lembar = Lembar.DaftarUlang }
    BagianPengingat(vm)
    Judul("Data")
    BagianData(vm, b)
    Judul(tr("Warna tema", "Theme colour"))
    (Tema.bawaan + vm.warnaSendiri.hari(vm.hariIni).tema()).chunked(3).forEach { baris ->
        Row(Modifier.padding(top = 10.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
            baris.forEach { t ->
                val ya = t.nama == W.tema.nama
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(role = Role.RadioButton) {
                        if (t.nama == WarnaSendiri.NAMA) { vm.warnai(vm.warnaSendiri); vm.simpanWarna(); vm.lembar = Lembar.AturWarna } else vm.pilihTema(t)
                    }.semantics(true) { selected = ya },
                    Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.fillMaxWidth().height(72.dp).background(t.dasar, RoundedCornerShape(16.dp)).border(if (ya) 2.dp else 1.dp, if (ya) W.Terang else W.Garis, RoundedCornerShape(16.dp)).padding(9.dp)) {
                        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(20.dp).background(t.naik, RoundedCornerShape(7.dp)))
                        if (ya) Ik(R.drawable.ic_check, t.terang, 20.dp)
                        if (t.nama == WarnaSendiri.NAMA) Box(Modifier.align(Alignment.TopEnd).size(20.dp).background(Brush.sweepGradient((0..6).map { warnaSeterang(it * 60f, .8f, .4f) }), CircleShape))
                    }
                    T(t.judul, teks(13.sp, if (ya) 600 else 400, if (ya) W.Tinta else W.Redup).copy(textAlign = TextAlign.Center))
                }
            }
        }
    }
    Judul("Liquid glass")
    T(when (vm.kaca) {
        Kaca.Bening -> tr("Menu bawah dan tombol tambah bening seperti kaca.", "The bottom menu and add button look like clear glass.")
        Kaca.Buram -> tr("Hanya menu bawah yang memakai kaca, dan isinya lebih samar.", "Only the bottom menu is glass, and what's behind it is more blurred.")
        Kaca.Mati -> tr("Menu bawah polos. Paling ringan untuk HP.", "The bottom menu is solid. Lightest on your phone.")
    }, teks(warna = W.Redup), Modifier.padding(top = 2.dp))
    Pilihan(Kaca.entries.map { it.judul to (it == vm.kaca) }, Modifier.padding(top = 10.dp).fillMaxWidth()) { vm.pilihKaca(Kaca.entries[it]) }
    Judul("Bahasa / Language")
    val kode = listOf(null, "id", "en")
    Pilihan(listOf(tr("Ikuti HP", "Phone"), "Indonesia", "English").mapIndexed { i, s -> s to (kode[i] == Bahasa.pilihan) }, Modifier.padding(top = 10.dp).fillMaxWidth()) { vm.pilihBahasa(kode[it]) }
    Judul(tr("Mode libur", "Holiday mode"))
    T(tr("Nyalakan saat pulang ke rumah atau libur semester. Pengingat berhenti dan hari libur tidak ikut dihitung ke rata-rata.", "Turn it on when you go home or on a break. Reminders stop and those days don't count towards your average."), teks(warna = W.Redup), Modifier.padding(top = 2.dp, bottom = 12.dp))
    if (b.liburAktif == null) Tombol(tr("Mulai libur hari ini", "Start holiday today"), Modifier.fillMaxWidth(), false) { vm.mulaiLibur() }
    else Tombol(tr("Akhiri libur", "End holiday"), Modifier.fillMaxWidth()) { vm.lembar = Lembar.AkhiriLibur }
    BagianKunci(vm)
    Judul(tr("Dibuat dengan", "Made with"))
    T(tr("Ikon Fluent Emoji dari Microsoft (MIT) dan Phosphor Icons (MIT). Huruf Anybody dan Onest (OFL). Efek kaca dari AndroidLiquidGlass oleh Kyant (Apache 2.0), lewat Artefact oleh Chethan616.", "Fluent Emoji icons by Microsoft (MIT) and Phosphor Icons (MIT). Anybody and Onest typefaces (OFL). Glass effect from AndroidLiquidGlass by Kyant (Apache 2.0), via Artefact by Chethan616."), teks(13.sp, warna = W.Redup), Modifier.padding(top = 2.dp))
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
        TimePickerDialog(Bahasa.konteks(ctx, gayaTanggal()), gayaTanggal(), { _, h, m -> vm.aturPengingat(LocalTime.of(h, m)) }, j.hour, j.minute, true).show()
    }
    val izin = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ditolak = !it; boleh = Pengingat.bolehNotifikasi(ctx); if (it) pilihJam() }
    Judul(tr("Pengingat harian", "Daily reminder"))
    val jam = vm.pengingat
    Menu(R.drawable.ic_bell, jam?.let { tr("Setiap hari pukul %02d.%02d", "Every day at %02d:%02d").format(it.hour, it.minute) } ?: tr("Belum dinyalakan", "Off"), if (jam == null) tr("Diingatkan mencatat sekali sehari", "A nudge to record, once a day") else tr("Tekan untuk ganti jam", "Tap to change the time")) {
        if (Pengingat.bolehNotifikasi(ctx)) pilihJam()
        else if (Build.VERSION.SDK_INT >= 33) izin.launch(Manifest.permission.POST_NOTIFICATIONS) else ditolak = true
    }
    if (!boleh && (ditolak || jam != null)) {
        T(tr("Notifikasi Receh dimatikan di HP ini, jadi pengingatnya tidak akan muncul.", "Notifications for Receh are off on this phone, so the reminder won't show."), teks(13.sp, warna = W.Minus), Modifier.padding(top = 8.dp))
        Tombol(tr("Buka pengaturan notifikasi", "Open notification settings"), Modifier.padding(top = 8.dp).fillMaxWidth(), false) {
            ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
    }
    AnimatedVisibility(jam != null, enter = expandVertically(tween(260, easing = Halus)) + fadeIn(tween(200)), exit = shrinkVertically(tween(220, easing = Halus)) + fadeOut(tween(120))) {
        Tombol(tr("Matikan pengingat", "Turn off reminder"), Modifier.padding(top = 8.dp).fillMaxWidth(), false) { vm.aturPengingat(null) }
    }
}

@Composable
private fun BagianData(vm: Vm, b: Buku) {
    val simpan = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { it?.let(vm::cadangkan) }
    val buka = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::periksaCadangan) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::eksporCsv) }
    T(tr("Semua catatan hanya ada di HP ini. Simpan cadangan sesekali, lalu taruh salinannya di luar HP.", "Your entries exist only on this phone. Save a backup now and then, and keep a copy somewhere else."), teks(warna = W.Redup), Modifier.padding(top = 2.dp))
    val o = vm.otomatisCadangan
    T(tr("Cadangan otomatis", "Automatic backup"), teks(16.sp, 500), Modifier.padding(top = 16.dp))
    T(
        if (!o.nyala) tr("Satu file di ${CadanganOtomatis.FOLDER}, diperbarui sendiri saat kamu keluar dari Receh. File itu tidak dikunci, jadi bisa dibuka siapa pun yang memegang HP ini.", "One file in ${CadanganOtomatis.FOLDER}, updated whenever you leave Receh. The file isn't locked, so anyone holding this phone can open it.")
        else when (o.masalah) {
            CadanganOtomatis.Masalah.Gagal -> tr("Yang terakhir gagal disimpan. Cek sisa penyimpanan HP.", "The last one couldn't be saved. Check your phone's free space.")
            CadanganOtomatis.Masalah.Susut -> tr("Ditahan karena catatanmu jauh berkurang. Cadangan yang lama masih ada. Kalau memang benar, tekan Cadangkan sekarang.", "On hold because you have far fewer entries than before. The old backup is still there. If that's right, tap Back up now.")
            null -> o.terakhir?.let { tr("Terakhir: ${it.toLocalDate().teks(vm.hariIni)} pukul ${"%02d.%02d".format(it.hour, it.minute)}, di ${CadanganOtomatis.FOLDER}", "Last: ${it.toLocalDate().teks(vm.hariIni)} at ${"%02d:%02d".format(it.hour, it.minute)}, in ${CadanganOtomatis.FOLDER}") } ?: tr("Tersimpan saat kamu keluar dari Receh, di ${CadanganOtomatis.FOLDER}", "Saved when you leave Receh, in ${CadanganOtomatis.FOLDER}")
        },
        teks(13.sp, warna = if (o.nyala && o.masalah != null) W.Minus else W.Redup), Modifier.padding(top = 2.dp),
    )
    Pilihan(listOf(tr("Mati", "Off") to !o.nyala, tr("Nyala", "On") to o.nyala), Modifier.padding(top = 10.dp).fillMaxWidth()) { if ((it == 1) != o.nyala) vm.aturCadanganOtomatis(it == 1) }
    if (o.nyala && o.masalah != null) Tombol(tr("Cadangkan sekarang", "Back up now"), Modifier.padding(top = 8.dp).fillMaxWidth(), false) { vm.cadangkanOtomatis(paksa = true) }
    Menu(R.drawable.ic_download_simple, tr("Simpan cadangan", "Save backup"), vm.cadanganTerakhir?.let { tr("Terakhir: ${it.teks(vm.hariIni)}", "Last: ${it.teks(vm.hariIni)}") } ?: if (o.nyala) tr("Belum pernah disimpan sendiri", "Never saved by hand") else tr("Belum pernah", "Never")) { simpan.launch("receh-${vm.hariIni}.db") }
    Menu(R.drawable.ic_upload_simple, tr("Pulihkan cadangan", "Restore backup"), tr("Mengganti semua isi Receh", "Replaces everything in Receh")) { buka.launch(arrayOf("*/*")) }
    Menu(R.drawable.ic_arrow_right, tr("Pindah dari Money Manager", "Move from Money Manager"), tr("Masuk ke ${b.akun.nama}", "Into ${b.akun.nama}")) { vm.lembar = Lembar.MulaiImpor }
    Menu(R.drawable.ic_file_csv, tr("Simpan untuk Excel", "Save for Excel"), tr("Catatan ${b.akun.nama} dalam file CSV", "${b.akun.nama} entries as a CSV file")) { csv.launch("receh-${b.akun.nama.replace(Regex("[^\\p{L}\\p{N}]+"), "-")}-${vm.hariIni}.csv") }
}
