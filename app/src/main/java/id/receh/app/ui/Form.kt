package id.receh.app.ui

import androidx.compose.ui.semantics.selected
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.core.content.FileProvider
import id.receh.app.tr
import id.receh.app.Lembar
import id.receh.app.fotoKamera
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.Buku
import id.receh.app.Isian
import id.receh.app.Jenis
import id.receh.app.JenisTitip
import id.receh.app.Kategori
import id.receh.app.LEMBAR
import id.receh.app.Langkah
import id.receh.app.R
import id.receh.app.Vm
import id.receh.app.pecah
import id.receh.app.rp
import id.receh.app.ribu
import id.receh.app.rpAsli
import id.receh.app.serupa
import id.receh.app.saran
import id.receh.app.teks
import kotlin.math.abs
import kotlin.math.min

@Composable
fun Form(vm: Vm, b: Buku, f: Isian) {
    val fokus = LocalFocusManager.current
    val ctx = LocalContext.current
    fun ubah(i: Isian) { vm.isian = i }
    /** Saat mengedit, memilih sesuatu tidak melompat ke bagian lain. */
    fun lanjut(i: Isian) = ubah(if (i.id == 0L) i.lanjut() else i.copy(langkah = Langkah.Tidak))
    fun ke(l: Langkah) { fokus.clearFocus(); ubah(f.copy(langkah = l)) }
    BackHandler { vm.tutupForm() }
    // yang ditandai karena Simpan ditekan selagi masih kosong
    var diminta by remember(f.form) { mutableStateOf<Langkah?>(null) }
    fun simpan(lagi: Boolean) {
        fokus.clearFocus()
        if (vm.memuatFoto) return vm.kabari(tr("Tunggu sebentar, fotonya masih disiapkan", "One moment, the photo is still being prepared"))
        val kurang = f.kurang ?: return vm.simpan(lagi)
        // ketukan ganda di Simpan & baru mengenai form berikutnya, jangan sampai menimpa tombol Urungkan
        if (System.nanoTime() - f.form in 0..600_000_000) return
        diminta = kurang
        when (kurang) {
            Langkah.Tidak -> vm.lembar = Lembar.IsiTeman
            else -> { if (kurang == Langkah.Jumlah) vm.kabari(tr("Isi jumlahnya dulu", "Enter the amount first")); ke(kurang) }
        }
    }

    // didaftarkan di sini, bukan di lembarnya, supaya hasilnya tetap diterima setelah lembar ditutup
    val alamat = remember { FileProvider.getUriForFile(ctx, "${ctx.packageName}.foto", fotoKamera(ctx)) }
    val kamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { if (it) vm.ambilFoto(alamat) }
    val galeri = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(vm::ambilFoto) }
    DisposableEffect(kamera, galeri) {
        vm.ambilDari = { lewatKamera ->
            vm.lembar = null
            if (!lewatKamera) galeri.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            else try { kamera.launch(alamat) } catch (e: ActivityNotFoundException) { vm.kabari(tr("Tidak ada aplikasi kamera di HP ini", "There is no camera app on this phone")) }
        }
        onDispose { vm.ambilDari = {} }
    }
    fun foto() {
        fokus.clearFocus()
        vm.lembar = Lembar.PilihFoto
    }

    val mengetik = f.langkah == Langkah.Nama || f.langkah == Langkah.Ket
    var bawahNama by remember { mutableFloatStateOf(0f) }
    // daftar saran menutup setelah dipilih, dan terbuka lagi begitu namanya diketik
    var sudahPilih by remember(f.form) { mutableStateOf(false) }
    val akar = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val gulir = rememberScrollState()
    // hanya terasa di layar pendek: baris yang sedang diisi dibawa ke tempat yang kelihatan
    LaunchedEffect(f.langkah, gulir.maxValue) {
        when (f.langkah) {
            Langkah.Nama, Langkah.Ket, Langkah.Ke -> gulir.animateScrollTo(gulir.maxValue)
            Langkah.Tidak -> Unit
            else -> gulir.animateScrollTo(0)
        }
    }
    Box(Modifier.fillMaxSize().background(W.Dasar).clickable(interactionSource = null, indication = null) { fokus.clearFocus() }.statusBarsPadding().then(if (mengetik) Modifier.imePadding() else Modifier)) {
        Column(Modifier.fillMaxSize().onPlaced { akar[0] = it }) {
            Row(Modifier.padding(start = 8.dp, end = 20.dp, top = 6.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
                TombolIkon(R.drawable.ic_arrow_left, tr("Kembali tanpa menyimpan", "Back without saving")) { vm.tutupForm() }
                val jenis = listOf(Jenis.Masuk to tr("Masuk", "Income"), Jenis.Keluar to tr("Keluar", "Expense"), Jenis.Transfer to "Transfer")
                Pilihan(jenis.map { it.second to (it.first == f.jenis) }, Modifier.weight(1f)) {
                    if (jenis[it].first != f.jenis) {
                        fokus.clearFocus()
                        ubah(f.copy(jenis = jenis[it].first, kategori = null, sub = null, ke = null, teman = emptyList()).let { n -> if (n.id == 0L) n.lanjut() else n.copy(langkah = if (n.jenis == Jenis.Transfer) Langkah.Ke else Langkah.Kategori) })
                    }
                }
            }
            // saat mengetik, jumlahnya mengecil supaya saran muat di atas keyboard
            Mengisi(mengetik, Modifier.weight(1f, !mengetik).padding(horizontal = 20.dp).verticalScroll(gulir), { Jumlah(f, Modifier.fillMaxHeight()) { ke(Langkah.Jumlah) } }) {
                Isi(
                    tr("Tanggal", "Date"), f.tgl.teks(vm.hariIni), false,
                    ekor = {
                        // yang berulang tidak bisa dibagi dengan teman, dan sebaliknya
                        if (f.cepat == null && f.teman.isEmpty() && f.dariTalangan == null)
                            Ekor(R.drawable.ic_repeat, f.pola?.pendek ?: tr("Ulangi", "Repeat"), f.pola?.teks ?: tr("Tidak berulang", "Doesn't repeat"), f.pola != null, tr("Atur pengulangan", "Set repeat")) { fokus.clearFocus(); vm.lembar = Lembar.PilihPola }
                    },
                ) {
                    fokus.clearFocus()
                    // tanggal yang belum datang hanya untuk yang berulang
                    pilihTanggal(ctx, f.tgl, if (f.pola != null && f.id == 0L) vm.hariIni.plusYears(1) else vm.hariIni) { t -> vm.isian?.let { ubah(it.copy(tgl = t)) } }
                }
                if (f.jenis == Jenis.Transfer) {
                    Isi(tr("Dari", "From"), b.namaDompet(f.dompet), f.langkah == Langkah.Dompet, diminta = diminta == Langkah.Dompet) { ke(Langkah.Dompet) }
                    Isi(tr("Ke", "To"), b.namaDompet(f.ke), f.langkah == Langkah.Ke, diminta = diminta == Langkah.Ke) { ke(Langkah.Ke) }
                } else {
                    val k = b.kategori(f.kategori)
                    Isi(tr("Kategori", "Category"), b.namaKategori(f.kategori, f.sub), f.langkah == Langkah.Kategori, k?.ikon, diminta == Langkah.Kategori, ekor = {
                        Ekor(R.drawable.ic_plus, tr("Baru", "New").takeIf { k == null }, tr("Tambah kategori", "Add category")) { fokus.clearFocus(); vm.lembar = Lembar.IsiKategori(f.jenis, null, dariForm = true) }
                    }) { ke(Langkah.Kategori) }
                    Isi(tr("Dompet", "Wallet"), b.namaDompet(f.dompet), f.langkah == Langkah.Dompet, diminta = diminta == Langkah.Dompet, ekor = {
                        if (f.jenis == Jenis.Keluar && f.cepat == null && f.pola == null && f.dariTalangan == null) Ekor(R.drawable.ic_users, tr("Teman", "Friends").takeIf { f.teman.isNotEmpty() || b.namaDompet(f.dompet).length <= 12 }, tr("Bayarin teman", "Paid for a friend"), f.teman.isNotEmpty()) {
                            fokus.clearFocus()
                            if (f.total > 0) vm.lembar = Lembar.IsiTeman else vm.kabari(tr("Isi dulu jumlah yang kamu bayar", "Enter the amount you paid first"))
                        }
                        // uang orang lain yang cuma dititipkan bukan pemasukan
                        if (f.jenis == Jenis.Masuk && f.cepat == null && f.pola == null) Ekor(R.drawable.ic_users, tr("Titipan", "Held").takeIf { b.namaDompet(f.dompet).length <= 12 }, tr("Ini uang titipan", "This is someone else's money"), false) {
                            fokus.clearFocus(); vm.lembar = Lembar.IsiTitipan(JenisTitip.Masuk)
                        }
                    }) { ke(Langkah.Dompet) }
                    if (f.teman.isNotEmpty()) Row(
                        Modifier.fillMaxWidth().height(48.dp).garisBawah(W.Garis, 1.5.dp).clickable(role = Role.Button) { fokus.clearFocus(); vm.lembar = Lembar.IsiTeman },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val titip = f.teman.sumOf { minOf(it.sen, b.sisaTitip(it.orang)) }
                        T(if (titip > 0) tr("Teman", "Friends") else tr("Talangan", "Lent"), teks(sempit(15, 16.dp), warna = W.Redup), Modifier.width(98.dp), 1)
                        val bagian = f.total - f.milik
                        val asal = if (titip == 0L) "" else if (titip == bagian) tr(" dari titipan", " from deposit") else tr(" (${rp(titip)} dari titipan)", " (${rp(titip)} from deposit)")
                        val siapa = "${f.teman.joinToString { it.orang }} ${rpAsli(bagian)}$asal"
                        T(
                            if (f.milik < 0) tr("Bagian teman melebihi jumlahnya", "Friends' share is more than the total") else tr("$siapa, bagianmu ${rpAsli(f.milik)}", "$siapa, your share ${rpAsli(f.milik)}"),
                            teks(sempit(14, 15.dp), warna = if (f.milik < 0) W.Minus else W.Tinta), Modifier.weight(1f), 2,
                        )
                    }
                }
                Box(Modifier.onGloballyPositioned { x -> akar[0]?.takeIf { it.isAttached }?.let { bawahNama = it.localBoundingBoxOf(x, false).bottom } }) {
                    Ketik(tr("Catatan", "Note"), f.nama, 40, f.langkah == Langkah.Nama, ImeAction.Next, { ubah(f.copy(langkah = Langkah.Nama)) }, { ke(Langkah.Ket) }, ekor = {
                        // transfer bukan pengeluaran atau pemasukan, jadi tidak ada yang bisa dijumlahkan per tag
                        if (f.jenis != Jenis.Transfer) Ekor(
                            R.drawable.ic_tag, f.tag.firstOrNull()?.plus(if (f.tag.size > 1) " +${f.tag.size - 1}" else "") ?: "Tag".takeIf { f.nama.isEmpty() && f.langkah != Langkah.Nama },
                            if (f.tag.isEmpty()) tr("Beri tag", "Add tag") else "Tag: ${f.tag.joinToString()}", f.tag.isNotEmpty(),
                        ) { fokus.clearFocus(); vm.lembar = Lembar.PilihTag }
                    }) { sudahPilih = false; ubah(f.copy(nama = it, langkah = Langkah.Nama)) }
                }
                Ketik(tr("Keterangan", "Details"), f.ket, 80, f.langkah == Langkah.Ket, ImeAction.Done, { ubah(f.copy(langkah = Langkah.Ket)) }, { ke(Langkah.Tidak) },
                    ekor = {
                        val g = if (f.adaFoto) gambarFoto(vm, f.foto, f.fotoBaru) else null
                        if (g == null) Ekor(R.drawable.ic_camera, tr("Foto", "Photo").takeIf { f.ket.isEmpty() && f.langkah != Langkah.Ket }, if (f.adaFoto) tr("Lihat foto", "View photo") else tr("Tambah foto", "Add photo")) { foto() }
                        else Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Lihat foto", "View photo"), role = Role.Button) { foto() }, Alignment.Center) {
                            Image(g, tr("Foto catatan", "Entry photo"), Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                        }
                    },
                ) { ubah(f.copy(ket = it, langkah = Langkah.Ket)) }
                // dari nama yang tersimpan, jadi tidak berubah-ubah selagi diketik
                val lama = if (f.id != 0L && f.cepat == null) remember(b, f.id) { b.catatan.firstOrNull { it.id == f.id } } else null
                val kali = remember(b, lama) { lama?.let { b.serupa(it.nama, it.jenis).size } ?: 0 }
                if (lama != null && kali > 1) Isi(tr("Riwayat", "History"), tr("${ribu(kali)} kali dicatat", "Recorded ${ribu(kali)} times"), false, ekor = { Ik(R.drawable.ic_caret_right, W.Redup, 18.dp) }) {
                    fokus.clearFocus(); vm.lembar = Lembar.Serupa(lama.nama, lama.jenis)
                }
            }
            // di luar yang digulir, supaya selalu kelihatan
            Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), Arrangement.spacedBy(9.dp)) {
                if (f.id != 0L) {
                    Tombol("", utama = false, ikon = R.drawable.ic_trash) { vm.hapus(f.id) }
                    Tombol(tr("Salin", "Copy"), utama = false, ikon = R.drawable.ic_copy) { fokus.clearFocus(); vm.salin() }
                }
                // warnanya menandakan sudah lengkap, tapi selalu bisa ditekan untuk tahu apa yang kurang
                Tombol(tr("Simpan", "Save"), Modifier.weight(1f), utama = f.siap, huruf = sempit(16, 17.dp)) { simpan(false) }
                if (f.id == 0L && f.cepat == null) Tombol(tr("Simpan & baru", "Save & new"), utama = false, huruf = sempit(16, 17.dp)) { simpan(true) }
            }
            if (!mengetik) Panel(vm, b, f, ::lanjut)
        }
        if (f.langkah == Langkah.Nama && !sudahPilih) {
            // catatan yang sedang diubah bukan saran untuk dirinya sendiri
            val lain = remember(b, f.id) { b.catatan.filter { it.id != f.id } }
            val hasil = remember(lain, f.jenis, f.nama) { saran(lain, f.jenis, f.nama) }
            if (hasil.isNotEmpty()) Column(
                Modifier.padding(start = 106.dp, end = 20.dp, top = with(LocalDensity.current) { bawahNama.toDp() }.coerceAtLeast(0.dp))
                    .fillMaxWidth().clip(RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)).background(W.Atas).verticalScroll(rememberScrollState()),
            ) {
                hasil.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { sudahPilih = true; ubah(f.pakai(c) { id -> b.dompetAktif.any { it.id == id } }) }.padding(horizontal = 12.dp),
                        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
                    ) {
                        T(tandai(c.nama, f.nama.trim()), teks(15.sp, 500), Modifier.weight(1f), 1)
                        T(b.tempat(c), teks(13.sp, warna = W.Redup), baris = 1)
                    }
                }
            }
        }
    }
}

