package com.ghostprint.basicinteraction

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    // Using lateinit vars for FindViewById references
    private lateinit var buttonStartServer: Button
    private lateinit var buttonStopServer: Button
    private lateinit var buttonUpdateServer: Button
    private lateinit var textStatus: TextView

    private var isServerRunning = false

    // Register the permissions callback
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                Log.d("MainActivity", "Notification permission granted.")
                startServerService()
            } else {
                Toast.makeText(this, "Notification permission denied. Cannot show service status.", Toast.LENGTH_LONG).show()
                startServerService()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Initialize UI components using FindViewById
        buttonStartServer = findViewById(R.id.buttonStartServer)
        buttonStopServer = findViewById(R.id.buttonStopServer)
        buttonUpdateServer = findViewById(R.id.buttonUpdateServer)
        textStatus = findViewById(R.id.textStatus)

        // Initialize server running state
        updateStatus(false)

        buttonStartServer.setOnClickListener {
            // Only START action uses startForegroundService (as it starts the FGS)
            requestNotificationPermission()
        }

        buttonStopServer.setOnClickListener {
            // STOP action uses startService to send a command
            stopServerService()
        }

        buttonUpdateServer.setOnClickListener {
            // UPDATE action uses startService to send a command, as the service might not be running
            val updateIntent = Intent(this, ServerService::class.java).apply {
                action = ServerService.ACTION_UPDATE_DATA
            }
            // MODIFICATION: Use startService for general commands (like data logging)
            startService(updateIntent)

            // Notification: Show a Toast that the command was sent
            Toast.makeText(this, "Update command dispatched. Check Logcat for status.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED -> {
                    startServerService()
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    Toast.makeText(this, "The app needs notification access to show the server status while running in the background.", Toast.LENGTH_LONG).show()
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> {
                    requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            startServerService()
        }
    }

    private fun startServerService() {
        if (!isServerRunning) {
            val startIntent = Intent(this, ServerService::class.java).apply {
                action = ServerService.ACTION_START_FOREGROUND_SERVICE
            }
            // Use startForegroundService() ONLY for the initial start to guarantee the foreground state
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
            // MODIFICATION: Use startService to dispatch the stop command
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

        // Update button is always enabled
        buttonUpdateServer.isEnabled = true
    }
}