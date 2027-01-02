package id.receh.app.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.semantics.selected
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
fun PilihBulan(vm: Vm, m: Modifier = Modifier, tampil: () -> YearMonth = { vm.bulan }) {
    val bulan = tampil()
    // tahun lain disingkat supaya tombol di kanannya tetap muat
    val tahunIni = bulan.year == vm.hariIni.year
    Panah(
        if (!tahunIni) "${bulan.bln()} ${bulan.year}" else if (jendela().width < 340.dp) bulan.bln() else bulan.teks(vm.hariIni), bulan.teks(vm.hariIni),
        tr("Bulan sebelumnya", "Previous month"), tr("Bulan berikutnya", "Next month"), bulan < YearMonth.from(vm.hariIni), m, vm::geserBulan,
    )
}

/** Judul di antara dua panah. Hurufnya mengecil kalau tempatnya kurang, supaya tombol di sampingnya tidak terdesak keluar. */
@Composable
fun Panah(judul: String, sebutan: String, mundur: String, maju: String, bisaMaju: Boolean, m: Modifier = Modifier, geser: (Long) -> Unit) = Row(
    // gambar panahnya sejajar tepi layar, jadi tombolnya mulai 12 dp lebih kiri
    m.layout { isi, k ->
        val x = 12.dp.roundToPx()
        val p = isi.measure(k.offset(horizontal = x))
        layout((p.width - x).coerceAtLeast(0), p.height) { p.place(-x, 0) }
    },
    Arrangement.spacedBy(if (jendela().width < 380.dp) (-8).dp else 2.dp), Alignment.CenterVertically,
) {
    TombolIkon(R.drawable.ic_caret_left, mundur) { geser(-1) }
    BasicText(
        judul, Modifier.weight(1f, false).semantics { contentDescription = sebutan }, teks(sempit(18, 20.dp), 600), overflow = TextOverflow.Ellipsis, maxLines = 1,
        autoSize = TextAutoSize.StepBased(11.sp, sempit(18, 20.dp)),
    )
    TombolIkon(R.drawable.ic_caret_right, maju, aktif = bisaMaju) { geser(1) }
}

@Composable
fun Huruf(a: Akun, ukuran: Int = 30) = Box(Modifier.size(ukuran.dp).background(Color(a.warna), RoundedCornerShape((ukuran * .32f).dp)), Alignment.Center) {
    T(a.nama.take(1).uppercase() + (a.nama.takeLast(1).takeIf { it.single().isDigit() && a.nama.length > 1 } ?: ""), angka((ukuran * .47f).sp, 700, Color.White), baris = 1)
}

@Composable
fun TombolAkun(vm: Vm, b: Buku) = Row(
    Modifier.height(48.dp).clip(RoundedCornerShape(14.dp)).clickable(onClickLabel = tr("Ganti akun", "Switch account"), role = Role.Button) { vm.lembar = Lembar.GantiAkun }
        .semantics { contentDescription = tr("Akun ${b.akun.nama}", "Account ${b.akun.nama}") }.padding(start = 8.dp),
    Arrangement.spacedBy(5.dp), Alignment.CenterVertically,
) { Huruf(b.akun); if (jendela().width >= 340.dp) Ik(R.drawable.ic_caret_up_down, ukuran = 20.dp) }

/** Seratus tahun ke belakang. Halaman terakhir adalah bulan ini. */
private const val HALAMAN = 1200

