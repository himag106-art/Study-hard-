package com.ibrahim.studyhard

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class BlockerService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastCheck = 0L
    private var beat = 0
    private var armed = false

    private val tick = object : Runnable {
        override fun run() {
            try { check() } catch (ex: Exception) {}
            try {
                if (beat % 40 == 0) arm(60000L)
            } catch (ex: Exception) {}
            try {
                if (beat % 10 == 0) {
                    getSharedPreferences("sh_setup", Context.MODE_PRIVATE)
                        .edit().putLong("hb", System.currentTimeMillis()).apply()
                }
            } catch (ex: Exception) {}
            beat++
            handler.postDelayed(this, 700)
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("blocker", "Study Hard", NotificationManager.IMPORTANCE_LOW)
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = Notification.Builder(this, "blocker")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("اجتهد")
            .setContentText("التطبيق شغال، دوس عشان تفتحه")
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        Store.setAlive(this, true)
        handler.post(tick)
    }

    private fun pending(): PendingIntent {
        val i = Intent(this, BlockerService::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getForegroundService(this, 7, i, flags)
    }

    private fun arm(delayMs: Long) {
        try {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, pending())
            armed = true
        } catch (ex: Exception) {}
    }

    private fun disarm() {
        try {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending())
        } catch (ex: Exception) {}
        armed = false
    }

    @Suppress("DEPRECATION")
    private fun check() {
        if (!Store.active(this)) {
            lastCheck = 0L
            return
        }
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val from = if (lastCheck == 0L) now - 3000 else lastCheck
        lastCheck = now
        val events = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        var pkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) pkg = e.packageName
        }
        if (pkg == null || pkg == packageName) return
        val blocked = if (Store.hard(this)) Store.locked(this) + Store.HARD_BLOCK else Store.locked(this)
        if (pkg !in blocked) return
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        startActivity(Intent(this, BlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onTaskRemoved(rootIntent: Intent?) {
        arm(1000L)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        Store.setAlive(this, false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
