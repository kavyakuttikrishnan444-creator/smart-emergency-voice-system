package com.example.smartemergencyapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.telephony.SmsManager
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import android.media.MediaRecorder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale


class MainActivity : AppCompatActivity() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var siren: Ringtone
    private lateinit var txtContacts: TextView

    private var emergencyActive = false
    private var monitoringActive = false

    private var emergencyNumbers = arrayOf<String>()

    private lateinit var speechRecognizer: SpeechRecognizer


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)
        speechRecognizer =
            SpeechRecognizer.createSpeechRecognizer(this)
        ContextCompat.registerReceiver(
            this,
            stopReceiver,
            android.content.IntentFilter(
                "com.example.smartemergencyapp.STOP_EMERGENCY"
            ),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )


        txtContacts = findViewById(R.id.txtContacts)

        fusedLocationClient =
            LocationServices.getFusedLocationProviderClient(this)


        // ==============================
        // SIREN
        // ==============================

        val audioManager =
            getSystemService(AUDIO_SERVICE) as AudioManager

        audioManager.setStreamVolume(
            AudioManager.STREAM_ALARM,
            audioManager.getStreamMaxVolume(
                AudioManager.STREAM_ALARM
            ),
            0
        )

        val alarmUri =
            RingtoneManager.getDefaultUri(
                RingtoneManager.TYPE_ALARM
            )

        siren =
            RingtoneManager.getRingtone(
                applicationContext,
                alarmUri
            )

        // ==============================
        // PERMISSIONS
        // ==============================

        requestPermissions()

        // ==============================
        // CONTACTS
        // ==============================

        loadEmergencyContact()

        // ==============================
        // FOREGROUND SERVICE
        // ==============================

        try {
            ContextCompat.startForegroundService(
                this,
                Intent(this, ForegroundService::class.java)
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // ==============================
        // EMERGENCY BUTTON
        // ==============================

        findViewById<Button>(R.id.btnEmergency)
            .setOnClickListener {

                if (emergencyNumbers.isEmpty()) {

                    Toast.makeText(
                        this,
                        "Please save an emergency contact first",
                        Toast.LENGTH_LONG
                    ).show()

                    return@setOnClickListener
                }

                Toast.makeText(
                    this,
                    "Say HELP",
                    Toast.LENGTH_SHORT
                ).show()

                monitoringActive = true
                startListening()
            }

        // ==============================
        // ADD CONTACT
        // ==============================

        findViewById<Button>(R.id.btnAddContact)
            .setOnClickListener {

                startActivity(
                    Intent(
                        this,
                        AddContactActivity::class.java
                    )
                )
            }
    }


    // =========================================
    // RESUME
    // =========================================

    override fun onResume() {
        super.onResume()
        loadEmergencyContact()
    }


    // =========================================
    // PERMISSIONS
    // =========================================

    private fun requestPermissions() {

        val permissions = arrayOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.SEND_SMS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ACCESS_FINE_LOCATION
        )

        ActivityCompat.requestPermissions(
            this,
            permissions,
            101
        )
    }

    // =========================================
