package id.receh.app

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.core.view.WindowCompat
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.snapshotFlow
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.pointer.PointerEventPass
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import id.receh.app.ui.*
import kotlin.math.abs

class MainActivity : ComponentActivity() {
    private val vm: Vm by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(AndroidColor.TRANSPARENT), SystemBarStyle.dark(AndroidColor.TRANSPARENT))
        super.onCreate(savedInstanceState)
        Bahasa.muat(this)
        if (savedInstanceState == null) bukaForm(intent)
        Tempo.muat(this)
        @OptIn(ExperimentalComposeUiApi::class)
        val induk = window.decorView.createLifecycleAwareWindowRecomposer(Tempo, lifecycle)
        setContent(induk) { CompositionLocalProvider(LocalIndication provides Tekan) { Terkunci(vm) { val b = vm.buku; if (b != null) CompositionLocalProvider(LocalSuara provides rememberSuara(vm)) { Aplikasi(vm, b) } else if (vm.gagalBuka) GagalBuka(vm) } } }
        // Vm harus sudah dibuat di sini: snapshotFlow tidak boleh menulis state, sedangkan Vm mengisi tema saat dibuat
        val v = vm
        lifecycleScope.launch { snapshotFlow { v.pakaiKunci }.collect(::samarkan) }
        lifecycleScope.launch { snapshotFlow { W.tema to (v.lembar != null && !v.terkunci) }.collect { (t, lembar) -> warnaiJendela(t, lembar) } }
        // ganti hari juga selagi layarnya menyala lewat tengah malam
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) { v.segarkanHari(); delay(Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).toMillis() + 200) }
            }
        }
        // layar pembuka tetap tampil sampai datanya terbaca
        val akar = findViewById<View>(android.R.id.content)
        akar.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (vm.buku == null && !vm.gagalBuka) return false
                akar.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        })
    }

    /** Ikon status bar, latar jendela, dan layar pembuka berikutnya mengikuti tema. Di belakang lembar selalu gelap. */
    private fun warnaiJendela(t: Tema, lembar: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).run { isAppearanceLightStatusBars = t.cerah && !lembar; isAppearanceLightNavigationBars = t.cerah }
        window.setBackgroundDrawable(t.dasar.toArgb().toDrawable())
        splashScreen.setSplashScreenTheme(if (t.cerah) R.style.Receh_Terang else R.style.Receh)
    }

    /** Isi Receh tidak ikut terlihat di daftar aplikasi terbaru selama kuncinya dipakai. */
    private fun samarkan(ya: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!ya)
        else if (ya) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun onStart() {
        super.onStart()
        Tempo.muat(this)
        vm.kembali()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) { vm.ditinggal(); vm.cadangkanOtomatis() }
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
}

@Composable
private fun Aplikasi(vm: Vm, b: Buku) = Box(Modifier.fillMaxSize().background(W.Dasar)) {
    val lapis = rememberLayerBackdrop()
    val kaca = if (vm.kaca != Kaca.Mati) lapis else null
    BackHandler(vm.tab != Tab.Catatan) { vm.tab = Tab.Catatan }
    val rapat = LocalDensity.current
    val sembunyi = remember(rapat) { with(rapat) { Sembunyi(24.dp.toPx(), 8.dp.toPx()) } }
    LaunchedEffect(sembunyi, vm.tab, vm.tampilan, vm.bulan, vm.saring, vm.isian == null, b) { sembunyi.tampil() }
    // dengan TalkBack tombolnya tetap di tempat, supaya tidak hilang saat dicari
    val ctx = LocalContext.current
    val talkback = remember { ctx.getSystemService(AccessibilityManager::class.java) }
    // yang tertutup form atau lembar tidak ikut dibaca TalkBack
    val tertutup = if (vm.isian != null || vm.lembar != null) Modifier.clearAndSetSemantics { } else Modifier
    Box(tertutup.fillMaxSize().nestedScroll(sembunyi).then(if (kaca != null) Modifier.layerBackdrop(kaca) else Modifier).background(W.Dasar).statusBarsPadding().padding(top = 6.dp).then(if (vm.tab == Tab.Statistik) Modifier.geser(vm) else Modifier)) {
        AnimatedContent(
            vm.tab,
            transitionSpec = {
                val arah = if (targetState > initialState) 1 else -1
                fadeIn(tween(200, 40)) + slideInHorizontally(tween(320, easing = Halus)) { arah * it / 12 } togetherWith fadeOut(tween(80))
            },
            label = "tab",
        ) {
            when (it) {
                Tab.Catatan -> Beranda(vm, b)
                Tab.Statistik -> Statistik(vm, b)
                Tab.Saldo -> Saldo(vm, b)
                Tab.Lainnya -> Lain(vm, b)
            }
        }
    }
    // supaya isi daftar tidak terbaca di celah bawah menu
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(64.dp).background(Brush.verticalGradient(0f to Color.Transparent, .55f to W.Dasar)))
    Column(tertutup.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp, 0.dp, 16.dp, 10.dp), horizontalAlignment = Alignment.End) {
        AnimatedVisibility(vm.tab == Tab.Catatan && (!sembunyi.ya || talkback.isTouchExplorationEnabled), enter = scaleIn(spring(.7f, 420f), .6f) + fadeIn(tween(120)), exit = scaleOut(tween(140), .6f) + fadeOut(tween(120))) {
            TombolTambah(vm, kaca.takeIf { vm.kaca == Kaca.Bening })
        }
        Pemberitahuan(vm, true)
        Menu(vm, kaca)
    }
    LapisForm(vm, b)
    LapisKalkulator(vm)
    LembarBawah(vm, b)
    // di atas form dan lembar, supaya "sudah ada" dan Urungkan tetap terlihat
    if (vm.isian != null || vm.lembar != null) Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp, if (vm.lembar != null) 8.dp else 62.dp)) { Pemberitahuan(vm, false) }
}

