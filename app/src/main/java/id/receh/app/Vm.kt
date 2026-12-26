package id.receh.app

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.receh.app.ui.Tema
import id.receh.app.ui.W
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val judul: String) { Catatan("Catatan"), Statistik("Statistik"), Saldo("Saldo"), Lainnya("Lainnya") }
enum class Tampilan { Harian, Kalender, Bulanan, Total, Tempel }
enum class Langkah { Jumlah, Kategori, Dompet, Ke, Nama, Ket, Tidak }

data class Isian(
    val id: Long = 0,
    val jenis: Jenis = Jenis.Keluar,
    val tgl: LocalDate,
    /** Jumlah sebelum tombol +, lalu angka yang sedang diketik. */
    val dasar: Long = 0,
    val sen: Long = 0,
    val kategori: Long? = null,
    val dompet: Long? = null,
    val ke: Long? = null,
    val nama: String = "",
    val ket: String = "",
    val langkah: Langkah = Langkah.Jumlah,
) {
    val total get() = dasar + sen
    val siap get() = total > 0 && dompet != null && if (jenis == Jenis.Transfer) ke != null && ke != dompet else kategori != null

    /** Pindah ke bagian pertama yang masih kosong, urutannya sama dengan aplikasi lama. */
    fun lanjut() = copy(
        langkah = when {
            total <= 0 -> Langkah.Jumlah
            jenis != Jenis.Transfer && kategori == null -> Langkah.Kategori
            dompet == null -> Langkah.Dompet
            jenis == Jenis.Transfer && ke == null -> Langkah.Ke
            else -> Langkah.Nama
        },
    )

    fun angka(teks: String): Isian {
        val baru = (sen / 100).toString() + teks
        val n = baru.toLongOrNull() ?: return this
        return if (dasar / 100 + n > MAKS) this else copy(sen = n * 100)
    }

    fun hapusAngka() = if (sen == 0L && dasar > 0) copy(sen = dasar, dasar = 0) else copy(sen = sen / 1000 * 100)
    fun lembar(rupiah: Long) = if (total / 100 + rupiah > MAKS) this else copy(sen = sen + rupiah * 100)

    /** Isi dari saran: namanya selalu, sisanya hanya yang masih kosong. */
    fun pakai(c: Catatan) = copy(
        nama = c.nama,
        kategori = kategori ?: c.kategori,
        sen = if (total == 0L) c.sen else sen,
        ke = if (jenis == Jenis.Transfer && dompet == null && ke == null) c.ke else ke,
        dompet = dompet ?: c.dompet,
    )

    fun catatan() = Catatan(
        id, jenis, tgl, total, kategori.takeIf { jenis != Jenis.Transfer }, dompet!!,
        ke.takeIf { jenis == Jenis.Transfer }, nama.trim(), ket.trim(),
    )

    companion object { const val MAKS = 999_999_999L }
}

sealed interface Lembar {
    data class Hari(val tgl: LocalDate) : Lembar
    data object GantiAkun : Lembar
    data object Cari : Lembar
    data class IsiTempel(val lama: Tempel?) : Lembar
    data class IsiDompet(val lama: Dompet?) : Lembar
    data class Sesuaikan(val dompet: Dompet) : Lembar
    data class Penyesuaian(val catatan: Catatan) : Lembar
    data object AkhiriLibur : Lembar
    data class AturKategori(val jenis: Jenis) : Lembar
    data class IsiKategori(val jenis: Jenis, val lama: Kategori?) : Lembar
    data object MulaiImpor : Lembar
    data class SelesaiImpor(val hasil: HasilImpor) : Lembar
    data class Pulihkan(val isi: IsiCadangan) : Lembar
}

class Pesan(val teks: String, val urungkan: (() -> Unit)?)

class Vm(app: Application) : AndroidViewModel(app) {
    private var data = Data(app)
    private val setelan = setelan(app)
    private val io = Dispatchers.IO.limitedParallelism(1)

    var hariIni: LocalDate by mutableStateOf(LocalDate.now()); private set
    var akun: List<Pair<Akun, Int>> by mutableStateOf(emptyList()); private set
    var buku: Buku? by mutableStateOf(null); private set
    var bulan: YearMonth by mutableStateOf(YearMonth.now())
    var tab by mutableStateOf(Tab.Catatan)
    var tampilan by mutableStateOf(Tampilan.Harian)
    var mingguan by mutableStateOf(false)
    var rincian: Long? by mutableStateOf(null)
    var isian: Isian? by mutableStateOf(null)
    var lembar: Lembar? by mutableStateOf(null)
    var pesan: Pesan? by mutableStateOf(null); private set
    var pakaiLembaran by mutableStateOf(false)
    var pengingat by mutableStateOf(Pengingat.jam(app)); private set
    var cadanganTerakhir by mutableStateOf(setelan.getString("cadangan", null)?.let(LocalDate::parse)); private set
    private var sibuk = false

    init {
        W.tema = Tema.entries.firstOrNull { it.name == setelan.getString("tema", null) } ?: Tema.Hitam
        Pengingat.jadwalkan(app)
        jalankan { }
    }