/** [atas] mengisi sisa tinggi di atas [isi]. Kalau tempatnya kurang, [atas] tetap 70 dp dan semuanya bisa digulir. */
@Composable
private fun Mengisi(kecil: Boolean, m: Modifier, atas: @Composable () -> Unit, isi: @Composable () -> Unit) = Layout({ Box { atas() }; Column { isi() } }, m) { (a, b), k ->
    val bawah = b.measure(k.copy(minHeight = 0))
    val paling = 70.dp.roundToPx()
    // tinggi paling sedikit yang diminta verticalScroll adalah tinggi yang kelihatan
    val t = if (kecil) paling else maxOf(k.minHeight - bawah.height, paling)
    val jumlah = a.measure(Constraints.fixed(k.maxWidth, t))
    layout(k.maxWidth, maxOf(t + bawah.height, k.minHeight)) { jumlah.place(0, 0); bawah.place(0, t) }
}

private fun tandai(s: String, q: String) = buildAnnotatedString {
    append(s)
    val i = s.indexOf(q, ignoreCase = true)
    if (i >= 0) addStyle(SpanStyle(W.Masuk, fontWeight = FontWeight(700)), i, i + q.length)
}

/** Jumlah besar dengan lembaran uang yang ikut bertambah di belakangnya. */
@Composable
private fun Jumlah(f: Isian, m: Modifier, klik: () -> Unit) {
    val lembar = remember(f.total) { pecah(f.total) }
    BoxWithConstraints(
        m.fillMaxWidth().garisBawah(if (f.langkah == Langkah.Jumlah) W.Terang else Color.Transparent, 1.5.dp)
            .clickable(onClickLabel = tr("Ubah jumlah", "Edit amount"), onClick = klik).semantics { contentDescription = tr("Jumlah ${rpAsli(f.total)}", "Amount ${rpAsli(f.total)}") },
        Alignment.BottomCenter,
    ) {
        val n = lembar.size
        val tinggi = maxHeight - 58.dp
        if (tinggi > 34.dp) {
            val h = minOf(tinggi, 70.dp)
            val jarak = if (n > 1) min(36f, 190f / (n - 1)) else 0f
            lembar.forEachIndexed { i, w ->
                key(i) {
                    val tengah = i - (n - 1) / 2f
                    val jatuh = remember(w) { Animatable(0f) }
                    LaunchedEffect(w) { jatuh.animateTo(1f, spring(.7f, Spring.StiffnessMediumLow)) }
                    Box(
                        Modifier.align(Alignment.TopCenter).graphicsLayer {
                            translationX = (tengah * jarak).dp.toPx()
                            translationY = (abs(tengah) * 2 + (1 - jatuh.value) * 90).dp.toPx() + (tinggi - h).toPx() * .6f + 6.dp.toPx()
                            rotationZ = tengah * min(5f, 36f / n)
                            alpha = jatuh.value.coerceIn(0f, 1f)
                            shadowElevation = 5.dp.toPx()
                            shape = RoundedCornerShape(8.dp)
                            clip = true
                        }.size(h * 2, h).uang(W.Lembar[w], RoundedCornerShape(8.dp), 78f),
                    )
                }
            }
        }
        val gaya = angka(44.sp, 700, if (f.jenis == Jenis.Masuk) W.Masuk else W.Tinta).copy(
            textAlign = TextAlign.Center, shadow = androidx.compose.ui.graphics.Shadow(W.Dasar, blurRadius = 18f),
        )
        androidx.compose.foundation.text.BasicText(
            buildAnnotatedString {
                withStyle(SpanStyle(W.Redup, fontSize = 20.sp)) { append("Rp ") }
                append(rpAsli(f.total))
            },
            Modifier.fillMaxWidth().padding(bottom = 8.dp), gaya, maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(20.sp, 44.sp),
        )
    }
}

