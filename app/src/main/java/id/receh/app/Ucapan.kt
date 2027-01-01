package id.receh.app

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * Mengubah satu ucapan atau ketikan, misalnya "kemarin kopi susu 18 ribu, parkir dua ribu pakai cash",
 * menjadi beberapa isian form. Dipotong di tiap nominal, karena hasil suara sering tanpa koma.
 * Yang tidak yakin dibiarkan kosong supaya diisi pengguna, dan tidak ada kata yang dibuang diam-diam.
 */

private class Tok(val asli: String, val awal: Int, val akhir: Int) { val k = asli.lowercase() }

private sealed interface Bagian {
    class Kata(val t: Tok) : Bagian
    class Uang(val rupiah: Long) : Bagian
    data object Pisah : Bagian
    class Hari(val tgl: LocalDate) : Bagian
    class Dari(val dompet: Long, val semua: Boolean) : Bagian
}

private val TOKEN = Regex("""rp\.?(?=\s*\d)|\d+(?:[.,]\d+)*|\p{L}[\p{L}\p{N}'’&/-]*|[,;\n]|\.(?=\s|$)""", RegexOption.IGNORE_CASE)
private fun token(s: String) = TOKEN.findAll(s).map { Tok(it.value, it.range.first, it.range.last + 1) }.toList()

private val SATUAN = mapOf(
    "satu" to 1, "dua" to 2, "tiga" to 3, "empat" to 4, "lima" to 5, "enam" to 6, "tujuh" to 7, "delapan" to 8, "sembilan" to 9,
    "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
)
private val JADI = mapOf(
    "sepuluh" to 10, "sebelas" to 11, "seratus" to 100, "ten" to 10, "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
    "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19, "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
    "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90,
)
private val KALI = mapOf("ribu" to 1_000L, "rb" to 1_000L, "rebu" to 1_000L, "k" to 1_000L, "thousand" to 1_000L, "juta" to 1_000_000L, "jt" to 1_000_000L, "million" to 1_000_000L)
private val SLANG = mapOf("goceng" to 5_000L, "ceban" to 10_000L, "noban" to 20_000L, "gocap" to 50_000L)
/** Angka tanpa "ribu" yang diikuti kata ini bukan uang. */
private val UKURAN = setOf("gram", "gr", "g", "kg", "ml", "l", "liter", "km", "m", "cm", "orang", "hari", "jam", "menit", "x", "buah", "pcs", "gb", "mb", "watt", "days", "people", "hours")

/** "18.000" dan "18,000" menjadi 18000, "1,5" menjadi 1,5. */
private fun digit(s: String): Double? {
    val p = s.split('.', ',')
    return if (p.size == 1 || p.drop(1).all { it.length == 3 }) p.joinToString("").toDoubleOrNull()
    else (p.dropLast(1).joinToString("") + "." + p.last()).toDoubleOrNull()
}