@Composable
fun Beranda(vm: Vm, asli: Buku) {
    BackHandler(vm.tampilan != Tampilan.Harian) { vm.tampilan = Tampilan.Harian }
    val b = remember(asli, vm.saring) { asli.saring(vm.saring) }
    val kini = YearMonth.from(vm.hariIni)
    key(kini) {
        val tuju = (HALAMAN - 1 - ChronoUnit.MONTHS.between(vm.bulan, kini)).toInt().coerceIn(0, HALAMAN - 1)
        fun bulanDi(p: Int) = kini.minusMonths(HALAMAN - 1L - p)
        val pager = rememberPagerState(tuju) { HALAMAN }
        LaunchedEffect(tuju) { if (pager.currentPage != tuju) pager.animateScrollToPage(tuju, animationSpec = tween(380, easing = Halus)) }
        LaunchedEffect(pager) {
            // hanya geseran jari yang boleh mengganti bulan, supaya tidak berebut dengan tombol panah
            var seret = false
            launch { pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) seret = true } }
            snapshotFlow { if (pager.isScrollInProgress || abs(pager.currentPageOffsetFraction) > .001f) -1 else pager.currentPage }.collect {
                if (it >= 0 && seret) { seret = false; vm.bulan = bulanDi(it) }
            }
        }
        // bulan di kiri dan kanan disiapkan saat layar diam, jadi sudah jadi ketika digeser
        var siap by remember { mutableStateOf<Tampilan?>(null) }
        LaunchedEffect(vm.tampilan) { delay(500); siap = vm.tampilan }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                PilihBulan(vm, Modifier.weight(1f)) { bulanDi(pager.targetPage) }
                Row {
                    TombolIkon(R.drawable.ic_magnifying_glass, tr("Cari", "Search")) { vm.lembar = Lembar.Cari() }
                    TombolIkon(if (vm.saring.aktif) R.drawable.ic_funnel_fill else R.drawable.ic_funnel, "Filter", Modifier.offset(x = (-6).dp)) { vm.lembar = Lembar.Filter }
                    TombolAkun(vm, b)
                }
            }
            PilihTampilan(vm)
            HorizontalPager(
                pager, Modifier.fillMaxSize(), key = { it },
                // cukup seperlima layar, supaya jentikan ringan sudah pindah bulan
                flingBehavior = PagerDefaults.flingBehavior(pager, snapPositionalThreshold = .2f),
                beyondViewportPageCount = if (siap == vm.tampilan && !pager.isScrollInProgress) 1 else 0,
            ) { Halaman(vm, b, asli, bulanDi(it)) }
        }
    }
}

/** Garis penanda meluncur ke tab yang dipilih. */
@Composable
private fun PilihTampilan(vm: Vm) {
    val letak = remember { mutableStateMapOf<Tampilan, Rect>() }
    val r = letak[vm.tampilan]
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).then(if (r == null) Modifier else Modifier.garisTab(r)), Arrangement.SpaceBetween) {
        Tampilan.entries.forEach { t ->
            val ya = t == vm.tampilan
            Box(Modifier.onPlaced { letak[t] = it.boundsInParent() }.height(48.dp).clickable(role = Role.Tab) { vm.tampilan = t }.semantics { selected = ya }, Alignment.Center) {
                T(t.judul, teks(sempit(15, 16.dp), if (ya) 600 else 500, if (ya) W.Tinta else W.Redup), baris = 1)
            }
        }
    }
}

@Composable
private fun Modifier.garisTab(r: Rect): Modifier {
    val x = animateFloatAsState(r.left, spring(.85f, 520f), label = "x")
    val l = animateFloatAsState(r.width, spring(.85f, 520f), label = "lebar")
    return drawBehind { drawRect(W.Terang, Offset(x.value, size.height - 2.5.dp.toPx()), Size(l.value, 2.5.dp.toPx())) }
}

