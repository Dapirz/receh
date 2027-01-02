package id.receh.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Pesannya langsung ditampilkan ke pengguna. */
class GagalBaca(pesan: String) : Exception(pesan)

class BarisLama(
    val uid: String, val jenis: Jenis, val sen: Long, val tgl: LocalDate, val waktu: Long,
    val nama: String, val ket: String, val dompet: String, val kategori: String?,
)

/** Isi cadangan Money Manager (Realbyte) yang sudah dirapikan. */
class IsiLama(
    val catatan: List<BarisLama>,
    /** uid ke nama */
    val dompet: Map<String, String>,
    val kategori: Map<String, String>,
    val tempel: List<String>,
    val terhapus: Int,
    val takDikenal: Int,
)

class HasilImpor(val akun: String, val baru: Int, val sudahAda: Int, val masuk: Long, val keluar: Long, val terhapus: Int, val takDikenal: Int, val saldo: List<Pair<Dompet, Long>>)

/** Rp 1 triliun. Sejauh ini puluhan ribu catatan pun tidak melewati batas Long saat dijumlahkan. */
private val PALING_BESAR = BigDecimal("1000000000000")

/** Tahun yang tidak masuk akal ikut ditolak, karena grafik dan daftar bulan dihitung sejak catatan pertama. */
fun keTanggal(teks: String): LocalDate =
    try { LocalDate.parse(teks) } catch (e: java.time.DateTimeException) { null }?.takeIf { it.year in 1900..2200 }
        ?: throw GagalBaca(tr("Ada tanggal yang tidak bisa dibaca di file itu.", "That file has a date that can't be read."))

/** "17133.33" menjadi 1713333, tanpa lewat pecahan biner. */
fun keSen(teks: String): Long = try {
    val n = BigDecimal(teks.trim())
    if (n.abs() > PALING_BESAR) throw GagalBaca(tr("Ada jumlah yang terlalu besar di file itu.", "That file has an amount that is too large."))
    n.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
} catch (e: ArithmeticException) {
    throw GagalBaca(tr("Ada jumlah yang tidak bisa dibaca di file itu.", "That file has an amount that can't be read."))
} catch (e: NumberFormatException) {
    throw GagalBaca(tr("Ada jumlah yang tidak bisa dibaca di file itu.", "That file has an amount that can't be read."))
}

/** Buang emoji: "🔥bayar bulanan" menjadi "bayar bulanan". */
fun rapikanNama(s: String): String {
    val b = StringBuilder()
    s.codePoints().forEach { c -> if (c < 0x2000 || Character.isLetterOrDigit(c)) b.appendCodePoint(c) }
    return b.trim().replace(Regex("\\s+"), " ").ifEmpty { s.trim() }
}

fun kunciKategori(s: String) = rapikanNama(s).lowercase()

/** Nama yang maksudnya sama: bawaan Receh dulu dan sekarang, dalam dua bahasa, dan bawaan Money Manager. */
private val SEPADAN = listOf(
    listOf("makan", "makanan", "food"), listOf("jajan", "snacks"), listOf("transport", "transportasi", "transportation"), listOf("belanja bulanan", "groceries"),
    listOf("tagihan", "bills", "bayar bulanan", "monthly bills"), listOf("belanja", "shopping", "beli barang"), listOf("hiburan", "fun", "entertainment"),
    listOf("kesehatan", "health"), listOf("pendidikan", "education"), listOf("hadiah", "gift", "gifts"), listOf("lainnya", "other"),
    listOf("kiriman", "allowance"), listOf("gaji", "salary"), listOf("tak terduga", "hal tak terduga", "unexpected"),
)

/**
 * Kategori mana yang dipakai untuk tiap nama [masuk], supaya "Food" tidak berdampingan dengan "Makan" yang kosong.
 * Dua nama yang berbeda di file tidak pernah digabung: yang namanya persis didahulukan, dan satu kategori hanya diisi satu nama.
 * Yang tidak ada di hasilnya dibuatkan kategori sendiri.
 */
fun cocokkanKategori(punya: Collection<String>, masuk: Collection<String>): Map<String, String> {
    val terisi = masuk.filterTo(HashSet()) { it in punya }
    return buildMap {
        for (n in masuk.distinct()) {
            if (n in punya) continue
            SEPADAN.firstOrNull { n in it }?.firstOrNull { it in punya && it !in terisi }?.let { put(n, it); terisi += it }
        }
    }
}

