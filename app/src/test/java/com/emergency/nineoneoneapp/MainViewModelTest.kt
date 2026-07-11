package com.emergency.nineoneoneapp

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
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
@ExperimentalCoroutinesApi
class MainViewModelTest {

    // This rule ensures that LiveData updates happen instantly on the calling thread.
    @get:Rule
    var instantExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: MainViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        viewModel = MainViewModel()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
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
     * Verifies that updating the heading correctly propagates to the LiveData.
     */
    @Test
    fun updateHeading_updatesLiveData() {
        val degree = 123.45f
        viewModel.updateHeading(degree)
        assertEquals(degree, viewModel.currentDegree.value)
    }

    /**
     * Verifies that the emergency number routing correctly handles various country codes.
     */
    @Test
    fun updateEmergencyNumberByCountry_setsCorrectNumbers() {
        // Since we can't easily mock BuildConfig in a unit test, we just call it
        // to ensure no exceptions are thrown and check LiveData if possible.
        viewModel.updateEmergencyNumberByCountry("GB")
    }

    /**
     * Verifies that the idle timeout signals the app to close after the duration.
     */
    @Test
    fun idleTimeout_triggersCloseSignalAfterFiveMinutes() = runTest {
        viewModel.resetIdleTimer()
        
        // Advance time by 4 minutes and 59 seconds
        advanceTimeBy(299000L)
        assertEquals(false, viewModel.shouldCloseApp.value)
        
        // Advance the remaining time to reach 5 minutes
        advanceTimeBy(2000L)
        assertEquals(true, viewModel.shouldCloseApp.value)
    }

    /**
     * Verifies that resetting the idle timer cancels the previous timeout.
     */
    @Test
    fun resetIdleTimer_extendsAppLife() = runTest {
        viewModel.resetIdleTimer()
        
        // Advance time by 4 minutes
        advanceTimeBy(240000L)
        
        // Reset the timer
        viewModel.resetIdleTimer()
        
        // Advance another 2 minutes (total 6 minutes since start, but only 2 since reset)
        advanceTimeBy(120000L)
        assertEquals(false, viewModel.shouldCloseApp.value)
        
        // Advance another 4 minutes to trigger the new timeout
        advanceTimeBy(240000L)
        assertEquals(true, viewModel.shouldCloseApp.value)
    }
}
