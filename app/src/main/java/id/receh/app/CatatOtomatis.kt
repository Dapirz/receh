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
    /** Diisi kalau data berubah saat aplikasinya di latar belakang, supaya layar dibaca ulang. */
    @Volatile var berubah = false

    /** Alarm pukul 07.00 di tanggal pengulangan terdekat. Tanpa aturan berulang, tidak ada alarm sama sekali. */
    fun jadwalkan(ctx: Context, d: Data) {
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val aksi = PendingIntent.getBroadcast(ctx, 3, Intent(ctx, TerimaAlarm::class.java).setAction(TerimaAlarm.CATAT), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val tgl = d.aturan().minOfOrNull { it.berikut } ?: return alarm.cancel(aksi)
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, tgl.atTime(7, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), aksi)
    }

    fun teks(c: Catatan, d: Data) = "${c.nama.ifBlank { d.namaKategori(c.kategori) ?: "Transfer" }} ${rp(c.sen)} tercatat"

    fun beriTahu(ctx: Context, isi: List<Catatan>, d: Data) {
        if (isi.isEmpty() || !Pengingat.bolehNotifikasi(ctx)) return
        val n = ctx.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel("berulang", "Catatan berulang", NotificationManager.IMPORTANCE_DEFAULT))
        val buka = PendingIntent.getActivity(ctx, 4, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE)
        fun dasar(judul: String) = Notification.Builder(ctx, "berulang").setSmallIcon(R.drawable.ic_receipt_fill).setContentTitle(judul).setContentIntent(buka).setAutoCancel(true)
        if (isi.size > 3) return n.notify(2, dasar("${isi.size} catatan berulang tercatat").setContentText("Buka Receh untuk memeriksanya.").build())
        for (c in isi) {
            val no = 1000 + (c.id % 1_000_000).toInt()
            val batal = PendingIntent.getBroadcast(
                ctx, no, Intent(ctx, TerimaAlarm::class.java).setAction(TerimaAlarm.BATALKAN).putExtra("id", c.id).putExtra("no", no),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            n.notify(no, dasar(teks(c, d)).setContentText("Belum dibayar? Tekan Batalkan.").addAction(Notification.Action.Builder(null, "Batalkan", batal).build()).build())
        }
    }
}
