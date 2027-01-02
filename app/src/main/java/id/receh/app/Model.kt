package id.receh.app

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt

/** Jenis catatan. [kode] yang disimpan di database, jangan diubah. */
enum class Jenis(val kode: String) {
    Keluar("out"), Masuk("in"), Transfer("tf"),

    /** Penyesuaian saldo: sen boleh minus, tidak dihitung sebagai pemasukan atau pengeluaran. */
    Sesuai("adj");

    companion object {
        fun dari(kode: String) = entries.first { it.kode == kode }
    }
}

data class Akun(val id: Long, val nama: String, val warna: Int)
data class Dompet(val id: Long, val nama: String, val arsip: Boolean = false)
data class Kategori(val id: Long, val jenis: Jenis, val nama: String, val ikon: String, val arsip: Boolean = false)
/** Pembagian di dalam satu kategori, misalnya Minuman di Makan. Selalu boleh dikosongkan. */
data class Sub(val id: Long, val kategori: Long, val nama: String)
data class Libur(val id: Long, val mulai: LocalDate, val selesai: LocalDate?)
data class Tempel(val id: Long, val teks: String)

/** Satu catatan. Uang selalu dalam sen (rupiah x 100) supaya tidak ada selisih pembulatan. */
data class Catatan(
    val id: Long,
    val jenis: Jenis,
    val tgl: LocalDate,
    val sen: Long,
    val kategori: Long?,
    val dompet: Long,
    val ke: Long?,
    val nama: String,
    val ket: String,
    val ulang: Long? = null,
    val foto: Long? = null,
    val tag: List<String> = emptyList(),
    /** Selalu milik [kategori]. */
    val sub: Long? = null,
)

/**
 * Uang yang dibayarkan dulu untuk teman. Keluar dari [dompet] tapi bukan pengeluaran, dan saat dibayar masuk ke
 * [lunasKe] tapi bukan pemasukan. [ket] untuk apa, misalnya "Makan malam".
 */
data class Talangan(
    val id: Long, val orang: String, val ket: String, val sen: Long, val tgl: LocalDate, val dompet: Long,
    val lunas: LocalDate? = null, val lunasKe: Long? = null,
)

/** [kode] yang disimpan di database, jangan diubah. */
enum class JenisTitip(val kode: String) {
    Masuk("in"), Beli("out"), Kembali("back");

    companion object {
        fun dari(kode: String) = entries.first { it.kode == kode }
    }
}

/**
 * Uang orang lain yang dipegang pengguna. Ikut di saldo dompetnya, tapi bukan pemasukan, dan belanja untuk orangnya
 * bukan pengeluaran. [dompet] null: uangnya sudah terhitung di saldo sebelum dicatat, jadi saldonya tidak berubah.
 */
data class Titipan(
    val id: Long, val orang: String, val jenis: JenisTitip, val ket: String, val sen: Long, val tgl: LocalDate, val dompet: Long?,
) {
    /** Yang ditambahkan ke sisa titipannya. */
    val arah get() = if (jenis == JenisTitip.Masuk) sen else -sen
}