    fun pilihTema(t: Tema) {
        W.tema = t
        setelan.edit().putString("tema", t.name).apply()
    }

    /** Tulis ke database lalu baca ulang. [sesudah] hanya dipanggil kalau berhasil. */
    private fun jalankan(sesudah: () -> Unit = {}, tulis: Data.() -> Unit) {
        if (sibuk) return
        sibuk = true
        viewModelScope.launch {
            try {
                val (a, b) = withContext(io) {
                    data.tulis()
                    val semua = data.akun()
                    val dipilih = setelan.getLong("akun", 0)
                    semua to data.buku((semua.firstOrNull { it.first.id == dipilih } ?: semua.first()).first)
                }
                akun = a
                buku = b
                sesudah()
            } catch (e: GagalBaca) {
                beri(e.message!!)
            } catch (e: Exception) {
                Log.e("Receh", "Gagal menulis atau membaca data", e)
                beri("Gagal, datanya tidak berubah. Coba lagi.")
            } finally {
                sibuk = false
            }
        }
    }

    private fun beri(teks: String, urungkan: (() -> Unit)? = null) {
        val p = Pesan(teks, urungkan)
        pesan = p
        viewModelScope.launch { delay(5000); if (pesan === p) pesan = null }
    }

    fun tutupPesan() { pesan = null }

    fun segarkanHari() {
        val baru = LocalDate.now()
        if (baru != hariIni) {
            if (bulan == YearMonth.from(hariIni)) bulan = YearMonth.from(baru)
            hariIni = baru
        }
    }

    fun geserBulan(n: Long) {
        val b = bulan.plusMonths(n)
        if (b <= YearMonth.from(hariIni)) bulan = b
    }

    fun baru(tgl: LocalDate = if (bulan == YearMonth.from(hariIni)) hariIni else bulan.atEndOfMonth()) {
        lembar = null
        isian = Isian(tgl = tgl)
    }

    fun buka(c: Catatan) {
        lembar = null
        isian = Isian(c.id, c.jenis, c.tgl, 0, c.sen, c.kategori, c.dompet, c.ke, c.nama, c.ket, Langkah.Tidak)
    }

    fun simpan(lagi: Boolean) {
        val b = buku ?: return
        val f = isian?.takeIf { it.siap } ?: return
        val c = f.catatan()
        val a = b.akun.id
        if (f.id != 0L) {
            val lama = b.catatan.first { it.id == f.id }
            jalankan({ tutupIsian(c.tgl); beri("Perubahan tersimpan") { jalankan { ubah(a, lama) } } }) { ubah(a, c) }
        } else {
            var id = 0L
            jalankan({
                if (lagi) isian = Isian(tgl = c.tgl, jenis = c.jenis) else tutupIsian(c.tgl)
                val minus = c.jenis != Jenis.Masuk && (buku?.saldo?.get(c.dompet) ?: 0) < 0
                beri(if (minus) "${b.namaDompet(c.dompet)} jadi minus, cek menu Saldo" else "Tersimpan ${rp(c.sen)}") { jalankan { hapus(a, id) } }
            }) { id = tambah(a, c) }
        }
    }

    private fun tutupIsian(tgl: LocalDate) {
        isian = null
        bulan = YearMonth.from(tgl)
        tab = Tab.Catatan
        if (tampilan != Tampilan.Kalender) tampilan = Tampilan.Harian
    }

    fun hapus(id: Long) {
        val b = buku ?: return
        val c = b.catatan.first { it.id == id }
        jalankan({
            isian = null
            lembar = null
            beri("Terhapus ${rp(c.sen)}") { jalankan { hapus(b.akun.id, id, false) } }
        }) { hapus(b.akun.id, id) }
    }

    fun salin() { isian = isian?.copy(id = 0, tgl = hariIni, langkah = Langkah.Jumlah) }

    fun pilihAkun(id: Long) {
        setelan.edit().putLong("akun", id).apply()
        jalankan({ lembar = null; rincian = null; pesan = null }) { }
    }

    fun namaiAkun(nama: String) = nama.trim().let { n -> if (n.isNotEmpty()) jalankan({ lembar = null }) { namaiAkun(buku!!.akun.id, n) } }

    fun simpanDompet(lama: Dompet?, nama: String) {
        val n = nama.trim()
        val b = buku ?: return
        if (n.isEmpty()) return
        if (b.dompet.any { it.id != lama?.id && it.nama.equals(n, true) }) return beri("Dompet $n sudah ada")
        jalankan({ lembar = null }) { if (lama == null) tambahDompet(b.akun.id, n) else namaiDompet(lama.id, n) }
    }

    fun hapusDompet(d: Dompet) = jalankan({ lembar = null }) { hapusDompet(d.id) }
    fun simpanTempel(lama: Tempel?, teks: String) = teks.trim().let { t -> if (t.isNotEmpty()) jalankan({ lembar = null }) { simpanTempel(buku!!.akun.id, lama?.id ?: 0, t) } }
    fun hapusTempel(t: Tempel) = jalankan({ lembar = null }) { hapusTempel(t.id) }

