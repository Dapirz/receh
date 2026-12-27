package id.receh.app.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.receh.app.*
import id.receh.app.R

val LocalSuara = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Membuka jendela suara milik Google. Mikrofonnya dipakai aplikasi itu, jadi Receh tidak perlu izin mikrofon.
 * Dipasang sekali di akar aplikasi, supaya hasilnya tetap diterima walau Android menutup Receh selama jendelanya terbuka.
 */
@Composable
fun rememberSuara(vm: Vm): () -> Unit {
    // ketukan ganda tidak membuka dua jendela
    var terbuka by remember { mutableStateOf(false) }
    // batal bicara: masih bisa mengetik
    fun batal() { vm.lembar = Lembar.CatatCepat }
    val jendela = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { h ->
        terbuka = false
        val teks = h.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (h.resultCode == Activity.RESULT_OK && !teks.isNullOrBlank()) vm.dengar(teks) else batal()
    }
    return suara@{
        if (terbuka) return@suara
        terbuka = true
        vm.setujuSuara()
        try {
            jendela.launch(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (vm.suaraInggris) "en-US" else "id-ID")
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, if (vm.suaraInggris) "en-US" else "id-ID")
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, if (vm.suaraInggris) "Example: coffee 18 thousand, parking 2 thousand" else "Contoh: kopi 18 ribu, parkir 2 ribu"),
            )
        } catch (e: ActivityNotFoundException) {
            terbuka = false
            vm.kabari(tr("HP ini tidak punya pengenal suara. Ketik saja di sini.", "This phone has no speech recogniser. Type it here instead."))
            batal()
        }
    }
}