/** Semua isi satu akun, dibaca sekali lalu dihitung di memori. [catatan] urut dari yang terbaru. */
class Buku(
    val akun: Akun,
    val dompet: List<Dompet>,
    val kategori: List<Kategori>,
    val catatan: List<Catatan>,
    val libur: List<Libur>,
    val tempel: List<Tempel>,
    /** Hanya aturan yang masih jalan. */
    val ulang: List<Ulang> = emptyList(),
    awal: LocalDate? = null,
    /** Dari yang terbaru, termasuk yang sudah lunas. */
    val talangan: List<Talangan> = emptyList(),
    /** Tag yang ditambah atau diurutkan sendiri. Semuanya ada di [semuaTag]. */
    val daftarTag: List<String> = emptyList(),
    val sub: List<Sub> = emptyList(),
    /** Dari yang terbaru. */
    val titipan: List<Titipan> = emptyList(),
) {
    private val kat = kategori.associateBy { it.id }
    private val subPer = sub.groupBy { it.kategori }
    private val subId = sub.associateBy { it.id }
    private val dom = dompet.associateBy { it.id }
    private val perBulan = catatan.groupBy { YearMonth.from(it.tgl) }

    val saldo: Map<Long, Long> = hitungSaldo(dompet, catatan, talangan, titipan)
    /** Per orang, dari talangan yang paling lama. Huruf besar kecil namanya tidak dibedakan. */
    val belumBayar: List<List<Talangan>> = talangan.filter { it.lunas == null }.sortedWith(compareBy({ it.tgl }, { it.id })).groupBy { it.orang.lowercase() }.values.toList()
    /** Per orang, dari yang terakhir dicatat, termasuk yang sudah habis. Huruf besar kecil namanya tidak dibedakan. */
    val titipPer: Map<String, List<Titipan>> = titipan.groupBy { it.orang.lowercase() }
    val totalTitip = titipan.sumOf { it.arah }
    fun sisaTitip(orang: String) = titipPer[orang.trim().lowercase()].orEmpty().sumOf { it.arah }
    /** Yang bisa dipilih. Dompet tersembunyi yang ternyata berisi uang muncul lagi, supaya tidak ada saldo yang hilang dari pandangan. */
    val dompetAktif = dompet.filter { !it.arsip || saldo[it.id] != 0L }
    val dompetSembunyi = dompet - dompetAktif.toSet()
    val pertama: LocalDate? = awal ?: catatan.lastOrNull { it.jenis != Jenis.Sesuai }?.tgl
    val liburAktif = libur.firstOrNull { it.selesai == null }
    /** Semua tag yang pernah dipakai beserta catatannya, dari yang terakhir dipakai. */
    val tag: Map<String, List<Catatan>> by lazy { catatan.flatMap { c -> c.tag.map { it to c } }.groupBy({ it.first }, { it.second }) }

    fun saring(s: Saring) = if (s.aktif) Buku(akun, dompet, kategori, catatan.filter(s::cocok), libur, tempel, ulang, pertama, talangan, daftarTag, sub, titipan) else this
    fun aturan(c: Catatan) = c.ulang?.let { u -> ulang.firstOrNull { it.id == u } }
    fun kategori(id: Long?) = id?.let { kat[it] }
    fun sub(id: Long?) = id?.let { subId[it] }
    fun subDari(kategori: Long?) = kategori?.let { subPer[it] }.orEmpty()
    /** "Makan", atau "Makan / Minuman" kalau ada subnya. */
    fun namaKategori(kategori: Long?, sub: Long?) = listOfNotNull(kategori(kategori)?.nama, sub(sub)?.nama).joinToString(" / ")
    fun namaDompet(id: Long?) = id?.let { dom[it]?.nama }.orEmpty()
    fun bulan(b: YearMonth) = perBulan[b].orEmpty()
    fun judul(c: Catatan) = c.nama.ifBlank { if (c.jenis == Jenis.Transfer) "Transfer" else kategori(c.kategori)?.nama.orEmpty() }
    fun tempat(c: Catatan) =
        if (c.jenis == Jenis.Transfer) tr("${namaDompet(c.dompet)} ke ${namaDompet(c.ke)}", "${namaDompet(c.dompet)} to ${namaDompet(c.ke)}") else namaKategori(c.kategori, c.sub)

    fun sedangLibur(tgl: LocalDate, hariIni: LocalDate) =
        libur.any { tgl >= it.mulai && tgl <= (it.selesai ?: hariIni) }
}

/**
 * Hari yang belum ada catatannya, dari yang terlama. [sejak]: awal deretan kosong yang bersambung sampai kemarin,
 * null kalau kemarin ada catatan.
 */
data class HariKosong(val hari: List<LocalDate>, val sejak: LocalDate?, val sudahMencatat: Boolean)

