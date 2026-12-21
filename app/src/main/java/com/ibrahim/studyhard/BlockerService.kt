package com.ibrahim.studyhard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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

    private val tick = object : Runnable {
        override fun run() {
            try { check() } catch (ex: Exception) {}
            handler.postDelayed(this, 700)
        }
    }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("blocker", "Study Hard", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "blocker")
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("اجتهد")
            .setContentText("التطبيق شغال")
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
        Store.setAlive(this, true)
        handler.post(tick)
    }

    @Suppress("DEPRECATION")
    private fun check() {
        if (!Store.active(this)) { lastCheck = 0L; return }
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

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        Store.setAlive(this, false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
