/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 */

package com.emergency.nineoneoneapp

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

/**
 * MainViewModel: Manages the state and business logic for the NineOneOneApp.
 * 
 * This follows the MVVM pattern by separating the data (Location, Heading, Auth State)
 * from the View (MainActivity).
 */
class MainViewModel : ViewModel() {

    // Location State
    private val _latitude = MutableLiveData<Double?>(null)
    val latitude: LiveData<Double?> = _latitude

    private val _longitude = MutableLiveData<Double?>(null)
    val longitude: LiveData<Double?> = _longitude

    // Emergency Number State
    private val _emergencyNumber = MutableLiveData(BuildConfig.TEST_PHONE_NUMBER)
    val emergencyNumber: LiveData<String> = _emergencyNumber

    // Heading/Compass State
    private val _currentDegree = MutableLiveData(0f)
    val currentDegree: LiveData<Float> = _currentDegree

    // Authentication State
    private val _isAuthenticated = MutableLiveData(false)
    val isAuthenticated: LiveData<Boolean> = _isAuthenticated

    private val _isFingerLifted = MutableLiveData(false)
    val isFingerLifted: LiveData<Boolean> = _isFingerLifted

    // Triage State
    private val _activeEmergencyType = MutableLiveData(MainActivity.EmergencyType.NONE)
    val activeEmergencyType: LiveData<MainActivity.EmergencyType> = _activeEmergencyType

    fun updateLocation(lat: Double, lon: Double) {
        _latitude.value = lat
        _longitude.value = lon
    }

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
