package com.trainalarm
import android.app.*
import android.content.*
import java.util.Calendar

const val RAMP_MS = 3_600_000L

object Sched {
    private fun pi(c: Context, code: Int) = PendingIntent.getBroadcast(c, code, Intent(c, AlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun prefs(c: Context) = c.getSharedPreferences("a", 0)

    fun set(c: Context, h: Int, m: Int): Long {
        val cal = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1)
        val ring = cal.timeInMillis
        prefs(c).edit().putLong("ring", ring).putBoolean("on", true).putInt("h", h).putInt("m", m).apply()
        val am = c.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        am.setAlarmClock(AlarmManager.AlarmClockInfo(ring, show), pi(c, 1))
        val start = maxOf(System.currentTimeMillis() + 500, ring - RAMP_MS)
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pi(c, 2)) }
        catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, start, pi(c, 2)) }
        return ring
    }
    fun cancel(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        am.cancel(pi(c, 1)); am.cancel(pi(c, 2))
        prefs(c).edit().putBoolean("on", false).apply()
        c.stopService(Intent(c, RampService::class.java))
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (c.getSharedPreferences("a", 0).getBoolean("on", false))
            c.startForegroundService(Intent(c, RampService::class.java))
    }
}
