package id.receh.app

import android.app.Application
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import id.receh.app.ui.Kaca
import id.receh.app.ui.Tema
import id.receh.app.ui.W
import id.receh.app.ui.WarnaSendiri
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(private val id: String, private val en: String) {
    Catatan("Catatan", "Entries"), Statistik("Statistik", "Stats"), Saldo("Saldo", "Balance"), Lainnya("Lainnya", "More");

    val judul get() = tr(id, en)
}

enum class Tampilan(private val en: String) {
    Harian("Daily"), Kalender("Calendar"), Bulanan("Monthly"), Total("Total"), Tempel("Notes");

    val judul get() = tr(if (this == Tempel) "Memo" else name, en)
}

enum class Langkah { Jumlah, Kategori, Dompet, Ke, Nama, Ket, Tidak }

/** Bagian satu teman dari yang sedang dicatat. */
data class BagianTeman(val orang: String, val sen: Long) : java.io.Serializable

data class Isian(
    val id: Long = 0,
    val jenis: Jenis = Jenis.Keluar,
    val tgl: LocalDate,
    val sen: Long = 0,
    val kategori: Long? = null,
    /** Boleh kosong, dan hanya berarti bersama [kategori]. Ganti lewat [pilihKategori]. */
    val sub: Long? = null,
    val dompet: Long? = null,
    val ke: Long? = null,
    val nama: String = "",
    val ket: String = "",
    val langkah: Langkah = Langkah.Jumlah,
    val pola: Pola? = null,
    val ulang: Long? = null,
    val foto: Long? = null,
    /** Foto yang belum disimpan, sudah dikecilkan. */
    val fotoBaru: ByteArray? = null,
    /** Nama salinan [fotoBaru] di [FotoIsian]. */
    val berkasFoto: String? = null,
    /** Penanda form, supaya foto yang selesai belakangan tidak masuk ke form lain. */
    val form: Long = System.nanoTime(),
    /** Urutannya di daftar catat cepat, kalau form ini untuk memperbaiki salah satunya. */
    val cepat: Int? = null,
    /** Yang terdengar untuk namanya, sebelum dicocokkan, supaya koreksinya bisa diingat. */
    val ucap: String = "",
    /** Dibayarkan dulu untuk teman, jadi tidak ikut dihitung sebagai pengeluaran sendiri. */
    val teman: List<BagianTeman> = emptyList(),
    /** Talangan yang akhirnya dijadikan pengeluaran sendiri. */
    val dariTalangan: Long? = null,
    val tag: List<String> = emptyList(),
    /** Terisi selama layar kalkulatornya terbuka. */
    val kalkulator: Kalkulator? = null,
) : java.io.Serializable {
    val milik get() = total - teman.sumOf { it.sen }
    private val semuaTeman get() = teman.isNotEmpty() && milik == 0L
    val adaFoto get() = foto != null || fotoBaru != null
    val total get() = sen
    val siap get() = total > 0 && dompet != null && if (jenis == Jenis.Transfer) ke != null && ke != dompet else milik >= 0 && (kategori != null || semuaTeman)

    /** Bagian yang membuat isian belum bisa disimpan, null kalau sudah siap. [Langkah.Tidak] berarti bagian teman melebihi jumlahnya. */
    val kurang: Langkah? get() = if (siap) null else lanjut().langkah.let { if (it != Langkah.Nama) it else if (jenis == Jenis.Transfer) Langkah.Ke else Langkah.Tidak }

    /** Pindah ke bagian pertama yang masih kosong, urutannya sama dengan aplikasi lama. */
    fun lanjut() = copy(
        langkah = when {
            total <= 0 -> Langkah.Jumlah
            jenis != Jenis.Transfer && kategori == null && !semuaTeman -> Langkah.Kategori
            dompet == null -> Langkah.Dompet
            jenis == Jenis.Transfer && ke == null -> Langkah.Ke
            else -> Langkah.Nama
        },
    )

    /** Kategori lain berarti subnya juga lepas. */
    fun pilihKategori(id: Long?, s: Long? = null) = copy(kategori = id, sub = s)

    fun angka(teks: String): Isian {
        val baru = (sen / 100).toString() + teks
        val n = baru.toLongOrNull() ?: return this
        return if (n > MAKS) this else copy(sen = n * 100)
    }

    fun hapusAngka() = copy(sen = sen / 1000 * 100)

    fun bukaKalkulator() = copy(kalkulator = Kalkulator.mulai(sen))
    /** Hasil kalkulator jadi jumlahnya, lalu pindah ke bagian berikutnya. Null kalau hasilnya tidak bisa dipakai. */
    fun pakaiHitungan(): Isian? {
        val k = kalkulator ?: return null
        // yang tidak disentuh tidak ikut dibulatkan
        val jadi = if (sen > 0 && k == Kalkulator.mulai(sen)) sen else k.sen?.takeIf { it > 0 } ?: return null
        return copy(sen = jadi, kalkulator = null).let { if (id == 0L) it.lanjut() else it.copy(langkah = Langkah.Tidak) }
    }

    fun lembar(rupiah: Long) = if (total / 100 + rupiah > MAKS) this else copy(sen = sen + rupiah * 100)

    /** Isi dari saran: namanya selalu, sisanya hanya yang masih kosong. */
    fun pakai(c: Catatan, bisa: (Long) -> Boolean = { true }) = copy(
        nama = c.nama,
        kategori = kategori ?: c.kategori,
        sub = sub ?: c.sub.takeIf { kategori == null || kategori == c.kategori },
        sen = if (total == 0L) c.sen else sen,
        ke = if (jenis == Jenis.Transfer && dompet == null && ke == null) c.ke?.takeIf(bisa) else ke,
        dompet = dompet ?: c.dompet.takeIf(bisa),
    )

    fun catatan() = Catatan(
        id, jenis, tgl, milik, kategori.takeIf { jenis != Jenis.Transfer }, dompet!!,
        ke.takeIf { jenis == Jenis.Transfer }, nama.trim(), ket.trim(), ulang, foto, if (jenis == Jenis.Transfer) emptyList() else tag,
        sub.takeIf { jenis != Jenis.Transfer && kategori != null },
    )

    companion object { const val MAKS = 999_999_999L }
}

sealed interface Lembar {
    data class Hari(val tgl: LocalDate) : Lembar
    data class HariKosong(val isi: id.receh.app.HariKosong) : Lembar
    data object GantiAkun : Lembar
    data class AturAkun(val akun: Akun) : Lembar
    /** [kosongkan]: isinya saja, akunnya tetap ada. */
    data class HapusAkun(val akun: Akun, val kosongkan: Boolean) : Lembar
    data class Cari(val awal: id.receh.app.Cari = id.receh.app.Cari()) : Lembar
    data object Filter : Lembar
    data object PilihPola : Lembar
    /** Riwayat catatan dengan nama yang sama. */
    data class Serupa(val nama: String, val jenis: Jenis) : Lembar
    data object DaftarUlang : Lembar
    data class AturUlang(val aturan: Ulang) : Lembar
    data object PilihFoto : Lembar
    data class IsiTempel(val lama: Tempel?) : Lembar
    data class IsiDompet(val lama: Dompet?) : Lembar
    data class GabungDompet(val dari: Dompet) : Lembar
    data class Sesuaikan(val dompet: Dompet) : Lembar
    data class Penyesuaian(val catatan: Catatan) : Lembar
    data object AkhiriLibur : Lembar
    data class AturKategori(val jenis: Jenis) : Lembar
    /** [dariForm]: kategori barunya langsung dipakai di isian yang sedang terbuka. */
    data class IsiKategori(val jenis: Jenis, val lama: Kategori?, val dariForm: Boolean = false) : Lembar
    data class AturSub(val kategori: Kategori) : Lembar
    data class IsiSub(val kategori: Kategori, val lama: Sub?, val dariForm: Boolean = false) : Lembar
    data object AturWarna : Lembar
    data object IsiTeman : Lembar
    data object DaftarTalangan : Lembar
    /** [lepas]: matikan kuncinya, bukan memasang yang baru. */
    data class AturPin(val lepas: Boolean) : Lembar
    data object PilihTag : Lembar
    data object DaftarTag : Lembar
    /** [nama] null: tag baru. [kelola]: dibuka dari Atur tag, jadi kembali ke sana. */
    data class AturTag(val nama: String?, val kelola: Boolean) : Lembar
    data class BayarTalangan(val orang: String) : Lembar
    data class SatuTalangan(val talangan: Talangan) : Lembar
    data object DaftarTitipan : Lembar
    data class OrangTitipan(val orang: String) : Lembar
    /** [orang] kosong: namanya diisi di lembarnya. */
    data class IsiTitipan(val jenis: JenisTitip, val orang: String = "") : Lembar
    data class SatuTitipan(val titipan: Titipan) : Lembar
    data object CatatCepat : Lembar
    data object MulaiImpor : Lembar
    data class SelesaiImpor(val hasil: HasilImpor) : Lembar
    data class Pulihkan(val isi: IsiCadangan) : Lembar
}

