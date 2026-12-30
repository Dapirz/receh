package id.receh.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import id.receh.app.*
import id.receh.app.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val Pil = RoundedCornerShape(28.dp)

/** Efek kaca di menu bawah. Namanya tersimpan di pengaturan, jangan diganti. */
enum class Kaca(private val id: String, private val en: String) {
    Bening("Bening", "Clear"), Buram("Buram", "Frosted"), Mati("Mati", "Off");

    val judul get() = tr(id, en)

    companion object {
        /** [nyala] adalah pilihan nyala/mati dari versi 0.7.0. */
        fun baca(s: String?, nyala: Boolean) = entries.firstOrNull { it.name == s } ?: if (nyala) Bening else Mati
    }
}

/** Tombol tambah: ketuk untuk mengisi sendiri, tahan untuk bicara. [kaca] null berarti warnanya polos. */
@Composable
fun TombolTambah(vm: Vm, kaca: LayerBackdrop?) = Row(Modifier.padding(bottom = 12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
 val buka = bukaSuara(vm)
 val suara = { vm.tutupPetunjuk(); buka() }
 if (vm.petunjukSuara) Box(Modifier.weight(1f, false).heightIn(min = 48.dp).background(W.Atas, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClick = suara).padding(14.dp, 8.dp), Alignment.Center) {
    T(tr("Tahan + untuk mencatat lewat suara", "Hold + to add by voice"), teks(14.sp, 500))
 }
 Box {
  Box(
    Modifier.size(62.dp).then(
        if (kaca == null) Modifier.shadow(12.dp, CircleShape).background(W.Terang, CircleShape)
        else Modifier.drawBackdrop(
            backdrop = kaca,
            shape = { CircleShape },
            effects = { vibrancy(); blur(3.dp.toPx()); lens(14.dp.toPx(), 30.dp.toPx(), chromaticAberration = true) },
            onDrawSurface = { drawRect(W.Terang.copy(.9f)) },
        ),
    ).clip(CircleShape).combinedClickable(
        onClickLabel = tr("Tambah catatan", "Add entry"), role = Role.Button,
        onLongClickLabel = tr("Catat lewat suara", "Add by voice"), onLongClick = suara,
    ) { vm.tutupPetunjuk(); vm.baru() },
    Alignment.Center,
  ) { Ik(R.drawable.ic_plus, W.DiTerang, 27.dp, tr("Tambah catatan", "Add entry")) }
  // penanda kecil bahwa tombolnya juga bisa ditahan
  Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(23.dp).background(W.Atas, CircleShape).border(1.dp, W.Garis, CircleShape), Alignment.Center) {
      Ik(R.drawable.ic_microphone, W.Tinta, 13.dp)
  }
 }
}

/**
 * Menu bawah. Penanda tabnya bisa diseret di semua pilihan kaca. Pada [Kaca.Bening],
 * selama disentuh atau berpindah, penandanya menjadi tetesan kaca yang membiaskan
 * ikon di bawahnya. Saat diam tetesannya tidak digambar, supaya ringan.
 */