/** Tombol di ujung baris. [nama] di samping ikonnya, null kalau tempatnya dipakai isiannya. [sebutan] yang dibacakan TalkBack. */
@Composable
private fun Ekor(ikon: Int, nama: String?, sebutan: String, aktif: Boolean = false, aksi: String? = null, klik: () -> Unit) = Row(
    Modifier.fillMaxHeight().widthIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = aksi, role = Role.Button, onClick = klik)
        .semantics(true) { contentDescription = sebutan }.padding(horizontal = 13.dp),
    Arrangement.spacedBy(7.dp, Alignment.End), Alignment.CenterVertically,
) {
    val warna = if (aktif) W.Masuk else W.Redup
    // di layar sesempit ini isiannya lebih perlu tempat, kecuali yang memang sudah dipilih
    if (nama != null && (aktif || jendela().width >= 340.dp)) T(nama, teks(sempit(14, 15.dp), if (aktif) 500 else 400, warna), Modifier.widthIn(max = 104.dp), 1)
    Ik(ikon, warna)
}

@Composable
private fun Isi(label: String, isi: String, aktif: Boolean, ikon: String? = null, diminta: Boolean = false, ekor: @Composable () -> Unit = {}, klik: () -> Unit) = Row(
    Modifier.fillMaxWidth().height(48.dp).garisBawah(animateColorAsState(if (aktif) W.Terang else W.Garis, label = "garis").value, 1.5.dp).clickable(role = Role.Button, onClick = klik),
    verticalAlignment = Alignment.CenterVertically,
) {
    T(label, teks(sempit(15, 16.dp), warna = W.Redup), Modifier.width(98.dp), 1)
    if (ikon != null) { GambarKategori(ikon, 24.dp); Box(Modifier.width(8.dp)) }
    if (diminta && isi.isEmpty()) T(tr("Pilih dulu", "Choose one"), teks(sempit(15, 16.dp), 500, W.Minus), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, 1)
    else T(isi, teks(16.sp), Modifier.weight(1f), 1)
    ekor()
}

