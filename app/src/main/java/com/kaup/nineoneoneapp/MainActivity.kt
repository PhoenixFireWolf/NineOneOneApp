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
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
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

class MainActivity : AppCompatActivity(), LocationListener, SensorEventListener {

    enum class EmergencyType { POLICE, EMS, FIRE, NONE }

    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var cameraExecutor: ExecutorService

    private lateinit var viewFinder: PreviewView
    private lateinit var btnPolice: Button
    private lateinit var btnEms: Button
    private lateinit var btnFire: Button

    private var latitude: Double? = null
    private var longitude: Double? = null
    private var locationManager: LocationManager? = null
    private var dynamicEmergencyNumber: String = BuildConfig.TEST_PHONE_NUMBER

    // Sensors for direction
    private lateinit var sensorManager: SensorManager
    private var accelerometerReading = FloatArray(3)
    private var magnetometerReading = FloatArray(3)
    private var currentDegree: Float = 0f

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

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            ActivityCompat.requestPermissions(this, REQUIRED_PERMISSIONS, REQUEST_CODE_PERMISSIONS)
        }

        setupHoldButton(btnPolice, EmergencyType.POLICE)
        setupHoldButton(btnEms, EmergencyType.EMS)
        setupHoldButton(btnFire, EmergencyType.FIRE)

        cameraExecutor = Executors.newSingleThreadExecutor()
        startLocationUpdates()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldButton(button: Button, type: EmergencyType) {
        button.setOnTouchListener { _, event ->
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
        activeType = type
        captureVideo()
    }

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

    private fun shareVideo(videoFile: File, type: EmergencyType) {
        val videoUri: Uri = FileProvider.getUriForFile(this, "com.kaup.nineoneoneapp.fileprovider", videoFile)

        val direction = getDirectionString(currentDegree)
        val locationText = if (latitude != null && longitude != null) {
            "\nLocation: https://www.google.com/maps/search/?api=1&query=$latitude,$longitude"
        } else ""

        val typeMessage = when (type) {
            EmergencyType.POLICE -> "POLICE NEEDED. Visual evidence attached. Facing: $direction. DO NOT CALL FOR 10 MIN - LEAVING AREA."
            EmergencyType.EMS -> "EMS NEEDED. Injury visual attached. Facing: $direction. REQUESTING IMMEDIATE CALL BACK FOR INSTRUCTIONS."
            EmergencyType.FIRE -> "FIRE DEPT NEEDED. Structure/Hazard visual attached. Facing: $direction."
            else -> "Emergency Report attached."
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            this.type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, videoUri)
            putExtra(Intent.EXTRA_TEXT, "$typeMessage$locationText")
            // Use the dynamically detected number (or test number)
            putExtra("address", dynamicEmergencyNumber) 
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        startActivity(Intent.createChooser(shareIntent, "Send $type Report"))
        videoFile.deleteOnExit()
    }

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

    private fun startLocationUpdates() {
        try {
            locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
            locationManager?.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000, 5f, this)
        } catch (e: SecurityException) {
            Log.e(TAG, "Location error", e)
        }
    }

    override fun onResume() {
        super.onResume()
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
        
        // Reverse Geocode to update the emergency number
        updateEmergencyNumber(location)
    }

    private fun updateEmergencyNumber(location: Location) {
        // Run Geocoder in a background thread to avoid UI freeze
        cameraExecutor.execute {
            try {
                val geocoder = Geocoder(this, Locale.getDefault())
                val addresses = geocoder.getFromLocation(location.latitude, location.longitude, 1)
                val countryCode = addresses?.firstOrNull()?.countryCode

                if (countryCode != null) {
                    val newNumber = getNumberForCountry(countryCode)
                    
                    // Only override if the BuildConfig number is "911" (standard)
                    // If the user has a custom test number in local.properties, keep that.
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

    private fun getNumberForCountry(code: String): String {
        return when (code.uppercase()) {
            "GB", "IE" -> "999"
            "AU" -> "000"
            // Most of Europe and many other regions use 112
            "FR", "DE", "ES", "IT", "BE", "CH", "IN", "AT", "NL", "PT", "SE" -> "112"
            else -> "911" // North America default
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        mainHandler.removeCallbacksAndMessages(null)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_PERMISSIONS && allPermissionsGranted()) startCamera()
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
