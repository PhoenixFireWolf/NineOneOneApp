/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 * 
 * This project and its source code are protected under the GNU GPL v3.0 License.
 */

package com.emergency.nineoneoneapp

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * MainViewModel: Manages application state and business logic for the NineOneOneApp.
 * 
 * Follows the MVVM pattern to ensure data persistence across configuration changes
 * and maintain a clean separation of concerns between UI and hardware data.
 */
class MainViewModel : ViewModel() {

    // --- Location State ---
    private val _latitude = MutableLiveData<Double?>(null)
    val latitude: LiveData<Double?> = _latitude

    private val _longitude = MutableLiveData<Double?>(null)
    val longitude: LiveData<Double?> = _longitude

    // --- Emergency Routing State ---
    private val _emergencyNumber = MutableLiveData(BuildConfig.TEST_PHONE_NUMBER)
    val emergencyNumber: LiveData<String> = _emergencyNumber

    // --- Hardware Sensor State ---
    private val _currentDegree = MutableLiveData(0f)
    val currentDegree: LiveData<Float> = _currentDegree

    // --- Security & Triage State ---
    private val _isAuthenticated = MutableLiveData(false)
    val isAuthenticated: LiveData<Boolean> = _isAuthenticated

    private val _isFingerLifted = MutableLiveData(false)
    val isFingerLifted: LiveData<Boolean> = _isFingerLifted

    private val _activeEmergencyType = MutableLiveData(MainActivity.EmergencyType.NONE)
    val activeEmergencyType: LiveData<MainActivity.EmergencyType> = _activeEmergencyType

    // --- Resource Management ---
    private val _shouldCloseApp = MutableLiveData(false)
    val shouldCloseApp: LiveData<Boolean> = _shouldCloseApp

    private var idleJob: Job? = null

    /**
     * Resets the 5-minute idle timeout timer.
     * Signals the app to close if no user activity is detected.
     */
    fun resetIdleTimer() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(300000L) // 5 Minutes
            _shouldCloseApp.value = true
        }
    }

    /**
     * Updates geographic coordinates if valid data is received.
     */
    fun updateLocation(lat: Double, lon: Double) {
        if (lat != 0.0 && lon != 0.0) {
            _latitude.value = lat
            _longitude.value = lon
        }
    }

    /**
     * Maps an ISO country code to its standard emergency number.
     * @param code The country code to resolve.
     */
    fun updateEmergencyNumberByCountry(code: String) {
        val newNumber = when (code.uppercase()) {
            "GB", "IE" -> "999"
            "AU" -> "000"
            "FR", "DE", "ES", "IT", "BE", "CH", "IN", "AT", "NL", "PT", "SE" -> "112"
            else -> "911"
        }
        updateEmergencyNumber(newNumber)
    }

    /**
     * Updates the emergency number if not currently in a testing override state.
     */
    fun updateEmergencyNumber(number: String) {
        if (BuildConfig.TEST_PHONE_NUMBER == "911") {
            _emergencyNumber.postValue(number)
        }
    }

    fun updateHeading(degree: Float) {
        _currentDegree.value = degree
    }

    fun setAuthenticated(auth: Boolean) {
        _isAuthenticated.value = auth
    }

    fun setFingerLifted(lifted: Boolean) {
        _isFingerLifted.value = lifted
    }

    fun setActiveEmergencyType(type: MainActivity.EmergencyType) {
        _activeEmergencyType.value = type
    }

    /**
     * Converts a compass heading (0-360) into a human-readable direction.
     */
    fun getDirectionString(degree: Float): String {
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
}