@Composable
private fun Ketik(label: String, isi: String, maks: Int, aktif: Boolean, aksi: ImeAction, fokus: () -> Unit, selesai: () -> Unit, ekor: @Composable () -> Unit = {}, ubah: (String) -> Unit) {
    val minta = remember { FocusRequester() }
    var nilai by remember { mutableStateOf(TextFieldValue(isi, TextRange(isi.length))) }
    if (nilai.text != isi) nilai = TextFieldValue(isi, TextRange(isi.length))
    LaunchedEffect(aktif) { if (aktif) minta.requestFocus() }
    Row(
        Modifier.fillMaxWidth().height(48.dp).garisBawah(animateColorAsState(if (aktif) W.Terang else W.Garis, label = "garis").value, 1.5.dp).clickable(interactionSource = null, indication = null) { minta.requestFocus() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(label, teks(sempit(15, 16.dp), warna = W.Redup), Modifier.width(98.dp), 1)
        BasicTextField(
            nilai,
            { v ->
                val t = v.text.replace("\n", " ")
                if (t.length <= maks || t.length < nilai.text.length) {
                    nilai = v.copy(text = t)
                    if (t != isi) ubah(t)
                }
            },
            Modifier.weight(1f).focusRequester(minta).onFocusChanged { if (it.isFocused && !aktif) fokus() }.semantics { contentDescription = label },
            textStyle = teks(16.sp), singleLine = true, cursorBrush = SolidColor(W.Terang),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = aksi),
            keyboardActions = KeyboardActions(onNext = { selesai() }, onDone = { selesai() }),
        )
        ekor()
    }
}

