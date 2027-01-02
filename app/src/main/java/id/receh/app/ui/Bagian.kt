package id.receh.app.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.tr
import id.receh.app.Buku
import id.receh.app.Catatan
import id.receh.app.Jenis
import id.receh.app.Nominal
import id.receh.app.R
import id.receh.app.rp
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun T(s: String, gaya: TextStyle = teks(), m: Modifier = Modifier, baris: Int = Int.MAX_VALUE) =
    BasicText(s, m, gaya, overflow = TextOverflow.Ellipsis, maxLines = baris)

@Composable
fun T(s: AnnotatedString, gaya: TextStyle = teks(), m: Modifier = Modifier, baris: Int = Int.MAX_VALUE) =
    BasicText(s, m, gaya, overflow = TextOverflow.Ellipsis, maxLines = baris)

/** Ukuran huruf untuk tempat sempit: ikut pengaturan huruf HP, tapi berhenti di [maks]. */
@Composable
fun sempit(ukuran: Int, maks: Dp) = with(LocalDensity.current) { if (ukuran.sp.toDp() > maks) maks.toSp() else ukuran.sp }

/** Ukuran jendela aplikasi, bukan layarnya, supaya layar terbagi juga ikut. */
@Composable
fun jendela() = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.let { DpSize(it.width.toDp(), it.height.toDp()) } }

private const val AWALAN = "Rp "

private fun tulisan(sen: Long, ukuran: Int = 44) = buildAnnotatedString {
    withStyle(SpanStyle(W.Redup, fontSize = (ukuran * .45f).sp)) { append(AWALAN) }
    // titiknya diturunkan supaya sejajar dengan "Rp" yang lebih kecil
    if (Nominal.tutup) withStyle(SpanStyle(baselineShift = BaselineShift(-.2f))) { append(rp(sen)) } else append(rp(sen))
}

/** Angka besar yang mengecil sendiri kalau tidak muat. */
@Composable
fun Besar(sen: Long, m: Modifier = Modifier, ukuran: Int = 44, warna: Color = W.Tinta, tertata: (TextLayoutResult) -> Unit = {}) = BasicText(
    tulisan(sen, ukuran), m, angka(ukuran.sp, 700, warna), onTextLayout = tertata, maxLines = 1, autoSize = TextAutoSize.StepBased(18.sp, ukuran.sp),
)

/**
 * [Besar] yang angkanya bergulir dari [dari], hanya di angka yang berubah. Teks aslinya selalu sudah yang baru,
 * yang bergulir cuma gambarnya, jadi tidak ada yang perlu ditunggu. Diam kalau animasi HP dimatikan.
 */
@Composable
fun BesarBergulir(sen: Long, dari: Long?, m: Modifier = Modifier, warna: Color = W.Tinta) {
    val jalan = remember(sen, dari) { Animatable(if (dari == null || dari == sen) 1f else 0f) }
    LaunchedEffect(jalan) { jalan.animateTo(1f, tween(300, 120, Halus)) }
    val ukur = rememberTextMeasurer()
    var tata by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tutup = Nominal.tutup
    Besar(sen, m.drawWithContent {
        val baru = tata
        val p = jalan.value
        if (p >= 1f || dari == null || tutup || baru == null) return@drawWithContent drawContent()
        val a = tulisan(dari)
        val b = baru.layoutInput.text
        val lama = ukur.measure(a, baru.layoutInput.style, maxLines = 1, softWrap = false)
        val arah = if (sen > dari) 1 else -1
        // dicocokkan dari belakang, supaya satuan bertemu satuan
        b.indices.forEach { i ->
            val k = baru.getBoundingBox(i)
            val j = i - b.length + a.length
            val c = if (j >= AWALAN.length) a[j] else null
            clipRect(k.left, k.top, k.right, k.bottom) {
                if (i < AWALAN.length || c == b[i]) return@clipRect drawText(baru)
                translate(0f, arah * (1 - p) * k.height) { drawText(baru) }
                if (c != null) { val l = lama.getBoundingBox(j); translate(k.left - l.left, k.top - l.top - arah * p * k.height) { drawText(lama) } }
            }
        }
    }, warna = warna) { tata = it }
}

@Composable
fun Ik(@DrawableRes id: Int, warna: Color = W.Tinta, ukuran: Dp = 22.dp, label: String? = null) =
    Image(painterResource(id), label, Modifier.size(ukuran), colorFilter = ColorFilter.tint(warna))

/** Tombol ikon 48 dp. */
@Composable
fun TombolIkon(@DrawableRes id: Int, label: String, m: Modifier = Modifier, aktif: Boolean = true, klik: () -> Unit) =
    Box(
        m.size(48.dp).clip(CircleShape).alpha(if (aktif) 1f else .3f).clickable(aktif, onClickLabel = label, role = Role.Button, onClick = klik),
        Alignment.Center,
    ) { Ik(id, label = label) }

