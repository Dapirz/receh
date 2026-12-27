package id.receh.app

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN pembuka Receh. Yang dikunci hanya layarnya: database dan cadangannya tidak dienkripsi. PIN-nya tidak ikut ke
 * cadangan, jadi memulihkan cadangan tidak pernah mengunci siapa pun.
 */
object Kunci {
    const val PANJANG = 4
    /** Ditinggal sebentar, misalnya untuk memotret struk, tidak langsung terkunci lagi. */
    const val TENGGANG = 30_000L
    private const val SANDI = "kunci_sandi"
    private const val GARAM = "kunci_garam"
    private const val SALAH = "kunci_salah"
    private const val SAMPAI = "kunci_sampai"

    fun nyala(s: SharedPreferences) = s.contains(SANDI)

    private fun acak(pin: String, garam: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(pin.toCharArray(), garam, 100_000, 256)).encoded

    private fun ByteArray.teks() = java.util.Base64.getEncoder().encodeToString(this)
    private fun String.bita() = java.util.Base64.getDecoder().decode(this)

    fun pasang(s: SharedPreferences, pin: String) {
        require(pin.length == PANJANG)
        val garam = ByteArray(16).also { SecureRandom().nextBytes(it) }
        check(s.edit().putString(GARAM, garam.teks()).putString(SANDI, acak(pin, garam).teks()).remove(SALAH).remove(SAMPAI).commit())
    }

    fun lepas(s: SharedPreferences) { check(s.edit().remove(GARAM).remove(SANDI).remove(SALAH).remove(SAMPAI).commit()) }

    /** Jeda setelah [salah] kali berturut-turut: 30 detik di kesalahan kelima, lalu dua kali lipat sampai 5 menit. */
    fun jeda(salah: Int): Long = if (salah < 5) 0 else minOf(30_000L shl minOf(salah - 5, 5), 300_000L)

    /** Sisa jeda dalam milidetik. Tidak pernah lebih dari jedanya, walau jam HP dimundurkan. */
    fun sisa(s: SharedPreferences, kini: Long = System.currentTimeMillis()): Long = (s.getLong(SAMPAI, 0) - kini).coerceIn(0, jeda(s.getInt(SALAH, 0)))

    /** Yang salah dicatat sebelum dijawab, supaya menutup paksa aplikasi tidak menghapus hitungannya. */
    @Synchronized
    fun coba(s: SharedPreferences, pin: String, kini: Long = System.currentTimeMillis()): Boolean {
        if (sisa(s, kini) > 0) return false
        val garam = s.getString(GARAM, null) ?: return false
        val sandi = s.getString(SANDI, null) ?: return false
        val benar = MessageDigest.isEqual(acak(pin, garam.bita()), sandi.bita())
        if (benar) s.edit().remove(SALAH).remove(SAMPAI).commit()
        else (s.getInt(SALAH, 0) + 1).let { n -> s.edit().putInt(SALAH, n).putLong(SAMPAI, kini + jeda(n)).commit() }
        return benar
    }
}
