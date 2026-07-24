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
import android.util.Log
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
 * DO NOT RUN THIS APPLICATION WITHOUT VERIFYING THE 'local.properties' FILE.
 *
 * For safety reasons and to prevent accidental emergency dispatch contact, the repository
 * includes a 'local.properties' file pre-configured with a dummy number (1234567890).
 *
 * To test the application safely:
 * 1. Open 'local.properties' in the project root directory.
 * 2. Replace the dummy number with your own safe testing number:
 *    test.phone.number=YOUR_SAFE_TEST_NUMBER
 * 3. Never enter "911" or actual emergency services numbers unless you are performing
 *    authorized live environment validation.
 *
 * MainActivity: The primary interface for the NineOneOneApp.
 * Handles UI, hardware integration (Camera, Sensors, Biometrics), and coordinates with MainViewModel.
 */
class MainActivity : AppCompatActivity(), SensorEventListener {

    /** Supported emergency report categories. */
    enum class EmergencyType { POLICE, EMS, FIRE, NONE }

    // --- CameraX Components ---
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var cameraExecutor: ExecutorService

    // --- State Management (MVVM) ---
    private val viewModel: MainViewModel by viewModels()

    // --- UI Components ---
    private lateinit var viewFinder: PreviewView
    private lateinit var btnPolice: Button
    private lateinit var btnEms: Button
    private lateinit var btnFire: Button
    private lateinit var buttonContainer: LinearLayout
    private lateinit var mainRoot: RelativeLayout
    private lateinit var fingerprintIcon: ImageView

    // --- Location Services ---
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    // --- Hardware Sensors (Compass) ---
    private lateinit var sensorManager: SensorManager
    private var accelerometerReading = FloatArray(3)
    private var magnetometerReading = FloatArray(3)

    // --- Timer & Safety Tasks ---
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoStopRunnable: Runnable? = null
    
    // Automatic unlock after 300ms if no definitiveACTION_UP is seen during authentication
    private val unlockSafetyRunnable = Runnable {
        if (viewModel.isAuthenticated.value == true && viewModel.isFingerLifted.value == false) {
            viewModel.setFingerLifted(true)
        }
    }

    /**
     * Initializes the Activity, binds UI components, and launches hardware services.
     */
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

        if (allPermissionsGranted()) {
            startCamera()
            authenticateUser()
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS)
        }

        setupHoldButton(btnPolice, EmergencyType.POLICE)
        setupHoldButton(btnEms, EmergencyType.EMS)
        setupHoldButton(btnFire, EmergencyType.FIRE)

        cameraExecutor = Executors.newSingleThreadExecutor()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        startLocationUpdates()
        
        cleanInternalCache()
        observeViewModel()
    }

    /**
     * Updates the UI based on ViewModel state changes.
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
     * Purges orphaned video files from the internal cache.
     */
    private fun cleanInternalCache() {
        cameraExecutor.execute {
            try {
                cacheDir.listFiles()?.forEach { file ->
                    // Delete .mp4 files modified more than 60 seconds ago
                    if (file.name.endsWith(".mp4") && (System.currentTimeMillis() - file.lastModified() > 60000)) {
                        file.delete()
                    }
                }
            } catch (e: Exception) {
                // Fail silently
            }
        }
    }

    /**
     * Configures a button for hold-to-record interaction.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldButton(button: Button, type: EmergencyType) {
        button.setOnTouchListener { _, event ->
            // Prevent interaction until biometric authentication is complete and finger is lifted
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

    private fun startEmergencyCapture(type: EmergencyType) {
        if (recording != null) return
        viewModel.setActiveEmergencyType(type)
        captureVideo()
    }

    /**
     * Captures a high-quality video clip with a 10-second safety cutoff.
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

    private fun stopRecording() {
        autoStopRunnable?.let { mainHandler.removeCallbacks(it) }
        recording?.stop()
        recording = null
    }

    private fun setButtonsEnabled(enabled: Boolean, active: EmergencyType) {
        btnPolice.isEnabled = enabled || active == EmergencyType.POLICE
        btnEms.isEnabled = enabled || active == EmergencyType.EMS
        btnFire.isEnabled = enabled || active == EmergencyType.FIRE
    }

    /**
     * Executes the "Dual-Strike" report logic: silent location SMS followed by an MMS intent.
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

        // --- STRIKE 1: Silent Background Location Alert ---
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
            try {
                val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    this.getSystemService(SmsManager::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    SmsManager.getDefault()
                }
                
                val instantAlert = "EMERGENCY: ${type.name} NEEDED. $latitudeText. $longitudeText. VIDEO EVIDENCE TO FOLLOW. IF EVIDENCE DOES NOT FOLLOW IMMEDIATELY, USER MAY BE COMPROMISED/INTERFERED WITH."
                
                val formattedNumber = if (emergencyNumber.length == 10) "+1$emergencyNumber" else emergencyNumber
                val parts = smsManager.divideMessage(instantAlert)
                smsManager.sendMultipartTextMessage(formattedNumber, null, parts, null, null)
                
                Toast.makeText(this, "Silent Alert Sent to $formattedNumber", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Direct SMS Failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }

        // --- STRIKE 2: Pre-loaded MMS Evidence (Bypassing Share Sheet) ---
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
            // Fallback if specific messenger targeting fails
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                this.type = "video/mp4"
                putExtra(Intent.EXTRA_STREAM, videoUri)
                putExtra(Intent.EXTRA_TEXT, reportMessage)
                putExtra("address", emergencyNumber) 
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Send $type Report"))
        }

        // Auto-delete video from cache after 60 seconds
        mainHandler.postDelayed({
            try {
                if (videoFile.exists()) videoFile.delete()
            } catch (e: Exception) { /* Fail silently */ }
        }, 60000)
    }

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
            } catch(e: Exception) { /* Bind failed */ }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Activates high-accuracy location tracking with fast initial acquisition.
     */
    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
            .setMinUpdateDistanceMeters(5f)
            .setWaitForAccurateLocation(false)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    onLocationChanged(location)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) onLocationChanged(location)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.resetIdleTimer()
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
     * Calculates magnetic orientation for compass heading.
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
        updateEmergencyNumber(location)
    }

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
                } catch (e: Exception) { /* Geocoder failed */ }
            }
        }
    }

    private fun handleAddressResult(address: Address?) {
        address?.countryCode?.let { viewModel.updateEmergencyNumberByCountry(it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
        cameraExecutor.shutdown()
        mainHandler.removeCallbacksAndMessages(null)
    }

    /**
     * Manages biometric access control.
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
                // Safety: Automatically unlock if no touch activity is detected within 300ms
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
     * Global touch intercept to manage safety timers and biometric finger-lift detection.
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        viewModel.resetIdleTimer()
        if (viewModel.isAuthenticated.value == true && viewModel.isFingerLifted.value == false) {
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