fun tebakIkon(nama: String): String {
    val n = nama.lowercase()
    return listOf(
        "refil" to "kiriman", "kirim" to "kiriman", "gaji" to "gaji", "bonus" to "bonus", "utang" to "kartu", "cash" to "koin",
        "makan" to "makan", "kopi" to "kopi", "jajan" to "jajan", "bensin" to "bensin", "listrik" to "listrik", "pulsa" to "hp",
        "kuota" to "hp", "kos" to "rumah", "baju" to "baju", "laundry" to "cucian", "obat" to "sehat", "game" to "game", "nonton" to "nonton",
        "terduga" to "terduga", "admin" to "admin", "belanja" to "belanja", "bayar" to "bayar", "barang" to "barang", "sosial" to "sosial", "social" to "sosial",
        "hewan" to "hewan", "pets" to "hewan", "household" to "rumah", "apparel" to "baju", "beauty" to "cukur", "culture" to "nonton", "development" to "belajar",
    ).firstOrNull { it.first in n }?.second ?: "lain"
}

/** Salin ke penyimpanan sementara lalu pastikan benar-benar database SQLite yang utuh. */
fun salinDatabase(ctx: Context, sumber: InputStream): File {
    val f = File.createTempFile("masuk", ".db", ctx.cacheDir)
    try {
        sumber.use { i -> f.outputStream().use { i.copyTo(it) } }
        val kepala = ByteArray(16)
        val n = f.inputStream().use { it.read(kepala) }
        if (n < 16 || String(kepala, 0, 15, Charsets.US_ASCII) != "SQLite format 3") throw GagalBaca(tr("File itu bukan file cadangan.", "That isn't a backup file."))
        return f
    } catch (e: Exception) {
        f.delete()
        throw e
    }
}

fun hapusSementara(f: File) { listOf("", "-journal", "-wal", "-shm").forEach { File(f.path + it).delete() } }

fun SQLiteDatabase.punyaTabel(vararg nama: String): Boolean =
    rawQuery("SELECT name FROM sqlite_master WHERE type = 'table'", null).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }.containsAll(nama.toList())

fun bacaMoneyManager(f: File): IsiLama {
    val db = SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY)
    return db.use {
        if (!db.punyaTabel("INOUTCOME", "ASSETS", "ZCATEGORY")) throw GagalBaca(tr("Ini bukan cadangan Money Manager.", "This isn't a Money Manager backup."))
        fun peta(sql: String) = db.rawQuery(sql, null).use { c -> buildMap { while (c.moveToNext()) put(c.getString(0).orEmpty().trim(), c.getString(1).orEmpty().trim()) } }
        val dompet = peta("SELECT uid, NIC_NAME FROM ASSETS")
        val kategori = peta("SELECT uid, NAME FROM ZCATEGORY")
        val isi = ArrayList<BarisLama>()
        var terhapus = 0
        var lain = 0
        db.rawQuery(
            "SELECT uid, DO_TYPE, ZMONEY, WDATE, ZDATE, ZCONTENT, ZDATA, assetUid, ctgUid, currencyUid, IS_DEL FROM INOUTCOME ORDER BY WDATE, CAST(ZDATE AS INTEGER), AID", null,
        ).use { c ->
            while (c.moveToNext()) {
                fun s(i: Int) = c.getString(i).orEmpty().trim()
                // jenis lain (transfer, kartu kredit) dan mata uang asing belum dipastikan artinya: hitung, jangan ditebak
                val jenis = when (s(1)) { "0" -> Jenis.Masuk; "1" -> Jenis.Keluar; "7" -> Jenis.Sesuai; else -> null }
                when {
                    s(10) == "1" -> terhapus++
                    jenis == null || s(9) != "IDR_IDR" || s(0).isEmpty() || s(7) !in dompet -> lain++
                    else -> {
                        val sen = keSen(s(2))
                        if (sen < 0) { lain++; continue }
                        val tgl = keTanggal(s(3))
                        isi += BarisLama(s(0), jenis, sen, tgl, s(4).toLongOrNull() ?: 0, s(5), s(6), s(7), s(8).takeIf { jenis != Jenis.Sesuai })
                    }
                }
            }
        }
        val tempel = if (!db.punyaTabel("MEMO")) emptyList() else
            db.rawQuery("SELECT title, content FROM MEMO WHERE pinned = 1 AND coalesce(isDel, 0) <> 1 ORDER BY id", null).use { c ->
                buildList { while (c.moveToNext()) add(listOf(c.getString(0), c.getString(1)).filter { !it.isNullOrBlank() }.joinToString("\n") { it.trim() }) }
            }.filter { it.isNotEmpty() }
        if (isi.isEmpty()) throw GagalBaca(tr("Tidak ada catatan di file itu.", "There are no entries in that file."))
        IsiLama(isi, dompet, kategori, tempel, terhapus, lain)
    }
}

