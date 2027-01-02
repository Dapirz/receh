package id.receh.app

import kotlinx.coroutines.flow.update
import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

const val BUKA_FORM = "catat"

fun setelan(ctx: Context) = ctx.getSharedPreferences("setelan", Context.MODE_PRIVATE)

/** Jam berikutnya: hari ini kalau belum lewat, kalau sudah besok. */
fun berikutnya(kini: LocalDateTime, jam: LocalTime): LocalDateTime = kini.toLocalDate().atTime(jam).let { if (it > kini) it else it.plusDays(1) }

object Pengingat {
    /** Menit sejak tengah malam, atau null kalau mati. */
    fun jam(ctx: Context): LocalTime? = setelan(ctx).getInt("pengingat", -1).takeIf { it >= 0 }?.let { LocalTime.of(it / 60, it % 60) }

    fun atur(ctx: Context, jam: LocalTime?) {
        setelan(ctx).edit().putInt("pengingat", jam?.let { it.hour * 60 + it.minute } ?: -1).apply()
        jadwalkan(ctx)
    }

    /** Alarm persis, karena yang tidak persis boleh digeser Android sampai satu jam. Hanya sekali sehari, jadi tidak boros. */
    fun jadwalkan(ctx: Context) {
        val alarm = ctx.getSystemService(AlarmManager::class.java)
        val aksi = PendingIntent.getBroadcast(ctx, 1, Intent(ctx, TerimaAlarm::class.java).setAction(TerimaAlarm.INGATKAN), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val jam = jam(ctx) ?: return alarm.cancel(aksi)
        val kapan = berikutnya(LocalDateTime.now(), jam).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (alarm.canScheduleExactAlarms()) alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, kapan, aksi)
        else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, kapan, aksi)
    }

    fun bolehNotifikasi(ctx: Context) =
        (android.os.Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    fun tampilkan(ctx: Context, jumlah: Int) {
        val n = ctx.getSystemService(NotificationManager::class.java)
        n.createNotificationChannel(NotificationChannel("harian", tr("Pengingat mencatat", "Entry reminder"), NotificationManager.IMPORTANCE_DEFAULT))
        val buka = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java).putExtra(BUKA_FORM, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        n.notify(
            1,
            Notification.Builder(ctx, "harian").setSmallIcon(R.drawable.ic_receipt_fill).setContentTitle(tr("Ada pengeluaran hari ini?", "Any spending today?"))
                .setContentText(if (jumlah == 0) tr("Belum ada yang dicatat hari ini.", "Nothing recorded today yet.") else tr("Sudah $jumlah yang dicatat hari ini.", "$jumlah recorded today."))
                .setContentIntent(buka).setAutoCancel(true).build(),
        )
    }
}

/** Alarm harian, catatan berulang, dan jadwal ulang setelah HP menyala, jam berubah, atau aplikasi diperbarui. */
class TerimaAlarm : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        Bahasa.muat(ctx)
        Nominal.muat(ctx)
        Pengingat.jadwalkan(ctx)
        val tunggu = goAsync()
        Thread {
            try {
                Data.sendiri(ctx) { d ->
                    if (i.action == BATALKAN) {
                        d.batalkan(i.getLongExtra("id", 0))
                        CatatOtomatis.berubah.update { it + 1 }
                        ctx.getSystemService(NotificationManager::class.java).cancel(i.getIntExtra("no", 0))
                        return@sendiri
                    }
                    val baru = d.catatUlang(java.time.LocalDate.now())
                    if (baru.isNotEmpty()) CatatOtomatis.berubah.update { it + 1 }
                    CatatOtomatis.beriTahu(ctx, baru, d)
                    CatatOtomatis.jadwalkan(ctx, d)
                    // selama libur tidak mengganggu
                    if (i.action == INGATKAN && Pengingat.jam(ctx) != null && !d.sedangLibur(setelan(ctx).getLong("akun", 0))) Pengingat.tampilkan(ctx, d.jumlahHariIni(setelan(ctx).getLong("akun", 0), java.time.LocalDate.now()))
                }
            } catch (e: Exception) {
                // dicoba lagi saat Receh dibuka
                android.util.Log.e("Receh", "Alarm gagal", e)
            } finally {
                tunggu.finish()
            }
        }.start()
    }

    companion object {
        const val INGATKAN = "id.receh.app.INGATKAN"
        const val CATAT = "id.receh.app.CATAT"
        const val BATALKAN = "id.receh.app.BATALKAN"
    }
}
