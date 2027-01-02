package id.receh.app.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Saldo semua dompet dari hari ke hari. Hitungannya baru dijalankan saat layar ini dibuka. */
@Composable
fun GrafikSaldo(vm: Vm, b: Buku) {
    BackHandler { vm.rincian = null }
    val semua = remember(b, vm.hariIni) { saldoHarian(b, vm.hariIni) }
    var pilihan by rememberSaveable { mutableIntStateOf(0) }
    val hari = when (pilihan) {
        0 -> vm.hariIni.minusMonths(6)
        1 -> vm.hariIni.minusYears(1)
        else -> null
    }?.let { ChronoUnit.DAYS.between(it, vm.hariIni).toInt() + 1 } ?: Int.MAX_VALUE
    val bulanan = remember(b, vm.hariIni, pilihan) { sisaBulanan(b, vm.hariIni, listOf(6, 12, Int.MAX_VALUE)[pilihan]) }
    val maks = remember(bulanan) { bulanan.maxOfOrNull { Math.abs(it.second) }?.coerceAtLeast(1) ?: 1 }
    val naik = tumbuh(pilihan)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                TombolIkon(R.drawable.ic_arrow_left, tr("Kembali", "Back"), Modifier.offset(x = (-12).dp)) { vm.rincian = null }
                T(tr("Perjalanan saldo", "Balance trend"), teks(18.sp, 600), Modifier.offset(x = (-12).dp), 1)
            }
            if (semua == null) Kosong(tr("Grafiknya muncul setelah ada catatan pertama", "The chart appears after your first entry"), Modifier.padding(top = 20.dp))
            else {
                Gelombang(semua, hari, pilihan, vm.hariIni)
                Pilihan(listOf(tr("6 bulan", "6 months"), tr("1 tahun", "1 year"), tr("Semua", "All")).mapIndexed { i, s -> s to (i == pilihan) }, Modifier.padding(top = 18.dp).fillMaxWidth()) { pilihan = it }
            }
        }
        if (bulanan.isNotEmpty()) item {
            Judul(tr("Tersisa atau tekor", "Saved or overspent"))
            T(tr("Pemasukan dikurangi pengeluaran tiap bulan", "Income minus expenses, month by month"), teks(13.sp, warna = W.Redup), Modifier.padding(top = 2.dp))
        }
        items(bulanan, key = { "${it.first}" }) { (m, v) -> BarisSisa(m, v, maks, vm.hariIni, naik, Modifier.animateItem()) }
    }
}

/** Batangnya mulai dari tengah: ke kanan tersisa, ke kiri tekor. */
@Composable
private fun BarisSisa(m: YearMonth, v: Long, maks: Long, hariIni: LocalDate, naik: State<Float>, letak: Modifier) = Column(letak.padding(top = 14.dp).fillMaxWidth().semantics(true) {}) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        T(m.teks(hariIni), teks(15.sp, 500), Modifier.weight(1f), 1)
        T(plus(v), angka(15.sp, 600), baris = 1)
    }
    Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(14.dp), verticalAlignment = Alignment.CenterVertically) {
        val bagian = (Math.abs(v).toFloat() / maks).coerceIn(.01f, 1f)
        val bentuk = RoundedCornerShape(3.dp)
        Box(Modifier.weight(1f).fillMaxHeight(), Alignment.CenterEnd) { if (v < 0) Box(Modifier.fillMaxWidth(bagian).memanjang(naik, true).fillMaxHeight().uang(W.Lembar[0], bentuk, 60f)) }
        Box(Modifier.width(2.dp).fillMaxHeight().background(W.Garis))
        Box(Modifier.weight(1f).fillMaxHeight()) { if (v > 0) Box(Modifier.fillMaxWidth(bagian).memanjang(naik).fillMaxHeight().uang(W.Lembar[2], bentuk, 60f)) }
    }
}