enum class Jangka(private val id: String, private val en: String) {
    Minggu("Minggu", "Week"), Bulan("Bulan", "Month"), Tahun("Tahun", "Year"), Bebas("Rentang", "Range");

    val judul get() = tr(id, en)
}

const val TANPA_SUB = -1L

/** Yang sedang dibuka di Statistik atau Saldo. */
sealed interface Rinci {
    /** [sub] menyaring isinya: null untuk semua, [TANPA_SUB] untuk yang tidak diberi sub. */
    data class Kategori(val id: Long, val sub: Long? = null) : Rinci
    data class Tag(val nama: String) : Rinci
    /** Grafik di layar Saldo. Isinya baru dihitung setelah ini terbuka. */
    data object Saldo : Rinci
}

/** Teksnya dibuat saat digambar, supaya nominalnya ikut tersamar kalau ikon mata ditekan selagi pesannya tampil. */
class Pesan(private val tulis: () -> String, val urungkan: (() -> Unit)?) {
    val teks get() = tulis()
}

class Vm(app: Application, simpanan: SavedStateHandle) : AndroidViewModel(app) {
    private val setelan = setelan(app)
    private var data: Data
    private val io = Dispatchers.IO.limitedParallelism(1)

    var hariIni: LocalDate by mutableStateOf(LocalDate.now()); private set
    var akun: List<Pair<Akun, Int>> by mutableStateOf(emptyList()); private set
    var buku: Buku? by mutableStateOf(null); private set
    var bulan: YearMonth by mutableStateOf(YearMonth.now())
    /** Lihat [id.receh.app.akhirGrafik]. Sama di halaman depan Statistik dan di rincian kategori. */
    var akhirGrafik: YearMonth? = null
    var tab by mutableStateOf(Tab.Catatan)
    var tampilan by mutableStateOf(Tampilan.Harian)
    var saring by mutableStateOf(Saring())
    var jangka by mutableStateOf(Jangka.Bulan)
    var statistik by mutableStateOf(Jenis.Keluar)
    var dari: LocalDate by mutableStateOf(LocalDate.now().minusDays(29))
    var sampai: LocalDate by mutableStateOf(LocalDate.now())
    var rincian: Rinci? by mutableStateOf(null)
    var isian: Isian? by mutableStateOf(null)
    var lembar: Lembar? by mutableStateOf(null)
    var pesan: Pesan? by mutableStateOf(null); private set
    var pakaiLembaran by mutableStateOf(false)
    var pengingat by mutableStateOf(Pengingat.jam(app)); private set
    var cadanganTerakhir by mutableStateOf(setelan.getString("cadangan", null)?.let(LocalDate::parse)); private set
    var kaca by mutableStateOf(Kaca.baca(setelan.getString("gaya_kaca", null), setelan.getBoolean("kaca", true))); private set
    var otomatisCadangan by mutableStateOf(CadanganOtomatis.keadaan(app)); private set
    private var versiDicek by mutableIntStateOf(0)
    var warnaSendiri by mutableStateOf(WarnaSendiri.baca(setelan.getString("warna_sendiri", null))); private set
    var memuatFoto by mutableStateOf(false); private set
    private var daftarCepat: Map<Long, List<Isian>> by mutableStateOf(emptyMap())
    /** Hasil suara atau ketikan yang belum disimpan, terpisah per akun. Kategori atau dompet yang sudah dihapus dikosongkan lagi. */
    val cepat: List<Isian> get() {
        val b = buku ?: return emptyList()
        return daftarCepat[b.akun.id].orEmpty().map { f ->
            fun ada(id: Long?) = id?.takeIf { x -> b.dompetAktif.any { it.id == x } }
            val k = b.kategori(f.kategori)?.takeIf { it.jenis == f.jenis && !it.arsip }?.id
            f.copy(kategori = k, sub = b.sub(f.sub)?.takeIf { it.kategori == k }?.id, dompet = ada(f.dompet), ke = ada(f.ke))
        }
    }
    private var ucapanTerakhir by mutableStateOf(0L to "")
    val terdengar get() = ucapanTerakhir.second.takeIf { ucapanTerakhir.first == buku?.akun?.id }.orEmpty()
    var suaraDisetujui by mutableStateOf(setelan.getBoolean("suara", false)); private set
    private var petunjukSelesai by mutableStateOf(setelan.getBoolean("petunjuk_suara", false))
    /** Hanya untuk yang baru mulai mencatat, dan hilang setelah tombol tambahnya dipakai sekali lagi. */
    val petunjukSuara get() = !petunjukSelesai && !suaraDisetujui && akun.sumOf { it.second } in 1..20
    /** Database tidak bisa dibuka sama sekali. */
    var gagalBuka by mutableStateOf(false); private set
    /** Kunci PIN terpasang, dan apakah layarnya sedang terkunci. */
    var pakaiKunci by mutableStateOf(Kunci.nyala(setelan)); private set
    var terkunci by mutableStateOf(pakaiKunci); private set
    var biometrik by mutableStateOf(setelan.getBoolean("kunci_biometrik", false)); private set
    private var ditinggalSejak = 0L
    private var sibuk = false
    private var otomatis: List<Catatan> = emptyList()

    init {
        Bahasa.muat(app)
        Nominal.muat(app)
        data = Data(app)
        W.tema = setelan.getString("tema", null).let { n -> if (n == WarnaSendiri.NAMA) warnaSendiri.hari(hariIni).tema() else Tema.bawaan.firstOrNull { it.nama == n } ?: Tema.Hitam }
        Pengingat.jadwalkan(app)
        // isian yang belum disimpan tetap ada kalau Android menutup Receh, misalnya saat kamera terbuka
        simpanan.get<Bundle>("layar")?.let { s ->
            runCatching {
                @Suppress("DEPRECATION")
                isian = (s.getSerializable("isian") as Isian?)?.denganFoto()
                tab = Tab.entries[s.getInt("tab")]
                @Suppress("DEPRECATION", "UNCHECKED_CAST")
                (s.getSerializable("cepat") as HashMap<Long, List<Isian>>?)?.let { d -> daftarCepat = d.mapValues { (_, x) -> x.map { it.denganFoto() } } }
            }
        }
        simpanan.setSavedStateProvider("layar") { Bundle().apply { putSerializable("isian", isian?.copy(fotoBaru = null)); putInt("tab", tab.ordinal); putSerializable("cepat", HashMap(daftarCepat.mapValues { (_, d) -> ArrayList(d.map { it.copy(fotoBaru = null) }) })) } }
        muat()
        viewModelScope.launch { CatatOtomatis.berubah.drop(1).collect { jalankan(tunggu = true) { } } }
    }

