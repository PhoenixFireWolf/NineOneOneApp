/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 * 
 * This project and its source code are protected under the GNU GPL v3.0 License.
 * You may use, distribute, and modify this code under the terms of the GPL v3.0 license.
 * Commercial use or redistribution without proper attribution and compliance 
 * with the GPL v3.0 terms is strictly prohibited.
 */

package com.emergency.nineoneoneapp

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.activity.viewModels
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
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * ⚠️ CRITICAL SAFETY WARNING:
 * **DO NOT RUN THIS APPLICATION WITHOUT CREATING A LOCAL.PROPERTIES FILE OR EMERGENCY 
 * DISPATCH WILL BE CONTACTED AS PER DESIGN.**
 * 
 * SETUP INSTRUCTIONS:
 * 1. Create a file named 'local.properties' in the project root directory.
 * 2. Add the following line to override the emergency number for testing:
 *    test.phone.number=YOUR_TEST_NUMBER_HERE
 *
 * MainActivity: The primary interface for the NineOneOneApp.
 * 
 * This class handles the 3-button emergency triage system, manages the CameraX video 
 * capture lifecycle (utilizing 16KB-aligned native libraries for Android 15+ compatibility),
 * integrates directional sensors (compass), and performs reverse-geocoding to identify 
 * localized emergency numbers.
 * 
 * Modernized Location Logic:
 * - Uses FusedLocationProviderClient: Replaces legacy LocationManager to provide faster 
 *   fixes by blending GPS, Wi-Fi, and Cell data. This significantly improves battery 
 *   efficiency and provides a reliable location fix even indoors or in "urban canyons".
 * - API 33+ Geocoder: Implements the modern listener-based Geocoder API to prevent UI 
 *   jank. By moving geocoding off the main thread and using the new callback system, 
 *   the app remains responsive even during network latency.
 * 
 * Architecture:
 * - MVVM (Model-View-ViewModel): Separates the business logic and state (ViewModel) 
 *   from the UI (Activity). This ensures a clean, testable, and maintainable codebase 
 *   that adheres to modern Android development standards.
 * 
 * Security features:
 * - Biometric authentication and a "Finger Lift" safety mechanism to prevent 
 *   accidental triggers.
 * 
 * Storage management:
 * - Implements active cache cleanup with a 10-second auto-deletion timer after sharing 
 *   to prevent storage buildup in background-heavy usage scenarios.
 * 
 * Resource Management:
 * - Automated 5-minute idle timeout proactively closes the application during periods 
 *   of inactivity. This ensures critical battery preservation, prioritizing phone 
 *   availability for emergency communication.
 */
class MainActivity : AppCompatActivity(), SensorEventListener {

    /** Types of emergency reports supported by the triage system */
    enum class EmergencyType { POLICE, EMS, FIRE, NONE }

    // CameraX Variables
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var cameraExecutor: ExecutorService

    // ViewModel
    private val viewModel: MainViewModel by viewModels()

    // UI Components
    private lateinit var viewFinder: PreviewView
    private lateinit var btnPolice: Button
    private lateinit var btnEms: Button
    private lateinit var btnFire: Button
    private lateinit var buttonContainer: LinearLayout
    private lateinit var mainRoot: RelativeLayout
    private lateinit var fingerprintIcon: ImageView

    // Location & Emergency Number Variables
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    // Sensor Variables (Compass/Direction)
    private lateinit var sensorManager: SensorManager
    private var accelerometerReading = FloatArray(3)
    private var magnetometerReading = FloatArray(3)

    // Timer & State Management
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null
    private val unlockSafetyRunnable = Runnable {
        if (viewModel.isAuthenticated.value == true && viewModel.isFingerLifted.value == false) {
            viewModel.setFingerLifted(true)
        }
    }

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
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        startLocationUpdates()
        
        // Clean up any orphaned emergency videos from previous sessions
        cleanInternalCache()
        
