/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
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
 * MainViewModel: Manages the application state and core business logic.
 * 
 * Implements the MVVM pattern to separate data and logic (Location, Heading, Auth State)
 * from the Activity. This ensures state persistence across configuration changes
 * and provides a structured, testable codebase.
 */
class MainViewModel : ViewModel() {

    // --- Location State ---
    private val _latitude = MutableLiveData<Double?>(null)
    /** LiveData for the current latitude. */
    val latitude: LiveData<Double?> = _latitude

    private val _longitude = MutableLiveData<Double?>(null)
    /** LiveData for the current longitude. */
    val longitude: LiveData<Double?> = _longitude

    // --- Emergency Routing State ---
    private val _emergencyNumber = MutableLiveData(BuildConfig.TEST_PHONE_NUMBER)
    /** LiveData for the resolved emergency contact number (e.g., 911, 999). */
    val emergencyNumber: LiveData<String> = _emergencyNumber

    // --- Hardware Sensor State ---
    private val _currentDegree = MutableLiveData(0f)
    /** LiveData for the current compass heading (0-360 degrees). */
    val currentDegree: LiveData<Float> = _currentDegree

    // --- Security & Triage State ---
    private val _isAuthenticated = MutableLiveData(false)
    /** LiveData tracking successful biometric authentication. */
    val isAuthenticated: LiveData<Boolean> = _isAuthenticated

    private val _isFingerLifted = MutableLiveData(false)
    /** LiveData tracking the finger-lift safety mechanism. */
    val isFingerLifted: LiveData<Boolean> = _isFingerLifted

    private val _activeEmergencyType = MutableLiveData(MainActivity.EmergencyType.NONE)
    /** LiveData for the current emergency triage category (POLICE, EMS, FIRE). */
    val activeEmergencyType: LiveData<MainActivity.EmergencyType> = _activeEmergencyType

    // --- Resource Management ---
    private val _shouldCloseApp = MutableLiveData(false)
    /** LiveData signal to close the app due to inactivity. */
    val shouldCloseApp: LiveData<Boolean> = _shouldCloseApp

    private var idleJob: Job? = null

    /**
     * Resets the 5-minute idle timeout timer. 
     * Signals the app to close if no activity is detected within the threshold.
     */
    fun resetIdleTimer() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(300000L) // 5 Minutes
            _shouldCloseApp.value = true
        }
    }

    /**
     * Updates geographic coordinates if valid values are provided.
     */
    fun updateLocation(lat: Double, lon: Double) {
        if (lat != 0.0 && lon != 0.0) {
            _latitude.value = lat
            _longitude.value = lon
        }
    }

    /**
     * Resolves the standard emergency number based on a country code.
     * @param code ISO 3166-1 alpha-2 country code.
     */
    fun updateEmergencyNumberByCountry(code: String) {
        val newNumber = when (code.uppercase()) {
            "GB", "IE" -> "999"
            "AU" -> "000"
            "FR", "DE", "ES", "IT", "BE", "CH", "IN", "AT", "NL", "PT", "SE" -> "112"
            else -> "911" // Default for North America and others
        }
        updateEmergencyNumber(newNumber)
    }

    /**
     * Updates the active emergency number if not overridden by a test configuration.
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
     * Maps a heading degree to a cardinal direction string.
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