    /** Fotonya tidak ikut disimpan Android karena terlalu besar, jadi dibaca lagi dari salinannya. */
    private fun Isian.denganFoto() = if (berkasFoto == null) this else copy(fotoBaru = FotoIsian.baca(getApplication(), berkasFoto))

    fun muat() {
        val dipakai = (daftarCepat.values.flatten() + listOfNotNull(isian)).mapNotNull { it.berkasFoto }.toSet()
        val kini = System.currentTimeMillis()
        jalankan { bersihkan(dipakai, kini) }
    }

    private fun Data.bersihkan(dipakai: Set<String>, kini: Long) {
        try {
            bersihkanFoto()
            FotoIsian.bersihkan(getApplication(), dipakai, kini)
            // sisa pemeriksaan cadangan yang dibatalkan
            getApplication<Application>().cacheDir.listFiles { f -> f.name.startsWith("masuk") }?.forEach { it.delete() }
        } catch (e: Exception) {
            Log.e("Receh", "Gagal bersih-bersih", e)
        }
    }

    fun pilihKaca(k: Kaca) {
        kaca = k
        setelan.edit().putString("gaya_kaca", k.name).apply()
    }

    fun sembunyikanNominal(ya: Boolean) = Nominal.pilih(getApplication(), ya)

    /** Saldo yang terakhir dilihat di tiap akun, supaya angkanya bergulir dari sana. */
    val saldoTerlihat = HashMap<Long, Long>()

    fun pilihTema(t: Tema) {
        W.tema = t
        setelan.edit().putString("tema", t.nama).apply()
    }

    /** Dipakai selagi digeser. Disimpan lewat [simpanWarna] begitu jarinya diangkat. */
    fun warnai(w: WarnaSendiri) {
        warnaSendiri = w
        W.tema = w.hari(hariIni).tema()
    }

    fun simpanWarna() {
        setelan.edit().putString("warna_sendiri", warnaSendiri.simpan()).apply()
        pilihTema(W.tema)
    }

    fun ditinggal() { ditinggalSejak = android.os.SystemClock.elapsedRealtime() }
    fun kembali() { if (pakaiKunci && ditinggalSejak > 0 && android.os.SystemClock.elapsedRealtime() - ditinggalSejak >= Kunci.TENGGANG) terkunci = true }
    fun bukaKunci() { terkunci = false }
    fun pilihBiometrik(ya: Boolean) { biometrik = ya; setelan.edit().putBoolean("kunci_biometrik", ya).apply() }
    val sisaJeda get() = Kunci.sisa(setelan)

    fun cobaPin(pin: String, hasil: (Boolean) -> Unit) { viewModelScope.launch { hasil(withContext(Dispatchers.Default) { Kunci.coba(setelan, pin) }) } }

    fun pasangPin(pin: String, denganBiometrik: Boolean) {
        val lama = pakaiKunci
        viewModelScope.launch {
            withContext(Dispatchers.Default) { Kunci.pasang(setelan, pin) }
            if (!lama) pilihBiometrik(denganBiometrik)
            pakaiKunci = true
            lembar = null
            beri(if (lama) tr("PIN diganti", "PIN changed") else tr("Kunci menyala. Receh minta PIN setelah ditinggal 30 detik.", "Lock is on. Receh asks for your PIN after 30 seconds away."))
        }
    }

    fun lepasKunci(lupa: Boolean) {
        Kunci.lepas(setelan)
        pilihBiometrik(false)
        pakaiKunci = false
        terkunci = false
        if (!lupa) lembar = null
        beri(if (lupa) tr("PIN lama dihapus. Pasang yang baru di Lainnya.", "Old PIN removed. Set a new one under More.") else tr("Kunci dimatikan", "Lock turned off"))
    }

    fun pilihBahasa(kode: String?) = Bahasa.pilih(getApplication(), kode)

    /** Untuk Urungkan: menunggu giliran, karena pesannya sudah telanjur ditutup. */
    private fun urung(tulis: Data.() -> Unit) = jalankan(tunggu = true, tulis = tulis)

    /**
     * Tulis ke database lalu baca ulang. [sesudah] hanya dipanggil kalau berhasil. Tanpa [tunggu], ketukan ganda diabaikan.
     * [ulangDulu] untuk yang mencocokkan saldo: yang berulang dan sudah jatuh tempo harus tercatat sebelum selisihnya dihitung.
     */
    private fun jalankan(sesudah: () -> Unit = {}, tunggu: Boolean = false, ulangDulu: Boolean = false, tulis: Data.() -> Unit) {
        if (sibuk && !tunggu) return
        viewModelScope.launch {
            while (sibuk) delay(20)
            sibuk = true
            var tertulis = false
            try {
                var oto = emptyList<Catatan>()
                val (a, b) = withContext(io) {
                    // kalau yang berulang gagal, yang disimpan pengguna tetap tersimpan
                    fun berulang() = try {
                        oto = oto + data.catatUlang(LocalDate.now())
                        CatatOtomatis.jadwalkan(getApplication(), data)
                    } catch (e: Exception) {
                        Log.e("Receh", "Gagal mencatat yang berulang", e)
                    }
                    if (ulangDulu) berulang()
                    data.tulis()
                    tertulis = true
                    berulang()
                    val semua = data.akun()
                    val dipilih = setelan.getLong("akun", 0)
                    semua to data.buku((semua.firstOrNull { it.first.id == dipilih } ?: semua.first()).first)
                }
                akun = a
                buku = b
                gagalBuka = false
                otomatis = oto
                // lebih dulu, supaya Urungkan milik tindakan pengguna tidak tertimpa
                // yang tercatat di akun lain tidak diberitahukan dan tidak ikut diurungkan dari sini
                val sini = oto.filter { o -> b.catatan.any { it.id == o.id } }
                val satu = sini.singleOrNull()?.let { CatatOtomatis.nama(it, data) }
                if (sini.isNotEmpty()) beri({ if (satu != null) CatatOtomatis.teks(satu, sini[0].sen) else tr("${sini.size} catatan berulang tercatat", "${sini.size} recurring entries added") }) { urung { sini.forEach { batalkan(it.id) } } }
                sesudah()
            } catch (e: GagalBaca) {
                beri(e.message!!)
            } catch (e: Exception) {
                Log.e("Receh", "Gagal menulis atau membaca data", e)
                if (buku == null) {
                    // percobaan pertama sudah dijelaskan layarnya sendiri
                    if (gagalBuka) beri(tr("Belum berhasil. Coba lagi, atau pilih cadangan lain.", "That didn't work. Try again, or choose another backup."))
                    gagalBuka = true
                } else if (tertulis) beri(tr("Sudah tersimpan, tapi layarnya gagal dimuat. Buka ulang Receh.", "Saved, but the screen couldn't refresh. Reopen Receh."))
                else beri(tr("Gagal, datanya tidak berubah. Coba lagi.", "That failed, nothing was changed. Try again."))
            } finally {
                sibuk = false
            }
        }
    }

    private fun beri(teks: String, urungkan: (() -> Unit)? = null) = beri({ teks }, urungkan)