/** Nominal mulai dari [mulai], berikut letak sesudahnya. Null kalau bukan nominal. */
private fun nominal(t: List<Tok>, mulai: Int): Pair<Long, Int>? {
    var i = mulai
    val rp = t[i].k.startsWith("rp") && t[i].k.trimEnd('.') == "rp"
    if (rp) i++
    var total = 0.0
    var kali = 0L // pengali terakhir yang dipakai
    var n = 0.0
    var d = 0 // angka satuan yang menunggu puluh, belas, atau ratus
    var ada = false
    var angka = false // ditulis dengan digit
    var awalRuas = i
    while (i < t.size) {
        val k = t[i].k
        val satuan = SATUAN[k]
        val jadi = JADI[k]
        val x = KALI[k]
        if (!ada) awalRuas = i
        if (k[0].isDigit()) { if (ada) break; n = digit(k) ?: break; angka = true; ada = true }
        else if (satuan != null) { if (d != 0 || angka) break; d = satuan; ada = true }
        else if (jadi != null) { if (d != 0 || angka) break; n += jadi; ada = true }
        else if (k == "puluh" || k == "belas" || k == "ratus" || k == "hundred") {
            if (!ada || (d == 0 && !angka)) break
            val v = if (angka) n else d.toDouble()
            if (angka) { n = 0.0; angka = false }
            n += when (k) { "puluh" -> v * 10; "belas" -> v + 10; else -> v * 100 }
            d = 0
        } else if (k == "setengah" && t.getOrNull(i + 1)?.k in setOf("juta", "jt")) { n += .5; ada = true }
        else if (x != null) {
            if (!ada || (kali != 0L && x >= kali)) break
            total += (n + d) * x; kali = x; n = 0.0; d = 0; ada = false; angka = false
        } else if (k == "seribu" || k == "sejuta") {
            val v = if (k == "seribu") 1_000L else 1_000_000L
            if (ada || (kali != 0L && v >= kali)) break
            total += v; kali = v
        } else if (k in SLANG) { if (ada || kali != 0L) break; total = SLANG.getValue(k).toDouble(); kali = 1; i++; break }
        else break
        i++
    }
    if (ada) {
        val sisa = n + d
        when {
            kali == 0L -> total = sisa
            // "dua ribu lima ratus" dan "satu juta dua ratus"
            kali > 1 && sisa in 100.0..999.0 && t.getOrNull(i)?.k !in UKURAN -> total += if (kali == 1_000_000L) sisa * 1_000 else sisa
            else -> i = awalRuas
        }
    }
    if (kali == 0L && !rp && (total < 100 || t.getOrNull(i)?.k in UKURAN)) return null
    // "tahun baru 2026 50 ribu": yang uang hanya yang terakhir
    if (kali == 0L && !rp && i < t.size && nominal(t, i) != null) return null
    if (total < 1 || total > Isian.MAKS) return null
    while (t.getOrNull(i)?.k in setOf("rupiah", "perak")) i++
    return Math.round(total) to i
}

private val PAKAI = setOf("pakai", "pake", "dari", "lewat", "via", "dengan", "with", "using", "from", "by")
private val SEMUA = setOf("semua", "semuanya", "all")
private val BLN = listOf("jan", "feb", "mar", "apr", "mei", "jun", "jul", "agu", "sep", "okt", "nov", "des")
private val BLN_EN = mapOf("may" to 5, "aug" to 8, "august" to 8, "oct" to 10, "october" to 10, "dec" to 12, "december" to 12)

/** Sebutan hari mulai dari [i], berikut letak sesudahnya. */
private fun hari(t: List<Tok>, i: Int, kini: LocalDate): Pair<LocalDate, Int>? {
    val k = t[i].k
    fun k(n: Int) = t.getOrNull(i + n)?.k
    if (k == "kemarin" || k == "kemaren" || k == "yesterday") return if (k(1) == "lusa") kini.minusDays(2) to i + 2 else kini.minusDays(1) to i + 1
    if (k == "semalam" || k == "last" && k(1) == "night") return kini.minusDays(1) to i + if (k == "last") 2 else 1
    if (k == "today") return kini to i + 1
    if (k == "hari" && k(1) == "ini") return kini to i + 2
    val n = SATUAN[k] ?: k.toIntOrNull()
    if (n != null && n in 1..366) {
        if (k(1) == "hari" && k(2) == "lalu") return kini.minusDays(n.toLong()) to i + 3
        if (k(1) == "hari" && k(2) == "yang" && k(3) == "lalu") return kini.minusDays(n.toLong()) to i + 4
        if ((k(1) == "days" || k(1) == "day") && k(2) == "ago") return kini.minusDays(n.toLong()) to i + 3
    }
    if (k == "tanggal" || k == "tgl") {
        val h = k(1)?.toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        val nama = k(2).orEmpty()
        val b = if (nama.length < 3) 0 else BLN_EN[nama] ?: (BLN.indexOf(nama.take(3)) + 1).takeIf { nama.length == 3 || nama in BULAN_PENUH } ?: 0
        // yang terakhir lewat, tidak pernah di masa depan
        var d = kini
        repeat(if (b == 0) 62 else 1_470) { if (d.dayOfMonth == h && (b == 0 || d.monthValue == b)) return d to i + if (b == 0) 2 else 3; d = d.minus(1, ChronoUnit.DAYS) }
    }
    return null
}
private val BULAN_PENUH = setOf("januari", "februari", "maret", "april", "juni", "juli", "agustus", "september", "oktober", "november", "desember", "january", "february", "march", "june", "july")

