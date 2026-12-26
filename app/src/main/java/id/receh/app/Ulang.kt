package id.receh.app

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Pola pengulangan, urutannya sama dengan Money Manager. [kode] yang disimpan di database, jangan diubah. */
enum class Pola(val kode: String, val teks: String, private val minggu: Int = 0, private val bulan: Int = 0) {
    Harian("h", "Setiap hari"), Kerja("k", "Hari kerja"), Pekan("p", "Akhir pekan"),
    Minggu1("m1", "Setiap minggu", 1), Minggu2("m2", "Setiap 2 minggu", 2), Minggu4("m4", "Setiap 4 minggu", 4),
    Bulan1("b1", "Setiap bulan", bulan = 1), AkhirBulan("ab", "Akhir bulan"),
    Bulan2("b2", "Setiap 2 bulan", bulan = 2), Bulan3("b3", "Setiap 3 bulan", bulan = 3), Bulan4("b4", "Setiap 4 bulan", bulan = 4),
    Bulan6("b6", "Setiap 6 bulan", bulan = 6), Tahunan("t", "Setiap tahun", bulan = 12);

    /**
     * Tanggal pertama setelah [sesudah]. Selalu dihitung dari [mulai], jadi tanggal 31 kembali ke 31
     * setelah melewati bulan yang lebih pendek.
     */
    fun berikut(mulai: LocalDate, sesudah: LocalDate): LocalDate = when {
        minggu > 0 -> mulai.plusDays((Math.floorDiv(ChronoUnit.DAYS.between(mulai, sesudah), minggu * 7L) + 1) * minggu * 7L)
        bulan > 0 -> {
            var k = maxOf(0, ChronoUnit.MONTHS.between(YearMonth.from(mulai), YearMonth.from(sesudah)) / bulan)
            while (mulai.plusMonths(k * bulan) <= sesudah) k++
            mulai.plusMonths(k * bulan)
        }
        this == AkhirBulan -> YearMonth.from(sesudah).atEndOfMonth().let { if (it > sesudah) it else YearMonth.from(sesudah).plusMonths(1).atEndOfMonth() }
        else -> generateSequence(sesudah.plusDays(1)) { it.plusDays(1) }.first {
            val pekan = it.dayOfWeek >= DayOfWeek.SATURDAY
            this == Harian || pekan == (this == Pekan)
        }
    }

    companion object { fun dari(kode: String) = entries.first { it.kode == kode } }
}

/** Aturan berulang. [terakhir] adalah tanggal terakhir yang sudah dicatat, [isi] yang dicatat tiap kali. */
data class Ulang(val id: Long, val pola: Pola, val mulai: LocalDate, val terakhir: LocalDate, val isi: Catatan) {
    val berikut: LocalDate get() = pola.berikut(mulai, terakhir)
}

/** Filter layar Catatan. Kosong berarti semua. */
data class Saring(val kategori: Set<Long> = emptySet(), val dompet: Set<Long> = emptySet()) {
    val aktif get() = kategori.isNotEmpty() || dompet.isNotEmpty()
    fun cocok(c: Catatan) = (kategori.isEmpty() || c.kategori in kategori) && (dompet.isEmpty() || c.dompet in dompet || c.ke in dompet)
}

data class Cari(
    val q: String = "", val dari: LocalDate? = null, val sampai: LocalDate? = null,
    val dompet: Long? = null, val kategori: Long? = null, val min: Long? = null, val maks: Long? = null,
) {
    val kosong get() = copy(q = q.trim()) == Cari()
    fun hasil(b: Buku): List<Catatan> {
        if (kosong) return emptyList()
        val k = q.trim()
        return b.catatan.filter { c ->
            c.jenis != Jenis.Sesuai && (dari == null || c.tgl >= dari) && (sampai == null || c.tgl <= sampai) &&
                (dompet == null || c.dompet == dompet || c.ke == dompet) && (kategori == null || c.kategori == kategori) &&
                (min == null || c.sen >= min) && (maks == null || c.sen <= maks) &&
                (k.isEmpty() || "${b.judul(c)} ${c.ket} ${b.tempat(c)}".contains(k, true))
        }
    }
}