    /** Untuk pesan yang memuat nominal. Isinya dihitung sebelum [tulis], karena datanya bisa sudah berubah saat digambar lagi. */
    private fun beri(tulis: () -> String, urungkan: (() -> Unit)? = null) {
        val p = Pesan(tulis, urungkan)
        pesan = p
        // 5 detik, kecuali pengaturan aksesibilitas HP memperpanjangnya
        val lama = getApplication<Application>().getSystemService(AccessibilityManager::class.java).getRecommendedTimeoutMillis(
            5_000,
            AccessibilityManager.FLAG_CONTENT_TEXT or if (urungkan == null) 0 else AccessibilityManager.FLAG_CONTENT_CONTROLS,
        )
        viewModelScope.launch { delay(lama.toLong()); if (pesan === p) pesan = null }
    }

    fun tutupPesan() { pesan = null }

    /** Dipasang form yang sedang tampil: true untuk kamera, false untuk galeri. Tidak disimpan di lembarnya, karena layar bisa dibuat ulang selagi lembarnya terbuka. */
    var ambilDari: (Boolean) -> Unit = {}

    fun segarkanHari() {
        val baru = LocalDate.now()
        if (baru != hariIni) {
            if (bulan == YearMonth.from(hariIni)) bulan = YearMonth.from(baru)
            hariIni = baru
            if (W.tema.nama == WarnaSendiri.NAMA) warnai(warnaSendiri)
            jalankan(tunggu = true) { }
        }
    }

    /** Rentang yang sedang ditampilkan di Statistik. */
    val rentang: Pair<LocalDate, LocalDate>
        get() = when (jangka) {
            Jangka.Minggu -> minOf(bulan.atEndOfMonth(), hariIni).let { it.minusDays(6) to it }
            Jangka.Bulan -> bulan.atDay(1) to bulan.atEndOfMonth()
            Jangka.Tahun -> LocalDate.of(bulan.year, 1, 1) to LocalDate.of(bulan.year, 12, 31)
            Jangka.Bebas -> dari to sampai
        }

    fun geserTahun(n: Long) {
        if (bulan.year + n <= hariIni.year) bulan = minOf(bulan.plusYears(n), YearMonth.from(hariIni))
    }

    fun geserBulan(n: Long) {
        if (tab == Tab.Statistik && jangka == Jangka.Tahun) return geserTahun(n)
        if (tab == Tab.Statistik && jangka == Jangka.Bebas) return
        val b = bulan.plusMonths(n)
        if (b <= YearMonth.from(hariIni)) bulan = b
    }

    fun baru(tgl: LocalDate? = null) {
        segarkanHari()
        lembar = null
        isian = Isian(tgl = tgl ?: if (bulan == YearMonth.from(hariIni)) hariIni else bulan.atEndOfMonth())
    }

    fun buka(c: Catatan) {
        lembar = null
        isian = Isian(c.id, c.jenis, c.tgl, c.sen, c.kategori, c.sub, c.dompet, c.ke, c.nama, c.ket, Langkah.Tidak, buku?.aturan(c)?.pola, buku?.aturan(c)?.id, c.foto, tag = c.tag)
    }

    fun simpan(lagi: Boolean) {
        val b = buku ?: return
        val f = isian?.takeIf { it.siap && !memuatFoto } ?: return
        if (f.cepat != null) return tutupForm(f)
        if (f.jenis == Jenis.Keluar && (f.teman.isNotEmpty() || f.dariTalangan != null)) return simpanTalangan(b, f, lagi)
        val c = f.catatan()
        val a = b.akun.id
        // tanggal yang belum datang: hanya dijadwalkan
        if (f.pola != null && c.tgl > hariIni) {
            var id = 0L
            return jalankan({
                if (lagi) isian = Isian(tgl = hariIni, jenis = c.jenis) else tutupIsian(null)
                beri(tr("Dijadwalkan mulai ${c.tgl.teks(hariIni)}", "Scheduled from ${c.tgl.teks(hariIni)}")) { urung { batalkanAturan(id) } }
            }) { id = buatAturan(a, c, f.pola, c.tgl.minusDays(1)) }
        }
        lateinit var s: Catatan
        if (f.id != 0L) {
            val lama = b.catatan.firstOrNull { it.id == f.id } ?: return sudahTiada()
            var aturanLama: Ulang? = null
            jalankan({
                val ikut = otomatis.filter { it.ulang == s.ulang }
                CatatOtomatis.tutup(getApplication(), f.id)
                tutupIsian(c)
                beri(tr("Perubahan tersimpan", "Changes saved")) {
                    urung {
                        ikut.forEach { batalkan(it.id) }
                        val u = aturanLama
                        if (u != null) aturUlang(u) else if (f.pola != null) batalkanAturan(s.ulang!!, s.id)
                        ubah(a, lama)
                    }
                }
            }) { aturanLama = aturan(a).firstOrNull { it.id == lama.ulang }; s = simpan(a, c.copy(ulang = c.ulang ?: lama.ulang.takeIf { f.pola == null }), f.pola, f.fotoBaru) }
        } else {
            jalankan({
                if (lagi) isian = Isian(tgl = c.tgl, jenis = c.jenis) else tutupIsian(c)
                val minus = c.jenis != Jenis.Masuk && (buku?.saldo?.get(c.dompet) ?: 0) < 0
                beri({ if (minus) tr("${b.namaDompet(c.dompet)} jadi minus, cek menu Saldo", "${b.namaDompet(c.dompet)} is now negative, check Balance") else tr("Tersimpan ${rp(c.sen)}", "Saved ${rp(c.sen)}") + if (f.pola != null) ", ${f.pola.teks.lowercase()}" else "" }) { urung { if (f.pola != null) batalkanAturan(s.ulang!!) else hapus(a, s.id) } }
            }) { s = simpan(a, c, f.pola, f.fotoBaru) }
        }
    }

    private fun simpanTalangan(b: Buku, f: Isian, lagi: Boolean) {
        val a = b.akun.id
        val lama = if (f.id == 0L) null else b.catatan.firstOrNull { it.id == f.id } ?: return sudahTiada()
        val c = f.catatan().takeIf { it.sen > 0 }?.copy(ulang = lama?.ulang)
        val ganti = f.dariTalangan?.let { id -> b.talangan.firstOrNull { it.id == id } ?: return sudahTiada() }
        val untuk = f.nama.trim().ifEmpty { f.ket.trim() }.ifEmpty { b.kategori(f.kategori)?.nama.orEmpty() }
        val bagi = b.bagi(f.teman, untuk, f.tgl, f.dompet!!)
        lateinit var s: Triple<Catatan?, List<Long>, List<Long>>
        jalankan({
            if (lama != null) CatatOtomatis.tutup(getApplication(), lama.id)
            if (lagi) isian = Isian(tgl = f.tgl) else tutupIsian(c)
            val minus = (buku?.saldo?.get(f.dompet) ?: 0) < 0
            val terbagi = pesanBagi(bagi)
            beri({
                if (minus) tr("${b.namaDompet(f.dompet)} jadi minus, cek menu Saldo", "${b.namaDompet(f.dompet)} is now negative, check Balance")
                else if (f.teman.isEmpty()) tr("Jadi pengeluaranmu ${rp(f.total)}", "Now your expense: ${rp(f.total)}")
                else terbagi()
            }) { urung { urungkanTalangan(a, lama, s.first, s.second, ganti, s.third, lama?.let(b::aturan)?.id) } }
        }) { s = simpanTalangan(a, lama, c, f.fotoBaru, bagi.talangan, ganti, bagi.titip) }
    }

    /** Setelah disimpan, jadi sisa titipannya sudah yang baru. */
    private fun pesanBagi(g: Bagi): () -> String {
        val sisa = g.titip.map { it.orang to buku!!.sisaTitip(it.orang) }
        return {
            val utang = g.talangan.joinToString { "${it.orang} ${rp(it.sen)}" }
            val titip = sisa.joinToString { (orang, sen) -> "$orang ${rp(sen)}" }
            listOfNotNull(
                tr("Tersimpan", "Saved"), tr("sisa titipan $titip", "deposit left: $titip").takeIf { sisa.isNotEmpty() }, tr("$utang belum bayar", "$utang to be paid back").takeIf { g.talangan.isNotEmpty() },
            ).joinToString()
        }
    }