@Composable
private fun Halaman(vm: Vm, b: Buku, asli: Buku, bulan: YearMonth) {
    val isi = remember(b, bulan) { b.bulan(bulan).filter { it.jenis != Jenis.Sesuai } }
    val keluar = remember(isi) { isi.jumlah(Jenis.Keluar) }
    val masuk = remember(isi) { isi.jumlah(Jenis.Masuk) }
    val daftar = rememberLazyListState()
    var lalu by rememberSaveable { mutableStateOf(vm.tampilan) }
    // sebelum daftarnya ditata. Kalau sesudahnya, isi tampilan lama tertinggal dan menumpuk di tampilan baru
    SideEffect { if (lalu != vm.tampilan) { lalu = vm.tampilan; daftar.requestScrollToItem(0) } }
    LazyColumn(Modifier.fillMaxSize(), daftar, PaddingValues(20.dp, 0.dp, 20.dp, BAWAH)) {
        item("atas") {
            TandaFilter(vm, asli)
            if (b.liburAktif != null) Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).arsir().padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T(tr("Lagi libur sejak ${b.liburAktif.mulai.dayOfMonth} ${b.liburAktif.mulai.bln()}", "On holiday since ${b.liburAktif.mulai.dayOfMonth} ${b.liburAktif.mulai.bln()}"), teks(tebal = 500), Modifier.weight(1f))
                Tombol(tr("Akhiri", "End")) { vm.lembar = Lembar.AkhiriLibur }
            }
            // cadangan yang macet diam-diam sama saja tidak punya cadangan
            if (vm.otomatisCadangan.run { nyala && masalah != null }) Row(
                Modifier.padding(top = 12.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(16.dp)).padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                T(if (vm.otomatisCadangan.masalah == CadanganOtomatis.Masalah.Gagal) tr("Cadangan otomatis gagal", "Automatic backup failed") else tr("Cadangan otomatis ditahan", "Automatic backup is on hold"), teks(tebal = 500, warna = W.Minus), Modifier.weight(1f))
                Tombol(tr("Lihat", "View"), utama = false, latar = W.Dasar) { vm.tab = Tab.Lainnya }
            }
            // dari buku aslinya, supaya filter tidak membuat harinya kelihatan kosong
            if (vm.tampilan == Tampilan.Harian && !vm.saring.aktif && bulan == YearMonth.from(vm.hariIni)) KartuPengingat(vm, asli)
            // memo tidak terikat bulan, jadi totalnya tidak ada hubungannya
            if (vm.tampilan == Tampilan.Tempel) return@item
            Besar(keluar, Modifier.padding(top = 18.dp))
            FlowRow(Modifier.padding(top = 6.dp), Arrangement.spacedBy(19.dp)) {
                listOf(Triple(tr("Masuk", "Income"), masuk, W.Masuk), Triple(tr("Selisih", "Net"), masuk - keluar, if (masuk < keluar) W.Minus else W.Tinta)).forEach { (s, n, w) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) { T(s, teks(warna = W.Redup)); T(rp(n), angka(15.sp, 600, w), baris = 1) }
                }
            }
        }
        when (vm.tampilan) {
            Tampilan.Harian -> harian(vm, b, isi, bulan)
            Tampilan.Kalender -> item("kalender") { Box(Modifier.animateItem()) { Kalender(vm, b, isi, bulan) } }
            Tampilan.Bulanan -> bulanan(vm, b)
            Tampilan.Total -> item("total") { Box(Modifier.animateItem()) { Total(vm, b, isi, bulan) } }
            Tampilan.Tempel -> tempel(vm, b)
        }
    }
}

/** Hari kosong dan talangan dalam satu kartu pendek, supaya totalnya tidak terdorong jauh ke bawah. */
@Composable
private fun KartuPengingat(vm: Vm, b: Buku) {
    val dicek = vm.dicek(b.akun.id)
    val kosong = remember(b, vm.hariIni, dicek) { b.hariKosong(vm.hariIni, dicek) }
    val utang = b.belumBayar
    if (kosong == null && utang.isEmpty()) return
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(W.Naik)) {
        if (kosong != null) BarisPengingat(R.drawable.ic_calendar, kosong.judul(vm.hariIni), null) { vm.lembar = Lembar.HariKosong(kosong) }
        if (kosong != null && utang.isNotEmpty()) Box(Modifier.padding(start = 50.dp).fillMaxWidth().height(1.dp).background(W.Garis))
        if (utang.isNotEmpty()) {
            val n = utang.map { it[0].orang }
            val siapa = if (n.size <= 2) n.joinToString(tr(" dan ", " and ")) else tr("${n.size} teman", "${n.size} friends")
            BarisPengingat(R.drawable.ic_users, tr("$siapa belum bayar", if (n.size == 1) "$siapa owes you" else "$siapa owe you"), utang.sumOf { o -> o.sumOf { it.sen } }) { vm.lembar = Lembar.DaftarTalangan }
        }
    }
}

@Composable
private fun BarisPengingat(ikon: Int, s: String, sen: Long?, klik: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = klik).padding(start = 16.dp, top = 8.dp, end = 12.dp, bottom = 8.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Ik(ikon)
    T(s, teks(15.sp, 500), Modifier.weight(1f), 2)
    if (sen != null) T(rp(sen), angka(15.sp, 600), baris = 1)
    Ik(R.drawable.ic_caret_right, W.Redup, 16.dp)
}

