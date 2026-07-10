/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 * 
 * This project and its source code are protected under the GNU GPL v3.0 License.
 * You may use, distribute, and modify this code under the terms of the GPL v3.0 license.
 * Commercial use or redistribution without proper attribution and compliance 
 * with the GPL v3.0 terms is strictly prohibited.
 */

package com.kaup.nineoneoneapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.PermissionChecker
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * MainActivity: The primary interface for the NineOneOneApp.
 * 
 * This class handles the 3-button emergency triage system, manages the CameraX video 
 * capture lifecycle (utilizing 16KB-aligned native libraries for Android 15+ compatibility),
 * integrates directional sensors (compass), and performs reverse-geocoding to identify 
 * localized emergency numbers.
 * 
 * Security features include Biometric authentication and a "Finger Lift" safety mechanism 
 * to prevent accidental triggers.
 */
class MainActivity : AppCompatActivity(), LocationListener, SensorEventListener {

    /** Types of emergency reports supported by the triage system */
    enum class EmergencyType { POLICE, EMS, FIRE, NONE }

    // CameraX Variables
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var cameraExecutor: ExecutorService

    // UI Components
    private lateinit var viewFinder: PreviewView
    private lateinit var btnPolice: Button
    private lateinit var btnEms: Button
    private lateinit var btnFire: Button
    private lateinit var buttonContainer: LinearLayout
    private lateinit var mainRoot: RelativeLayout
    private lateinit var fingerprintIcon: ImageView

    // Biometric State
    private var isAuthenticated = false
    private var isFingerLifted = false

    // Location & Emergency Number Variables
    private var latitude: Double? = null
    private var longitude: Double? = null
    private var locationManager: LocationManager? = null
    private var dynamicEmergencyNumber: String = BuildConfig.TEST_PHONE_NUMBER

    // Sensor Variables (Compass/Direction)
    private lateinit var sensorManager: SensorManager
    private var accelerometerReading = FloatArray(3)
    private var magnetometerReading = FloatArray(3)
    private var currentDegree: Float = 0f

    // Timer & State Management
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null
    private var activeType = EmergencyType.NONE

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        setContentView(R.layout.activity_main)

        viewFinder = findViewById(R.id.viewFinder)
        btnPolice = findViewById(R.id.btn_police)
        btnEms = findViewById(R.id.btn_ems)
        btnFire = findViewById(R.id.btn_fire)
        buttonContainer = findViewById(R.id.buttonContainer)
        mainRoot = findViewById(R.id.mainRoot)
        fingerprintIcon = findViewById(R.id.fingerprintIcon)

        sensorManager = getSystemService(SensorManager::class.java)