    /** Terima, belanjakan, atau kembalikan titipan. Dari form, tanggalnya ikut form, dan pemasukan yang sedang diubah diganti menjadi titipan. */
    fun simpanTitipan(jenis: JenisTitip, nama: String, sen: Long, ket: String, dompet: Long?) {
        if (lembar !is Lembar.IsiTitipan) return // lihat bayarTalangan
        val b = buku ?: return
        val a = b.akun.id
        val f = isian
        val ganti = f?.id?.takeIf { it != 0L }
        val lama = ganti?.let { id -> b.catatan.firstOrNull { it.id == id } ?: return sudahTiada() }
        // ejaan namanya ikut yang sudah ada
        val orang = nama.trim().let { n -> b.titipPer[n.lowercase()]?.first()?.orang ?: n }
        val tgl = f?.tgl ?: hariIni
        fun selesai() { if (f != null) tutupIsian(null); lembar = if (f == null) Lembar.OrangTitipan(orang) else null }
        fun minus() = dompet?.takeIf { jenis != JenisTitip.Masuk && (buku!!.saldo[it] ?: 0) < 0 }?.let { tr("${b.namaDompet(it)} jadi minus, cek menu Saldo", "${b.namaDompet(it)} is now negative, check Balance") }
        if (jenis == JenisTitip.Beli) {
            val bagi = b.bagi(listOf(BagianTeman(orang, sen)), ket.trim(), tgl, dompet!!)
            lateinit var s: Triple<Catatan?, List<Long>, List<Long>>
            return jalankan({ selesai(); val minus = minus(); val terbagi = pesanBagi(bagi); beri({ minus ?: terbagi() }) { urung { urungkanTalangan(a, null, null, s.second, null, s.third) } } }) { s = simpanTalangan(a, null, null, null, bagi.talangan, null, bagi.titip) }
        }
        var id = 0L
        jalankan({
            if (ganti != null) CatatOtomatis.tutup(getApplication(), ganti)
            selesai()
            val minus = minus()
            val sisa = buku!!.sisaTitip(orang)
            beri({ minus ?: tr("Titipan $orang sekarang ${rp(sisa)}", "$orang's deposit is now ${rp(sisa)}") }) { urung { urungkanTitipan(a, id, ganti, lama?.let(b::aturan)?.id) } }
        }) { id = simpanTitipan(a, Titipan(0, orang, jenis, ket.trim(), sen, tgl, dompet), ganti) }
    }

    fun ubahNominalTitipan(t: Titipan, sen: Long) {
        if (lembar !is Lembar.SatuTitipan) return // lihat bayarTalangan
        val a = buku?.akun?.id ?: return
        jalankan({
            lembar = Lembar.OrangTitipan(t.orang)
            val sisa = buku!!.sisaTitip(t.orang)
            beri({ tr("Titipan ${t.orang} sekarang ${rp(sisa)}", "${t.orang}'s deposit is now ${rp(sisa)}") }) { urung { ubahNominalTitipan(a, t.id, t.sen) } }
        }) { ubahNominalTitipan(a, t.id, sen) }
    }

    fun hapusTitipan(t: Titipan) {
        val a = buku?.akun?.id ?: return
        jalankan({
            lembar = if (t.orang.lowercase() in buku!!.titipPer) Lembar.OrangTitipan(t.orang) else null
            beri({ tr("Terhapus ${rp(t.sen)}", "Deleted ${rp(t.sen)}") }) { urung { hapusTitipan(a, t.id, false) } }
        }) { hapusTitipan(a, t.id) }
    }

    fun bayarTalangan(orang: String, sen: Long, ke: Long) {
        if (lembar !is Lembar.BayarTalangan) return // "Selesai" di keyboard bisa ditekan lagi selagi lembarnya menutup
        val a = buku?.akun?.id ?: return
        var hasil: Data.Bayaran? = null
        jalankan({
            lembar = null
            val sisa = buku!!.belumBayar.firstOrNull { it[0].orang.equals(orang, true) }?.sumOf { it.sen } ?: 0
            beri({ if (sisa == 0L) tr("$orang sudah lunas", "$orang has paid you back") else tr("$orang bayar ${rp(sen)}, sisa ${rp(sisa)}", "$orang paid ${rp(sen)}, ${rp(sisa)} left") }) { urung { urungkanBayar(hasil!!) } }
        }) { hasil = bayarTalangan(a, orang, sen, ke, hariIni) }
    }

    fun ubahNominalTalangan(t: Talangan, sen: Long) {
        if (lembar !is Lembar.SatuTalangan) return // lihat bayarTalangan
        jalankan({
            lembar = null
            val dompet = buku!!.namaDompet(t.dompet)
            val minus = sen > t.sen && (buku!!.saldo[t.dompet] ?: 0) < 0
            beri({
                if (minus) tr("$dompet jadi minus, cek menu Saldo", "$dompet is now negative, check Balance")
                else tr("Talangan ${t.orang} jadi ${rp(sen)}", "${t.orang} now owes ${rp(sen)}")
            }) { urung { ubahNominalTalangan(t, t.sen) } }
        }) { ubahNominalTalangan(t, sen) }
    }

    fun hapusTalangan(t: Talangan) = jalankan({ lembar = null; beri(tr("Talangan ${t.orang} terhapus", "Removed what ${t.orang} owed")) { urung { hapusTalangan(t.id, false) } } }) { hapusTalangan(t.id) }
    fun belumLunas(t: Talangan) = jalankan({ lembar = null; beri({ tr("${t.orang} belum bayar ${rp(t.sen)}", "${t.orang} still owes ${rp(t.sen)}") }) { urung { lunasLagi(t) } } }) { belumLunas(t) }

    /** Temannya tidak jadi bayar. Talangannya baru hilang setelah pengeluarannya disimpan. */
    fun jadikanPengeluaran(t: Talangan) {
        val b = buku ?: return
        lembar = null
        isian = Isian(tgl = t.tgl, sen = t.sen, dompet = t.dompet.takeIf { d -> b.dompetAktif.any { it.id == d } }, nama = t.ket.take(40), ket = t.orang, dariTalangan = t.id).lanjut()
    }

    /** Menutup form tanpa menyimpan. Untuk catat cepat, kembali ke daftarnya, dengan [baru] kalau diperbaiki. */
    fun tutupForm(baru: Isian? = null) {
        val i = isian?.cepat
        isian = null
        if (i == null) return
        val lama = cepat.getOrNull(i)
        if (baru != null) {
            aturCepat(cepat.mapIndexed { n, x -> if (n == i) baru.copy(cepat = null) else x })
            if (lama != null && baru.jenis != Jenis.Transfer && !baru.nama.trim().equals(lama.nama.trim(), true)) ingat(baru)
        }
        lembar = Lembar.CatatCepat
    }

    private fun kunciIngatan(akun: Long) = "ingatan_$akun"
    private fun ingatan(akun: Long): Map<String, String> = runCatching {
        val o = org.json.JSONObject(setelan.getString(kunciIngatan(akun), null) ?: "{}")
        o.keys().asSequence().associateWith { o.getString(it) }
    }.getOrDefault(emptyMap())
    private fun simpanIngatan(akun: Long, isi: Map<String, String>) = setelan.edit().putString(kunciIngatan(akun), org.json.JSONObject(isi).toString()).apply()