/** Judul untuk kartu dan lembarnya. */
fun HariKosong.judul(hariIni: LocalDate) =
    if (hari.size == 1) tr("${hari[0].teks(hariIni)} belum kamu catat", "You added nothing for ${hari[0].teksTengah(hariIni)}") else tr("${hari.size} hari belum kamu catat", "${hari.size} days you haven't added to")

@Composable
fun IsiHariKosong(vm: Vm, b: Buku, k: HariKosong) {
    val awal = k.hari.first().teks(vm.hariIni)
    if (k.hari.size > 1) T(if (k.hari.size == 2) awal + tr(" dan ", " and ") + k.hari[1].teksTengah(vm.hariIni) else tr("Mulai $awal", "From $awal"), teks())
    // dijelaskan kenapa tetap ditanyakan padahal ada isinya
    if (remember(b, k) { b.catatan.any { it.tgl in k.hari } }) T(tr("Catatan berulang tidak dihitung.", "Recurring entries aren't counted."), teks(warna = W.Redup), Modifier.padding(top = 4.dp))
    Tombol(tr("Catat", "Add"), Modifier.padding(top = 16.dp).fillMaxWidth()) { vm.baru(k.hari.first()) }
    Row(Modifier.padding(top = 9.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        Tombol(tr("Memang kosong", "Nothing spent"), Modifier.weight(1f), false, latar = W.Dasar, huruf = sempit(16, 17.dp)) { vm.memangKosong(k) }
        if (k.sejak != null) Tombol(tr("Libur", "Holiday"), utama = false, latar = W.Dasar, huruf = sempit(16, 17.dp)) { vm.ternyataLibur(k) }
    }
}

private fun LazyListScope.harian(vm: Vm, b: Buku, isi: List<Catatan>, bulan: YearMonth) {
    if (b.catatan.isEmpty() && !vm.saring.aktif) {
        item("mulai") {
            Column(Modifier.animateItem().padding(top = 24.dp).fillMaxWidth().background(W.Naik, RoundedCornerShape(18.dp)).padding(18.dp)) {
                T(tr("Isi uangmu sekarang dulu", "Set your current money first"), teks(17.sp, 600))
                T(tr("Biar saldonya benar dari awal dan tidak langsung minus.", "So the balance starts out right and doesn't go negative."), teks(warna = W.Redup), Modifier.padding(top = 4.dp, bottom = 14.dp))
                Tombol(tr("Isi uang di ${b.dompetAktif.first().nama}", "Set ${b.dompetAktif.first().nama} balance"), Modifier.fillMaxWidth()) { vm.lembar = Lembar.Sesuaikan(b.dompetAktif.first()) }
                Tombol(tr("Pindah dari Money Manager", "Move from Money Manager"), Modifier.padding(top = 9.dp).fillMaxWidth(), false, latar = W.Dasar) { vm.lembar = Lembar.MulaiImpor }
            }
        }
        return
    }
    item("batang") { Column(Modifier.animateItem()) { Batang(vm, isi, bulan) } }
    if (isi.isEmpty()) {
        item("kosong") { Kosong(if (vm.saring.aktif) tr("Tidak ada yang cocok dengan filter di ${bulan.teks(vm.hariIni)}", "Nothing matches the filter in ${bulan.teks(vm.hariIni)}") else if (b.sedangLibur(bulan.atDay(1), vm.hariIni) || b.sedangLibur(bulan.atEndOfMonth(), vm.hariIni)) tr("Libur, tidak dicatat", "Holiday, not recorded") else tr("Belum ada catatan di ${bulan.teks(vm.hariIni)}. Tekan + untuk mulai.", "No entries in ${bulan.teks(vm.hariIni)}. Tap + to start."), Modifier.animateItem().padding(top = 20.dp)) }
        return
    }
    val hari = isi.groupBy { it.tgl }
    hari.entries.forEachIndexed { i, (tgl, c) ->
        item(key = "h$tgl", contentType = "hari") {
            // menekan harinya menambah catatan di tanggal itu. Yang belum datang hanya ada kalau jam HP pernah salah
            val bisa = tgl <= vm.hariIni
            Row(
                Modifier.animateItem().padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(bisa, onClickLabel = tr("Tambah catatan di tanggal ini", "Add an entry on this day"), role = Role.Button) { vm.baru(tgl) }.padding(vertical = 10.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    T(tgl.teks(vm.hariIni), teks(15.sp, 600), Modifier.weight(1f, false), 1)
                    if (bisa) Ik(R.drawable.ic_plus, W.Redup, 14.dp)
                }
                T(rp(c.jumlah(Jenis.Keluar)), angka(14.sp, 500, W.Redup))
            }
        }
        if (i == 0) item(key = "t$tgl") { Box(Modifier.animateItem()) { Tumpukan(b, c, vm::buka) } }
        else items(c, key = { "c${it.id}" }, contentType = { "catatan" }) { Box(Modifier.animateItem()) { Baris(b, it) { vm.buka(it) } } }
    }
}

/** Hari di posisi [x] pada grafik selebar [lebar], tidak melewati [akhir]. */
internal fun hariDi(x: Float, lebar: Int, n: Int, akhir: Int) = (x / lebar.coerceAtLeast(1) * n).toInt().plus(1).coerceIn(1, akhir)

/** Batang pengeluaran per hari. Warnanya lembaran untuk pengeluaran terbesar hari itu. */
@Composable
private fun Batang(vm: Vm, isi: List<Catatan>, bulan: YearMonth) {
    val n = bulan.lengthOfMonth()
    val hari = remember(isi) { isi.filter { it.jenis == Jenis.Keluar }.groupBy { it.tgl.dayOfMonth } }
    val maks = hari.values.maxOfOrNull { a -> a.sumOf { it.sen } }?.coerceAtLeast(1) ?: 1
    // hari yang sedang ditunjuk jari, null kalau grafiknya tidak digeser
    var tunjuk by remember(bulan) { mutableStateOf<Int?>(null) }
    val akhir = if (bulan == YearMonth.from(vm.hariIni)) vm.hariIni.dayOfMonth else n
    val view = LocalView.current
    Box(Modifier.padding(top = 18.dp).fillMaxWidth().height(64.dp)) {
      Row(Modifier.fillMaxSize().pointerInput(bulan, akhir) {
        awaitEachGesture {
            val awal = awaitFirstDown(requireUnconsumed = false)
            fun ke(x: Float) {
                val d = hariDi(x, size.width, n, akhir)
                if (d != tunjuk) { tunjuk = d; view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
            }
            // geseran mendatar di grafik memilih hari, di luar grafik tetap mengganti bulan
            val seret = awaitHorizontalTouchSlopOrCancellation(awal.id) { p, _ -> p.consume() } ?: return@awaitEachGesture
            try {
                ke(seret.position.x)
                if (horizontalDrag(seret.id) { ke(it.position.x); it.consume() }) tunjuk?.let { vm.lembar = Lembar.Hari(bulan.atDay(it)) }
            } finally { tunjuk = null }
        }
      }) {
        for (d in 1..n) {
            val tgl = bulan.atDay(d)
            val a = hari[d].orEmpty()
            val jumlah = a.sumOf { it.sen }
            val tinggi = animateFloatAsState((56f * jumlah / maks).coerceAtLeast(4f), spring(.8f, 380f), label = "batang")
            val warna = if (a.isEmpty()) W.Garis else W.untuk(a.maxOf { it.sen })
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable(interactionSource = null, indication = null, enabled = tgl <= vm.hariIni) { vm.lembar = Lembar.Hari(tgl) }
                    .semantics { contentDescription = "${tgl.teks(vm.hariIni)}, ${rp(jumlah)}" },
                Alignment.BottomCenter,
            ) {
                // tingginya dibaca saat menggambar saja, jadi tidak menata ulang 31 batang tiap bingkai
                Box(Modifier.width(7.dp).fillMaxHeight().drawBehind { tinggi.value.dp.toPx().let { h -> drawRoundRect(warna, Offset(0f, size.height - h), Size(size.width, h), CornerRadius(4.dp.toPx()), alpha = if (tunjuk == null || tunjuk == d) 1f else .35f) } })
            }
        }
      }
      tunjuk?.let { d ->
        // melayang di atas batangnya, supaya tidak tertutup jari dan tidak menggeser isi layar
        Row(
            Modifier.layout { m, k ->
                val p = m.measure(k.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity))
                val x = ((d - .5f) * k.maxWidth / n - p.width / 2f).roundToInt().coerceIn(0, (k.maxWidth - p.width).coerceAtLeast(0))
                layout(0, 0) { p.place(x, -p.height - 6.dp.roundToPx()) }
            }.background(W.Atas, RoundedCornerShape(12.dp)).padding(12.dp, 7.dp),
            Arrangement.spacedBy(9.dp), Alignment.CenterVertically,
        ) {
            T(bulan.atDay(d).teks(vm.hariIni), teks(14.sp, 500), baris = 1)
            T(rp(hari[d].orEmpty().sumOf { it.sen }), angka(14.sp, 600), baris = 1)
        }
      }
    }
    Row(Modifier.padding(top = 5.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
        listOf(1, 10, 20, n).forEach { T("$it", angka(13.sp, 500, W.Redup)) }
    }
}

@Composable
private fun Kalender(vm: Vm, b: Buku, isi: List<Catatan>, bulan: YearMonth) {
    val hari = remember(isi) { isi.filter { it.jenis == Jenis.Keluar }.groupBy({ it.tgl.dayOfMonth }, { it.sen }).mapValues { it.value.sum() } }
    val geser = bulan.atDay(1).dayOfWeek.value - 1
    val n = bulan.lengthOfMonth()
    Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(5.dp)) {
        Row { namaHari().forEach { T(it, teks(13.sp, warna = W.Redup).copy(textAlign = TextAlign.Center), Modifier.weight(1f)) } }
        for (w in 0 until (geser + n + 6) / 7) Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (k in 0..6) {
                val d = w * 7 + k - geser + 1
                if (d !in 1..n) { Spacer(Modifier.weight(1f)); continue }
                val tgl = bulan.atDay(d)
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
                    T("$d", angka(13.sp, 500, if (v > 0) W.DiUang else if (lewat) W.Tinta else W.Mati))
                    if (v > 0) T(ribuan(v), angka(sempit(15, 16.dp), 600, W.DiUang), baris = 1)
                }
            }
        }
        T(tr("Pengeluaran per hari dalam ribuan. Arsiran berarti libur, dan warnanya mulai dari:", "Daily spending in thousands. Hatching means holiday, and colours start from:"), teks(13.sp, warna = W.Redup), Modifier.padding(top = 10.dp))
        ArtiWarna()
    }
}