private fun rapat(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

/** Nama dompet mulai dari [i]. "go pay" cocok dengan "GoPay". */
private fun dompet(t: List<Tok>, i: Int, b: Buku): Pair<Long, Int>? {
    var s = ""
    var hasil: Pair<Long, Int>? = null
    for (j in i until minOf(i + 4, t.size)) {
        // koma mengakhiri nama dompet
        s += rapat(t[j].k).ifEmpty { return hasil }
        b.dompetAktif.firstOrNull { rapat(it.nama) == s }?.let { hasil = it.id to j + 1 }
    }
    return hasil
}

private fun bagian(t: List<Tok>, b: Buku, kini: LocalDate): List<Bagian> = buildList {
    var i = 0
    while (i < t.size) {
        val k = t[i].k
        if (k in setOf(",", ";", "\n", ".")) { add(Bagian.Pisah); i++; continue }
        val h = hari(t, i, kini)
        if (h != null) { add(Bagian.Hari(h.first)); i = h.second } else {
            var p = i
            val semua = k in SEMUA
            if (semua) p++
            if (t.getOrNull(p)?.k in PAKAI) p++
            val d = if (p < t.size && (!semua || p > i + 1)) dompet(t, p, b) else null
            val u = if (d == null) nominal(t, i) else null
            when {
                d != null -> { add(Bagian.Dari(d.first, semua)); i = d.second }
                u != null -> { add(Bagian.Uang(u.first)); i = u.second }
                else -> { add(Bagian.Kata(t[i])); i++ }
            }
        }
    }
}

private val DEPAN = setOf("dan", "terus", "trus", "lalu", "kemudian", "sama", "plus", "tolong", "catat", "catet", "aku", "gue", "gw", "saya", "tadi", "beli", "untuk", "buat", "juga", "ada", "itu", "habis", "abis", "jadi", "and", "then", "i", "bought", "paid", "spent", "on", "for")
private val BELAKANG = setOf("seharga", "harga", "harganya", "sebesar", "total", "totalnya", "habis", "abis", "cuma", "cuman", "sekitar", "itu", "jadi", "kena", "dan", "terus", "lalu", "for", "cost", "costs", "was", "at")
private val TERIMA = setOf("dapat", "dapet", "terima", "menerima", "pemasukan", "income", "received", "got")
private val MASUK = TERIMA + setOf("gaji", "gajian", "bonus", "salary")
/** Kata pemisah antara nama catatan dan keterangannya. */
private val RINCI = setOf("detail", "detailnya", "details", "keterangan", "keterangannya", "isinya", "yaitu")
private val WAKTU = setOf("pagi", "siang", "sore", "malam", "malem")

private class Rakit(var sen: Long = 0, var kata: List<Tok> = emptyList(), var ket: List<Tok> = emptyList(), var tgl: LocalDate? = null, var dompet: Long? = null)

private fun potong(s: String, t: List<Tok>): String = buildString {
    t.forEachIndexed { i, x -> if (i > 0 && t[i - 1].akhir != x.awal) append(' '); append(s, x.awal, x.akhir) }
}

/** [ingatan]: ucapan huruf kecil ke nama yang pernah dibetulkan pengguna, dari [pelajari]. */
fun uraikan(teks: String, b: Buku, hariIni: LocalDate, ingatan: Map<String, String> = emptyMap()): List<Isian> {
    val isi = bagian(token(teks), b, hariIni)
    val hasil = ArrayList<Rakit>()
    val pertama = isi.indexOfFirst { it is Bagian.Uang }
    // hanya kalau tiap nominal diikuti namanya. "gaji 2 juta, kopi 18 ribu" bukan
    fun bernama(i: Int) = isi.drop(i + 1).takeWhile { it !is Bagian.Uang }.any { it is Bagian.Kata }
    val nominalDulu = pertama >= 0 && isi.take(pertama).none { it is Bagian.Kata && it.t.k !in DEPAN && it.t.k !in TERIMA } && isi.indices.all { isi[it] !is Bagian.Uang || bernama(it) }
    var ikut: LocalDate? = null // "kemarin" di depan berlaku untuk yang sesudahnya juga
    var semua: Long? = null
    var kini = Rakit()

    if (nominalDulu) {
        isi.forEach { x ->
            when (x) {
                is Bagian.Uang -> { if (kini.sen > 0) { hasil += kini; kini = Rakit() }; kini.sen = x.rupiah * 100; if (kini.tgl == null) kini.tgl = ikut }
                is Bagian.Kata -> kini.kata += x.t
                is Bagian.Hari -> { if (kini.sen == 0L) ikut = x.tgl; kini.tgl = x.tgl }
                is Bagian.Dari -> if (x.semua) semua = x.dompet else kini.dompet = x.dompet
                Bagian.Pisah -> Unit
            }
        }
        if (kini.sen > 0) hasil += kini
    } else {
        // tiap ruas dari sesudah nominal sampai nominal berikutnya
        var ruas = ArrayList<Bagian>()
        fun tutup(rupiah: Long) {
            val akhirnya = hasil.lastOrNull()
            val lama = akhirnya?.takeIf { it.sen > 0 }
            // yang menempel di belakang nominal milik catatan sebelumnya: "18 ribu pakai GoPay", "50 ribu kemarin"
            while (lama != null && ruas.isNotEmpty()) {
                val x = ruas[0]
                if (x is Bagian.Dari && !x.semua) lama.dompet = x.dompet
                else if (x is Bagian.Hari && (ruas.size == 1 || ruas[1] is Bagian.Pisah)) lama.tgl = x.tgl
                else break
                ruas.removeAt(0)
            }
            val potongan = ArrayList<List<Bagian>>()
            var p = ArrayList<Bagian>()
            ruas.forEach { if (it is Bagian.Pisah) { potongan += p; p = ArrayList() } else p += it }
            potongan += p
            potongan.forEachIndexed { i, isiRuas ->
                val akhir = i == potongan.lastIndex && rupiah > 0
                val r = Rakit(if (akhir) rupiah * 100 else 0, isiRuas.filterIsInstance<Bagian.Kata>().map { it.t })
                var sudahKata = false
                val sudahHari = isiRuas.any { it is Bagian.Hari }
                isiRuas.forEach { x ->
                    when (x) {
                        is Bagian.Kata -> sudahKata = true
                        is Bagian.Hari -> { r.tgl = x.tgl; if (!sudahKata) ikut = x.tgl }
                        is Bagian.Dari -> if (x.semua) semua = x.dompet else r.dompet = x.dompet
                        else -> Unit
                    }
                }
                if (r.tgl == null) r.tgl = ikut
                val kosong = bersih(r.kata).isEmpty()
                when {
                    akhir -> hasil += r
                    // "50 ribu, pakai GoPay" atau "50 ribu, kemarin"
                    kosong -> { r.dompet?.let { akhirnya?.dompet = it }; if (sudahHari && rupiah == 0L) akhirnya?.tgl = r.tgl }
                    // komentar tepat setelah nominal, tanpa koma. Kalau belum bernama, itu namanya
                    i == 0 && lama != null -> {
                        if (bersih(lama.kata).isEmpty()) lama.kata = r.kata else lama.ket += r.kata
                        r.dompet?.let { lama.dompet = it }
                        if (sudahHari) lama.tgl = r.tgl
                    }
                    else -> hasil += r
                }
            }
            ruas = ArrayList()
        }
        isi.forEach { x -> if (x is Bagian.Uang) tutup(x.rupiah) else ruas += x }
        if (ruas.isNotEmpty()) tutup(0)
    }
    return hasil.map { r -> r.isian(teks, b, hariIni, semua, ingatan) }
}

private fun bersih(t: List<Tok>): List<Tok> {
    var h = t
    while (h.isNotEmpty() && h.first().k in DEPAN) h = h.drop(1)
    while (h.isNotEmpty() && h.last().k in BELAKANG) h = h.dropLast(1)
    return h
}

/** Sebutan yang artinya sama. Hanya dipakai kalau salah satunya memang ada di catatan atau kategori pengguna. */
private val SAMA = listOf(
    setOf("maksi", "maxi", "makan siang", "lunch"), setOf("makmal", "makan malam", "makan malem", "dinner"), setOf("sarapan", "makan pagi", "breakfast"),
    setOf("bensin", "bbm", "isi bensin"), setOf("pulsa", "isi pulsa"), setOf("kuota", "paket data", "isi kuota"), setOf("laundry", "laundri", "londri", "cucian"),
    setOf("ortu", "orang tua"), setOf("kos", "kost", "kosan", "uang kos", "bayar kos"), setOf("transport", "transpor", "transportasi"),
)
private fun sama(s: String) = SAMA.firstOrNull { s in it }.orEmpty()

private fun kunci(s: String) = token(s).joinToString(" ") { it.k }

/**
 * Yang perlu diingat dari koreksi: ucapan ke nama barunya. Ekor ucapan yang dipindah ke keterangan tidak ikut,
 * jadi "makan siang ayam geprek" yang dibetulkan jadi Maksi + ayam geprek cukup mengingat "makan siang".
 */
fun pelajari(ucap: String, nama: String, ket: String): Pair<String, String>? {
    val n = kunci(nama)
    val rinci = token(ket).map { it.k }.toSet()
    val k = token(ucap).map { it.k }.dropLastWhile { it in rinci }
    if (n.isEmpty() || k.none { it[0].isLetter() }) return null
    // hanya menambah kata, misalnya roti jadi roti bakar, bukan sebutan lain
    if (k.joinToString(" ") != n && n.split(" ").containsAll(k)) return null
    return k.joinToString(" ") to nama.trim()
}

private fun Rakit.isian(teks: String, b: Buku, hariIni: LocalDate, semua: Long?, ingatan: Map<String, String>): Isian {
    var k = bersih(kata)
    val masuk = k.any { it.k in MASUK }
    val terima = k.firstOrNull()?.k in TERIMA
    if (terima && k.size > 1) k = bersih(k.drop(1))
    fun cari(s: String, syarat: (Catatan) -> Boolean = { true }) = if (s.isEmpty()) null else b.catatan.firstOrNull { it.nama.trim().equals(s, true) && (it.jenis == Jenis.Keluar || it.jenis == Jenis.Masuk) && syarat(it) }
    fun teks(t: List<Tok>) = potong(teks, t).trim()
    /** Catatan lama untuk sebutan ini: dari koreksi, lalu nama persisnya, lalu sebutan yang artinya sama. */
    fun kenal(t: List<Tok>, syarat: (Catatan) -> Boolean = { true }): Catatan? {
        val s = t.joinToString(" ") { it.k }
        ingatan[s]?.let { n -> if (cari(n) != null || kunci(n) == s) return cari(n, syarat) }
        return cari(teks(t), syarat) ?: sama(s).firstNotNullOfOrNull { cari(it, syarat) }
    }
    var rinci = emptyList<Tok>()
    val batas = k.indexOfFirst { it.k in RINCI }
    if (batas > 0) { rinci = k.drop(batas + 1); k = bersih(k.take(batas)) }
    val ucap = k
    if (batas <= 0 && kenal(k) == null) {
        // "sarapan nasi uduk": Sarapan pernah dicatat dengan keterangan, jadi sisanya keterangan. Tanpa itu, "kopi tubruk" tetap satu nama
        (k.size - 1 downTo 1).firstOrNull { n -> kenal(k.take(n)) { it.ket.isNotBlank() } != null }?.let { n -> rinci = k.drop(n); k = k.take(n) }
    }
    // kelebihannya pindah ke keterangan, tidak dibuang
    while (k.size > 1 && teks(k).length > 40) { rinci = listOf(k.last()) + rinci; k = k.dropLast(1) }
    val nama = teks(k).take(40)
    val pernah = kenal(k)
    // namanya tetap, tapi kategori dan dompetnya bisa ikut sebutan di depannya
    val awalan = if (pernah != null) null else (k.size - 1 downTo 1).firstNotNullOfOrNull { n -> k.take(n).let { t -> t.joinToString(" ") { it.k }.takeIf { it in ingatan || sama(it).isNotEmpty() }?.let { kenal(t) } } }
    // "gaji ART" yang selama ini pengeluaran tetap pengeluaran
    val jenis = if (terima) Jenis.Masuk else pernah?.jenis ?: if (masuk) Jenis.Masuk else awalan?.jenis ?: Jenis.Keluar
    val sama = pernah?.takeIf { it.jenis == jenis }
    val acuan = sama ?: awalan?.takeIf { it.jenis == jenis }
    fun aktif(id: Long?) = id?.takeIf { x -> b.dompetAktif.any { it.id == x } }
    val kategori = b.kategori(acuan?.kategori)?.takeIf { !it.arsip }?.id
    return Isian(
        jenis = jenis, tgl = tgl ?: hariIni, sen = sen,
        kategori = kategori ?: tebakKategori(b, jenis, nama), sub = acuan?.sub.takeIf { kategori != null },
        dompet = dompet ?: semua ?: aktif(acuan?.dompet) ?: b.dompetAktif.singleOrNull()?.id ?: aktif(b.catatan.firstOrNull { it.jenis == jenis }?.dompet),
        nama = sama?.nama ?: nama.replaceFirstChar { it.uppercase() },
        ket = listOf(teks(rinci), teks(ket)).filter { it.isNotEmpty() }.joinToString(" ").take(80), langkah = Langkah.Tidak, ucap = teks(ucap),
    )
}

/** Dari nama kategorinya sendiri, lalu dari catatan lama yang katanya paling banyak sama. */
private fun tebakKategori(b: Buku, jenis: Jenis, nama: String): Long? {
    fun semua(s: String) = token(s).map { it.k }.filter { it.length >= 3 && !it[0].isDigit() }.toSet()
    fun kata(s: String) = semua(s) - WAKTU
    val q = kata(nama)
    val w = semua(nama) - q
    if (q.isEmpty()) return null
    val ada = b.kategori.filter { it.jenis == jenis && !it.arsip }
    ada.firstOrNull { val n = kata(it.nama); n.isNotEmpty() && q.containsAll(n) }?.let { return it.id }
    // "makan siang ayam geprek" untuk kategori Maksi
    val t = token(nama).map { it.k }
    (t.size downTo 1).firstNotNullOfOrNull { n -> sama(t.take(n).joinToString(" ")).firstNotNullOfOrNull { s -> ada.firstOrNull { kunci(it.nama) == s } } }?.let { return it.id }
    val boleh = ada.map { it.id }.toSet()
    return b.catatan.asSequence().filter { it.jenis == jenis && it.kategori in boleh }
        .mapNotNull { c ->
            // siang atau malam hanya membedakan yang katanya sudah mirip
            val n = semua(c.nama)
            n.count { it in q }.takeIf { it > 0 }?.let { c.kategori!! to it * 2 + n.count { x -> x in w } }
        }
        .groupBy({ it.first }, { it.second }).maxWithOrNull(compareBy({ it.value.max() }, { it.value.size }))?.key
}
