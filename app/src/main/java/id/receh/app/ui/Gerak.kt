package id.receh.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import kotlin.math.roundToInt
import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Cepat di awal, mengerem halus di akhir. Dipakai semua perpindahan supaya terasa satu aplikasi. */
val Halus = CubicBezierEasing(.05f, .7f, .1f, 1f)

/** Semua animasi berjalan tiga perempat dari durasi yang tertulis di kodenya, dikalikan lagi dengan skala animasi di pengaturan HP. */
object Tempo : MotionDurationScale {
    private var hp = 1f
    override val scaleFactor get() = hp * .75f

    fun muat(ctx: Context) { hp = Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) }
}

/**
 * Menyingkirkan tombol tambah saat daftar digulir turun, supaya jumlah di bawahnya terbaca.
 * Muncul lagi begitu digulir naik [naik] piksel, atau saat daftarnya sudah mentok.
 */
class Sembunyi(private val turun: Float, private val naik: Float) : NestedScrollConnection {
    var ya by mutableStateOf(false)
        private set
    private var jarak = 0f

    fun tampil() { ya = false; jarak = 0f }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val y = consumed.y
        if (y == 0f) { if (available.y != 0f) tampil(); return Offset.Zero }
        if (y * jarak < 0) jarak = 0f
        jarak += y
        if (jarak <= -turun) ya = true else if (jarak >= naik) ya = false
        return Offset.Zero
    }
}

/** Umpan balik saat ditekan: mengecil sedikit dan terang sebentar. Hanya digambar ulang, tidak menata ulang layar. */
object Tekan : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = Titik(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 1

    private class Titik(private val sumber: InteractionSource) : Modifier.Node(), DrawModifierNode {
        private val p = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                sumber.interactions.collect { i ->
                    when (i) {
                        is PressInteraction.Press -> launch { p.animateTo(1f, tween(80)) }
                        // ketukan kilat tetap terlihat: naik dulu, baru turun
                        is PressInteraction.Release, is PressInteraction.Cancel -> launch {
                            if (i is PressInteraction.Release && p.value < .6f) p.animateTo(.8f, tween(50))
                            p.animateTo(0f, spring(.7f, 500f))
                        }
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val v = p.value
            if (v == 0f) return drawContent()
            // baris lebar mengecil sama banyaknya dalam piksel dengan tombol kecil
            val s = 1f - v * (6.dp.toPx() / size.maxDimension).coerceAtMost(.08f)
            scale(s) { this@draw.drawContent() }
            drawRect(W.Tinta.copy((.07f * v).coerceIn(0f, 1f)))
        }
    }
}

/** Dari 0 ke 1 saat halamannya dibuka atau [kunci] berganti. Dipegang halamannya, bukan barisnya, supaya tidak terulang saat digulir. */
@Composable
fun tumbuh(kunci: Any? = null): State<Float> {
    val p = remember(kunci) { Animatable(0f) }
    LaunchedEffect(p) { p.animateTo(1f, tween(460, 60, Halus)) }
    return p.asState()
}

/** Batang mendatar yang memanjang mengikuti [p]. Hanya memotong gambarnya, jadi tidak ada yang ditata ulang. */
fun Modifier.memanjang(p: State<Float>, keKiri: Boolean = false) = drawWithContent {
    val x = size.width * p.value
    if (p.value >= 1f) drawContent() else if (keKiri) clipRect(left = size.width - x) { this@drawWithContent.drawContent() } else clipRect(right = x) { this@drawWithContent.drawContent() }
}

/** Selebar [bagian] dari tempatnya. Dibaca saat menata, jadi isinya tidak disusun ulang tiap bingkai. */
fun Modifier.selebar(bagian: State<Float>) = layout { m, k ->
    val x = (k.maxWidth * bagian.value).roundToInt()
    m.measure(k.copy(minWidth = x, maxWidth = x)).let { layout(it.width, it.height) { it.place(0, 0) } }
}

/** Nilai sebelum yang sekarang, untuk angka yang bergulir. Null saat pertama tampil. */
@Composable
fun sebelum(nilai: Long): Long? {
    val ingat = remember { arrayOfNulls<Long>(1) }
    val lalu = remember(nilai) { ingat[0] }
    SideEffect { ingat[0] = nilai }
    return lalu
}

/** Kalimat yang berganti dengan halus. */
@Composable
fun Berganti(s: String, gaya: TextStyle, m: Modifier = Modifier) = AnimatedContent(
    s, m, { fadeIn(tween(220, 60)) togetherWith fadeOut(tween(90)) using SizeTransform(false) { _, _ -> tween(260, easing = Halus) } }, label = "kalimat",
) { T(it, gaya) }

/** Latar pilihan aktif yang meluncur di antara [n] kolom sama lebar. */
@Composable
fun Modifier.pil(ke: Int, n: Int, warna: Color, sudut: Dp): Modifier {
    val x = animateFloatAsState(ke.toFloat(), spring(.82f, 520f), label = "pil")
    return drawBehind {
        val l = size.width / n
        drawRoundRect(warna, Offset(x.value * l, 0f), Size(l, size.height), CornerRadius(sudut.toPx()))
    }
}