/** Semua catatan satu akun untuk dibuka di Excel. Titik koma dan BOM supaya terbaca benar di pengaturan Indonesia. */
fun keCsv(b: Buku): String = buildString {
    append('\uFEFF').append(tr("Tanggal;Jenis;Kategori;Dompet;Ke;Catatan;Keterangan;Jumlah;Tag;Subkategori\r\n", "Date;Type;Category;Wallet;To;Note;Details;Amount;Tag;Subcategory\r\n"))
    // teks yang diawali tanda rumus diberi petik supaya Excel tidak menjalankannya
    fun s(t: String) = (if (t.isNotEmpty() && t[0] in "=+-@\t\r") "'$t" else t).let { "\"" + it.replace("\"", "\"\"") + "\"" }
    fun jumlah(sen: Long) = BigDecimal.valueOf(sen, 2).let { if (sen % 100 == 0L) it.setScale(0) else it }.toPlainString().replace('.', ',')
    // talangan ditulis di tanggalnya, dan sekali lagi di tanggal dibayarnya, supaya saldonya bisa dihitung ulang. Titipan cukup sekali, di tanggalnya
    val lain = b.talangan.flatMap { t ->
        listOfNotNull(
            t.tgl to listOf(t.tgl.toString(), tr("Talangan", "Lent"), s(""), s(b.namaDompet(t.dompet)), s(""), s(t.orang), s(t.ket), jumlah(t.sen), s(""), s("")),
            t.lunas?.let { l -> l to listOf(l.toString(), tr("Talangan dibayar", "Paid back"), s(""), s(""), s(b.namaDompet(t.lunasKe)), s(t.orang), s(t.ket), jumlah(t.sen), s(""), s("")) },
        )
    }.plus(b.titipan.map { t ->
        val jenis = when (t.jenis) { JenisTitip.Masuk -> tr("Titipan masuk", "Deposit received"); JenisTitip.Beli -> tr("Belanja titipan", "Spent from deposit"); JenisTitip.Kembali -> tr("Titipan kembali", "Deposit returned") }
        val (dari, ke) = b.namaDompet(t.dompet).let { if (t.jenis == JenisTitip.Masuk) "" to it else it to "" }
        t.tgl to listOf(t.tgl.toString(), jenis, s(""), s(dari), s(ke), s(t.orang), s(t.ket), jumlah(t.sen), s(""), s(""))
    }).sortedBy { it.first }.toMutableList()
    fun tulisLain(sampai: LocalDate?) { while (lain.isNotEmpty() && (sampai == null || lain[0].first < sampai)) append(lain.removeAt(0).second.joinToString(";")).append("\r\n") }
    for (c in b.catatan.asReversed()) {
        tulisLain(c.tgl)
        val jenis = when (c.jenis) { Jenis.Keluar -> tr("Keluar", "Expense"); Jenis.Masuk -> tr("Masuk", "Income"); Jenis.Transfer -> "Transfer"; Jenis.Sesuai -> tr("Penyesuaian", "Adjustment") }
        append(listOf(c.tgl.toString(), jenis, s(b.kategori(c.kategori)?.nama.orEmpty()), s(b.namaDompet(c.dompet)), s(b.namaDompet(c.ke)), s(c.nama), s(c.ket), jumlah(c.sen), s(c.tag.joinToString(", ")), s(b.sub(c.sub)?.nama.orEmpty())).joinToString(";")).append("\r\n")
    }
    tulisLain(null)
}
