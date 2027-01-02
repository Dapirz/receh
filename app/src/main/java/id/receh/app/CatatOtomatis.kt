package id.receh.app

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZoneId

/** Catatan berulang di latar belakang. Aplikasi yang sedang dibuka mencatat sendiri lewat Vm. */
object CatatOtomatis {
    /** Naik tiap kali alarm atau notifikasi mengubah data, supaya layar yang sedang terbuka dibaca ulang. */
    val berubah = kotlinx.coroutines.flow.MutableStateFlow(0)

    /** Alarm pukul 07.00 di tanggal pengulangan terdekat. Tanpa aturan berulang, tidak ada alarm sama sekali. */
    fun jadwalkan(ctx: Context, d: Data) {
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val aksi = PendingIntent.getBroadcast(ctx, 3, Intent(ctx, TerimaAlarm::class.java).setAction(TerimaAlarm.CATAT), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val tgl = d.aturan().minOfOrNull { it.berikut } ?: return alarm.cancel(aksi)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, tgl.atTime(7, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), aksi)
    }

    fun teks(c: Catatan, d: Data): String {
        val apa = (c.nama.ifBlank { d.namaKategori(c.kategori) ?: "Transfer" }) + if (Nominal.tutup) "" else " ${rp(c.sen)}"
        return tr("$apa tercatat", "$apa added")
    }

    private fun nomor(id: Long) = 1000 + (id % 1_000_000).toInt()

    /** Setelah catatannya diubah atau dihapus di aplikasi, tombol Batalkan di notifikasinya tidak berlaku lagi. */
    fun tutup(ctx: Context, id: Long) = ctx.getSystemService(NotificationManager::class.java).cancel(nomor(id))

    /** Hanya untuk akun yang sedang dipakai. Yang di akun lain tetap tercatat, tanpa notifikasi. */
    fun beriTahu(ctx: Context, semua: List<Catatan>, d: Data) {
        if (semua.isEmpty() || !Pengingat.bolehNotifikasi(ctx)) return
        val isi = d.milikAkun(setelan(ctx).getLong("akun", 0), semua)
        if (isi.isEmpty()) return
        val n = ctx.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel("berulang", tr("Catatan berulang", "Recurring entries"), NotificationManager.IMPORTANCE_DEFAULT))
        val buka = PendingIntent.getActivity(ctx, 4, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        fun dasar(judul: String) = Notification.Builder(ctx, "berulang").setSmallIcon(R.drawable.ic_receipt_fill).setContentTitle(judul).setContentIntent(buka).setAutoCancel(true)
        if (isi.size > 3) return n.notify(2, dasar(tr("${isi.size} catatan berulang tercatat", "${isi.size} recurring entries added")).setContentText(tr("Buka Receh untuk memeriksanya.", "Open Receh to check them.")).build())
        for (c in isi) {
            val no = nomor(c.id)
            val batal = PendingIntent.getBroadcast(
                ctx, no, Intent(ctx, TerimaAlarm::class.java).setAction(TerimaAlarm.BATALKAN).putExtra("id", c.id).putExtra("no", no),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            n.notify(no, dasar(teks(c, d)).setContentText(tr("Belum dibayar? Tekan Batalkan.", "Not paid yet? Tap Undo.")).addAction(Notification.Action.Builder(null, tr("Batalkan", "Undo"), batal).build()).build())
        }
    }
}