    /** Nama yang dibetulkan di daftar catat cepat dipakai lagi untuk ucapan yang sama berikutnya. */
    private fun ingat(f: Isian) {
        val akun = buku?.akun?.id ?: return
        val (ucap, nama) = pelajari(f.ucap, f.nama, f.ket) ?: return
        val lama = ingatan(akun)
        simpanIngatan(akun, lama + (ucap to nama))
        beri(tr("Diingat: “$ucap” dicatat sebagai $nama", "Remembered: “$ucap” is saved as $nama")) { simpanIngatan(akun, lama) }
    }

    private fun aturCepat(isi: List<Isian>) { val a = buku?.akun?.id ?: return; daftarCepat = daftarCepat + (a to isi); if (isi.isEmpty()) ucapanTerakhir = a to "" }
    /** Terpisah dari bahasa tampilan: HP berbahasa Inggris pun biasanya diajak bicara bahasa Indonesia. */
    var suaraInggris by mutableStateOf(setelan.getBoolean("suara_inggris", false)); private set
    fun pilihSuara(inggris: Boolean) { suaraInggris = inggris; setelan.edit().putBoolean("suara_inggris", inggris).apply() }
    fun tutupPetunjuk() { if (petunjukSuara) { petunjukSelesai = true; setelan.edit().putBoolean("petunjuk_suara", true).apply() } }
    fun setujuSuara() { if (!suaraDisetujui) { suaraDisetujui = true; setelan.edit().putBoolean("suara", true).apply() } }

    fun dengar(teks: String) {
        val b = buku ?: return
        val isi = uraikan(teks, b, hariIni, ingatan(b.akun.id))
        aturCepat(cepat + isi)
        ucapanTerakhir = b.akun.id to if (cepat.isEmpty()) "" else teks.trim()
        lembar = Lembar.CatatCepat
        if (isi.isEmpty()) beri(tr("Tidak ada catatan yang dikenali", "No entries recognised"))
    }

    fun buangCepat(i: Int) = aturCepat(cepat.filterIndexed { n, _ -> n != i })
    fun bukaCepat(i: Int) { val f = cepat.getOrNull(i) ?: return; lembar = null; isian = (if (f.siap) f else f.lanjut()).copy(cepat = i, form = System.nanoTime()) }

    fun simpanCepat() {
        val b = buku ?: return
        val f = cepat
        if (f.isEmpty() || !f.all { it.siap }) return
        val c = f.map { it.catatan() }
        var s = emptyList<Catatan>()
        jalankan({
            aturCepat(emptyList())
            lembar = null
            tutupIsian(c.maxBy { it.tgl })
            if (!c.all(saring::cocok)) saring = Saring()
            val minus = c.filter { it.jenis == Jenis.Keluar }.map { it.dompet }.distinct().firstOrNull { (buku?.saldo?.get(it) ?: 0) < 0 }
            beri(if (minus != null) tr("${b.namaDompet(minus)} jadi minus, cek menu Saldo", "${b.namaDompet(minus)} is now negative, check Balance") else tr("${c.size} catatan tersimpan", if (c.size == 1) "1 entry saved" else "${c.size} entries saved")) { urung { s.forEach { batalkan(it.id) } } }
        }) { s = simpanBanyak(b.akun.id, c.mapIndexed { i, x -> x to f[i].fotoBaru }) }
    }

    private fun tutupIsian(c: Catatan?) {
        isian = null
        bulan = YearMonth.from(c?.tgl ?: hariIni)
        // jangan sampai catatan yang baru disimpan tersembunyi oleh filter
        if (c != null && !saring.cocok(c)) saring = Saring()
        tab = Tab.Catatan
        if (tampilan != Tampilan.Kalender) tampilan = Tampilan.Harian
    }

    /** Pasang atau lepaskan satu tag di form. */
    fun balikTag(ketikan: String) {
        val t = buku?.cariTag(ketikan) ?: return
        isian = isian?.let { f -> f.copy(tag = f.tag.filterNot { it.equals(t, true) }.let { if (it.size < f.tag.size) it else it + t }) }
    }

    /** [baru] null: tagnya dilepas dari semua catatan. Nama yang sudah dipakai tag lain berarti keduanya digabung. */
    fun gantiTag(lama: String, baru: String?, kelola: Boolean) {
        val a = buku?.akun?.id ?: return
        lateinit var g: Data.GantiTag
        jalankan({
            lembar = if (kelola) Lembar.DaftarTag else null
            saring = saring.copy(tag = emptySet())
            if (rincian == Rinci.Tag(lama)) rincian = baru?.let { Rinci.Tag(it) }
            beri(if (baru == null) tr("Tag #$lama dihapus, catatannya tetap ada", "Tag #$lama removed, its entries are kept") else tr("#$lama menjadi #$baru", "#$lama is now #$baru")) { urung { urungkanTag(g) } }
        }) { g = gantiTag(a, lama, baru) }
    }

    fun tambahTag(ketikan: String) {
        val b = buku ?: return
        val n = rapikanTag(ketikan).ifEmpty { return }
        if (b.semuaTag().any { it.equals(n, true) }) return beri(tr("#$n sudah ada", "#$n already exists"))
        // pesannya juga menutup Urungkan dari perubahan tag sebelumnya, yang akan membuang tag baru ini
        jalankan({ lembar = Lembar.DaftarTag; beri(tr("Tag #$n ditambahkan", "Tag #$n added")) }) { aturDaftarTag(b.akun.id, b.semuaTag() + n) }
    }

    fun geserTag(nama: String, arah: Int) {
        val b = buku ?: return
        val isi = b.semuaTag().toMutableList()
        val i = isi.indexOf(nama)
        if (i < 0 || i + arah !in isi.indices) return
        isi[i] = isi[i + arah].also { isi[i + arah] = nama }
        // Urungkan dari perubahan tag sebelumnya akan mengembalikan urutan yang lama
        tutupPesan()
        jalankan { aturDaftarTag(b.akun.id, isi) }
    }

    fun pilihPola(p: Pola?) {
        lembar = null
        isian = isian?.let { it.copy(pola = p, tgl = if (p == null) minOf(it.tgl, hariIni) else it.tgl) }
    }

    fun ubahAturan(u: Ulang, sen: Long) = jalankan({ lembar = Lembar.DaftarUlang; beri(tr("Berlaku mulai ${u.berikut.teks(hariIni)}", "Applies from ${u.berikut.teks(hariIni)}")) { urung { ubahJumlahAturan(u.id, u.isi.sen) } } }) { ubahJumlahAturan(u.id, sen) }
    fun hentikan(u: Ulang) = jalankan({ lembar = null; beri(tr("Pengulangan dihentikan", "Recurring entry stopped")) { urung { lanjutkanAturan(u.id) } } }) { hentikan(u.id) }

    fun ambilFoto(u: Uri) {
        val form = isian?.form ?: return
        memuatFoto = true
        viewModelScope.launch {
            try {
                val (b, berkas) = withContext(Dispatchers.IO) { kecilkanFoto(getApplication(), u).let { it to FotoIsian.simpan(getApplication(), it) } }
                isian = isian?.let { if (it.form == form) it.copy(fotoBaru = b, berkasFoto = berkas) else it }
            } catch (e: GagalBaca) {
                beri(e.message!!)
            } catch (e: Exception) {
                Log.e("Receh", "Foto gagal dibaca", e)
                beri(tr("Foto itu tidak bisa dibuka.", "That photo can't be opened."))
            } finally {
                memuatFoto = false
                withContext(Dispatchers.IO) { fotoKamera(getApplication()).delete() }
            }
        }
    }

    fun hapusFoto() { lembar = null; isian = isian?.copy(foto = null, fotoBaru = null, berkasFoto = null) }
    fun kabari(teks: String) = beri(teks)
    suspend fun foto(id: Long): ByteArray? = withContext(io) { data.foto(id) }

