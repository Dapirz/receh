package id.receh.app

import android.content.Intent
import android.os.Bundle
import android.graphics.Color as AndroidColor
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import id.receh.app.ui.*
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) bukaForm(intent)
        setContent { vm.buku?.let { Aplikasi(vm, it) } }
        // layar pembuka tetap tampil sampai datanya terbaca
        val akar = findViewById<View>(android.R.id.content)
        akar.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (vm.buku == null && vm.pesan == null) return false
                akar.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        bukaForm(intent)
    }

    /** Dari notifikasi: langsung ke isian baru, tanpa membuang isian yang sedang dikerjakan. */
    private fun bukaForm(i: Intent) {
        if (i.getBooleanExtra(BUKA_FORM, false) && vm.isian == null) { vm.segarkanHari(); vm.baru(vm.hariIni) }
        i.removeExtra(BUKA_FORM)
    }

    override fun onResume() {
        super.onResume()
        vm.segarkanHari()
    }
}

@Composable
private fun Aplikasi(vm: Vm, b: Buku) = Box(Modifier.fillMaxSize().background(W.Dasar)) {
    val kaca = rememberLayerBackdrop()
    BackHandler(vm.tab != Tab.Catatan) { vm.tab = Tab.Catatan }
    // yang tertutup form atau lembar tidak ikut dibaca TalkBack
    val tertutup = if (vm.isian != null || vm.lembar != null) Modifier.clearAndSetSemantics { } else Modifier
    Box(tertutup.fillMaxSize().layerBackdrop(kaca).background(W.Dasar).statusBarsPadding().padding(top = 6.dp).geser(vm)) {
        when (vm.tab) {
            Tab.Catatan -> Beranda(vm, b)
            Tab.Statistik -> Statistik(vm, b)
            Tab.Saldo -> Saldo(vm, b)
            Tab.Lainnya -> Lain(vm, b)
        }
    }
    // supaya isi daftar tidak terbaca di celah bawah menu
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(Brush.verticalGradient(0f to Color.Transparent, .55f to W.Dasar)))
    Column(tertutup.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp, 0.dp, 16.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.End) {
        if (vm.tab == Tab.Catatan) Box(
            Modifier.shadow(12.dp, CircleShape).size(62.dp).clip(CircleShape).background(W.Terang).clickable(onClickLabel = "Tambah catatan", role = Role.Button) { vm.baru() },
            Alignment.Center,
        ) { Ik(R.drawable.ic_plus, W.DiTerang, 27.dp, "Tambah catatan") }
        Pemberitahuan(vm)
        Menu(vm, kaca)
    }
    vm.isian?.let {
        Box(if (vm.lembar != null) Modifier.clearAndSetSemantics { } else Modifier) { Form(vm, b, it) }
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp, 62.dp)) { Pemberitahuan(vm) }
    }
    LembarBawah(vm, b)
}

/** Geser kiri atau kanan untuk ganti bulan. */
private fun Modifier.geser(vm: Vm) = pointerInput(vm) {
    var x = 0f
    detectHorizontalDragGestures(
        onDragStart = { x = 0f },
        onDragEnd = { if (abs(x) > 70.dp.toPx() && (vm.tab == Tab.Catatan || vm.tab == Tab.Statistik)) vm.geserBulan(if (x < 0) 1 else -1) },
    ) { _, d -> x += d }
}

@Composable
private fun Menu(vm: Vm, kaca: LayerBackdrop) = Row(
    Modifier.fillMaxWidth().height(68.dp).drawBackdrop(
        backdrop = kaca,
        shape = { RoundedCornerShape(34.dp) },
        effects = { vibrancy(); blur(9.dp.toPx()); lens(16.dp.toPx(), 30.dp.toPx()) },
        onDrawSurface = { drawRect(W.Atas.copy(.6f)) },
    ).padding(6.dp),
) {
    Tab.entries.forEach { t ->
        val ya = t == vm.tab
        val ikon = when (t) {
            Tab.Catatan -> if (ya) R.drawable.ic_receipt_fill else R.drawable.ic_receipt
            Tab.Statistik -> if (ya) R.drawable.ic_chart_bar_horizontal_fill else R.drawable.ic_chart_bar_horizontal
            Tab.Saldo -> if (ya) R.drawable.ic_wallet_fill else R.drawable.ic_wallet
            Tab.Lainnya -> if (ya) R.drawable.ic_dots_three_fill else R.drawable.ic_dots_three
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(28.dp)).background(if (ya) Color.White.copy(.10f) else Color.Transparent)
                .clickable(role = Role.Tab) { vm.tab = t; vm.rincian = null }.semantics { selected = ya },
            Arrangement.Center, Alignment.CenterHorizontally,
        ) {
            Ik(ikon, if (ya) W.Tinta else W.Redup)
            T(t.judul, teks(13.sp, if (ya) 600 else 500, if (ya) W.Tinta else W.Redup), baris = 1)
        }
    }
}

@Composable
private fun Pemberitahuan(vm: Vm) = vm.pesan?.let { p ->
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).background(W.Tinta, RoundedCornerShape(27.dp)).padding(start = 20.dp, end = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        T(p.teks, teks(15.sp, 500, W.DiTerang), Modifier.weight(1f).padding(vertical = 6.dp))
        p.urungkan?.let { u ->
            Box(Modifier.height(48.dp).clip(CircleShape).clickable(role = Role.Button) { vm.tutupPesan(); u() }.padding(horizontal = 14.dp), Alignment.Center) { T("Urungkan", teks(15.sp, 700, W.DiTerang)) }
        }
    }
} ?: Unit

@Composable
private fun LembarBawah(vm: Vm, b: Buku) {
    val l = vm.lembar
    // isi terakhir tetap digambar selama animasi menutup
    var terakhir by remember { mutableStateOf(l) }
    if (l != null) terakhir = l
    BackHandler(l != null) { vm.lembar = null }
    AnimatedVisibility(l != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(.72f)).clickable(interactionSource = null, indication = null) { vm.lembar = null })
    }
    AnimatedVisibility(
        l != null, Modifier.fillMaxSize(),
        enter = slideInVertically(spring(.85f, Spring.StiffnessMediumLow)) { it / 2 } + fadeIn(tween(120)), exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(160)),
    ) {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 40.dp), Alignment.BottomCenter) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(W.Naik)
                    .clickable(interactionSource = null, indication = null) { }
                    .imePadding().navigationBarsPadding().then(if (terakhir is Lembar.Cari || terakhir is Lembar.PilihFoto) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(20.dp, 14.dp, 20.dp, 18.dp),
            ) { terakhir?.let { IsiLembar(vm, b, it) } }
        }
    }
}