/** Menahan sentuhan selama animasi menutup. */
@Composable
private fun Penahan() = Box(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } } })

@Composable
private fun GagalBuka(vm: Vm) = Box(Modifier.fillMaxSize().background(W.Dasar).safeDrawingPadding().padding(20.dp), Alignment.Center) {
    val pilih = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { it?.let(vm::pulihkanLangsung) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        T(tr("Data Receh tidak bisa dibuka", "Receh's data can't be opened"), teks(20.sp, 600))
        T(tr("Filenya tidak dihapus. Coba lagi dulu. Kalau tetap gagal, pulihkan dari cadangan, dan file yang sekarang tetap disisakan.", "The file hasn't been deleted. Try again first. If it still fails, restore a backup, and the current file is kept aside."), teks(warna = W.Redup))
        vm.pesan?.let { T(it.teks, teks(warna = W.Minus)) }
        Tombol(tr("Coba lagi", "Try again"), Modifier.fillMaxWidth()) { vm.muat() }
        Tombol(tr("Pulihkan cadangan", "Restore backup"), Modifier.fillMaxWidth(), utama = false) { pilih.launch(arrayOf("*/*")) }
    }
}

/** Form naik dari bawah saat dibuka dan turun lagi saat ditutup. */
@Composable
private fun LapisForm(vm: Vm, b: Buku) {
    val f = vm.isian
    // isi terakhir tetap digambar selama animasi menutup
    var terakhir by remember { mutableStateOf(f) }
    if (f != null) terakhir = f
    AnimatedVisibility(
        f != null, Modifier.fillMaxSize(),
        enter = slideInVertically(tween(340, easing = Halus)) { it / 5 } + fadeIn(tween(80)),
        exit = slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(180)),
    ) {
        Box(if (vm.lembar != null || f == null || f.kalkulator != null) Modifier.clearAndSetSemantics { } else Modifier) {
            (f ?: terakhir)?.let { Form(vm, b, it) }
            // sentuhan saat menutup tidak boleh membuka form lagi
            if (f == null) Penahan()
        }
    }
}

/** Kalkulator menutupi form, gerakannya sama. */
@Composable
private fun LapisKalkulator(vm: Vm) {
    val k = vm.isian?.kalkulator
    var terakhir by remember { mutableStateOf(k) }
    if (k != null) terakhir = k
    AnimatedVisibility(
        k != null, Modifier.fillMaxSize(),
        enter = slideInVertically(tween(340, easing = Halus)) { it / 5 } + fadeIn(tween(80)),
        exit = slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(180)),
    ) {
        Box(if (k == null) Modifier.clearAndSetSemantics { } else Modifier) {
            (k ?: terakhir)?.let { LayarKalkulator(vm, it) }
            if (k == null) Penahan()
        }
    }
}