@Composable
fun Menu(vm: Vm, kaca: LayerBackdrop?) {
    val n = Tab.entries.size
    val posisi = remember { Animatable(vm.tab.ordinal.toFloat()) }
    val tekan = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val bening = vm.kaca == Kaca.Bening
    LaunchedEffect(vm.tab) {
        val ke = vm.tab.ordinal.toFloat()
        if (posisi.targetValue == ke && !posisi.isRunning && posisi.value == ke) return@LaunchedEffect
        if (bening) launch { tekan.animateTo(1f, tween(110)); tekan.animateTo(0f, tween(320, 90)) }
        posisi.animateTo(ke, spring(.78f, 420f))
    }
    val seret = Modifier.pointerInput(vm) {
        awaitEachGesture {
            val awal = awaitFirstDown(false, PointerEventPass.Initial)
            var geser = false
            var batal = false
            var tujuan = vm.tab.ordinal.toFloat()
            scope.launch { tekan.animateTo(1f, tween(140)) }
            while (true) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == awal.id } ?: break
                // sentuhan yang diambil alih sistem datang sebagai lepas yang sudah terpakai
                if (!c.pressed) { batal = c.isConsumed; if (geser) c.consume(); break }
                if (!geser && abs(c.position.x - awal.position.x) > viewConfiguration.touchSlop) geser = true
                if (geser) {
                    c.consume()
                    tujuan = (c.position.x / size.width * n - .5f).coerceIn(0f, n - 1f)
                    val t = tujuan
                    scope.launch { posisi.animateTo(t, spring(.9f, 1400f)) }
                }
            }
            if (geser) {
                val t = if (batal) vm.tab else Tab.entries[tujuan.roundToInt()]
                if (t != vm.tab) { vm.tab = t; vm.rincian = null }
                scope.launch { posisi.animateTo(t.ordinal.toFloat(), spring(.7f, 420f)) }
            }
            scope.launch { tekan.animateTo(0f, tween(320)) }
        }
    }
    val isi = rememberLayerBackdrop()
    Box(Modifier.fillMaxWidth().height(68.dp).then(seret)) {
        Row(
            Modifier.fillMaxSize().then(
                if (kaca == null) Modifier.shadow(10.dp, RoundedCornerShape(34.dp)).background(W.Atas, RoundedCornerShape(34.dp)).border(1.dp, W.Garis, RoundedCornerShape(34.dp))
                else (if (bening) Modifier.layerBackdrop(isi) else Modifier).drawBackdrop(
                    backdrop = kaca,
                    shape = { RoundedCornerShape(34.dp) },
                    effects = {
                        vibrancy()
                        if (bening) { blur(5.dp.toPx()); lens(20.dp.toPx(), 40.dp.toPx(), chromaticAberration = true) } else { blur(9.dp.toPx()); lens(16.dp.toPx(), 30.dp.toPx()) }
                    },
                    onDrawSurface = { drawRect(W.Atas.copy(if (bening) .64f else .6f)) },
                ),
            ).padding(6.dp).drawBehind {
                val l = size.width / n
                drawRoundRect(W.Tinta.copy(.10f), Offset(posisi.value * l, 0f), Size(l, size.height), CornerRadius(28.dp.toPx()))
            },
        ) {
            Tab.entries.forEach { t ->
                val ya = t == vm.tab
                val ikon = when (t) {
                    Tab.Catatan -> if (ya) R.drawable.ic_receipt_fill else R.drawable.ic_receipt
                    Tab.Statistik -> if (ya) R.drawable.ic_chart_bar_horizontal_fill else R.drawable.ic_chart_bar_horizontal
                    Tab.Saldo -> if (ya) R.drawable.ic_wallet_fill else R.drawable.ic_wallet
                    Tab.Lainnya -> if (ya) R.drawable.ic_dots_three_fill else R.drawable.ic_dots_three
                }
                // di atas kaca bening, abu-abu W.Redup bisa tenggelam oleh warna di belakangnya
                val warna = if (ya) W.Tinta else if (bening) W.Tinta.copy(.92f) else W.Redup
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(Pil)
                        .clickable(role = Role.Tab) { vm.tab = t; vm.rincian = null }.semantics { selected = ya },
                    Arrangement.Center, Alignment.CenterHorizontally,
                ) {
                    Ik(ikon, warna)
                    T(t.judul, teks(13.sp, if (ya) 600 else 500, warna), baris = 1)
                }
            }
        }
        val tampak by remember { derivedStateOf { tekan.value > .01f } }
        if (kaca != null && bening && tampak) Box(
            Modifier.padding(6.dp).fillMaxHeight().fillMaxWidth(1f / n)
                .graphicsLayer { translationX = posisi.value * size.width }
                .drawBackdrop(
                    backdrop = rememberCombinedBackdrop(kaca, isi),
                    shape = { Pil },
                    effects = { lens(12.dp.toPx() * tekan.value, 20.dp.toPx() * tekan.value, chromaticAberration = true) },
                    highlight = { Highlight.Default.copy(alpha = tekan.value) },
                    shadow = null,
                    innerShadow = { InnerShadow(radius = 8.dp * tekan.value, alpha = tekan.value) },
                    layerBlock = {
                        val v = (abs(posisi.velocity) / 40f).coerceAtMost(.18f)
                        scaleX = (1f + .10f * tekan.value) * (1f + v)
                        scaleY = (1f + .22f * tekan.value) * (1f - v * .5f)
                    },
                    onDrawSurface = { drawRect(W.Tinta.copy(.05f * tekan.value)) },
                ),
        )
    }
}