private fun LazyListScope.bulanan(vm: Vm, b: Buku) {
    val awal = b.pertama?.let(YearMonth::from) ?: return item("kosong") { Kosong(tr("Belum ada catatan", "No entries yet"), Modifier.animateItem().padding(top = 20.dp)) }
    val kini = YearMonth.from(vm.hariIni)
    item("judulBulanan") {
        Row(Modifier.animateItem().padding(top = 18.dp).fillMaxWidth().garisBawah().padding(bottom = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            T(tr("Bulan", "Month"), teks(13.sp, warna = W.Redup), Modifier.weight(.7f), 1)
            T(tr("Masuk", "Income"), teks(13.sp, warna = W.Redup).copy(textAlign = TextAlign.End), Modifier.weight(1f), 1)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                T(tr("Keluar", "Expense"), teks(13.sp, 600), baris = 1)
                T(tr("Selisih", "Net"), teks(13.sp, warna = W.Redup), baris = 1)
            }
        }
    }
    items(generateSequence(kini) { it.minusMonths(1) }.takeWhile { it >= awal }.toList(), key = { "b$it" }, contentType = { "bulan" }) { m ->
        val c = b.bulan(m).filter { it.jenis != Jenis.Sesuai }
        val o = c.jumlah(Jenis.Keluar)
        val i = c.jumlah(Jenis.Masuk)
        Row(
            Modifier.animateItem().fillMaxWidth().heightIn(min = 60.dp).garisBawah().clickable(role = Role.Button) { vm.bulan = m; vm.tampilan = Tampilan.Harian }
                .semantics { if (c.isNotEmpty()) contentDescription = "${m.teks(vm.hariIni)}, " + tr("masuk ${rp(i)}, keluar ${rp(o)}, selisih ${rp(i - o)}", "income ${rp(i)}, expense ${rp(o)}, net ${rp(i - o)}") },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(.7f)) {
                T(m.bln() + if (m.year == kini.year) "" else " ${m.year}", teks(15.sp, 600))
                if (c.isEmpty()) T(if (b.sedangLibur(m.atDay(15), vm.hariIni)) tr("Libur, tidak dicatat", "Holiday, not recorded") else tr("Tidak ada catatan", "No entries"), teks(13.sp, warna = W.Redup))
            }
            if (c.isNotEmpty()) {
                T(rp(i), angka(sempit(15, 17.dp), 500, W.Masuk).copy(textAlign = TextAlign.End), Modifier.weight(1f), 1)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    T(rp(o), angka(sempit(16, 18.dp), 600), baris = 1)
                    T(rp(i - o), angka(sempit(13, 15.dp), 500, if (i < o) W.Minus else W.Redup), baris = 1)
                }
            }
        }
    }
}

