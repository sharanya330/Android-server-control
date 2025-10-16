package com.ghostprint.basicinteraction

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    // Declare UI elements for FindViewById
    private lateinit var buttonStartServer: Button
    private lateinit var buttonStopServer: Button
    private lateinit var buttonUpdateServer: Button
    private lateinit var textStatus: TextView

    private var isServerRunning = false

    // Register the permissions callback, which handles the user's response to the
    // system permissions dialog.
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                // Permission is granted. Continue with the service.
                startServerService()
            } else {
                // Permission denied. Notify the user.
                Toast.makeText(this, "Notification permission denied. Cannot show service status.", Toast.LENGTH_LONG).show()
                // We still proceed to try and start the service, but it might be less visible.
                startServerService()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // 1. Initialize UI elements using FindViewById
        buttonStartServer = findViewById(R.id.buttonStartServer)
        buttonStopServer = findViewById(R.id.buttonStopServer)
        buttonUpdateServer = findViewById(R.id.buttonUpdateServer)
        textStatus = findViewById(R.id.textStatus)

        // Initialize server running state (assuming it's off when the app starts)
        updateStatus(false)

        // 2. Set up Click Listeners
        buttonStartServer.setOnClickListener {
            // Check for Notification Permission before starting service (Android 13+)
            requestNotificationPermission()
        }

        buttonStopServer.setOnClickListener {
            stopServerService()
        }

        buttonUpdateServer.setOnClickListener {
            // Dispatch the Update Server action
            val updateIntent = Intent(this, ServerService::class.java).apply {
                action = ServerService.ACTION_UPDATE_DATA
            }
            // Use startForegroundService() to ensure API compatibility for command delivery
            ContextCompat.startForegroundService(this, updateIntent)
            Toast.makeText(this, "Attempting to send data to server...", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED -> {
                    // Permission already granted
                    startServerService()
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    // Explain why permission is needed (in a real app, this would be a custom dialog)
                    Toast.makeText(this, "The app needs notification access to show the server status while running in the background.", Toast.LENGTH_LONG).show()
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> {
                    // Request the permission
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            // Android 12 and below don't require this runtime permission
            startServerService()
        }
    }

    private fun startServerService() {
        if (!isServerRunning) {
            val startIntent = Intent(this, ServerService::class.java).apply {
                action = ServerService.ACTION_START_FOREGROUND_SERVICE
            }
            // Use startForegroundService() to launch a service that runs in the background
            ContextCompat.startForegroundService(this, startIntent)
            Toast.makeText(this, "Starting Server...", Toast.LENGTH_SHORT).show()
            updateStatus(true)
        } else {
            Toast.makeText(this, "Server is already running.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopServerService() {
        if (isServerRunning) {
            val stopIntent = Intent(this, ServerService::class.java).apply {
                action = ServerService.ACTION_STOP_FOREGROUND_SERVICE
            }
            // Use startService to dispatch the stop command
            startService(stopIntent)
            Toast.makeText(this, "Server stopped.", Toast.LENGTH_SHORT).show()
            updateStatus(false)
        } else {
            Toast.makeText(this, "Server is already stopped.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateStatus(running: Boolean) {
        isServerRunning = running
        textStatus.text = if (running) "Status: Running" else "Status: Stopped"
        buttonStartServer.isEnabled = !running
        buttonStopServer.isEnabled = running
        buttonUpdateServer.isEnabled = running // Can only update if running
    }
}