@Composable
fun Tombol(s: String, m: Modifier = Modifier, utama: Boolean = true, aktif: Boolean = true, @DrawableRes ikon: Int? = null, latar: Color = W.Naik, keterangan: String = tr("Hapus", "Delete"), huruf: TextUnit = 16.sp, klik: () -> Unit) {
    val warna = if (utama) W.DiTerang else W.Tinta
    Row(
        m.heightIn(min = 52.dp).alpha(if (aktif) 1f else .4f).clip(RoundedCornerShape(26.dp)).background(if (utama) W.Terang else latar)
            .clickable(aktif, role = Role.Button, onClick = klik).padding(horizontal = 18.dp),
        Arrangement.Center, Alignment.CenterVertically,
    ) {
        if (ikon != null) Ik(ikon, warna, 20.dp, if (s.isEmpty()) keterangan else null)
        if (ikon != null && s.isNotEmpty()) Spacer(Modifier.width(7.dp))
        if (s.isNotEmpty()) T(s, teks(huruf, 600, warna), baris = 1)
    }
}

/** Garis bergelombang seperti di lembaran uang, dihitung sekali untuk semua. */
private val gelombang = Path().apply {
    repeat(9) { k ->
        for (i in 0..52) {
            val x = i * 5f
            val y = (45 + sin(x / 260 * PI * 4 + k * .33) * (30 - k * 2.6)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
    }
}

fun DrawScope.garisUang(tinggi: Float = 90f, warna: Color = Color.White.copy(.13f)) {
    val s = density * tinggi / 90f
    clipRect {
        withTransform({ translate(0f, size.height / 2 - 45 * s); scale(s, s, Offset.Zero) }) {
            var x = 0f
            while (x * s < size.width) {
                withTransform({ translate(x, 0f) }) { drawPath(gelombang, warna, style = Stroke(.8f)) }
                x += 260f
            }
        }
    }
}

/** Latar lembaran uang. */
fun Modifier.uang(warna: Color, bentuk: Shape, tinggi: Float = 90f, garis: Boolean = true) = clip(bentuk).drawBehind {
    drawRect(Brush.linearGradient(listOf(lerp(warna, Color.White, .13f), warna, lerp(warna, Color.Black, .16f)), Offset.Zero, Offset(size.width, size.height * .4f)))
    if (garis) {
        garisUang(tinggi, if (warna == W.Pemasukan) W.DiPemasukan.copy(.16f) else Color.White.copy(.13f))
        drawRect(Color.White.copy(.25f), size = Size(size.width, density))
    }
}

fun Modifier.putus() = drawBehind {
    drawRoundRect(
        W.Garis, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(14.dp.toPx()),
    )
}

fun Modifier.garisBawah(warna: Color = W.Garis, tebal: Dp = 1.dp) = drawBehind {
    drawRect(warna, Offset(0f, size.height - tebal.toPx()), Size(size.width, tebal.toPx()))
}

/** Arsiran tanda libur. */
fun Modifier.arsir() = drawBehind {
    drawRect(W.Sel)
    val l = 5.dp.toPx()
    clipRect {
        var x = -size.height
        while (x < size.width) {
            drawLine(W.Arsir, Offset(x, size.height), Offset(x + size.height, 0f), l)
            x += l * 2.8f
        }
    }
}

val IKON = linkedMapOf(
    "makan" to R.drawable.k_makan,
    "jajan" to R.drawable.k_jajan,
    "kopi" to R.drawable.k_kopi,
    "rokok" to R.drawable.k_rokok,
    "transport" to R.drawable.k_transport,
    "bensin" to R.drawable.k_bensin,
    "bus" to R.drawable.k_bus,
    "pesawat" to R.drawable.k_pesawat,
    "belanja" to R.drawable.k_belanja,
    "barang" to R.drawable.k_barang,
    "baju" to R.drawable.k_baju,
    "rumah" to R.drawable.k_rumah,
    "listrik" to R.drawable.k_listrik,
    "air" to R.drawable.k_air,
    "cucian" to R.drawable.k_cucian,
    "hp" to R.drawable.k_hp,
    "laptop" to R.drawable.k_laptop,
    "bayar" to R.drawable.k_bayar,
    "admin" to R.drawable.k_admin,
    "kartu" to R.drawable.k_kartu,
    "koin" to R.drawable.k_koin,
    "sehat" to R.drawable.k_sehat,
    "klinik" to R.drawable.k_klinik,
    "cukur" to R.drawable.k_cukur,
    "olahraga" to R.drawable.k_olahraga,
    "belajar" to R.drawable.k_belajar,
    "sosial" to R.drawable.k_sosial,
    "acara" to R.drawable.k_acara,
    "nonton" to R.drawable.k_nonton,
    "game" to R.drawable.k_game,
    "hewan" to R.drawable.k_hewan,
    "hadiah" to R.drawable.k_hadiah,
    "terduga" to R.drawable.k_terduga,
    "kiriman" to R.drawable.k_kiriman,
    "gaji" to R.drawable.k_gaji,
    "bonus" to R.drawable.k_bonus,
    "lain" to R.drawable.k_lain,
)

/** Emoji terakhir di [teks], utuh dengan warna kulit, bendera, atau gabungannya. Null kalau tidak ada. */
fun emojiDari(teks: String): String? {
    val batas = android.icu.text.BreakIterator.getCharacterInstance().apply { setText(teks) }
    fun sifat(c: Int, s: Int) = android.icu.lang.UCharacter.hasBinaryProperty(c, s)
    return generateSequence(batas.first() to batas.next()) { (_, a) -> a to batas.next() }.takeWhile { it.second != android.icu.text.BreakIterator.DONE }
        .map { (a, z) -> teks.substring(a, z) }
        .lastOrNull { s ->
            '\uFE0F' in s || s.codePoints().anyMatch { sifat(it, android.icu.lang.UProperty.EMOJI_PRESENTATION) || it > 0x2190 && sifat(it, android.icu.lang.UProperty.EMOJI) }
        }
}

/** Ikon bawaan, atau emoji pilihan pengguna yang digambar oleh huruf emoji di HP. */
@Composable
fun GambarKategori(ikon: String, ukuran: Dp = 28.dp) {
    val bawaan = IKON[ikon]
    if (bawaan != null || ikon.isEmpty() || ikon.all { it < '\u0080' && it.isLetter() }) return Image(painterResource(bawaan ?: R.drawable.k_lain), null, Modifier.size(ukuran))
    // ukurannya tetap, tidak ikut pengaturan huruf HP
    val huruf = with(LocalDensity.current) { (ukuran * .8f).toSp() }
    Box(Modifier.size(ukuran).clearAndSetSemantics { }, Alignment.Center) { BasicText(ikon, Modifier.wrapContentSize(unbounded = true), TextStyle(fontSize = huruf), maxLines = 1, softWrap = false) }
}

@Composable
private fun GambarCatatan(b: Buku, c: Catatan, ukuran: Dp) {
    if (c.jenis == Jenis.Transfer) Box(Modifier.size(ukuran), Alignment.Center) { Ik(R.drawable.ic_arrows_left_right, ukuran = 20.dp) }
    else GambarKategori(b.kategori(c.kategori)?.ikon.orEmpty(), ukuran)
}

fun warnaCatatan(c: Catatan) = when (c.jenis) {
    Jenis.Masuk -> W.Pemasukan
    Jenis.Transfer -> Color(0xFF345A68)
    else -> W.untuk(c.sen)
}

private fun judul(b: Buku, c: Catatan, tambahan: Color) = buildAnnotatedString {
    append(b.judul(c))
    if (c.ket.isNotBlank()) withStyle(SpanStyle(tambahan, 14.sp, androidx.compose.ui.text.font.FontWeight(400))) { append("  " + c.ket) }
}

/** Tanda kecil untuk catatan yang berulang atau punya foto. */
@Composable
private fun Tanda(b: Buku, c: Catatan, warna: Color) {
    if (b.aturan(c) != null) Ik(R.drawable.ic_repeat, warna, 15.dp, tr("Berulang", "Repeat"))
    if (c.tag.isNotEmpty()) Ik(R.drawable.ic_tag, warna, 15.dp, "Tag: ${c.tag.joinToString()}")
    if (c.foto != null) Ik(R.drawable.ic_image, warna, 16.dp, tr("Ada foto", "Has a photo"))
}

private fun jumlah(c: Catatan) = if (c.jenis == Jenis.Masuk) plus(c.sen) else AnnotatedString(rp(c.sen))

/** Jumlah dengan tanda plus. Plus di huruf Anybody terlalu kecil, jadi dipinjam dari Onest. */
fun plus(sen: Long, tulis: (Long) -> String = ::rp) = buildAnnotatedString {
    if (sen > 0) withStyle(SpanStyle(fontFamily = Onest)) { append("+") }
    append(tulis(sen))
}

/** Baris catatan biasa. Garis kiri memakai warna lembaran sesuai besarnya. */
@Composable
fun Baris(b: Buku, c: Catatan, tambahan: String? = null, klik: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = klik),
    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Box(Modifier.size(5.dp, 32.dp).background(warnaCatatan(c), RoundedCornerShape(3.dp)))
    GambarCatatan(b, c, 30.dp)
    Column(Modifier.weight(1f)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { T(judul(b, c, W.Redup), teks(15.sp, 500), Modifier.weight(1f, false), 1); Tanda(b, c, W.Redup) }
        T(listOfNotNull(b.tempat(c), tambahan).joinToString(", "), teks(13.sp, warna = W.Redup), baris = 1)
    }
    T(jumlah(c), angka(16.sp, 500, if (c.jenis == Jenis.Masuk) W.Masuk else W.Tinta), baris = 1)
}

/** Tumpukan lembaran untuk catatan di satu hari. */
@Composable
fun Tumpukan(b: Buku, isi: List<Catatan>, klik: (Catatan) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy((-28).dp)) {
    isi.forEachIndexed { i, c ->
        val bentuk = RoundedCornerShape(14.dp)
        val tinta = if (c.jenis == Jenis.Masuk) W.DiPemasukan else Color.White
        Row(
            Modifier.fillMaxWidth().height(if (i == isi.lastIndex) 52.dp else 78.dp).uang(warnaCatatan(c), bentuk)
                .border(1.dp, Color.Black.copy(.18f), bentuk)
                .clickable(role = Role.Button) { klik(c) }.padding(start = 12.dp, end = 16.dp),
            Arrangement.spacedBy(11.dp),
        ) {
            Row(Modifier.height(50.dp).weight(1f), Arrangement.spacedBy(11.dp), Alignment.CenterVertically) {
                GambarCatatan(b, c, 30.dp)
                T(judul(b, c, tinta.copy(.88f)), teks(16.sp, 600, tinta), Modifier.weight(1f), 1)
                Tanda(b, c, tinta)
                T(jumlah(c), angka(18.sp, 600, tinta), baris = 1)
            }
        }
    }
}

@Composable
fun Kosong(s: String, m: Modifier = Modifier) = Box(m.fillMaxWidth().putus().padding(16.dp, 20.dp)) { T(s, teks(warna = W.Redup)) }

@Composable
fun Judul(s: String, m: Modifier = Modifier) = T(s, teks(17.sp, 600), m.padding(top = 28.dp))

@Composable
fun Pilihan(isi: List<Pair<String, Boolean>>, m: Modifier = Modifier, klik: (Int) -> Unit) =
    Row(m.clip(RoundedCornerShape(26.dp)).background(W.Gelap).padding(2.dp).pil(isi.indexOfFirst { it.second }.coerceAtLeast(0), isi.size, W.Naik, 24.dp)) {
        isi.forEachIndexed { i, (s, aktif) -> Segmen(s, aktif) { klik(i) } }
    }

@Composable
private fun RowScope.Segmen(s: String, aktif: Boolean, klik: () -> Unit) = Box(
    Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp))
        .clickable(role = Role.Tab, onClick = klik).semantics { selected = aktif },
    Alignment.Center,
) { T(s, teks(sempit(15, 16.dp), if (aktif) 600 else 500, if (aktif) W.Tinta else W.Redup), baris = 1) }