@Composable
private fun Total(vm: Vm, b: Buku, isi: List<Catatan>, bulan: YearMonth) = Column(Modifier.padding(top = 10.dp)) {
    val r = remember(b, bulan, vm.hariIni) { ringkas(b, bulan, vm.hariIni) }
    val d = remember(b, bulan, vm.hariIni) { banding(b, bulan, vm.hariIni) }
    val lalu = bulan.minusMonths(1).bln()
    listOf(
        tr("Rata-rata per hari", "Average per day") to rp(r.rata / 100 * 100),
        tr("Hari libur, tidak dihitung", "Holidays, not counted") to tr("${r.hariLibur} hari", "${r.hariLibur} ${if (r.hariLibur == 1) "day" else "days"}"),
        when (d.sampai) {
            null -> tr("Dibanding bulan lalu", "Compared to last month")
            1 -> tr("Dibanding 1 $lalu", "Compared to 1 $lalu")
            else -> tr("Dibanding 1-${d.sampai} $lalu", "Compared to 1-${d.sampai} $lalu")
        } to when {
            d.persen == null -> tr("Tidak ada data", "No data")
            d.persen > 0 -> tr("${d.persen}% lebih banyak", "${d.persen}% more")
            d.persen < 0 -> tr("${-d.persen}% lebih sedikit", "${-d.persen}% less")
            else -> tr("Hampir sama", "About the same")
        },
        tr("Dipindah antar dompet", "Moved between wallets") to rp(isi.jumlah(Jenis.Transfer)),
        tr("Jumlah catatan", "Number of entries") to "${isi.size}",
    ).forEach { (k, v) ->
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).garisBawah(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { T(k, m = Modifier.weight(1f)); T(v, angka()) }
    }
}

private fun LazyListScope.tempel(vm: Vm, b: Buku) {
    items(b.tempel, key = { "p${it.id}" }) { t ->
        Row(
            Modifier.animateItem().padding(top = 10.dp).fillMaxWidth().uang(if (b.tempel.indexOf(t) % 2 == 0) W.Lembar[0] else W.Lembar[4], RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { vm.lembar = Lembar.IsiTempel(t) }.padding(16.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
        ) { Ik(R.drawable.ic_push_pin, W.DiUang, 20.dp); T(t.teks, teks(15.sp, 500, W.DiUang)) }
    }
    item("tambah") { Box(Modifier.animateItem()) { TombolPutus(tr("Tambah memo", "Add pinned note")) { vm.lembar = Lembar.IsiTempel(null) } } }
}

@Composable
fun TombolPutus(s: String, klik: () -> Unit) = Row(
    Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).putus().clickable(role = Role.Button, onClick = klik).padding(16.dp),
    Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
) { Ik(R.drawable.ic_plus, ukuran = 18.dp); T(s, teks(15.sp, 500)) }