/** Seminggu terakhir, atau lebih kalau kosongnya bersambung sampai kemarin. [dicek] dan sebelumnya sudah dipastikan pengguna. */
fun Buku.hariKosong(hariIni: LocalDate, dicek: LocalDate?): HariKosong? {
    // catatan berulang masuk sendiri, jadi bukan tanda pengguna mencatat, kecuali di hari pengulangannya dibuat
    val ada = catatan.filter { c -> c.ulang == null || aturan(c)?.mulai == c.tgl }.map { it.tgl }.toSet() + talangan.map { it.tgl } + titipan.map { it.tgl }
    val pertama = pertama ?: return null
    if (liburAktif != null) return null
    fun kosong(t: LocalDate) = t > pertama && (dicek == null || t > dicek) && t !in ada && !sedangLibur(t, hariIni)
    val kemarin = hariIni.minusDays(1)
    val sambung = generateSequence(kemarin) { it.minusDays(1) }.takeWhile(::kosong).take(366).toList()
    val lain = (1L..7L).map(hariIni::minusDays).filter { it !in sambung && kosong(it) }
    return (sambung + lain).sorted().ifEmpty { null }?.let { HariKosong(it, sambung.lastOrNull(), hariIni in ada) }
}

fun hitungSaldo(dompet: List<Dompet>, catatan: List<Catatan>, talangan: List<Talangan> = emptyList(), titipan: List<Titipan> = emptyList()): Map<Long, Long> {
    val s = dompet.associate { it.id to 0L }.toMutableMap()
    fun tambah(id: Long?, n: Long) { if (id != null) s[id] = (s[id] ?: 0) + n }
    for (c in catatan) when (c.jenis) {
        Jenis.Masuk, Jenis.Sesuai -> tambah(c.dompet, c.sen)
        Jenis.Keluar -> tambah(c.dompet, -c.sen)
        Jenis.Transfer -> { tambah(c.dompet, -c.sen); tambah(c.ke, c.sen) }
    }
    for (t in talangan) { tambah(t.dompet, -t.sen); if (t.lunas != null) tambah(t.lunasKe, t.sen) }
    for (t in titipan) tambah(t.dompet, t.arah)
    return s
}

/** Pilihan dompet untuk titipan. Saat [mengubah] pemasukan lama, dompet [asal] tetap ditawarkan walau tersembunyi, supaya uangnya tidak berpindah diam-diam. */
fun Buku.dompetTitip(asal: Long?, mengubah: Boolean): List<Dompet> = (if (mengubah) dompetSembunyi.filter { it.id == asal } else emptyList()) + dompetAktif

/** Bagian teman yang dipotong dari titipannya, dan sisanya yang harus ditagih. */
class Bagi(val titip: List<Titipan>, val talangan: List<Talangan>)

/** Titipannya dipakai dulu sampai habis. */
fun Buku.bagi(teman: List<BagianTeman>, ket: String, tgl: LocalDate, dompet: Long): Bagi {
    val potong = teman.map { it to minOf(it.sen, sisaTitip(it.orang)).coerceAtLeast(0) }
    return Bagi(
        potong.filter { it.second > 0 }.map { (t, n) -> Titipan(0, t.orang, JenisTitip.Beli, ket, n, tgl, dompet) },
        potong.filter { (t, n) -> n < t.sen }.map { (t, n) -> Talangan(0, t.orang, ket, t.sen - n, tgl, dompet) },
    )
}

/** Jumlah uang di semua dompet pada akhir tiap hari, dari [mulai] sampai hari ini. */
class SaldoHarian(val mulai: LocalDate, val sen: LongArray) {
    fun tgl(i: Int): LocalDate = mulai.plusDays(i.toLong())

