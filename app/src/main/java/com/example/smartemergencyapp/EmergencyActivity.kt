package com.example.smartemergencyapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import java.util.Locale
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

class EmergencyActivity : AppCompatActivity() {

    private lateinit var txtAddress: TextView
    private lateinit var txtPoliceStations: TextView

    private var latitude = 0.0
    private var longitude = 0.0
    private fun getDistanceAndDirection(
        destinationLatitude: Double,
        destinationLongitude: Double
    ): String {

        val currentLocation = Location("current")
        currentLocation.latitude = latitude
        currentLocation.longitude = longitude

        val destinationLocation = Location("destination")
        destinationLocation.latitude = destinationLatitude
        destinationLocation.longitude = destinationLongitude

        val distanceMeters =
            currentLocation.distanceTo(destinationLocation)

        val bearing =
            currentLocation.bearingTo(destinationLocation)

        val direction = when {
            bearing >= -22.5 && bearing < 22.5 -> "North (N)"
            bearing >= 22.5 && bearing < 67.5 -> "North-East (NE)"
            bearing >= 67.5 && bearing < 112.5 -> "East (E)"
            bearing >= 112.5 && bearing < 157.5 -> "South-East (SE)"
            bearing >= 157.5 || bearing < -157.5 -> "South (S)"
            bearing >= -157.5 && bearing < -112.5 -> "South-West (SW)"
            bearing >= -112.5 && bearing < -67.5 -> "West (W)"
            else -> "North-West (NW)"
        }

        val distanceKm = distanceMeters / 1000.0

        return String.format(
            Locale.getDefault(),
            "%.1f km\nDirection: %s",
            distanceKm,
            direction
        )
    }
    private fun findNearestPoliceStation() {

        if (latitude == 0.0 || longitude == 0.0) {
            txtPoliceStations.text =
                "🚓 Police station location unavailable"
            return
        }

        txtPoliceStations.text =
            "🚓 Finding nearest police station..."

        try {

            val boxSize = 0.30

            val west = longitude - boxSize
            val east = longitude + boxSize
            val south = latitude - boxSize
            val north = latitude + boxSize

            val url =
                "https://nominatim.openstreetmap.org/search" +
                        "?q=%5Bpolice%5D" +
                        "&format=jsonv2" +
                        "&limit=50" +
                        "&viewbox=$west,$north,$east,$south" +
                        "&bounded=1"

            val request = Request.Builder()
                .url(url)
                .addHeader(
                    "User-Agent",
                    "SmartEmergencyApp/1.0"
                )
                .build()

            OkHttpClient().newCall(request).enqueue(
                object : Callback {

                    override fun onFailure(
                        call: Call,
                        e: IOException
                    ) {
                        runOnUiThread {
                            txtPoliceStations.text =
                                "🚓 Police search failed"
                        }
                    }

                    override fun onResponse(
                        call: Call,
                        response: Response
                    ) {

                        response.use {

                            if (!response.isSuccessful) {
                                runOnUiThread {
                                    txtPoliceStations.text =
                                        "🚓 Police search failed\nServer: ${response.code}"
                                }
                                return
                            }

                            val responseBody =
                                response.body?.string()

                            if (responseBody.isNullOrEmpty()) {
                                runOnUiThread {
                                    txtPoliceStations.text =
                                        "🚓 No nearby police station found"
                                }
                                return
                            }

                            try {

                                val results =
                                    org.json.JSONArray(responseBody)

                                if (results.length() == 0) {
                                    runOnUiThread {
                                        txtPoliceStations.text =
                                            "🚓 No nearby police station found"
                                    }
                                    return
                                }

                                var nearestName =
                                    "Nearest Police Station"

                                var nearestLatitude = 0.0
                                var nearestLongitude = 0.0

                                var nearestDistance =
                                    Float.MAX_VALUE

                                for (i in 0 until results.length()) {

                                    val place =
                                        results.getJSONObject(i)

                                    val placeLatitude =
                                        place.getDouble("lat")

                                    val placeLongitude =
                                        place.getDouble("lon")

                                    val currentLocation =
                                        Location("current")

                                    currentLocation.latitude =
                                        latitude
                                    currentLocation.longitude =
                                        longitude

                                    val policeLocation =
                                        Location("police")

                                    policeLocation.latitude =
                                        placeLatitude
                                    policeLocation.longitude =
                                        placeLongitude

                                    val distance =
                                        currentLocation.distanceTo(
                                            policeLocation
                                        )

                                    if (distance < nearestDistance) {

                                        nearestDistance =
                                            distance

                                        nearestLatitude =
                                            placeLatitude

                                        nearestLongitude =
                                            placeLongitude

                                        nearestName =
                                            place.optString(
                                                "display_name",
                                                "Nearest Police Station"
                                            )
                                                .split(",")
                                                .take(2)
                                                .reversed()
                                                .joinToString(" ")
                                    }
                                }

                                val distanceDirection =
                                    getDistanceAndDirection(
                                        nearestLatitude,
                                        nearestLongitude
                                    )

                                runOnUiThread {

                                    txtPoliceStations.text =
                                        "🚓 $nearestName\n$distanceDirection"
                                }

                            } catch (e: Exception) {

                                runOnUiThread {

                                    txtPoliceStations.text =
                                        "🚓 Unable to read police station data"
                                }
                            }
                        }
                    }
                }
            )

        } catch (e: Exception) {

            txtPoliceStations.text =
                "🚓 Police search failed"
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_emergency)


        // Show activity over lock screen
        if (android.os.Build.VERSION.SDK_INT >=
            android.os.Build.VERSION_CODES.O_MR1
        ) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        txtAddress = findViewById(R.id.txtAddress)
        txtPoliceStations = findViewById(R.id.txtPoliceStations)

        latitude = intent.getDoubleExtra("LATITUDE", 0.0)
        longitude = intent.getDoubleExtra("LONGITUDE", 0.0)

        showCurrentAddress()
        findNearestPoliceStation()

        // ==========================================
        // NEAREST POLICE STATION
        // ==========================================

        findViewById<Button>(R.id.btnPolice).setOnClickListener {

            if (latitude != 0.0 && longitude != 0.0) {

                val uri = Uri.parse(
                    "geo:$latitude,$longitude?q=police+station"
                )

                val mapIntent = Intent(
                    Intent.ACTION_VIEW,
                    uri
                )

                mapIntent.setPackage("com.google.android.apps.maps")

                try {
                    startActivity(mapIntent)
                } catch (e: Exception) {

                    val browserIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                            "https://www.google.com/maps/search/?api=1&query=police+station"
                        )
                    )

                    startActivity(browserIntent)
                }

            } else {

                Toast.makeText(
                    this,
                    "Location unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // ==========================================
        // NEAREST HOSPITAL
        // ==========================================

        findViewById<Button>(R.id.btnHospital).setOnClickListener {

            if (latitude != 0.0 && longitude != 0.0) {

                val uri = Uri.parse(
                    "geo:$latitude,$longitude?q=hospital"
                )

                val mapIntent = Intent(
                    Intent.ACTION_VIEW,
                    uri
                )

                mapIntent.setPackage("com.google.android.apps.maps")

                try {
                    startActivity(mapIntent)
                } catch (e: Exception) {

                    val browserIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse(
                            "https://www.google.com/maps/search/?api=1&query=hospital"
                        )
                    )

                    startActivity(browserIntent)
                }

            } else {

                Toast.makeText(
                    this,
                    "Location unavailable",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // ==========================================
        // CALL POLICE 112
        // ==========================================

        findViewById<Button>(R.id.btnCallPolice).setOnClickListener {

            val callIntent = Intent(Intent.ACTION_CALL)

            callIntent.data = Uri.parse("tel:112")

            if (
                ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
            ) {

                startActivity(callIntent)

            } else {

                Toast.makeText(
                    this,
                    "Call permission not granted",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // ==========================================
        // I'M SAFE
        // ==========================================

        findViewById<Button>(R.id.btnSafe).setOnClickListener {

            showPinDialog()
        }
    }

    // ==============================================
    // SHOW CURRENT ADDRESS
    // ==============================================

    private fun showCurrentAddress() {

        if (latitude == 0.0 || longitude == 0.0) {

            txtAddress.text = "Current address unavailable"

            return
        }

        try {

            val geocoder = Geocoder(
                this,
                Locale.getDefault()
            )

            if (android.os.Build.VERSION.SDK_INT >=
                android.os.Build.VERSION_CODES.TIRAMISU
            ) {

                geocoder.getFromLocation(
                    latitude,
                    longitude,
                    1
                ) { addresses ->

                    runOnUiThread {

                        if (addresses.isNotEmpty()) {

                            txtAddress.text =
                                addresses[0].getAddressLine(0)

                        } else {

                            txtAddress.text =
                                "Address unavailable"
                        }
                    }
                }

            } else {

                @Suppress("DEPRECATION")
                val addresses =
                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        1
                    )

                if (!addresses.isNullOrEmpty()) {

                    txtAddress.text =
                        addresses[0].getAddressLine(0)

                } else {

                    txtAddress.text =
                        "Address unavailable"
                }
            }

        } catch (e: Exception) {

            txtAddress.text =
                "Address unavailable"
        }
    }

    // ==============================================
    // PIN DIALOG
    // ==============================================

    private fun showPinDialog() {

        val pinInput =
            android.widget.EditText(this)

        pinInput.hint = "Enter Emergency PIN"

        pinInput.inputType =
            android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Stop Emergency")
            .setMessage(
                "Enter PIN to confirm that you are safe."
            )
            .setView(pinInput)
            .setCancelable(false)

            .setPositiveButton("OK") { _, _ ->

                val enteredPin =
                    pinInput.text.toString()

                if (enteredPin == "1234") {

                    resolveEmergency()

                } else {

                    Toast.makeText(
                        this,
                        "Incorrect PIN! Emergency continues.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            .setNegativeButton("Cancel", null)
            .show()
    }

    // ==============================================
    // RESOLVE EMERGENCY
    // ==============================================

    private fun resolveEmergency() {

        // ---------------------------------------------
        // SEND STOP COMMAND TO MAIN ACTIVITY
        // ---------------------------------------------

        val stopIntent =
            Intent("com.example.smartemergencyapp.STOP_EMERGENCY")

        stopIntent.setPackage(packageName)

        sendBroadcast(stopIntent)

        // ---------------------------------------------
        // SEND SAFE SMS
        // ---------------------------------------------

        val sharedPref =
            getSharedPreferences(
                "emergency",
                MODE_PRIVATE
            )

        val numbers = arrayOf(
            sharedPref.getString("contact1", "") ?: "",
            sharedPref.getString("contact2", "") ?: "",
            sharedPref.getString("contact3", "") ?: ""
        ).filter {
            it.isNotEmpty()
        }

        val safeMessage =
            "I am safe now. Emergency resolved."

        if (
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED
        ) {

            try {

                val smsManager =
                    android.telephony.SmsManager.getDefault()

                for (number in numbers) {

                    smsManager.sendTextMessage(
                        number,
                        null,
                        safeMessage,
                        null,
                        null
                    )
                }

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        Toast.makeText(
            this,
            "Emergency resolved successfully",
            Toast.LENGTH_LONG
        ).show()

        finish()
    }
    @Suppress("MissingSuperCall")
    override fun onBackPressed() {

        // Prevent accidentally leaving emergency mode
        Toast.makeText(
            this,
            "Please use I'M SAFE and enter the PIN to stop emergency.",
            Toast.LENGTH_LONG
        ).show()
    }
}