/** Penggeser 0 sampai 1. [selesai] dipanggil saat jari diangkat. */
@Composable
fun Geseran(nilai: Float, label: String, jalur: Brush, selesai: () -> Unit, ubah: (Float) -> Unit) {
    val geser by rememberUpdatedState(ubah)
    val usai by rememberUpdatedState(selesai)
    Box(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(nilai, 0f..1f)
                setProgress { geser(it.coerceIn(0f, 1f)); usai(); true }
            }
            .pointerInput(Unit) {
                fun ke(x: Float) = geser(((x - 14.dp.toPx()) / (size.width - 28.dp.toPx())).coerceIn(0f, 1f))
                detectTapGestures { ke(it.x); usai() }
            }
            .pointerInput(Unit) {
                fun ke(x: Float) = geser(((x - 14.dp.toPx()) / (size.width - 28.dp.toPx())).coerceIn(0f, 1f))
                detectHorizontalDragGestures(onDragEnd = { usai() }, onDragCancel = { usai() }) { p, _ -> p.consume(); ke(p.position.x) }
            }
            .drawBehind {
                val r = 14.dp.toPx()
                val t = 16.dp.toPx()
                drawRoundRect(jalur, Offset(0f, (size.height - t) / 2), Size(size.width, t), CornerRadius(t / 2))
                val x = r + nilai * (size.width - 2 * r)
                drawCircle(Color.Black.copy(.35f), r + 1.5.dp.toPx(), Offset(x, size.height / 2))
                drawCircle(Color.White, r, Offset(x, size.height / 2))
            },
    )
}