        // Initialize Camera or request permissions if missing
        if (allPermissionsGranted()) {
            startCamera()
            authenticateUser()
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS)
        }

        // Set up the Hold-to-Record interaction for all triage buttons
        setupHoldButton(btnPolice, EmergencyType.POLICE)
        setupHoldButton(btnEms, EmergencyType.EMS)
        setupHoldButton(btnFire, EmergencyType.FIRE)

        cameraExecutor = Executors.newSingleThreadExecutor()
        startLocationUpdates()
    }

    /**
     * Configures a button to start recording on press and stop recording on release.
     * Only functions if the user is authenticated and has lifted their finger once.
     * @param button The button to attach the listener to.
     * @param type The type of emergency to trigger (POLICE/EMS/FIRE).
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldButton(button: Button, type: EmergencyType) {
        button.setOnTouchListener { _, event ->
            if (!isAuthenticated || !isFingerLifted) return@setOnTouchListener false
            
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startEmergencyCapture(type)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    stopRecording()
                    true
                }
                else -> false
            }
        }
    }

    /**
     * Initiates the state for a new emergency capture.
     * Prevents multiple concurrent recordings.
     */
    private fun startEmergencyCapture(type: EmergencyType) {
        if (recording != null) return
        activeType = type
        captureVideo()
    }

    /**
     * Sets up and starts the CameraX VideoCapture session.
     * Saves the output to the application's private cache directory.
     * Implements a 10-second safety auto-stop.
     */
    private fun captureVideo() {
        val videoCapture = this.videoCapture ?: return
        
        setButtonsEnabled(false, activeType)

        val name = SimpleDateFormat(FILENAME_FORMAT, Locale.US).format(System.currentTimeMillis())
        val videoFile = File(cacheDir, "${activeType.name}_$name.mp4")
        val outputOptions = FileOutputOptions.Builder(videoFile).build()

        recording = videoCapture.output
            .prepareRecording(this, outputOptions)
            .apply {
                if (PermissionChecker.checkSelfPermission(this@MainActivity, Manifest.permission.RECORD_AUDIO) == PermissionChecker.PERMISSION_GRANTED) {
                    withAudioEnabled()
                }
            }
            .start(ContextCompat.getMainExecutor(this)) { recordEvent ->
                when(recordEvent) {
                    is VideoRecordEvent.Start -> {
                        Toast.makeText(this, "Recording ${activeType.name}...", Toast.LENGTH_SHORT).show()
                        // Schedule safety stop at 10 seconds
                        autoStopRunnable = Runnable { stopRecording() }
                        mainHandler.postDelayed(autoStopRunnable!!, 10000)
                    }
                    is VideoRecordEvent.Finalize -> {
                        if (!recordEvent.hasError()) {
                            shareVideo(videoFile, activeType)
                        } else {
                            Log.e(TAG, "Video error: ${recordEvent.error}")
                        }
                        activeType = EmergencyType.NONE
                        setButtonsEnabled(true, EmergencyType.NONE)
                    }
                }
            }
    }

    /**
     * Stops the active recording session and cancels any pending auto-stop timers.
     */
    private fun stopRecording() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        recording?.stop()
        recording = null
    }

    /**
     * Disables buttons during recording, except for the one currently being pressed.
     */
    private fun setButtonsEnabled(enabled: Boolean, active: EmergencyType) {
        btnPolice.isEnabled = enabled || active == EmergencyType.POLICE
        btnEms.isEnabled = enabled || active == EmergencyType.EMS
        btnFire.isEnabled = enabled || active == EmergencyType.FIRE
    }

    /**
     * Prepares and launches the sharing intent (MMS/Text-to-911).
     * Attaches the video evidence and appends location/heading data.
     * 
     * @param videoFile The file stored in private cache.
     * @param type The triage type used to generate specialized messaging.
     */
    private fun shareVideo(videoFile: File, type: EmergencyType) {
        val videoUri: Uri = FileProvider.getUriForFile(this, "com.kaup.nineoneoneapp.fileprovider", videoFile)

        val direction = getDirectionString(currentDegree)
        val heading = "$direction (${currentDegree.toInt()}°)"
        
        val latitudeText = latitude?.let { "Latitude: $it" } ?: "Latitude: Unavailable"
        val longitudeText = longitude?.let { "Longitude: $it" } ?: "Longitude: Unavailable"

        val reportMessage = when (type) {
            EmergencyType.POLICE -> """
                POLICE NEEDED: Crime in Progress
                Crime/Evidence video attached
                $latitudeText
                $longitudeText
                Facing: $heading
                NOT SAFE TO CALL FOR 10min - Leaving Area
            """.trimIndent()
            
            EmergencyType.EMS -> """
                EMS NEEDED: Medical Emergency
                Medical incident video attached
                $latitudeText
                $longitudeText
                Facing: $heading
                PLEASE CALL IMMEDIATELY
            """.trimIndent()
            
            EmergencyType.FIRE -> """
                FIRE DEPT NEEDED: Fire/Hazard
                Fire/Hazard assessment video attached
                $latitudeText
                $longitudeText
                Facing: $heading
                CALL IF ADDITIONAL INFO IS NEEDED
            """.trimIndent()
            
            else -> "Emergency Report Attached"
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, videoUri)
            putExtra(Intent.EXTRA_TEXT, reportMessage)
            putExtra("address", dynamicEmergencyNumber) 
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(shareIntent, "Send $type Report"))
        videoFile.deleteOnExit()
    }

    /**
     * Converts a numerical degree (0-360) into a human-readable cardinal direction.
     */
    private fun getDirectionString(degree: Float): String {
        return when (degree) {
            in 337.5..360.0, in 0.0..22.5 -> "North"
            in 22.5..67.5 -> "North East"
            in 67.5..112.5 -> "East"
            in 112.5..157.5 -> "South East"
            in 157.5..202.5 -> "South"
            in 202.5..247.5 -> "South West"
            in 247.5..292.5 -> "West"
            in 292.5..337.5 -> "North West"
            else -> "Unknown"
        }
    }

    /**
     * Initializes CameraX ProcessCameraProvider and binds the preview and video 
     * use cases to the Activity lifecycle.
     */
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider: ProcessCameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(viewFinder.surfaceProvider)
            }
            val recorder = Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, videoCapture)
            } catch(exc: Exception) {
                Log.e(TAG, "Camera binding failed", exc)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Starts listening for GPS and Network location updates.
     * Immediately checks for the last known location to avoid null states.
     */
    private fun startLocationUpdates() {
        try {
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            for (provider in providers) {
                if (locationManager?.isProviderEnabled(provider) == true) {
                    locationManager?.requestLocationUpdates(provider, 5000, 5f, this)
                    
                    val lastKnown = locationManager?.getLastKnownLocation(provider)
                    if (lastKnown != null && (latitude == null || lastKnown.accuracy < 100)) {
                        onLocationChanged(lastKnown)
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Location error", e)
        }
    }

    override fun onResume() {
        super.onResume()
        // Register sensor listeners for compass functionality
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.also {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager.unregisterListener(this)
    }

    /**
     * Calculates the phone's azimuth (heading) using Accelerometer and Magnetometer data.
     */
    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            System.arraycopy(event.values, 0, accelerometerReading, 0, accelerometerReading.size)
        } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            System.arraycopy(event.values, 0, magnetometerReading, 0, magnetometerReading.size)
        }

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        SensorManager.getRotationMatrix(rotationMatrix, null, accelerometerReading, magnetometerReading)
        SensorManager.getOrientation(rotationMatrix, orientationAngles)
        
        val azimuth = Math.toDegrees(orientationAngles[0].toDouble()).toFloat()
        currentDegree = (azimuth + 360) % 360
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onLocationChanged(location: Location) {
        latitude = location.latitude
        longitude = location.longitude
        
        // Use geocoding to determine if the emergency number needs adjustment
        updateEmergencyNumber(location)
    }

    /**
     * Uses reverse-geocoding to find the user's current country code 
     * and set the appropriate emergency number (e.g., 911 vs 112).
     */
    private fun updateEmergencyNumber(location: Location) {
        cameraExecutor.execute {
            try {
                val geocoder = Geocoder(this, Locale.getDefault())
                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                val countryCode = addresses?.firstOrNull()?.countryCode

                if (countryCode != null) {
                    val newNumber = getNumberForCountry(countryCode)
                    
                    // Only override if the BuildConfig number is "911" (standard)
                    // If a specific test number is set in local.properties, it takes precedence.
                    if (BuildConfig.TEST_PHONE_NUMBER == "911") {
                        dynamicEmergencyNumber = newNumber
                        Log.d(TAG, "Detected Country: $countryCode. Using Number: $dynamicEmergencyNumber")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Geocoder failed", e)
            }
        }
    }

    /**
     * Lookup table for international emergency standards.
     */
    private fun getNumberForCountry(code: String): String {
        return when (code.uppercase()) {
            "GB", "IE" -> "999"
            "AU" -> "000"
            "FR", "DE", "ES", "IT", "BE", "CH", "IN", "AT", "NL", "PT", "SE" -> "112"
            else -> "911" // North America default
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Initiates biometric authentication.
     * Upon success, waits for a finger lift before enabling emergency buttons.
     */
    private fun authenticateUser() {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                Toast.makeText(applicationContext, "Auth Error: $errString", Toast.LENGTH_SHORT).show()
            }

            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                isAuthenticated = true
                fingerprintIcon.visibility = View.GONE
                Toast.makeText(applicationContext, "Authenticated. Lift finger to unlock buttons.", Toast.LENGTH_LONG).show()
                
                // Set up the "Lift Finger" safety check to prevent accidental triggers
                mainRoot.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                        isFingerLifted = true
                        buttonContainer.visibility = View.VISIBLE
                        mainRoot.setOnTouchListener(null) // Remove safety listener
                        Toast.makeText(applicationContext, "Emergency Buttons Active", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                Toast.makeText(applicationContext, "Auth Failed", Toast.LENGTH_SHORT).show()
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Emergency Access Required")
            .setSubtitle("Authenticate to enable emergency triage buttons")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS && allPermissionsGranted()) {
            startCamera()
            authenticateUser()
        }
    }

    companion object {
        private const val TAG = "NineOneOneApp"
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = mutableListOf(
            Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
        ).toTypedArray()
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
    override fun onProviderEnabled(p: String) {}
    override fun onProviderDisabled(p: String) {}
}