@Composable
private fun Panel(vm: Vm, b: Buku, f: Isian, lanjut: (Isian) -> Unit) = AnimatedContent(
    f.langkah.takeIf { it == Langkah.Kategori || it == Langkah.Dompet || it == Langkah.Ke },
    Modifier.fillMaxWidth().background(W.Gelap).navigationBarsPadding().height(if (jendela().height < 700.dp) 236.dp else 292.dp).padding(horizontal = 12.dp, vertical = 10.dp),
    transitionSpec = { fadeIn(tween(180, 50)) + slideInVertically(tween(260, easing = Halus)) { it / 14 } togetherWith fadeOut(tween(70)) },
    label = "panel",
) { langkah ->
    when (langkah) {
        Langkah.Kategori -> {
            val isi = b.kategori.filter { it.jenis == f.jenis && !it.arsip }
            // yang punya sub menunggu subnya dipilih, tapi sudah bisa disimpan tanpa itu
            fun pilih(id: Long) = f.pilihKategori(id).let { if (b.subDari(id).isEmpty() || id == f.kategori) lanjut(it) else vm.isian = it.copy(langkah = Langkah.Kategori) }
            val k = isi.firstOrNull { it.id == f.kategori && b.subDari(it.id).isNotEmpty() }
            if (k == null) Kisi(isi.map { Triple(it.id, it.nama, it.ikon) }, f.kategori, { b.subDari(it).isNotEmpty() }, ::pilih)
            else DuaKolom(b, isi, k, f.sub, ::pilih, { lanjut(f.pilihKategori(k.id, it)) }) { vm.lembar = Lembar.IsiSub(k, null, dariForm = true) }
        }
        Langkah.Dompet -> Kisi(b.dompetAktif.map { Triple(it.id, it.nama, null) }, f.dompet) { lanjut(f.copy(dompet = it, ke = f.ke.takeIf { k -> k != it })) }
        Langkah.Ke -> {
            val lain = b.dompetAktif.filter { it.id != f.dompet }
            if (lain.isEmpty()) Kosong(tr("Baru ada satu dompet. Tambah dulu lewat menu Saldo.", "You only have one wallet. Add another under Balance."))
            else Kisi(lain.map { Triple(it.id, it.nama, null) }, f.ke) { lanjut(f.copy(ke = it)) }
        }
        else -> Angka(vm) { vm.isian?.let(lanjut) }
    }
}

