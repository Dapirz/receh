package id.receh.app.ui

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import id.receh.app.*
import id.receh.app.R
import kotlinx.coroutines.delay

private fun bisa(ctx: Context, cara: Int) = ctx.getSystemService(BiometricManager::class.java)?.canAuthenticate(cara) == BiometricManager.BIOMETRIC_SUCCESS
fun adaBiometrik(ctx: Context) = bisa(ctx, Authenticators.BIOMETRIC_WEAK)
private fun adaKunciHp(ctx: Context) = bisa(ctx, Authenticators.DEVICE_CREDENTIAL)

/** Jendela sidik jari atau wajah dari Android, atau kunci layar HP kalau PIN Receh lupa. */
private fun minta(ctx: Context, lupa: Boolean, batal: CancellationSignal, gagal: (String) -> Unit, berhasil: () -> Unit) {
    val b = BiometricPrompt.Builder(ctx)
    if (lupa) b.setTitle(tr("Pakai kunci layar HP", "Use your phone's screen lock")).setDescription(tr("PIN Receh yang lama akan dihapus.", "Your old Receh PIN will be removed.")).setAllowedAuthenticators(Authenticators.DEVICE_CREDENTIAL)
    else b.setTitle(tr("Buka Receh", "Unlock Receh")).setNegativeButton(tr("Pakai PIN", "Use PIN"), ctx.mainExecutor) { _, _ -> }.setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK).setConfirmationRequired(false)
    b.build().authenticate(batal, ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { if (!batal.isCanceled) berhasil() }
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED && errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED) gagal(errString.toString())
        }
    })
}

/**
 * Isi Receh baru disusun setelah kunci pertama kali dibuka. Sesudah itu tetap ada di belakang layar kunci, tanpa
 * digambar dan tanpa terbaca TalkBack, supaya isian dan foto yang sedang diambil tidak hilang.
 */
@Composable
fun Terkunci(vm: Vm, isi: @Composable () -> Unit) {
    var pernah by remember { mutableStateOf(!vm.terkunci) }
    if (!vm.terkunci) pernah = true
    Box(Modifier.fillMaxSize().background(W.Dasar)) {
        if (pernah) Box(if (vm.terkunci) Modifier.fillMaxSize().clearAndSetSemantics { }.drawWithContent { } else Modifier.fillMaxSize()) { isi() }
        AnimatedVisibility(vm.terkunci, enter = EnterTransition.None, exit = slideOutVertically(tween(300, easing = Halus)) { -it / 5 } + fadeOut(tween(220))) { LayarKunci(vm) }
    }
}

@Composable
private fun LayarKunci(vm: Vm) {
    val ctx = LocalContext.current
    val layar = LocalActivity.current
    val fokus = LocalFocusManager.current
    val papan = LocalSoftwareKeyboardController.current
    // bisa berubah di pengaturan HP selagi terkunci
    var ada by remember { mutableStateOf(adaBiometrik(ctx) to adaKunciHp(ctx)) }
    val pakaiBiometrik = vm.biometrik && ada.first
    var pin by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf<String?>(null) }
    var salah by remember { mutableIntStateOf(0) }
    var sisa by remember { mutableLongStateOf(vm.sisaJeda) }
    var periksa by remember { mutableStateOf(false) }
    var batal by remember { mutableStateOf<CancellationSignal?>(null) }
    fun jendela(lupa: Boolean) {
        batal?.cancel()
        val b = CancellationSignal().also { batal = it }
        minta(ctx, lupa, b, { pesan = it }) { if (lupa) vm.lepasKunci(true) else vm.bukaKunci() }
    }
    // tombol kembali keluar dari Receh, bukan menutup isian yang ada di belakang kunci
    BackHandler { layar?.moveTaskToBack(true) }
    LaunchedEffect(Unit) { fokus.clearFocus(true); papan?.hide() }
    LaunchedEffect(salah) { do { sisa = vm.sisaJeda; delay(250) } while (sisa > 0) }
    // ditawarkan sekali tiap kali Receh dibuka, bukan tiap kali jendelanya ditutup
    var ditawari by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ada = adaBiometrik(ctx) to adaKunciHp(ctx); if (vm.biometrik && ada.first && !ditawari && vm.terkunci) { ditawari = true; jendela(false) } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { ditawari = false; pin = "" }
    DisposableEffect(Unit) { onDispose { batal?.cancel() } }

    Column(Modifier.fillMaxSize().background(W.Dasar).clickable(interactionSource = null, indication = null) { }.safeDrawingPadding().padding(horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            T(tr("Masukkan PIN", "Enter your PIN"), teks(20.sp, 600))
            LembarPin(pin.length, salah)
            val detik = (sisa + 999) / 1000
            T(
                if (sisa > 0) tr("Terlalu banyak salah. Coba lagi dalam $detik detik.", "Too many wrong tries. Try again in $detik ${if (detik == 1L) "second" else "seconds"}.") else pesan.orEmpty(),
                teks(warna = W.Minus).copy(textAlign = TextAlign.Center), Modifier.padding(top = 18.dp).heightIn(min = 44.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        PapanPin(
            kiri = { if (pakaiBiometrik) Tuts(label = tr("Buka dengan sidik jari atau wajah", "Unlock with fingerprint or face"), ikon = R.drawable.ic_fingerprint) { jendela(false) } else Spacer(Modifier.weight(1f)) },
            hapus = { if (!periksa) pin = pin.dropLast(1) },
        ) { n ->
            if (periksa || sisa > 0 || !vm.terkunci || pin.length >= Kunci.PANJANG) return@PapanPin
            pin += n
            pesan = null
            if (pin.length == Kunci.PANJANG) {
                periksa = true
                vm.cobaPin(pin) { ya -> periksa = false; if (ya) vm.bukaKunci() else { pin = ""; pesan = tr("PIN salah", "Wrong PIN"); salah++ } }
            }
        }
        Box(Modifier.height(64.dp), Alignment.Center) {
            if (ada.second) Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).clickable(role = Role.Button) { jendela(true) }.padding(horizontal = 20.dp), Alignment.Center) { T(tr("Lupa PIN?", "Forgot your PIN?"), teks(15.sp, 600, W.Redup)) }
        }
    }
}

