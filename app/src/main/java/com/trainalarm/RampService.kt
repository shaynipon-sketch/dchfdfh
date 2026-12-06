package com.trainalarm
import android.app.*
import android.content.*
import android.media.*
import android.os.*

class RampService : Service() {
    private var mp: MediaPlayer? = null
    private val h = Handler(Looper.getMainLooper())
    private lateinit var wl: PowerManager.WakeLock

    private val tick = object : Runnable {
        override fun run() {
            val ring = getSharedPreferences("a", 0).getLong("ring", 0)
            val now = System.currentTimeMillis()
            if (now > ring + 600_000L) { finish(); return }
            val p = ((now - (ring - RAMP_MS)).toFloat() / RAMP_MS).coerceIn(0f, 1f)
            val v = (0.004f + 0.996f * Math.pow(p.toDouble(), 2.2).toFloat())
            mp?.setVolume(v, v)
            h.postDelayed(this, 3000)
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "STOP") { finish(); return START_NOT_STICKY }
        if (mp != null) return START_STICKY
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("t", "Train Alarm", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, RampService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "t").setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Train Alarm").setContentText("Поезд приближается…")
            .addAction(Notification.Action.Builder(null, "СТОП", stop).build()).setOngoing(true).build()
        startForeground(1, n)
        wl = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "train:w").apply { acquire(75 * 60_000L) }
        val am = getSystemService(AudioManager::class.java)
        am.setStreamVolume(AudioManager.STREAM_ALARM, am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        mp = MediaPlayer.create(this, R.raw.train, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), am.generateAudioSessionId()).apply { isLooping = true; setVolume(0.004f, 0.004f); start() }
        h.post(tick)
        return START_STICKY
    }

    private fun finish() {
        h.removeCallbacks(tick); mp?.release(); mp = null
        getSharedPreferences("a", 0).edit().putBoolean("on", false).apply()
        if (::wl.isInitialized && wl.isHeld) wl.release()
        stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
    }
    override fun onDestroy() { h.removeCallbacks(tick); mp?.release(); mp = null; super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}