@Composable
private fun Kisi(isi: List<Triple<Long, String, String?>>, dipilih: Long?, bercabang: (Long) -> Boolean = { false }, klik: (Long) -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(7.dp),
) {
    // di layar kecil ikon dan hurufnya mengalah, supaya "Transport" tidak patah di tengah kata
    val kecil = jendela().width < 360.dp
    val huruf = if (kecil) sempit(12, 12.dp) else sempit(13, 13.dp)
    isi.chunked(3).forEach { baris ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
            baris.forEach { (id, nama, ikon) ->
                val ya = id == dipilih
                Row(
                    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (ya) W.Terang else W.Naik)
                        .clickable(role = Role.RadioButton) { klik(id) }.semantics { selected = ya }.padding(horizontal = if (kecil) 5.dp else 7.dp),
                    Arrangement.spacedBy(if (kecil) 5.dp else 6.dp), Alignment.CenterVertically,
                ) {
                    if (ikon != null) GambarKategori(ikon, if (kecil) 22.dp else 26.dp) else Ik(R.drawable.ic_wallet, if (ya) W.DiTerang else W.Tinta, 20.dp)
                    T(nama, teks(huruf, 500, if (ya) W.DiTerang else W.Tinta).copy(lineHeight = sempit(15, 16.dp)), Modifier.weight(1f), 2)
                    if (bercabang(id)) Ik(R.drawable.ic_caret_right, if (ya) W.DiTerang else W.Redup, 12.dp)
                }
            }
            repeat(3 - baris.size) { Box(Modifier.weight(1f)) }
        }
    }
}