/** Geser kiri atau kanan untuk ganti bulan di Statistik. Di Catatan, halamannya sendiri yang digeser. */
private fun Modifier.geser(vm: Vm) = pointerInput(vm) {
    var x = 0f
    detectHorizontalDragGestures(
        onDragStart = { x = 0f },
        onDragEnd = { if (abs(x) > 70.dp.toPx()) vm.geserBulan(if (x < 0) 1 else -1) },
    ) { _, d -> x += d }
}

@Composable
private fun Pemberitahuan(vm: Vm, bawah: Boolean) {
    val kini = vm.pesan
    var terakhir by remember { mutableStateOf(kini) }
    if (kini != null) terakhir = kini
    val arah = if (bawah) 1 else -1
    AnimatedVisibility(
        kini != null,
        enter = expandVertically(tween(260, easing = Halus), clip = false) + slideInVertically(tween(260, easing = Halus)) { arah * it / 2 } + fadeIn(tween(160)),
        exit = shrinkVertically(tween(200), clip = false) + fadeOut(tween(120)),
    ) {
        val p = terakhir ?: return@AnimatedVisibility
        Row(
            Modifier.padding(bottom = 12.dp).fillMaxWidth().heightIn(min = 54.dp).background(W.Tinta, RoundedCornerShape(27.dp)).padding(start = 20.dp, end = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            T(p.teks, teks(15.sp, 500, W.DiTerang), Modifier.weight(1f).padding(vertical = 6.dp))
            p.urungkan?.let { u ->
                // hanya sekali, walau ditekan lagi saat pesannya sedang menghilang
                Box(Modifier.height(48.dp).clip(CircleShape).clickable(role = Role.Button) { if (vm.pesan === p) { vm.tutupPesan(); u() } }.padding(horizontal = 14.dp), Alignment.Center) { T(tr("Urungkan", "Undo"), teks(15.sp, 700, W.DiTerang)) }
            }
        }
    }
}

/** Isi lembar yang berganti tanpa ditutup dulu muncul dengan halus, dan hari sebelum atau sesudahnya datang dari arahnya. */
@Composable
private fun Modifier.gantiLembar(l: Lembar): Modifier {
    val lalu = remember { arrayOfNulls<Lembar>(1) }
    // yang pertama sudah naik bersama lembarnya
    val p = remember(l) { Animatable(if (lalu[0] == null) 1f else 0f) }
    val arah = remember(l) { val d = (lalu[0] as? Lembar.Hari)?.tgl; if (d == null || l !is Lembar.Hari) 0 else l.tgl.compareTo(d).coerceIn(-1, 1) }
    SideEffect { lalu[0] = l }
    LaunchedEffect(p) { p.animateTo(1f, tween(280, easing = Halus)) }
    return graphicsLayer { alpha = p.value; translationX = arah * (1 - p.value) * 36.dp.toPx() }
}

@Composable
private fun LembarBawah(vm: Vm, b: Buku) {
    val l = vm.lembar
    // isi terakhir tetap digambar selama animasi menutup
    var terakhir by remember { mutableStateOf(l) }
    if (l != null) terakhir = l
    // dipasang saat lembarnya muncul, karena tombol Kembali jatuh ke yang terakhir dipasang. Kalau lebih dulu dari form, yang tertutup malah form-nya
    if (l != null) BackHandler { vm.lembar = null }
    AnimatedVisibility(l != null, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(if (W.tema.cerah) .5f else .72f)).clickable(interactionSource = null, indication = null) { vm.lembar = null })
    }
    AnimatedVisibility(
        l != null, Modifier.fillMaxSize(),
        enter = slideInVertically(tween(360, easing = Halus)) { it / 2 } + fadeIn(tween(120)), exit = slideOutVertically(tween(220)) { it / 2 } + fadeOut(tween(200)),
    ) {
        Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = 40.dp), Alignment.BottomCenter) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(W.Naik)
                    .clickable(interactionSource = null, indication = null) { }
                    .imePadding().navigationBarsPadding().animateContentSize(tween(260, easing = Halus)).then(if (terakhir is Lembar.Cari || terakhir is Lembar.PilihFoto) Modifier else Modifier.verticalScroll(rememberScrollState())).padding(20.dp, 14.dp, 20.dp, 18.dp),
            ) { terakhir?.let { Box(Modifier.gantiLembar(it)) { IsiLembar(vm, b, it) } } }
            if (l == null) Penahan()
        }
    }
}