        observeViewModel()
    }

    /**
     * Observes the ViewModel state to update UI components.
     */
    private fun observeViewModel() {
        viewModel.isAuthenticated.observe(this) { authenticated ->
            if (authenticated) {
                fingerprintIcon.visibility = View.GONE
            }
        }

        viewModel.isFingerLifted.observe(this) { lifted ->
            if (lifted) {
                buttonContainer.visibility = View.VISIBLE
            }
        }

        viewModel.shouldCloseApp.observe(this) { shouldClose ->
            if (shouldClose) {
                finishAffinity()
            }
        }
    }

    /**
     * Deletes any old emergency video files left in the cache directory
     * to prevent storage buildup.
     */
    private fun cleanInternalCache() {
        cameraExecutor.execute {
            try {
                cacheDir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".mp4") && (System.currentTimeMillis() - file.lastModified() > 60000)) {
                        file.delete()
                    }
                }
            } catch (e: Exception) {
                // Cache cleanup failed
            }
        }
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
            if (viewModel.isAuthenticated.value != true || viewModel.isFingerLifted.value != true) return@setOnTouchListener false
            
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
        viewModel.setActiveEmergencyType(type)
        captureVideo()
    }

    /**
     * Sets up and starts the CameraX VideoCapture session.
     * Saves the output to the application's private cache directory.
     * Implements a 10-second safety auto-stop.
     */
    private fun captureVideo() {
        val videoCapture = this.videoCapture ?: return
        val activeType = viewModel.activeEmergencyType.value ?: EmergencyType.NONE
        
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
                        }
                        viewModel.setActiveEmergencyType(EmergencyType.NONE)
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
        val videoUri: Uri = FileProvider.getUriForFile(this, "com.emergency.nineoneoneapp.fileprovider", videoFile)

        val currentDegree = viewModel.currentDegree.value ?: 0f
        val direction = viewModel.getDirectionString(currentDegree)
        val heading = "$direction (${currentDegree.toInt()}°)"
        
        val latitude = viewModel.latitude.value
        val longitude = viewModel.longitude.value
        val latitudeText = latitude?.let { "Latitude: $it" } ?: "Latitude: Unavailable"
        val longitudeText = longitude?.let { "Longitude: $it" } ?: "Longitude: Unavailable"
        val emergencyNumber = viewModel.emergencyNumber.value ?: BuildConfig.TEST_PHONE_NUMBER

        val reportMessage = when (type) {
            EmergencyType.POLICE -> """
                POLICE NEEDED: Crime in Progress
                Visual evidence for previous alert
                $latitudeText
                $longitudeText
                Facing: $heading
                IF EVIDENCE DOES NOT IMMEDIATELY FOLLOW, USER MAY BE COMPROMISED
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

        // PRODUCTION LIVE MODE: "Dual-Strike" Stealth Transmission
        // 1. Instant Text Report (Zero-Tap/Silent)
        // This sends the location and emergency type in the background.
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
            try {
                val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    this.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                
                val instantAlert = "EMERGENCY: ${type.name} NEEDED. $latitudeText. $longitudeText. VIDEO EVIDENCE TO FOLLOW. IF EVIDENCE DOES NOT FOLLOW IMMEDIATELY, USER MAY BE COMPROMISED/INTERFERED WITH."
                
                // Ensure international format for reliability
                val formattedNumber = if (emergencyNumber.length == 10) "+1$emergencyNumber" else emergencyNumber
                
                // Use multipart to handle messages > 160 characters
                val parts = smsManager.divideMessage(instantAlert)
                smsManager.sendMultipartTextMessage(formattedNumber, null, parts, null, null)
                
                Toast.makeText(this, "Silent Alert Sent to $formattedNumber", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Direct SMS Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, "ERROR: SMS Permission Required for Silent Alert", Toast.LENGTH_LONG).show()
        }

        // 2. Video Evidence & Stealth Transmission
        // Note: Automatic MMS requires being the Default SMS App to bypass the confirmation screen.
        // Current Strategy: Open the system messaging app with everything pre-loaded for a "One-Tap" send.
        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = "video/mp4"
            `package` = android.provider.Telephony.Sms.getDefaultSmsPackage(this@MainActivity)
            putExtra(Intent.EXTRA_STREAM, videoUri)
            putExtra(Intent.EXTRA_TEXT, reportMessage)
            putExtra("address", emergencyNumber)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        try {
            startActivity(intent)
        } catch (e: Exception) {
            // Fallback if direct package targeting fails
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                this.type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_TEXT, reportMessage)
                putExtra("address", emergencyNumber) 
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Send $type Report"))
        }

        /*
        // TESTING MODE: Standard Share Intent (User must hit Send)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, videoUri)
            putExtra(Intent.EXTRA_TEXT, reportMessage)
            putExtra("address", emergencyNumber) 
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Send $type Report"))
        */

        // Delete the file after 60 seconds (increased from 10s to ensure user has time to hit send on MMS)
        mainHandler.postDelayed({
            try {
                if (videoFile.exists()) {
                    videoFile.delete()
                }
            } catch (e: Exception) {
                // Failed to delete cache file
            }
        }, 60000)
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
            } catch(e: Exception) {
                // Camera binding failed
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Starts listening for high-accuracy location updates using FusedLocationProvider.
     * This modern API blends GPS, Wi-Fi, and Cell data for faster, more reliable fixes.
     */
    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMinUpdateDistanceMeters(5f)
            .setWaitForAccurateLocation(false) // Get a fix as fast as possible, even if less accurate initially
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    onLocationChanged(location)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )

        // Force an immediate attempt to get the absolute last known location
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                onLocationChanged(location)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.resetIdleTimer()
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
        viewModel.updateHeading((azimuth + 360) % 360)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    fun onLocationChanged(location: Location) {
        viewModel.updateLocation(location.latitude, location.longitude)
        
        // Use geocoding to determine if the emergency number needs adjustment
        updateEmergencyNumber(location)
    }

    /**
     * Uses reverse-geocoding to find the user's current country code 
     * and set the appropriate emergency number (e.g., 911 vs 112).
     * Implements API 33+ compatibility and safety timeouts.
     */
    private fun updateEmergencyNumber(location: Location) {
        val geocoder = Geocoder(this, Locale.getDefault())
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            geocoder.getFromLocation(location.latitude, location.longitude, 1) { addresses ->
                handleAddressResult(addresses.firstOrNull())
            }
        } else {
            cameraExecutor.execute {
                try {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    handleAddressResult(addresses?.firstOrNull())
                } catch (e: Exception) {
                    // Geocoder failed
                }
            }
        }
    }

    private fun handleAddressResult(address: Address?) {
        val code = address?.countryCode
        if (code != null) {
            viewModel.updateEmergencyNumberByCountry(code)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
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
                viewModel.setAuthenticated(true)
                
                // If the user tapped for auth (quick release), we won't see an ACTION_UP.
                // We wait for a short period of "touch silence" to assume the finger is up.
                mainHandler.postDelayed(unlockSafetyRunnable, 300)
                
                Toast.makeText(applicationContext, "Authenticated.", Toast.LENGTH_SHORT).show()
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

    /**
     * Safety Intercept: Detects when the user lifts their finger after authentication.
     * This prevents "pass-through" taps from accidentally triggering an emergency button.
     * If the finger is already up (e.g., from a quick tap), the timeout in authenticateUser 
     * will handle the unlock.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        viewModel.resetIdleTimer()
        if (viewModel.isAuthenticated.value == true && viewModel.isFingerLifted.value == false) {
            // Any interaction confirms the finger is currently down. Cancel the timeout
            // and wait for a definitive ACTION_UP.
            mainHandler.removeCallbacks(unlockSafetyRunnable)

            if (ev.action == MotionEvent.ACTION_UP || ev.action == MotionEvent.ACTION_CANCEL) {
                viewModel.setFingerLifted(true)
                Toast.makeText(applicationContext, "Emergency Buttons Active", Toast.LENGTH_SHORT).show()
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    companion object {
        private const val FILENAME_FORMAT = "yyyy-MM-dd-HH-mm-ss-SSS"
        private const val REQUEST_CODE_PERMISSIONS = 10
        private val REQUIRED_PERMISSIONS = mutableListOf(
            Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.SEND_SMS
        ).toTypedArray()
    }
}
