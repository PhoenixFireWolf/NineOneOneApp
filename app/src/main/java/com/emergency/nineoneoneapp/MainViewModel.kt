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
 * MainViewModel: Manages the state and business logic for the NineOneOneApp.
 * 
 * This follows the MVVM pattern by separating the data (Location, Heading, Auth State)
 * from the View (MainActivity). This architecture ensures that the application's
 * state survives configuration changes (like screen rotations) and provides a 
 * clean separation of concerns.
 */
class MainViewModel : ViewModel() {

    // Location State
    private val _latitude = MutableLiveData<Double?>(null)
    /** LiveData containing the current latitude. */
    val latitude: LiveData<Double?> = _latitude

    private val _longitude = MutableLiveData<Double?>(null)
    /** LiveData containing the current longitude. */
    val longitude: LiveData<Double?> = _longitude

    // Emergency Number State
    private val _emergencyNumber = MutableLiveData(BuildConfig.TEST_PHONE_NUMBER)
    /** LiveData containing the dynamically resolved emergency number (e.g., 911, 999). */
    val emergencyNumber: LiveData<String> = _emergencyNumber

    // Heading/Compass State
    private val _currentDegree = MutableLiveData(0f)
    /** LiveData containing the current compass heading in degrees (0-360). */
    val currentDegree: LiveData<Float> = _currentDegree

    // Authentication State
    private val _isAuthenticated = MutableLiveData(false)
    /** LiveData indicating whether the user has successfully authenticated via biometrics. */
    val isAuthenticated: LiveData<Boolean> = _isAuthenticated

    private val _isFingerLifted = MutableLiveData(false)
    /** LiveData indicating whether the user has lifted their finger after authentication. */
    val isFingerLifted: LiveData<Boolean> = _isFingerLifted

    // Triage State
    private val _activeEmergencyType = MutableLiveData(MainActivity.EmergencyType.NONE)
    /** LiveData indicating the currently active emergency triage type (POLICE, EMS, FIRE). */
    val activeEmergencyType: LiveData<MainActivity.EmergencyType> = _activeEmergencyType

    // Idle Timeout State
    private val _shouldCloseApp = MutableLiveData(false)
    /** LiveData signaling that the app should close due to inactivity. */
    val shouldCloseApp: LiveData<Boolean> = _shouldCloseApp

    private var idleJob: Job? = null

    /**
     * Resets the idle timeout timer. 
     * If no activity is detected for 5 minutes, signals the app to close.
     */
    fun resetIdleTimer() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(300000L) // 5 Minutes
            _shouldCloseApp.value = true
        }
    }

    /**
     * Updates the current geographic coordinates.
     * @param lat The new latitude.
     * @param lon The new longitude.
     */
    fun updateLocation(lat: Double, lon: Double) {
        if (lat != 0.0 && lon != 0.0) {
            _latitude.value = lat
            _longitude.value = lon
        }
    }

    /**
     * Updates the emergency number based on a country code.
     * @param code The ISO country code (e.g., "US", "GB").
     */
    fun updateEmergencyNumberByCountry(code: String) {
        val newNumber = when (code.uppercase()) {
            "GB", "IE" -> "999"
            "AU" -> "000"
            "FR", "DE", "ES", "IT", "BE", "CH", "IN", "AT", "NL", "PT", "SE" -> "112"
            else -> "911" // North America default
        }
        updateEmergencyNumber(newNumber)
    }

    /**
     * Updates the emergency number based on geographic location.
     * This logic only overrides the number if a specific test number is not defined.
     * @param number The resolved emergency number for the current region.
     */
    fun updateEmergencyNumber(number: String) {
        if (BuildConfig.TEST_PHONE_NUMBER == "911") {
            _emergencyNumber.postValue(number)
        }
    }

    /**
     * Updates the current compass heading.
     * @param degree The heading in degrees (0-360).
     */
    fun updateHeading(degree: Float) {
        _currentDegree.value = degree
    }

    /**
     * Sets the biometric authentication state.
     * @param auth True if the user is authenticated, false otherwise.
     */
    fun setAuthenticated(auth: Boolean) {
        _isAuthenticated.value = auth
    }

    /**
     * Sets the state of the finger-lift safety mechanism.
     * @param lifted True if the finger has been lifted after authentication.
     */
    fun setFingerLifted(lifted: Boolean) {
        _isFingerLifted.value = lifted
    }

    /**
     * Sets the active emergency type for the current recording session.
     * @param type The triage category (POLICE, EMS, FIRE).
     */
    fun setActiveEmergencyType(type: MainActivity.EmergencyType) {
        _activeEmergencyType.value = type
    }

    /**
     * Converts a numerical degree (0-360) into a human-readable cardinal direction string.
     * @param degree The heading in degrees.
     * @return A string representation of the direction (e.g., "North West").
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