    /** Misalnya dibatalkan lewat notifikasi selagi formnya terbuka. */
    private fun sudahTiada() { isian = null; lembar = null; beri(tr("Catatan itu sudah dihapus", "That entry was already deleted")) }

    fun hapus(id: Long) {
        val b = buku ?: return
        val c = b.catatan.firstOrNull { it.id == id } ?: return sudahTiada()
        jalankan({
            CatatOtomatis.tutup(getApplication(), id)
            isian = null
            lembar = null
            beri({ tr("Terhapus ${rp(c.sen)}", "Deleted ${rp(c.sen)}") + if (b.aturan(c) != null) tr(", pengulangannya tetap jalan", ", it will still repeat") else "" }) { urung { hapus(b.akun.id, id, false) } }
        }) { hapus(b.akun.id, id) }
    }

    fun salin() { isian = isian?.copy(id = 0, tgl = hariIni, langkah = Langkah.Jumlah, pola = null, ulang = null, foto = null, fotoBaru = null, berkasFoto = null, form = System.nanoTime(), teman = emptyList(), dariTalangan = null) }

    fun pilihAkun(id: Long) {
        jalankan({ saring = Saring(); lembar = null; rincian = null; pesan = null }) { setelan.edit().putLong("akun", id).apply() }
    }

    fun tambahAkun() {
        val nama = generateSequence(1) { it + 1 }.map { tr("Akun $it", "Account $it") }.first { n -> akun.none { it.first.nama.equals(n, true) } }
        if (akun.size >= Data.MAKS_AKUN) return
        jalankan({ saring = Saring(); rincian = null; lembar = Lembar.AturAkun(buku!!.akun); beri(tr("$nama dibuat dan dipakai", "$nama created and selected")) }) {
            val id = tambahAkun(nama)
            setelan.edit().putLong("akun", id).apply()
        }
    }

    fun hapusAkun(a: Akun) = jalankan({ daftarCepat = daftarCepat - a.id; saring = Saring(); rincian = null; lembar = null; beri(tr("${a.nama} dihapus", "${a.nama} deleted")) }) { hapusAkun(a.id); setelan.edit().remove(kunciIngatan(a.id)).remove(kunciDicek(a.id)).apply(); bersihkanFoto() }

    fun kosongkanAkun(a: Akun) = jalankan({ daftarCepat = daftarCepat - a.id; saring = Saring(); rincian = null; lembar = null; beri(tr("${a.nama} sudah kosong", "${a.nama} is now empty")) }) { kosongkanAkun(a.id); setelan.edit().remove(kunciIngatan(a.id)).remove(kunciDicek(a.id)).apply(); bersihkanFoto() }

    fun namaiAkun(a: Akun, nama: String) = nama.trim().let { n -> if (n.isNotEmpty()) jalankan({ lembar = null }) { namaiAkun(a.id, n) } }

    fun simpanDompet(lama: Dompet?, nama: String) {
        val n = nama.trim()
        val b = buku ?: return
        if (n.isEmpty()) return
        b.dompet.firstOrNull { it.id != lama?.id && it.nama.equals(n, true) }?.let { return beri(if (it in b.dompetSembunyi) tr("Dompet ${it.nama} ada di daftar tersembunyi", "${it.nama} is in your hidden wallets") else tr("Dompet ${it.nama} sudah ada", "${it.nama} already exists")) }
        jalankan({ lembar = null }) { if (lama == null) tambahDompet(b.akun.id, n) else namaiDompet(lama.id, n) }
    }

    fun sembunyikanDompet(d: Dompet, ya: Boolean) = jalankan({
        lembar = null
        beri(if (ya) tr("${d.nama} disembunyikan", "${d.nama} hidden") else tr("${d.nama} muncul lagi", "${d.nama} is back")) { urung { sembunyikanDompet(d.id, !ya) } }
    }) { sembunyikanDompet(d.id, ya) }

    fun gabungkanDompet(dari: Dompet, ke: Dompet) {
        lateinit var g: Gabungan
        jalankan({
            lembar = null
            saring = saring.copy(dompet = saring.dompet - dari.id)
            beri(tr("${dari.nama} digabung ke ${ke.nama}", "${dari.nama} merged into ${ke.nama}")) { urung { urungkanGabung(g) } }
        }) { g = gabungkanDompet(dari.id, ke.id) }
    }

    // Urungkan dari sebelumnya bisa menunjuk dompet atau kategori yang dihapus ini
    fun hapusDompet(d: Dompet) { tutupPesan(); jalankan({ lembar = null }) { hapusDompet(d.id) } }
    fun simpanTempel(lama: Tempel?, teks: String) = teks.trim().let { t -> if (t.isNotEmpty()) jalankan({ lembar = null }) { simpanTempel(buku!!.akun.id, lama?.id ?: 0, t) } }
    fun hapusTempel(t: Tempel) = jalankan({ lembar = null }) { hapusTempel(t.id) }

    fun sesuaikan(d: Dompet, asli: Long) {
        if (lembar !is Lembar.Sesuaikan) return
        val b = buku ?: return
        val pertama = b.catatan.none { it.jenis == Jenis.Sesuai && it.dompet == d.id }
        var id: Long? = null
        jalankan({
            lembar = null
            id?.let { n -> beri(tr("Saldo ${d.nama} disesuaikan", "${d.nama} balance adjusted")) { urung { hapus(b.akun.id, n) } } } ?: beri(tr("Sudah cocok", "Already matches"))
        }, ulangDulu = true) { id = sesuaikan(b.akun, d.id, asli, hariIni, if (pertama) tr("Saldo awal", "Opening balance") else tr("Penyesuaian", "Adjustment")) }
    }

    private fun kunciDicek(akun: Long) = "dicek_$akun"
    /** Hari terakhir yang sudah dipastikan pengguna memang kosong. */
    fun dicek(akun: Long): LocalDate? { versiDicek; return setelan.getString(kunciDicek(akun), null)?.let(LocalDate::parse) }

    fun memangKosong(k: HariKosong) {
        val a = buku?.akun?.id ?: return
        val lama = setelan.getString(kunciDicek(a), null)
        fun simpan(t: String?) { setelan.edit().putString(kunciDicek(a), t).apply(); versiDicek++ }
        lembar = null
        simpan(k.hari.last().toString())
        beri(tr("Oke, tidak ditanya lagi", "OK, won't ask again")) { simpan(lama) }
    }

    /** Hari-hari yang kosong itu libur. Kalau hari ini sudah mencatat lagi, liburnya langsung selesai kemarin. */
    fun ternyataLibur(k: HariKosong) {
        val a = buku?.akun?.id ?: return
        val mulai = k.sejak ?: return
        var id = 0L
        jalankan({ lembar = null; beri(tr("Libur sejak ${mulai.teksTengah(hariIni)}", "Holiday since ${mulai.teksTengah(hariIni)}")) { urung { hapusLibur(id) } } }) { id = mulaiLibur(a, mulai, if (k.sudahMencatat) hariIni.minusDays(1) else null) }
    }

    fun mulaiLibur() = buku!!.akun.id.let { a -> jalankan { mulaiLibur(a, hariIni) } }

    fun akhiriLibur(asli: Long?) {
        val b = buku ?: return
        val l = b.liburAktif ?: return
        jalankan({ lembar = null; beri(tr("Selamat mencatat lagi", "Welcome back")) }, ulangDulu = asli != null) { akhiriLibur(b.akun, l, hariIni, b.dompetAktif.first().id, asli) }
    }