// VOICE LISTENING
// =========================================

    private fun startListening() {

        if (!monitoringActive || emergencyActive) {
            return
        }

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {

            Toast.makeText(
                this,
                "Speech recognition is not available",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        val speechIntent =
            Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            )

        speechIntent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )

        speechIntent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            "en-US"
        )

        speechIntent.putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            false
        )

        speechRecognizer.setRecognitionListener(
            object : RecognitionListener {

                override fun onResults(results: Bundle?) {

                    val matches =
                        results?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                    val helpDetected =
                        matches?.any {
                            it.lowercase(Locale.getDefault())
                                .contains("help")
                        } == true

                    if (helpDetected && !emergencyActive) {

                        monitoringActive = false

                        Toast.makeText(
                            this@MainActivity,
                            "Heard: help",
                            Toast.LENGTH_SHORT
                        ).show()

                        try {
                            speechRecognizer.stopListening()
                            speechRecognizer.cancel()
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }

                        triggerEmergency()

                        return
                    }

                    if (
                        monitoringActive &&
                        !emergencyActive
                    ) {
                        startListening()
                    }
                }

                override fun onError(error: Int) {

                    if (
                        monitoringActive &&
                        !emergencyActive
                    ) {

                        android.os.Handler(mainLooper)
                            .postDelayed({

                                if (
                                    monitoringActive &&
                                    !emergencyActive
                                ) {
                                    startListening()
                                }

                            }, 500)
                    }
                }

                override fun onReadyForSpeech(
                    params: Bundle?
                ) {
                }

                override fun onBeginningOfSpeech() {
                }

                override fun onRmsChanged(
                    rmsdB: Float
                ) {
                }

                override fun onBufferReceived(
                    buffer: ByteArray?
                ) {
                }

                override fun onEndOfSpeech() {
                }

                override fun onPartialResults(
                    partialResults: Bundle?
                ) {
                }

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {
                }
            }
        )

        try {
            speechRecognizer.startListening(speechIntent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }


    // =========================================
    // TRIGGER EMERGENCY
    // =========================================

    private fun triggerEmergency() {

        if (emergencyActive) {
            return
        }

        if (emergencyNumbers.isEmpty()) {

            Toast.makeText(
                this,
                "Please save an emergency contact first",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        emergencyActive = true

        // =====================================
        // SHOW OVER LOCK SCREEN
        // =====================================

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
        )

        // =====================================
        // START SIREN IMMEDIATELY
        // =====================================

        try {

            if (!siren.isPlaying) {
                siren.play()
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }

        // =====================================
        // CHECK LOCATION PERMISSION
        // =====================================

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            Toast.makeText(
                this,
                "Location permission not granted",
                Toast.LENGTH_LONG
            ).show()

            callEmergencyContact()
            openEmergencyScreen(null)

            return
        }

        // =====================================
        // GET LOCATION
        // =====================================

        fusedLocationClient.lastLocation
            .addOnSuccessListener { location ->

                if (location != null) {

                    sendEmergencySMS(location)

                    openEmergencyScreen(location)

                    android.os.Handler(mainLooper).postDelayed({

                        callEmergencyContact()

                    }, 1000)

                } else {

                    Toast.makeText(
                        this,
                        "Location unavailable",
                        Toast.LENGTH_SHORT
                    ).show()

                    callEmergencyContact()
                    openEmergencyScreen(null)
                }
            }
            .addOnFailureListener {

                callEmergencyContact()
                openEmergencyScreen(null)
            }
    }

    // =========================================
    // SEND EMERGENCY SMS
    // =========================================

    private fun sendEmergencySMS(
        location: Location
    ) {

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            Toast.makeText(
                this,
                "SMS permission not granted",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        val message =
            "HELP! I am in danger.\n" +
                    "My current location:\n" +
                    "https://maps.google.com/?q=" +
                    "${location.latitude},${location.longitude}"

        try {

            val smsManager =
                SmsManager.getDefault()

            for (number in emergencyNumbers) {

                smsManager.sendTextMessage(
                    number,
                    null,
                    message,
                    null,
                    null
                )
            }

            Toast.makeText(
                this,
                "Emergency SMS sent",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "SMS failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =========================================
    // CALL FIRST EMERGENCY CONTACT
    // =========================================

    private fun callEmergencyContact() {

        if (emergencyNumbers.isEmpty()) {
            return
        }

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.CALL_PHONE
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            Toast.makeText(
                this,
                "Call permission not granted",
                Toast.LENGTH_LONG
            ).show()

            return
        }

        try {

            val callIntent =
                Intent(
                    Intent.ACTION_CALL,
                    Uri.parse(
                        "tel:${emergencyNumbers[0]}"
                    )
                )

            startActivity(callIntent)

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Call failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =========================================
    // OPEN EMERGENCY SCREEN
    // =========================================

    private fun openEmergencyScreen(
        location: Location?
    ) {

        val intent =
            Intent(
                this,
                EmergencyActivity::class.java
            )

        if (emergencyNumbers.isNotEmpty()) {

            intent.putExtra(
                "FIRST_CONTACT",
                emergencyNumbers[0]
            )
        }

        if (location != null) {

            intent.putExtra(
                "LATITUDE",
                location.latitude
            )

            intent.putExtra(
                "LONGITUDE",
                location.longitude
            )
        }

        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        )

        startActivity(intent)
    }

    // =========================================
    // STOP EMERGENCY
    // =========================================

    private fun stopEmergency() {
        emergencyActive = false

        try {
            if (siren.isPlaying) {
                siren.stop()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        getSharedPreferences(
            "emergency",
            MODE_PRIVATE
        )
            .edit()
            .putBoolean("emergency_active", false)
            .apply()

        window.clearFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
    }

    // =========================================
    // LOAD CONTACTS
    // =========================================

    private fun loadEmergencyContact() {

        val sharedPref =
            getSharedPreferences(
                "emergency",
                MODE_PRIVATE
            )

        val contact1 =
            sharedPref.getString(
                "contact1",
                ""
            ) ?: ""

        val contact2 =
            sharedPref.getString(
                "contact2",
                ""
            ) ?: ""

        val contact3 =
            sharedPref.getString(
                "contact3",
                ""
            ) ?: ""

        emergencyNumbers =
            arrayOf(
                contact1,
                contact2,
                contact3
            )
                .filter {
                    it.isNotEmpty()
                }
                .toTypedArray()

        if (emergencyNumbers.isEmpty()) {

            txtContacts.text =
                "No Contact Saved"

        } else {

            txtContacts.text =
                emergencyNumbers.joinToString("\n")
        }
    }

    // =========================================
    // RECEIVE STOP COMMAND
    // =========================================

    private val stopReceiver =
        object : android.content.BroadcastReceiver() {

            override fun onReceive(
                context: android.content.Context?,
                intent: android.content.Intent?
            ) {

                if (
                    intent?.action ==
                    "com.example.smartemergencyapp.STOP_EMERGENCY"
                ) {

                    emergencyActive = false

                    // STOP SIREN
                    try {
                        if (siren.isPlaying) {
                            siren.stop()
                        }

                        siren.stop()

                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

    // =========================================
    // DESTROY
    // =========================================

    override fun onDestroy() {

        try {
            unregisterReceiver(stopReceiver)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        try {
            siren.stop()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        super.onDestroy()
    }
}