/** Pertama kali, atau kalau masih ada yang belum disimpan, yang terbuka daftarnya dulu. */
@Composable
fun TombolSuara(vm: Vm) {
    val bicara = LocalSuara.current
    Box(
        Modifier.padding(bottom = 12.dp).size(50.dp).shadow(10.dp, CircleShape).background(W.Atas, CircleShape).border(1.dp, W.Garis, CircleShape).clip(CircleShape)
            .clickable(onClickLabel = tr("Catat lewat suara", "Add by voice"), role = Role.Button) { if (vm.suaraDisetujui && vm.cepat.isEmpty()) bicara() else vm.lembar = Lembar.CatatCepat },
        Alignment.Center,
    ) { Ik(R.drawable.ic_microphone, W.Tinta, 23.dp, tr("Catat lewat suara", "Add by voice")) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IsiCepat(vm: Vm, b: Buku) {
    val bicara = LocalSuara.current
    val fokus = LocalFocusManager.current
    var ketikan by remember { mutableStateOf("") }
    fun tambah() { if (ketikan.isNotBlank()) { fokus.clearFocus(); vm.dengar(ketikan); ketikan = "" } }
    val isi = vm.cepat
    val gulir = rememberScrollState()
    var banyak by remember { mutableIntStateOf(isi.size) }
    // yang baru ditambahkan ada di bawah
    LaunchedEffect(isi.size) { if (isi.size > banyak) gulir.animateScrollTo(Int.MAX_VALUE); banyak = isi.size }
    // selama mengetik hanya yang perlu, supaya muat di atas keyboard dan ketikannya tidak tertinggal saat menyimpan
    val mengetik = WindowInsets.isImeVisible || ketikan.isNotBlank()
    if (!vm.suaraDisetujui) T(
        tr("Suaramu diubah jadi teks oleh Google dan bisa dikirim ke server mereka. Receh sendiri tetap tidak punya akses internet. Kalau tidak mau, ketik saja.", "Google turns your voice into text and may send it to their servers. Receh itself still has no internet access. If you'd rather not, just type."),
        teks(warna = W.Redup),
    ) else if (isi.isEmpty()) T(tr("Sebut beberapa sekaligus: sarapan nasi uduk 15 ribu pakai cash, parkir 2 ribu.", "Say several at once: coffee 18 thousand with cash, parking 2 thousand."), teks(warna = W.Redup))
    if (vm.terdengar.isNotEmpty()) T("“${vm.terdengar}”", teks(13.sp, warna = W.Redup), Modifier.padding(top = 4.dp), 3)
    Column(Modifier.padding(top = 8.dp).heightIn(max = if (mengetik) 200.dp else 300.dp).verticalScroll(gulir)) {
        isi.forEachIndexed { i, f ->
            val k = b.kategori(f.kategori)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = tr("Perbaiki", "Edit"), role = Role.Button) { vm.bukaCepat(i) },
                Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                GambarKategori(k?.ikon ?: "lain", 30.dp)
                Column(Modifier.weight(1f)) {
                    T(listOf(f.nama.ifEmpty { k?.nama ?: tr("Tanpa nama", "No name") }, f.ket).filter { it.isNotEmpty() }.joinToString("  "), teks(15.sp, 500), baris = 1)
                    val kurang = f.jenis != Jenis.Transfer && k == null || f.dompet == null
                    T(
                        listOfNotNull(k?.nama ?: tr("Pilih kategori", "Choose category").takeIf { f.jenis != Jenis.Transfer }, f.dompet?.let(b::namaDompet) ?: tr("pilih dompet", "choose wallet"), f.tgl.teks(vm.hariIni).takeIf { f.tgl != vm.hariIni }).joinToString(", "),
                        teks(13.sp, warna = if (kurang) W.Minus else W.Redup), baris = 1,
                    )
                }
                if (f.total > 0) T(if (f.jenis == Jenis.Masuk) plus(f.total) else androidx.compose.ui.text.AnnotatedString(rp(f.total)), angka(16.sp, 500, if (f.jenis == Jenis.Masuk) W.Masuk else W.Tinta), baris = 1)
                else T(tr("Isi jumlah", "Set amount"), teks(13.sp, warna = W.Minus), baris = 1)
                TombolIkon(R.drawable.ic_x, tr("Buang ${f.nama}", "Remove ${f.nama}")) { vm.buangCepat(i) }
            }
        }
    }
    Kotak(ketikan, tr("Ketik: kopi 18rb, parkir 2rb", "Type: coffee 18k, parking 2k"), false, selesai = ::tambah) { ketikan = it.take(400) }
    if (!mengetik) Row(Modifier.padding(top = 10.dp).fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        T(tr("Bahasa suara", "Voice language"), teks(14.sp, warna = W.Redup), Modifier.weight(.7f), 2)
        Pilihan(listOf("Indonesia" to !vm.suaraInggris, "English" to vm.suaraInggris), Modifier.weight(1f)) { vm.pilihSuara(it == 1) }
    }
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), Arrangement.spacedBy(9.dp)) {
        if (ketikan.isNotBlank()) Tombol(tr("Tambahkan", "Add"), Modifier.weight(1f)) { tambah() }
        else Tombol(if (isi.isEmpty()) tr("Bicara", "Speak") else tr("Bicara lagi", "Speak again"), Modifier.weight(1f), isi.isEmpty(), ikon = R.drawable.ic_microphone, latar = W.Dasar, keterangan = tr("Bicara", "Speak")) { bicara() }
    }
    val kurang = isi.count { !it.siap }
    if (isi.isNotEmpty() && !mengetik) Tombol(
        if (kurang > 0) tr("Lengkapi $kurang catatan dulu", if (kurang == 1) "Complete 1 entry first" else "Complete $kurang entries first")
        else tr("Simpan ${isi.size} catatan", if (isi.size == 1) "Save 1 entry" else "Save ${isi.size} entries"),
        Modifier.padding(top = 9.dp).fillMaxWidth(),
    ) { if (kurang > 0) vm.bukaCepat(isi.indexOfFirst { !it.siap }) else vm.simpanCepat() }
}