/** Kategori di kiri, sub dari yang dipilih di kanan. Menekan kategorinya sekali lagi berarti tanpa sub. */
@Composable
private fun DuaKolom(b: Buku, kategori: List<Kategori>, dipilih: Kategori, sub: Long?, klik: (Long) -> Unit, pilihSub: (Long?) -> Unit, baru: () -> Unit) = Row(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
    val jarak = Arrangement.spacedBy(6.dp)
    LazyColumn(Modifier.weight(.48f).fillMaxHeight(), rememberLazyListState((kategori.indexOf(dipilih) - 1).coerceAtLeast(0)), verticalArrangement = jarak) {
        items(kategori, key = { it.id }) { k ->
            val ya = k.id == dipilih.id
            val warna = if (ya) W.DiTerang else W.Tinta
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (ya) W.Terang else Color.Transparent)
                    .clickable(onClickLabel = if (ya) tr("Pakai tanpa sub", "Use without a subcategory") else null, role = Role.RadioButton) { klik(k.id) }.semantics { selected = ya }.padding(horizontal = 9.dp),
                Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
            ) {
                GambarKategori(k.ikon, 26.dp)
                T(k.nama, teks(sempit(14, 15.dp), 500, warna), Modifier.weight(1f), 1)
                if (b.subDari(k.id).isNotEmpty()) Ik(R.drawable.ic_caret_right, if (ya) warna else W.Redup, 14.dp)
            }
        }
    }
    LazyColumn(Modifier.weight(.52f).fillMaxHeight(), verticalArrangement = jarak) {
        items(b.subDari(dipilih.id), key = { it.id }) { s ->
            val ya = s.id == sub
            Box(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (ya) W.Terang else W.Naik)
                    .clickable(role = Role.RadioButton) { pilihSub(s.id) }.semantics { selected = ya }.padding(horizontal = 13.dp),
                Alignment.CenterStart,
            ) { T(s.nama, teks(sempit(14, 15.dp), 500, if (ya) W.DiTerang else W.Tinta), baris = 1) }
        }
        item("bawah") {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                listOf(tr("Tanpa sub", "None") to { pilihSub(null) }, tr("Baru", "New") to baru).forEachIndexed { i, (s, aksi) ->
                    Row(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = aksi)
                            .semantics(true) { contentDescription = if (i == 0) tr("Tanpa subkategori", "No subcategory") else tr("Tambah subkategori", "Add subcategory") },
                        Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
                    ) { if (i == 1) Ik(R.drawable.ic_plus, W.Redup, 15.dp); T(s, teks(sempit(13, 14.dp), 500, W.Redup), baris = 1) }
                }
            }
        }
    }
}

