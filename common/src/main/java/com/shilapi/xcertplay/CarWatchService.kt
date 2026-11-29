package com.shilapi.xcertplay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.shilapi.xcertplay.host.R

/**
 * Car tablet: keeps DiPlay's process, and with it CarParking's car power watch, alive after the car goes
 * off. Android delivers power-connected only to running apps, so without this the next drive needed a tap.
 */
class CarWatchService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Waiting for the car", NotificationManager.IMPORTANCE_MIN))
            Notification.Builder(this, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setPriority(Notification.PRIORITY_MIN)
        }
        val notification = builder.setSmallIcon(R.drawable.ic_diplay_notification)
            .setContentTitle("DiPlay").setContentText("Opens CarPlay when the car starts").setOngoing(true).build()
        val started = runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            else startForeground(ID, notification)
        }
        if (started.isFailure) {
            Log.w(TAG, "car watch could not run in the foreground", started.exceptionOrNull())
            stopSelf()
            return START_NOT_STICKY
        }
        CarParking.watchPower(applicationContext)
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "diplay_car_watch"
        private const val ID = 2
        private const val TAG = "DiPlayCarWatch"

        fun start(context: Context) {
            if (!DiPlayPreferences.connectOnPhoneBluetooth(context)) return
            runCatching { ContextCompat.startForegroundService(context, Intent(context, CarWatchService::class.java)) }
                .onFailure { Log.w(TAG, "car watch did not start", it) }
        }
    }
}