    fun simpanKategori(jenis: Jenis, lama: Kategori?, nama: String, ikon: String, dariForm: Boolean = false, tujuan: Lembar = Lembar.AturKategori(jenis)) {
        val n = nama.trim()
        val b = buku ?: return
        if (n.isEmpty()) return
        val ada = b.kategori.firstOrNull { it.id != lama?.id && it.jenis == jenis && it.nama.equals(n, true) }
        if (ada != null && !dariForm) return beri(tr("Kategori $n sudah ada", "$n already exists"))
        var id = 0L
        jalankan({
            lembar = if (dariForm) null else tujuan
            if (dariForm) isian?.takeIf { it.jenis == jenis }?.pilihKategori(id)?.let { isian = if (it.id == 0L) it.lanjut() else it.copy(langkah = Langkah.Tidak) }
        }) {
            // dari form, yang sudah ada langsung dipakai, dan yang tersembunyi ditampilkan lagi
            if (ada != null) { id = ada.id; if (ada.arsip) tampilkanKategori(id) } else id = simpanKategori(b.akun.id, lama?.id ?: 0, jenis, n, ikon)
        }
    }

    fun hapusKategori(k: Kategori) { tutupPesan(); jalankan({ lembar = Lembar.AturKategori(k.jenis) }) { hapusKategori(k.id) } }
    fun tampilkanKategori(k: Kategori) = jalankan { tampilkanKategori(k.id) }

    fun geserKategori(k: Kategori, arah: Int) {
        val semua = buku!!.kategori
        val tampil = semua.filter { it.jenis == k.jenis && !it.arsip }
        val tukar = tampil.getOrNull(tampil.indexOf(k) + arah) ?: return
        jalankan { urutkanKategori(semua.map { if (it == k) tukar.id else if (it == tukar) k.id else it.id }) }
    }

    fun simpanSub(k: Kategori, lama: Sub?, nama: String, dariForm: Boolean = false) {
        val n = nama.trim()
        val b = buku ?: return
        if (n.isEmpty()) return
        val ada = b.subDari(k.id).firstOrNull { it.id != lama?.id && it.nama.equals(n, true) }
        if (ada != null && !dariForm) return beri(tr("$n sudah ada di ${k.nama}", "$n already exists in ${k.nama}"))
        var id = ada?.id ?: 0L
        // Urungkan dari penghapusan sebelumnya akan memunculkan nama yang sama dua kali
        tutupPesan()
        jalankan({
            lembar = if (dariForm) null else Lembar.AturSub(k)
            if (dariForm) isian?.takeIf { it.jenis == k.jenis }?.pilihKategori(k.id, id)?.let { isian = if (it.id == 0L) it.lanjut() else it.copy(langkah = Langkah.Tidak) }
        }) { if (ada == null) id = simpanSub(b.akun.id, k.id, lama?.id ?: 0, n) }
    }

    fun hapusSub(k: Kategori, s: Sub) {
        lateinit var h: Data.SubLama
        jalankan({
            lembar = Lembar.AturSub(k)
            beri(tr("${s.nama} dihapus, catatannya tetap di ${k.nama}", "${s.nama} deleted, its entries stay in ${k.nama}")) { urung { urungkanSub(h) } }
        }) { h = hapusSub(s.id) }
    }

    fun geserSub(s: Sub, arah: Int) {
        val isi = buku!!.subDari(s.kategori)
        val tukar = isi.getOrNull(isi.indexOf(s) + arah) ?: return
        jalankan { urutkanSub(isi.map { if (it == s) tukar.id else if (it == tukar) s.id else it.id }) }
    }

    fun aturPengingat(jam: java.time.LocalTime?) {
        Pengingat.atur(getApplication(), jam)
        pengingat = jam
    }

    private fun masukan(u: Uri) = getApplication<Application>().contentResolver.openInputStream(u) ?: throw GagalBaca(tr("File itu tidak bisa dibuka.", "That file can't be opened."))
    private fun tulisKe(u: Uri, isi: (java.io.OutputStream) -> Unit) =
        (getApplication<Application>().contentResolver.openOutputStream(u, "wt") ?: throw GagalBaca(tr("Tidak bisa menyimpan ke tempat itu.", "Can't save to that location."))).use(isi)

    fun impor(u: Uri) {
        val a = buku?.akun ?: return
        lembar = null
        beri(tr("Membaca file Money Manager", "Reading the Money Manager file"))
        var hasil: HasilImpor? = null
        jalankan({ pesan = null; lembar = Lembar.SelesaiImpor(hasil!!) }) {
            val f = salinDatabase(getApplication(), masukan(u))
            try { hasil = impor(a, bacaMoneyManager(f)) } catch (e: android.database.sqlite.SQLiteDatabaseCorruptException) { throw GagalBaca(tr("File itu rusak.", "That file is damaged.")) } finally { hapusSementara(f) }
        }
    }

    /** Dipanggil saat Receh ditinggalkan. Sengaja tidak lewat [jalankan], karena datanya tidak berubah. */
    fun cadangkanOtomatis(paksa: Boolean = false) {
        if (!otomatisCadangan.nyala || buku == null) return
        viewModelScope.launch {
            withContext(io) { CadanganOtomatis.jalankan(getApplication(), data, paksa) }
            otomatisCadangan = CadanganOtomatis.keadaan(getApplication())
        }
    }

    fun aturCadanganOtomatis(ya: Boolean) {
        CadanganOtomatis.nyalakan(getApplication(), ya)
        otomatisCadangan = CadanganOtomatis.keadaan(getApplication())
        cadangkanOtomatis()
    }

    fun cadangkan(u: Uri) = jalankan({
        setelan.edit().putString("cadangan", hariIni.toString()).apply()
        cadanganTerakhir = hariIni
        beri(tr("Cadangan tersimpan", "Backup saved"))
    }) {
        val f = java.io.File(getApplication<Application>().cacheDir, "cadangan.db")
        try { cadangkan(f); tulisKe(u) { o -> f.inputStream().use { it.copyTo(o) } } } finally { f.delete() }
    }

    fun eksporCsv(u: Uri) = buku!!.let { b -> jalankan({ beri(tr("File Excel tersimpan", "Excel file saved")) }) { tulisKe(u) { it.write(keCsv(b).toByteArray()) } } }

    fun periksaCadangan(u: Uri) {
        var isi: IsiCadangan? = null
        jalankan({ lembar = Lembar.Pulihkan(isi!!) }) { isi = Cadangan.periksa(getApplication(), masukan(u)) }
    }

    /** Dari layar gagal buka: periksa dan pulihkan sekaligus. Data yang rusak disisakan oleh [Cadangan.pulihkan]. */
    fun pulihkanLangsung(u: Uri) = pulihkanDari { Cadangan.periksa(getApplication(), masukan(u)) }

    fun pulihkan(c: IsiCadangan) {
        lembar = null
        rincian = null
        pulihkanDari { c }
    }

    private fun pulihkanDari(ambil: () -> IsiCadangan) = jalankan({
        saring = Saring()
        // nomor kategori dan dompetnya milik data sebelumnya
        daftarCepat = emptyMap()
        isian = null
        saldoTerlihat.clear()
        // notifikasi lama menunjuk nomor catatan dari data sebelumnya
        getApplication<Application>().getSystemService(android.app.NotificationManager::class.java).cancelAll()
        beri(tr("Data dipulihkan", "Data restored"))
    }) {
        val c = ambil()
        close()
        try { Cadangan.pulihkan(getApplication(), c) } finally { data = Data(getApplication()) }
        // tanggal "Memang kosong" milik data sebelumnya
        setelan.edit().apply { setelan.all.keys.filter { it.startsWith("dicek_") }.forEach { remove(it) } }.apply()
    }

    override fun onCleared() = data.close()
}