    /**
     * Hari mana saja dari [n] hari terakhir yang digambar. Yang panjang diringkas menjadi [kotak] bagian, dan
     * tiap bagian menyumbang titik tertinggi dan terendahnya, supaya puncak dan dasarnya tidak hilang.
     */
    fun titik(n: Int, kotak: Int): List<Int> {
        val awal = (sen.size - n).coerceAtLeast(0)
        val akhir = sen.lastIndex
        val banyak = sen.size - awal
        if (banyak <= kotak * 2) return (awal..akhir).toList()
        return (0 until kotak).flatMap { k ->
            val bagian = awal + (banyak.toLong() * k / kotak).toInt() until awal + (banyak.toLong() * (k + 1) / kotak).toInt()
            listOf(bagian.minBy { sen[it] }, bagian.maxBy { sen[it] })
        }.plus(listOf(awal, akhir)).distinct().sorted()
    }
}

/** Tanggal ngawur dari impor lama ditarik ke sini, supaya grafiknya tidak dihitung dari jutaan tahun lalu. */
private val TERAWAL = LocalDate.of(1900, 1, 1)

/** Baru dihitung saat grafiknya dibuka. Null kalau belum ada apa-apa. Hari terakhirnya selalu sama dengan jumlah [Buku.saldo]. */
fun saldoHarian(b: Buku, hariIni: LocalDate): SaldoHarian? {
    val titip = b.titipan.filter { it.dompet != null }
    val mulai = (b.catatan.map { it.tgl } + b.talangan.map { it.tgl } + titip.map { it.tgl }).minOrNull()?.let { it.coerceIn(TERAWAL, hariIni) } ?: return null
    val sen = LongArray((mulai.until(hariIni, java.time.temporal.ChronoUnit.DAYS) + 1).toInt())
    // tanggal yang belum datang, misalnya karena jam HP pernah salah, sudah ikut di saldo sekarang
    fun tambah(t: LocalDate, n: Long) { sen[mulai.until(t.coerceIn(mulai, hariIni), java.time.temporal.ChronoUnit.DAYS).toInt()] += n }
    for (c in b.catatan) when (c.jenis) {
        Jenis.Masuk, Jenis.Sesuai -> tambah(c.tgl, c.sen)
        Jenis.Keluar -> tambah(c.tgl, -c.sen)
        Jenis.Transfer -> Unit
    }
    for (t in b.talangan) { tambah(t.tgl, -t.sen); t.lunas?.let { tambah(it, t.sen) } }
    for (t in titip) tambah(t.tgl, t.arah)
    for (i in 1..sen.lastIndex) sen[i] += sen[i - 1]
    return SaldoHarian(mulai, sen)
}

/** Pemasukan dikurangi pengeluaran tiap bulan, dari bulan ini ke belakang, paling banyak [n] bulan. */
fun sisaBulanan(b: Buku, hariIni: LocalDate, n: Int): List<Pair<YearMonth, Long>> {
    val awal = YearMonth.from(b.pertama ?: return emptyList())
    return generateSequence(YearMonth.from(hariIni)) { it.minusMonths(1) }.takeWhile { it >= awal }.take(n).map { m -> m to b.bulan(m).let { it.jumlah(Jenis.Masuk) - it.jumlah(Jenis.Keluar) } }.toList()
}

/** Bulan paling kanan di grafik enam bulan. Grafiknya baru bergeser kalau [bulan] ada di luarnya, supaya bulan di kiri dan kanannya tetap bisa ditekan. */
fun akhirGrafik(lama: YearMonth?, bulan: YearMonth, kini: YearMonth): YearMonth = (lama ?: kini).let { if (bulan in it.minusMonths(5)..it) it else bulan }

/** Satu baris pembagian kategori. [sub] null: catatan yang tidak diberi sub. */
data class BagianSub(val sub: Sub?, val n: Int, val jumlah: Long)