    private fun selisih(d: Dompet, asli: Long, nama: String): Catatan? {
        val n = asli - (buku!!.saldo[d.id] ?: 0)
        return if (n == 0L) null else Catatan(0, Jenis.Sesuai, hariIni, n, null, d.id, null, nama, "")
    }

    fun sesuaikan(d: Dompet, asli: Long) {
        val b = buku ?: return
        val pertama = b.catatan.none { it.jenis == Jenis.Sesuai && it.dompet == d.id }
        val c = selisih(d, asli, if (pertama) "Saldo awal" else "Penyesuaian")
        if (c == null) { lembar = null; return beri("Sudah cocok") }
        var id = 0L
        jalankan({ lembar = null; beri("Saldo ${d.nama} disesuaikan") { jalankan { hapus(b.akun.id, id) } } }) { id = tambah(b.akun.id, c) }
    }

    fun mulaiLibur() = buku!!.akun.id.let { a -> jalankan { mulaiLibur(a, hariIni) } }

    fun akhiriLibur(asli: Long?) {
        val b = buku ?: return
        val l = b.liburAktif ?: return
        val c = asli?.let { selisih(b.dompet.first(), it, "Selesai libur") }
        jalankan({ lembar = null; beri("Selamat mencatat lagi") }) { akhiriLibur(b.akun.id, l, hariIni, c) }
    }

    fun simpanKategori(jenis: Jenis, lama: Kategori?, nama: String, ikon: String) {
        val n = nama.trim()
        val b = buku ?: return
        if (n.isEmpty()) return
        if (b.kategori.any { it.id != lama?.id && it.jenis == jenis && it.nama.equals(n, true) }) return beri("Kategori $n sudah ada")
        jalankan({ lembar = Lembar.AturKategori(jenis) }) { simpanKategori(b.akun.id, lama?.id ?: 0, jenis, n, ikon) }
    }

    fun hapusKategori(k: Kategori) = jalankan({ lembar = Lembar.AturKategori(k.jenis) }) { hapusKategori(k.id) }
    fun tampilkanKategori(k: Kategori) = jalankan { tampilkanKategori(k.id) }

    fun geserKategori(k: Kategori, arah: Int) {
        val semua = buku!!.kategori
        val tampil = semua.filter { it.jenis == k.jenis && !it.arsip }
        val tukar = tampil.getOrNull(tampil.indexOf(k) + arah) ?: return
        jalankan { urutkanKategori(semua.map { if (it == k) tukar.id else if (it == tukar) k.id else it.id }) }
    }

    fun aturPengingat(jam: java.time.LocalTime?) {
        Pengingat.atur(getApplication(), jam)
        pengingat = jam
    }

    private fun masukan(u: Uri) = getApplication<Application>().contentResolver.openInputStream(u) ?: throw GagalBaca("File itu tidak bisa dibuka.")
    private fun tulisKe(u: Uri, isi: (java.io.OutputStream) -> Unit) =
        (getApplication<Application>().contentResolver.openOutputStream(u, "wt") ?: throw GagalBaca("Tidak bisa menyimpan ke tempat itu.")).use(isi)

    fun impor(u: Uri) {
        val a = buku?.akun ?: return
        lembar = null
        beri("Membaca file Money Manager")
        var hasil: HasilImpor? = null
        jalankan({ pesan = null; lembar = Lembar.SelesaiImpor(hasil!!) }) {
            val f = salinDatabase(getApplication(), masukan(u))
            try { hasil = impor(a, bacaMoneyManager(f)) } catch (e: android.database.sqlite.SQLiteDatabaseCorruptException) { throw GagalBaca("File itu rusak.") } finally { hapusSementara(f) }
        }
    }

    fun cadangkan(u: Uri) = jalankan({
        setelan.edit().putString("cadangan", hariIni.toString()).apply()
        cadanganTerakhir = hariIni
        beri("Cadangan tersimpan")
    }) {
        val f = java.io.File(getApplication<Application>().cacheDir, "cadangan.db")
        try { cadangkan(f); tulisKe(u) { o -> f.inputStream().use { it.copyTo(o) } } } finally { f.delete() }
    }

    fun eksporCsv(u: Uri) = buku!!.let { b -> jalankan({ beri("File Excel tersimpan") }) { tulisKe(u) { it.write(keCsv(b).toByteArray()) } } }

    fun periksaCadangan(u: Uri) {
        var isi: IsiCadangan? = null
        jalankan({ lembar = Lembar.Pulihkan(isi!!) }) { isi = Cadangan.periksa(getApplication(), masukan(u)) }
    }

    fun pulihkan(c: IsiCadangan) {
        lembar = null
        rincian = null
        jalankan({ beri("Data dipulihkan") }) {
            close()
            try { Cadangan.pulihkan(getApplication(), c) } finally { data = Data(getApplication()) }
        }
    }

    override fun onCleared() = data.close()
}
