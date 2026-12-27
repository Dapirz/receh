package id.receh.app

const val MAKS_TAG = 24

/** "#Liburan  Jogja," menjadi "Liburan Jogja". Koma dibuang karena dipakai sebagai pemisah di CSV. */
fun rapikanTag(s: String) = s.replace(Regex("[\\s,#]+"), " ").trim().take(MAKS_TAG).trim()

/** Nama yang sudah ada dipakai lagi, supaya "jogja" dan "Jogja" tidak menjadi dua tag. Null kalau kosong. */
fun Buku.cariTag(ketikan: String): String? = rapikanTag(ketikan).ifEmpty { null }?.let { n -> semuaTag().firstOrNull { it.equals(n, true) } ?: n }

/** Urutan dari Atur tag, lalu yang lain dari yang terakhir dipakai. Termasuk yang baru ada di catatan berulang yang belum jatuh tempo. */
fun Buku.semuaTag(): List<String> = (daftarTag + tag.keys + ulang.flatMap { it.isi.tag }).distinct()
