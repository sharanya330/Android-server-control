package com.ghostprint.basicinteraction
import kotlinx.coroutines.cancel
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
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ServerService : Service() {

    private val JOB_ID = 1001
    private val CHANNEL_ID = "ServerControlChannel"
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // Constants used by MainActivity to communicate with this Service
    companion object {
        const val ACTION_START_FOREGROUND_SERVICE = "ACTION_START_FOREGROUND_SERVICE"
        const val ACTION_STOP_FOREGROUND_SERVICE = "ACTION_STOP_FOREGROUND_SERVICE"
        const val ACTION_UPDATE_DATA = "ACTION_UPDATE_DATA"
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null // This service doesn't support binding
    }

    // Called when the service is started by an Intent (from MainActivity)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_FOREGROUND_SERVICE -> startForegroundServer()
            ACTION_STOP_FOREGROUND_SERVICE -> stopForegroundServer()
            ACTION_UPDATE_DATA -> handleDataUpdate()
        }
        // START_STICKY means the OS will try to recreate the service if it's killed
        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Server Status"
            val descriptionText = "Displays the current running status of the server."
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): NotificationCompat.Builder {
        createNotificationChannel()

        // Intent to launch MainActivity when the user taps the notification
        val notificationIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent: PendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Server Control App")
            .setContentText("Server is currently running...")
            // Use a standard system icon as a reliable fallback
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent) // Set the intent to launch the activity
            .setOngoing(true) // Makes the notification non-dismissible
    }

    private fun startForegroundServer() {
        // Start the service in the foreground immediately
        val notification = createNotification().build()
        startForeground(JOB_ID, notification)

        // ----------------------------------------------------
        // MOCK SERVER LOGIC START
        // Replace this with actual server polling or monitoring logic
        scope.launch {
            // This loop would typically run indefinitely, performing background tasks
            // For now, we'll just show a toast indicating it started.
            with(Handler(Looper.getMainLooper())) {
                post { Toast.makeText(applicationContext, "Server is active in the background.", Toast.LENGTH_LONG).show() }
            }
        }
        // MOCK SERVER LOGIC END
        // ----------------------------------------------------
    }

    private fun stopForegroundServer() {
        // Stop the service gracefully
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleDataUpdate() {
        // ----------------------------------------------------
        // MOCK DATA UPDATE LOGIC START
        scope.launch {
            try {
                // Simulate network latency for sending data to your database
                delay(2500)
                // Success: Notify the user on the main thread
                with(Handler(Looper.getMainLooper())) {
                    post { Toast.makeText(applicationContext, "Data update successful! (MOCK)", Toast.LENGTH_SHORT).show() }
                }
            } catch (e: Exception) {
                // Handle network/database error
                with(Handler(Looper.getMainLooper())) {
                    post { Toast.makeText(applicationContext, "Data update FAILED.", Toast.LENGTH_SHORT).show() }
                }
            }
        }
        // MOCK DATA UPDATE LOGIC END
        // ----------------------------------------------------
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.coroutineContext.cancel()
    }
}
