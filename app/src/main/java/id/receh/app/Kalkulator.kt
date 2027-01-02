package id.receh.app

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Kalkulator di form catatan. [rumus] berisi angka dengan titik sebagai koma, dan tanda + − × ÷, misalnya "5000+12000×1.1".
 * [selesai]: isinya hasil hitungan, jadi angka berikutnya memulai yang baru sedangkan tanda hitung meneruskannya.
 */
data class Kalkulator(val rumus: String = "", val selesai: Boolean = false) : java.io.Serializable {
    private val akhir get() = rumus.takeLastWhile { it !in TANDA }
    val adaTanda get() = rumus.any { it in TANDA }

    fun angka(t: String): Kalkulator {
        if (selesai) return Kalkulator().angka(t)
        val lama = akhir
        val baru = if (lama.isEmpty() || lama == "0") t.trimStart('0').ifEmpty { "0" } else lama + t
        if (baru.substringBefore('.').length > 9 || baru.substringAfter('.', "").length > 4 || rumus.length > 60) return this
        return Kalkulator(rumus.dropLast(lama.length) + baru)
    }

    fun koma(): Kalkulator = when {
        selesai -> Kalkulator("0.")
        '.' in akhir -> this
        else -> Kalkulator(rumus + if (akhir.isEmpty()) "0." else ".")
    }

    /** Tanda yang ditekan setelah tanda lain menggantikannya. */
    fun tanda(t: Char): Kalkulator {
        val r = rumus.trimEnd('.', *TANDA.toCharArray())
        return if (r.isEmpty() || r.length > 60) this else Kalkulator(r + t)
    }

    fun hapus() = Kalkulator(rumus.dropLast(1))

    /** Kali dan bagi didahulukan. Tanda di ujung yang belum ada angkanya diabaikan. Null kalau dibagi nol. */
    val hasil: BigDecimal? get() {
        val isi = rumus.trimEnd(*TANDA.toCharArray())
        if (isi.isEmpty()) return BigDecimal.ZERO
        val angka = isi.split(*TANDA.toCharArray()).map { BigDecimal(it.trimEnd('.')) }
        var jumlah = BigDecimal.ZERO
        var suku = angka[0]
        isi.filter { it in TANDA }.forEachIndexed { i, t ->
            val n = angka[i + 1]
            when (t) {
                '×' -> suku = suku.multiply(n, MathContext.DECIMAL128)
                '÷' -> suku = if (n.signum() == 0) return null else suku.divide(n, MathContext.DECIMAL128)
                else -> { jumlah += suku; suku = if (t == '−') -n else n }
            }
        }
        return jumlah + suku
    }

    /** Hasilnya dalam sen, dibulatkan ke rupiah. Null kalau dibagi nol atau terlalu besar. */
    val sen: Long? get() = hasil?.setScale(0, RoundingMode.HALF_UP)?.takeIf { it.abs() <= BigDecimal(Isian.MAKS) }?.let { it.toLong() * 100 }

    fun samaDengan() = sen.let { if (it == null || it < 0) this else mulai(it) }

    /** Rumus untuk dibaca: "5.000 + 12.000 × 1,1". */
    val tampil get() = buildString {
        var n = ""
        fun tulis() { if (n.isNotEmpty()) append(rpAsli(n.substringBefore('.').toLong() * 100)).append(if ('.' in n) "," + n.substringAfter('.') else ""); n = "" }
        rumus.forEach { if (it in TANDA) { tulis(); append(" $it ") } else n += it }
        tulis()
    }.trim()

    companion object {
        const val TANDA = "+−×÷"
        fun mulai(sen: Long) = if (sen <= 0) Kalkulator() else Kalkulator(BigDecimal.valueOf(sen, 2).stripTrailingZeros().toPlainString(), true)
    }
}