/** Dari yang terbesar, dan yang tanpa sub paling bawah. [isi] sudah dari satu kategori. */
fun perSub(b: Buku, isi: List<Catatan>): List<BagianSub> =
    isi.groupBy { b.sub(it.sub) }.map { (s, c) -> BagianSub(s, c.size, c.sumOf { it.sen }) }.sortedWith(compareBy<BagianSub> { it.sub == null }.thenByDescending { it.jumlah })

fun persen(sen: Long, dari: Long) = if (dari == 0L) 0 else (sen * 100.0 / dari).roundToInt()

/** Yang ada isinya tapi kurang dari setengah persen tidak ditulis 0%. */
fun teksPersen(sen: Long, dari: Long) = persen(sen, dari).let { if (it == 0 && sen > 0) "<1%" else "$it%" }

fun List<Catatan>.jumlah(j: Jenis) = sumOf { if (it.jenis == j) it.sen else 0L }

/**
 * Saran catatan, hanya dari yang pernah dicatat dengan jenis yang sama. Yang persis sama paling atas,
 * lalu yang depannya cocok, lalu yang paling sering. Isinya catatan terakhir dengan nama itu.
 */
fun saran(catatan: List<Catatan>, jenis: Jenis, ketikan: String, maks: Int = 5): List<Catatan> {
    val q = ketikan.trim().lowercase()
    if (q.isEmpty()) return emptyList()
    return catatan.asSequence()
        .filter { it.jenis == jenis && it.nama.contains(q, true) }
        .groupBy { it.nama.trim().lowercase() }
        .filterKeys { q in it }
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, List<Catatan>>> { it.key == q }.thenByDescending { it.key.startsWith(q) }.thenByDescending { it.value.size })
        .take(maks)
        .map { it.value.first() }
}

/** Catatan sejenis dengan nama yang sama, dari yang terbaru. Kosong untuk transfer dan yang tidak bernama. */
fun Buku.serupa(nama: String, jenis: Jenis): List<Catatan> {
    val n = nama.trim()
    if (n.isEmpty() || (jenis != Jenis.Masuk && jenis != Jenis.Keluar)) return emptyList()
    return catatan.filter { it.jenis == jenis && it.nama.trim().equals(n, true) }.sortedWith(compareByDescending<Catatan> { it.tgl }.thenByDescending { it.id })
}

class RingkasanBulan(val rata: Long, val hariLibur: Int)

/** Rata-rata pengeluaran per hari: hari libur yang kosong dan hari sebelum catatan pertama tidak dihitung. */
fun ringkas(buku: Buku, bulan: YearMonth, hariIni: LocalDate): RingkasanBulan {
    val keluar = buku.bulan(bulan).filter { it.jenis == Jenis.Keluar }
    val isi = buku.bulan(bulan).filter { it.jenis != Jenis.Sesuai }.map { it.tgl }.toSet()
    val awal = maxOf(bulan.atDay(1), buku.pertama ?: bulan.atDay(1))
    val akhir = minOf(bulan.atEndOfMonth(), hariIni)
    var hari = 0
    var libur = 0
    var d = awal
    while (d <= akhir) {
        if (d !in isi && buku.sedangLibur(d, hariIni)) libur++ else hari++
        d = d.plusDays(1)
    }
    return RingkasanBulan(if (hari == 0) 0 else keluar.sumOf { it.sen } / hari, libur)
}

/**
 * Pengeluaran dibanding bulan sebelumnya. [persen]: 39 berarti 39% lebih banyak, null kalau tidak ada pembandingnya.
 * [sampai]: tanggal terakhir yang dibandingkan di bulan sebelumnya, null kalau sebulan penuh.
 */
class Banding(val persen: Int?, val sampai: Int?)