/** Garis saldo dengan gelombang lembaran uang di bawahnya. Yang di bawah nol berwarna merah. */
@Composable
private fun Gelombang(g: SaldoHarian, hari: Int, pilihan: Int, hariIni: LocalDate) {
    val akhir = g.sen.lastIndex
    val awal = (g.sen.size - hari.coerceAtMost(g.sen.size))
    val titik = remember(g, hari) { g.titik(hari, 150) }
    // [g] ikut jadi kunci, karena saldonya bisa berubah walau harinya sama
    // nol selalu kelihatan, supaya tinggi gelombangnya jujur
    val atas = remember(g, titik) { maxOf(0L, titik.maxOf { g.sen[it] }) }
    val bawah = remember(g, titik) { minOf(0L, titik.minOf { g.sen[it] }) }
    var tunjuk by remember(g, hari) { mutableStateOf<Int?>(null) }
    val nilai = g.sen[tunjuk ?: akhir]
    val muncul = remember { Animatable(0f) }
    LaunchedEffect(pilihan) { muncul.snapTo(0f); muncul.animateTo(1f, tween(700, easing = Halus)) }
    val view = LocalView.current

    Besar(nilai, Modifier.padding(top = 8.dp), warna = if (nilai < 0) W.Minus else W.Tinta)
    T(tunjuk?.let { g.tgl(it).teks(hariIni) } ?: tr("Sekarang, semua dompet", "Now, all wallets"), teks(warna = W.Redup), Modifier.padding(top = 4.dp), 1)

    val garis = W.Masuk
    val minus = W.Minus
    val tepi = W.Garis
    val dasar = W.Dasar
    val tinta = W.Tinta
    val uraian = remember(g, titik, hariIni, Bahasa.en, Nominal.tutup) {
        // dari saldonya sendiri, bukan [atas] dan [bawah] yang selalu memuat nol
        val (tinggi, rendah) = rp(titik.maxOf { g.sen[it] }) to rp(titik.minOf { g.sen[it] })
        tr("Saldo dari ${g.tgl(awal).teks(hariIni)} sampai hari ini. Tertinggi $tinggi, terendah $rendah", "Balance from ${g.tgl(awal).teks(hariIni)} to today. Highest $tinggi, lowest $rendah")
    }
    Box(
        Modifier.padding(top = 18.dp).fillMaxWidth().height(210.dp).semantics { contentDescription = uraian }.pointerInput(g, hari) {
            awaitEachGesture {
                val turun = awaitFirstDown(requireUnconsumed = false)
                fun ke(x: Float) {
                    val i = awal + Math.round((x / size.width).coerceIn(0f, 1f) * (akhir - awal))
                    if (i != tunjuk) { tunjuk = i; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
                }
                // geseran tegak tetap menggulir layar
                val seret = awaitHorizontalTouchSlopOrCancellation(turun.id) { p, _ -> p.consume() } ?: return@awaitEachGesture
                try { ke(seret.position.x); horizontalDrag(seret.id) { ke(it.position.x); it.consume() } } finally { tunjuk = null }
            }
        }.drawWithCache {
            val ruang = 8.dp.toPx()
            val tinggi = size.height - ruang * 2
            val rentang = (atas - bawah).coerceAtLeast(1).toFloat()
            fun y(sen: Long) = ruang + tinggi * ((atas - sen) / rentang)
            fun x(i: Int) = if (akhir == awal) size.width else size.width * (i - awal) / (akhir - awal)
            val nol = y(0)
            val jalur = Path().apply {
                if (titik.size == 1) { moveTo(0f, y(g.sen[akhir])); lineTo(size.width, y(g.sen[akhir])) }
                else titik.forEachIndexed { n, i -> if (n == 0) moveTo(x(i), y(g.sen[i])) else lineTo(x(i), y(g.sen[i])) }
            }
            val isi = Path().apply { addPath(jalur); lineTo(size.width, nol); lineTo(0f, nol); close() }
            val hijau = Brush.verticalGradient(listOf(W.Lembar[2], W.Lembar[2].copy(.45f)), 0f, nol.coerceAtLeast(1f))
            val merah = Brush.verticalGradient(listOf(W.Lembar[0].copy(.45f), W.Lembar[0]), nol, size.height.coerceAtLeast(nol + 1))
            val goresan = Stroke(2.5.dp.toPx(), join = StrokeJoin.Round)
            val putus = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            onDrawBehind {
                clipRect(right = size.width * muncul.value) {
                    clipPath(isi) {
                        clipRect(bottom = nol) { drawRect(hijau) }
                        clipRect(top = nol) { drawRect(merah) }
                        for (n in -1..1) translate(0f, n * 62.dp.toPx()) { garisUang(120f, Color.White.copy(.2f)) }
                    }
                    clipRect(top = -ruang, bottom = nol) { drawPath(jalur, garis, style = goresan) }
                    clipRect(top = nol, bottom = size.height + ruang) { drawPath(jalur, minus, style = goresan) }
                }
                drawLine(tepi, Offset(0f, nol), Offset(size.width, nol), 1.dp.toPx(), pathEffect = if (bawah < 0) putus else null)
                val i = tunjuk ?: akhir
                val p = Offset(x(i).coerceIn(5.dp.toPx(), size.width - 5.dp.toPx()), y(g.sen[i]))
                if (tunjuk != null) drawLine(tinta.copy(.55f), Offset(p.x, 0f), Offset(p.x, size.height), 1.dp.toPx())
                if (tunjuk != null || muncul.value > .97f) {
                    drawCircle(dasar, 7.dp.toPx(), p)
                    drawCircle(if (g.sen[i] < 0) minus else garis, 5.dp.toPx(), p)
                }
            }
        },
    )
    Sumbu(remember(g, hari) { labelBulan(g.tgl(awal), hariIni) })
    T(tr("Geser jari di grafik untuk melihat saldo tiap harinya", "Slide across the chart to see any day's balance"), teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
}

/** Awal bulan yang diberi nama, paling banyak enam, dengan letaknya dari 0 sampai 1. Januari ditulis tahunnya. */
internal fun labelBulan(dari: LocalDate, sampai: LocalDate): List<Pair<Float, String>> {
    val panjang = ChronoUnit.DAYS.between(dari, sampai).toFloat()
    if (panjang <= 0) return emptyList()
    val pertama = YearMonth.from(dari).let { if (dari.dayOfMonth == 1) it else it.plusMonths(1) }
    val semua = generateSequence(pertama) { it.plusMonths(1) }.takeWhile { it.atDay(1) <= sampai }.toList()
    // selangnya membagi setahun, jadi Januari selalu ikut kalau grafiknya lewat tahun baru
    val selang = listOf(1, 2, 3, 6, 12).firstOrNull { s -> semua.count { (it.monthValue - 1) % s == 0 } <= 6 }
    val dipakai = if (selang != null) semua.filter { (it.monthValue - 1) % selang == 0 }
        else semua.filter { it.monthValue == 1 }.let { t -> t.filterIndexed { i, _ -> i % ((t.size + 5) / 6) == 0 } }
    return dipakai.map { ChronoUnit.DAYS.between(dari, it.atDay(1)) / panjang to if (it.monthValue == 1) "${it.year}" else it.bln() }
}

/** Nama bulan tepat di bawah harinya. Yang akan keluar layar atau menimpa sebelahnya digeser atau dilewati. */
@Composable
private fun Sumbu(isi: List<Pair<Float, String>>) = Layout({ isi.forEach { T(it.second, teks(13.sp, warna = W.Redup), baris = 1) } }, Modifier.padding(top = 6.dp).fillMaxWidth()) { anak, k ->
    val p = anak.map { it.measure(Constraints()) }
    layout(k.maxWidth, p.maxOfOrNull { it.height } ?: 0) {
        var batas = 0
        p.forEachIndexed { i, t ->
            val x = (isi[i].first * k.maxWidth - t.width / 2f).toInt().coerceIn(0, (k.maxWidth - t.width).coerceAtLeast(0))
            if (x >= batas) { t.place(x, 0); batas = x + t.width + 6.dp.roundToPx() }
        }
    }
}
