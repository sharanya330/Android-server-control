package com.ghostprint.basicinteraction

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject

// NOTE: We define the tag IDs here using a generic key to avoid system resource conflicts.
private object TagIds {
    const val DWELL_TIME = 0x7f0a0001
    const val KEY_DOWN_TIME = 0x7f0a0003
    const val LAST_KEY_UP_TIME = 0x7f0a0004
}

class MainActivity : AppCompatActivity() {

    // UI components
    private lateinit var buttonStartServer: Button
    private lateinit var buttonStopServer: Button
    private lateinit var buttonUpdateServer: Button
    private lateinit var textStatus: TextView
    private lateinit var inputKeyLog: EditText

    private var isServerRunning = false
    private val keystrokeDataList = mutableListOf<KeyDataPoint>()

    // Data structure for each captured keystroke
    data class KeyDataPoint(
        val keyChar: Char,
        val keyCode: Int,
        val dwellTimeMs: Long,
        val flightTimeMs: Long,
        val timestamp: Long = System.currentTimeMillis()
    )

    // Helper class to capture keystroke timings
    private inner class KeyLogger(private val context: Context) : View.OnTouchListener, TextWatcher {

        private var keyDownTime: Long = 0L
        private var lastKeyUpTime: Long = 0L

        // 1. OnTouchListener: Captures key down (Dwell Time start) and key up (Flight Time start)
        override fun onTouch(v: View?, event: MotionEvent?): Boolean {
            if (event != null) {
                val currentTime = System.currentTimeMillis()
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        keyDownTime = currentTime
                        v?.setTag(TagIds.KEY_DOWN_TIME, keyDownTime)
                        v?.setTag(TagIds.LAST_KEY_UP_TIME, lastKeyUpTime)
                    }
                    MotionEvent.ACTION_UP -> {
                        val keyUpTime = currentTime
                        val dwellTime = keyUpTime - keyDownTime
                        lastKeyUpTime = keyUpTime

                        v?.setTag(TagIds.DWELL_TIME, dwellTime)

                        keyDownTime = 0L
                    }
                }
            }
            return false // Allow normal touch event processing (typing)
        }

        // 2. TextWatcher: Captures the actual character and finalizes the data point
        override fun afterTextChanged(s: Editable?) {
            if (s.isNullOrEmpty() || s.length == 0) return

            // We only process if text was added (count > 0)
            if (s.length > 0) {
                val typedChar = s.last()
                val keyCode = typedChar.code

                // Retrieve timing data stored during the ACTION_UP/DOWN events
                val dwellTime = inputKeyLog.getTag(TagIds.DWELL_TIME) as? Long ?: 0L
                val recordedKeyDownTime = inputKeyLog.getTag(TagIds.KEY_DOWN_TIME) as? Long ?: 0L
                val recordedLastKeyUpTime = inputKeyLog.getTag(TagIds.LAST_KEY_UP_TIME) as? Long ?: 0L

                // Calculate Flight Time: Gap between previous key release and current key press
                val flightTime = if (recordedLastKeyUpTime > 0 && recordedKeyDownTime > recordedLastKeyUpTime) {
                    recordedKeyDownTime - recordedLastKeyUpTime
                } else {
                    0L
                }

                if (dwellTime > 0) {
                    val dataPoint = KeyDataPoint(
                        keyChar = typedChar,
                        keyCode = keyCode,
                        dwellTimeMs = dwellTime,
                        flightTimeMs = flightTime
                    )
                    keystrokeDataList.add(dataPoint)
                    Log.i("KeyLogger", "Data Captured: Char='$typedChar', Dwell=${dwellTime}ms, Flight=${flightTime}ms")

                    inputKeyLog.setTag(TagIds.DWELL_TIME, 0L)
                }
            }
        }

        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
    }

    // Permissions boilerplate setup
    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) startServerService() else startServerService()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Use the system-generated R.layout (which should be correct after previous fixes)
        setContentView(R.layout.activity_main)

        // Initialize UI components using clean FindViewById calls
        // THIS IS THE CRITICAL CHANGE: Using unqualified R.id
        buttonStartServer = findViewById(R.id.buttonStartServer)
        buttonStopServer = findViewById(R.id.buttonStopServer)
        buttonUpdateServer = findViewById(R.id.buttonUpdateServer)
        textStatus = findViewById(R.id.textStatus)
        inputKeyLog = findViewById(R.id.inputKeyLog)

        // Attach the custom listeners to the EditText field
        inputKeyLog.setOnTouchListener(KeyLogger(this))
        inputKeyLog.addTextChangedListener(KeyLogger(this))

        // Initialize server running state
        updateStatus(false)

        buttonStartServer.setOnClickListener { requestNotificationPermission() }
        buttonStopServer.setOnClickListener { stopServerService() }
        buttonUpdateServer.setOnClickListener {
            logKeystrokeData()
        }
    }

    private fun logKeystrokeData() {
        if (keystrokeDataList.isEmpty()) {
            Toast.makeText(this, "No keystroke data to log.", Toast.LENGTH_SHORT).show()
            return
        }

        // Format data into a JSON Array for server transmission/logging
        val jsonArray = JSONArray()
        for (dataPoint in keystrokeDataList) {
            val jsonObject = JSONObject()
            jsonObject.put("char_value", dataPoint.keyChar.toString())
            jsonObject.put("ascii_code", dataPoint.keyCode)
            jsonObject.put("dwell_time_ms", dataPoint.dwellTimeMs)
            jsonObject.put("flight_time_ms", dataPoint.flightTimeMs)
            jsonObject.put("timestamp_ms", dataPoint.timestamp)
            jsonObject.put("entered_text", inputKeyLog.text.toString()) // Include final text
            jsonArray.put(jsonObject)
        }

        // Log the final JSON structure (equivalent of sending to server)
        Log.d("KeyStrokeData", "--- LOGGING KEENSTROKE DATA ---")
        Log.d("KeyStrokeData", jsonArray.toString(2)) // Use indent 2 for readable output in Logcat

        Toast.makeText(this, "Keystroke data (${keystrokeDataList.size} keys) logged. Check Logcat.", Toast.LENGTH_LONG).show()

        // Clear data and text box after logging
        keystrokeDataList.clear()
        inputKeyLog.setText("")
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED -> startServerService()
                else -> requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
        buttonUpdateServer.isEnabled = true // Always enabled to log data
    }
}