/** Tiap angka yang diketik menjatuhkan satu lembar uang. Bergoyang kalau PIN-nya salah. */
@Composable
private fun LembarPin(n: Int, salah: Int) {
    val goyang = remember { Animatable(0f) }
    LaunchedEffect(salah) { if (salah > 0) goyang.animateTo(0f, keyframes { durationMillis = 360; -14f at 60; 14f at 130; -9f at 200; 6f at 270 }) }
    val bentuk = RoundedCornerShape(5.dp)
    Row(
        Modifier.padding(top = 26.dp).graphicsLayer { translationX = goyang.value.dp.toPx() }.clearAndSetSemantics { contentDescription = tr("$n dari ${Kunci.PANJANG} angka", "$n of ${Kunci.PANJANG} digits") },
        Arrangement.spacedBy(10.dp),
    ) {
        repeat(Kunci.PANJANG) { i ->
            Box(Modifier.size(56.dp, 30.dp).border(1.5.dp, W.Garis, bentuk)) {
                if (i < n) {
                    val jatuh = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { jatuh.animateTo(1f, spring(.65f, Spring.StiffnessMedium)) }
                    Box(Modifier.fillMaxSize().graphicsLayer { translationY = (jatuh.value - 1) * 26.dp.toPx(); alpha = jatuh.value.coerceIn(0f, 1f) }.uang(W.Lembar[i], bentuk, 30f))
                }
            }
        }
    }
}

@Composable
private fun PapanPin(kiri: @Composable RowScope.() -> Unit, hapus: () -> Unit, latar: Color = W.Naik, angka: (String) -> Unit) = Column(Modifier.fillMaxWidth().height(280.dp), Arrangement.spacedBy(7.dp)) {
    val baris = Modifier.weight(1f).fillMaxWidth()
    ("123" to "456").toList().plus("789").forEach { r -> Row(baris, Arrangement.spacedBy(7.dp)) { r.forEach { c -> Tuts("$c", latar = latar) { angka("$c") } } } }
    Row(baris, Arrangement.spacedBy(7.dp)) { kiri(); Tuts("0", latar = latar) { angka("0") }; Tuts(label = tr("Hapus angka", "Delete digit"), ikon = R.drawable.ic_backspace, latar = latar, klik = hapus) }
}