@Composable
private fun Angka(vm: Vm, selesai: () -> Unit) = Column(Modifier.fillMaxSize(), Arrangement.spacedBy(7.dp)) {
    // selalu dari isian terbaru, supaya ketikan cepat tidak ada yang hilang
    fun ubah(aksi: Isian.() -> Isian) { vm.isian = vm.isian?.aksi() }
    val hapus: @Composable RowScope.() -> Unit = { Tuts(label = tr("Hapus angka", "Delete digit"), ikon = R.drawable.ic_backspace, lama = { ubah { copy(sen = 0) } }) { ubah { hapusAngka() } } }
    val ganti: @Composable RowScope.() -> Unit = {
        Tuts(label = if (vm.pakaiLembaran) tr("Pakai angka", "Use numbers") else tr("Pakai lembaran uang", "Use banknotes"), ikon = if (vm.pakaiLembaran) R.drawable.ic_numpad else R.drawable.ic_money) { vm.pakaiLembaran = !vm.pakaiLembaran }
    }
    val baris = Modifier.weight(1f).fillMaxWidth()
    if (vm.pakaiLembaran) {
        LEMBAR.indices.chunked(4).forEachIndexed { r, isi ->
            Row(baris, Arrangement.spacedBy(7.dp)) {
                isi.forEach { i -> Tuts(tr("${LEMBAR[i].first / 1000} rb", "${LEMBAR[i].first / 1000}k"), warna = W.Lembar[i]) { ubah { lembar(LEMBAR[i].first) } } }
                if (r == 1) Tuts("500") { ubah { lembar(500) } }
            }
        }
        Row(baris, Arrangement.spacedBy(7.dp)) {
            hapus(); ganti()
            Tuts(tr("Selesai", "Done"), lebar = 2f, utama = true, klik = selesai)
        }
    } else {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", "000")).forEachIndexed { r, isi ->
            Row(baris, Arrangement.spacedBy(7.dp)) {
                isi.forEach { n -> Tuts(n) { ubah { angka(n) } } }
                when (r) {
                    0 -> hapus()
                    1 -> Tuts(label = tr("Buka kalkulator", "Open calculator"), ikon = R.drawable.ic_calculator) { ubah { bukaKalkulator() } }
                    2 -> ganti()
                    else -> Tuts(tr("Selesai", "Done"), utama = true, klik = selesai)
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
internal fun RowScope.Tuts(
    s: String = "", label: String? = null, ikon: Int? = null, warna: Color? = null, lebar: Float = 1f, utama: Boolean = false,
    lama: (() -> Unit)? = null, latar: Color = W.Naik, tinta: Color = W.Tinta, klik: () -> Unit,
) {
    val view = LocalView.current
    val bentuk = RoundedCornerShape(12.dp)
    Box(
        Modifier.weight(lebar).fillMaxHeight()
            .then(if (warna != null) Modifier.uang(warna, bentuk, 70f) else Modifier.clip(bentuk).background(if (utama) W.Terang else latar))
            .combinedClickable(role = Role.Button, onLongClick = lama) {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                klik()
            },
        Alignment.Center,
    ) {
        if (ikon != null) Ik(ikon, tinta, label = label)
        else T(s, if (utama) teks(sempit(16, 17.dp), 600, W.DiTerang) else if (warna != null) angka(17.sp, 600, W.DiUang) else angka(21.sp, 600, tinta), if (label != null) Modifier.semantics { contentDescription = label } else Modifier, 1)
    }
}
