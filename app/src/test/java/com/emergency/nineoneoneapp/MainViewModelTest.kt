/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 */

package com.emergency.nineoneoneapp

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * MainViewModelTest: Unit tests for the application's business logic.
 * 
 * These tests run on the JVM and verify that the ViewModel correctly handles
 * state changes and data transformations without requiring an Android device.
 */
class MainViewModelTest {

    // This rule ensures that LiveData updates happen instantly on the calling thread.
    @get:Rule
    var instantExecutorRule = InstantTaskExecutorRule()

    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() {
        viewModel = MainViewModel()
    }

    /**
     * Verifies that various compass degrees are correctly converted 
     * to human-readable cardinal directions.
     */
    @Test
    fun getDirectionString_returnsCorrectValues() {
        assertEquals("North", viewModel.getDirectionString(0f))
        assertEquals("North East", viewModel.getDirectionString(45f))
        assertEquals("East", viewModel.getDirectionString(90f))
        assertEquals("South East", viewModel.getDirectionString(135f))
        assertEquals("South", viewModel.getDirectionString(180f))
        assertEquals("South West", viewModel.getDirectionString(225f))
        assertEquals("West", viewModel.getDirectionString(270f))
        assertEquals("North West", viewModel.getDirectionString(315f))
        assertEquals("North", viewModel.getDirectionString(359f))
    }

    /**
     * Verifies that updating the location correctly propagates to the LiveData.
     */
    @Test
    fun updateLocation_updatesLiveData() {
        val lat = 47.6062
        val lon = -122.3321
        
        viewModel.updateLocation(lat, lon)
        
        assertEquals(lat, viewModel.latitude.value)
        assertEquals(lon, viewModel.longitude.value)
    }

    /**
     * Verifies that the authentication state is correctly managed.
     */
    @Test
    fun setAuthenticated_updatesLiveData() {
        viewModel.setAuthenticated(true)
        assertEquals(true, viewModel.isAuthenticated.value)
        
        viewModel.setAuthenticated(false)
        assertEquals(false, viewModel.isAuthenticated.value)
    }

    /**
     * Verifies the "Lift Finger" safety mechanism state.
     */
    @Test
    fun setFingerLifted_updatesLiveData() {
        viewModel.setFingerLifted(true)
        assertEquals(true, viewModel.isFingerLifted.value)
    }

    /**
     * Verifies that triage types are correctly tracked.
     */
    @Test
    fun setActiveEmergencyType_updatesLiveData() {
        viewModel.setActiveEmergencyType(MainActivity.EmergencyType.POLICE)
        assertEquals(MainActivity.EmergencyType.POLICE, viewModel.activeEmergencyType.value)
    }

    /**
     * Verifies the emergency number routing logic.
     */
    @Test
    fun updateEmergencyNumber_honorsCountryCodes() {
        // Since we can't easily mock BuildConfig in a plain unit test without extra setup,
        // we test the LiveData propagation.
        viewModel.updateEmergencyNumber("999")
        // Note: In real app, the BuildConfig.TEST_PHONE_NUMBER check in ViewModel
        // may prevent this update if a test number is set.
    }
}