/** Pasang, ganti, atau matikan. Yang sudah terpasang selalu minta PIN lama dulu. */
@Composable
fun IsiAturPin(vm: Vm, lepas: Boolean) {
    val ctx = LocalContext.current
    var lama by remember { mutableStateOf(vm.pakaiKunci) }
    var pertama by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var pesan by remember { mutableStateOf<String?>(null) }
    var salah by remember { mutableIntStateOf(0) }
    var periksa by remember { mutableStateOf(false) }
    T(if (lama) tr("Masukkan PIN yang sekarang", "Enter your current PIN") else if (pertama == null) tr("Pilih ${Kunci.PANJANG} angka", "Choose ${Kunci.PANJANG} digits") else tr("Ketik sekali lagi", "Type it once more"), teks(warna = W.Redup))
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        LembarPin(pin.length, salah)
        T(pesan.orEmpty(), teks(13.sp, warna = W.Minus).copy(textAlign = TextAlign.Center), Modifier.padding(vertical = 12.dp).heightIn(min = 20.dp).semantics { liveRegion = LiveRegionMode.Polite })
    }
    PapanPin(kiri = { Spacer(Modifier.weight(1f)) }, hapus = { if (!periksa) pin = pin.dropLast(1) }, latar = W.Dasar) { n ->
        if (periksa || pin.length >= Kunci.PANJANG) return@PapanPin
        pin += n
        pesan = null
        if (pin.length < Kunci.PANJANG) return@PapanPin
        val ketikan = pin
        fun ulangi(s: String) { pin = ""; pesan = s; salah++ }
        if (lama) {
            periksa = true
            vm.cobaPin(ketikan) { ya ->
                periksa = false
                if (!ya) ulangi(vm.sisaJeda.let { if (it > 0) tr("Terlalu banyak salah. Coba lagi dalam ${(it + 999) / 1000} detik.", "Too many wrong tries. Try again in ${(it + 999) / 1000} s.") else tr("PIN salah", "Wrong PIN") })
                else if (lepas) vm.lepasKunci(false)
                else { lama = false; pin = "" }
            }
        } else if (pertama == null) { pertama = ketikan; pin = "" }
        else if (pertama != ketikan) { pertama = null; ulangi(tr("Tidak sama. Ulangi dari awal.", "They don't match. Start again.")) }
        else { periksa = true; vm.pasangPin(ketikan, adaBiometrik(ctx)) }
    }
    val kunciHp = remember { adaKunciHp(ctx) }
    if (!lepas) T(
        if (kunciHp) tr("Kalau lupa, PIN bisa dihapus dengan kunci layar HP.", "If you forget it, your phone's screen lock can remove the PIN.")
        else tr("HP ini belum punya kunci layar, jadi PIN yang lupa tidak bisa dihapus. Catat baik-baik.", "This phone has no screen lock, so a forgotten PIN can't be removed. Keep it somewhere safe."),
        teks(13.sp, warna = if (kunciHp) W.Redup else W.Minus), Modifier.padding(top = 12.dp),
    )
}

@Composable
fun BagianKunci(vm: Vm) {
    val ctx = LocalContext.current
    var ada by remember { mutableStateOf(adaBiometrik(ctx)) }
    // bisa didaftarkan di pengaturan HP selagi Receh terbuka
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ada = adaBiometrik(ctx) }
    Judul(tr("Kunci aplikasi", "App lock"))
    T(tr("Yang dikunci hanya layar Receh. File cadangan dan notifikasi tetap bisa dilihat.", "This locks only Receh's screen. Backup files and notifications can still be seen."), teks(warna = W.Redup), Modifier.padding(top = 2.dp))
    if (!vm.pakaiKunci) return Menu(R.drawable.ic_lock, tr("Pasang PIN", "Set a PIN"), if (ada) tr("Bisa dibuka juga dengan sidik jari atau wajah", "You can also unlock with fingerprint or face") else tr("Diminta tiap kali Receh dibuka", "Asked each time you open Receh")) { vm.lembar = Lembar.AturPin(false) }
    if (ada) {
        T(tr("Sidik jari atau wajah", "Fingerprint or face"), teks(16.sp, 500), Modifier.padding(top = 16.dp))
        Pilihan(listOf(tr("Mati", "Off") to !vm.biometrik, tr("Nyala", "On") to vm.biometrik), Modifier.padding(top = 10.dp).fillMaxWidth()) { vm.pilihBiometrik(it == 1) }
    }
    Menu(R.drawable.ic_lock, tr("Ganti PIN", "Change PIN"), tr("Diminta setelah Receh ditinggal 30 detik", "Asked after 30 seconds away from Receh")) { vm.lembar = Lembar.AturPin(false) }
    Tombol(tr("Matikan kunci", "Turn off lock"), Modifier.padding(top = 8.dp).fillMaxWidth(), false) { vm.lembar = Lembar.AturPin(true) }
}
