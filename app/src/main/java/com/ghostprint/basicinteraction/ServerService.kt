package com.ghostprint.basicinteraction

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ServerService : Service() {

    private val JOB_ID = 1001
    private val CHANNEL_ID = "ServerControlChannel"
    private lateinit var notificationManager: NotificationManager
    private lateinit var baseNotificationBuilder: NotificationCompat.Builder
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Constants used by MainActivity to communicate with this Service
    companion object {
        const val ACTION_START_FOREGROUND_SERVICE = "ACTION_START_FOREGROUND_SERVICE"
        const val ACTION_STOP_FOREGROUND_SERVICE = "ACTION_STOP_FOREGROUND_SERVICE"
        const val ACTION_UPDATE_DATA = "ACTION_UPDATE_DATA"
    }

    override fun onCreate() {
        super.onCreate()
        // Initialize the notification channel and builder immediately when the service is created
        createNotificationChannel()
        baseNotificationBuilder = createNotificationBuilder()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    // Called when the service is started by an Intent (from MainActivity)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_FOREGROUND_SERVICE -> startForegroundServer()
            ACTION_STOP_FOREGROUND_SERVICE -> stopForegroundServer()
            ACTION_UPDATE_DATA -> handleDataUpdate()
        }
        return START_STICKY
    }

    private fun createNotificationChannel() {
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Server Status"
            val descriptionText = "Displays the current running status of the server."
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotificationBuilder(): NotificationCompat.Builder {
        // Intent to launch MainActivity when the user taps the notification
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Keystroke Biometric Logger")
            .setContentText("Server is active and monitoring...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
    }

    private fun startForegroundServer() {
        Log.d("ServerService", "Starting Foreground Server.")

        // Use the pre-built notification builder for instantaneous start
        val notification = baseNotificationBuilder.build()
        startForeground(JOB_ID, notification)

        // MOCK SERVER LOGIC START
        scope.launch {
            with(Handler(Looper.getMainLooper())) {
                post { Toast.makeText(applicationContext, "Server is active in the background.", Toast.LENGTH_LONG).show() }
            }
        }
        // MOCK SERVER LOGIC END
    }

    private fun stopForegroundServer() {
        Log.d("ServerService", "Stopping Foreground Server.")
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleDataUpdate() {
        Log.d("ServerService", "Received data update command.")
        scope.launch {
            try {
                delay(1500)

                Log.i("ServerService", "Data Update: Keystroke data processed and logged.")
                with(Handler(Looper.getMainLooper())) {
                    post { Toast.makeText(applicationContext, "Data Update: SUCCESS", Toast.LENGTH_SHORT).show() }
                }
            } catch (e: Exception) {
                Log.e("ServerService", "Data update FAILED: ${e.message}")
                with(Handler(Looper.getMainLooper())) {
                    post { Toast.makeText(applicationContext, "Data Update: FAILED", Toast.LENGTH_SHORT).show() }
                }
            }
        }
    }

    override fun onDestroy() {
        Log.d("ServerService", "Service destroyed.")
        super.onDestroy()
        scope.coroutineContext.cancel()
    }
}