/** Bulan yang masih berjalan hanya dibandingkan sampai tanggal yang sama, supaya awal bulan tidak kelihatan hemat. */
fun banding(buku: Buku, bulan: YearMonth, hariIni: LocalDate): Banding {
    val lalu = bulan.minusMonths(1)
    val sampai = hariIni.dayOfMonth.takeIf { YearMonth.from(hariIni) == bulan && hariIni < bulan.atEndOfMonth() && it < lalu.lengthOfMonth() }
    val dulu = buku.bulan(lalu).filter { sampai == null || it.tgl.dayOfMonth <= sampai }.jumlah(Jenis.Keluar)
    val kini = buku.bulan(bulan).jumlah(Jenis.Keluar)
    return Banding(if (dulu <= 0) null else ((kini - dulu) * 100.0 / dulu).roundToInt(), sampai)
}

/** Lembaran rupiah: nilai dalam rupiah dan warnanya. */
val LEMBAR = listOf(
    100_000L to 0xFFC23342, 50_000L to 0xFF2A66C4, 20_000L to 0xFF1F7D4B, 10_000L to 0xFF7748B3,
    5_000L to 0xFFA35F22, 2_000L to 0xFF5E6B76, 1_000L to 0xFF6F751C,
)

fun lembarUntuk(sen: Long): Int = LEMBAR.indexOfFirst { sen >= it.first * 100 }.let { if (it < 0) LEMBAR.lastIndex else it }

/** Pecah jumlah jadi lembaran dari yang terbesar, paling banyak [maks]. */
fun pecah(sen: Long, maks: Int = 11): List<Int> {
    var sisa = sen / 100
    val hasil = ArrayList<Int>()
    LEMBAR.forEachIndexed { i, (nilai, _) -> while (sisa >= nilai && hasil.size < maks) { hasil += i; sisa -= nilai } }
    return hasil
}

/** 1500050 menjadi "15.000,50"; tanpa koma kalau sennya nol. Untuk layar pakai [rp], ini hanya untuk angka yang sedang diketik. */
fun rpAsli(sen: Long): String {
    val a = Math.abs(sen)
    val utuh = (a / 100).toString().reversed().chunked(3).joinToString(".").reversed()
    val pecahan = if (a % 100 == 0L) "" else "," + (a % 100).toString().padStart(2, '0')
    return (if (sen < 0) "-" else "") + utuh + pecahan
}

/** Letak angka di [lama] yang nilai tempatnya sama dengan huruf ke-[i] di [baru]. Patokannya satuan, karena sen hanya ditulis kalau ada. */
fun setempat(baru: CharSequence, lama: CharSequence, i: Int): Int {
    fun satuan(s: CharSequence) = s.indexOf(',').let { if (it < 0) s.length else it }
    return i - satuan(baru) + satuan(lama)
}

/** Banyaknya sesuatu, bukan uang. */
fun ribu(n: Int) = rpAsli(n * 100L)

private val HARI = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
private val BULAN = listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember")
private val HARI_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val BULAN_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val BLN_EN = BULAN_EN.map { it.take(3) }
private val BLN = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")

fun namaHari() = if (Bahasa.en) HARI_EN else HARI
fun LocalDate.bln() = (if (Bahasa.en) BLN_EN else BLN)[monthValue - 1]
fun YearMonth.bln() = (if (Bahasa.en) BLN_EN else BLN)[monthValue - 1]
fun YearMonth.teks(hariIni: LocalDate) = (if (Bahasa.en) BULAN_EN else BULAN)[monthValue - 1] + if (year == hariIni.year) "" else " $year"
/** Untuk di tengah kalimat: hanya kata seperti "kemarin" yang dikecilkan, bukan nama hari. */
fun LocalDate.teksTengah(hariIni: LocalDate) = teks(hariIni).let { if (this in hariIni.minusDays(1)..hariIni) it.replaceFirstChar(Char::lowercase) else it }
fun LocalDate.teks(hariIni: LocalDate): String = when (this) {
    hariIni -> tr("Hari ini", "Today")
    hariIni.minusDays(1) -> tr("Kemarin", "Yesterday")
    else -> "${namaHari()[dayOfWeek.value - 1]}, $dayOfMonth ${bln()}" + if (year == hariIni.year) "" else " $year"
}
