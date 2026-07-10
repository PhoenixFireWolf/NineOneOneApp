/*
 * Copyright (c) 2026 Fredrick Kaup.
 * All rights reserved.
 */

package com.emergency.nineoneoneapp

import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * MainActivityInstrumentedTest: UI and Integration tests for NineOneOneApp.
 * 
 * These tests run on a physical device or emulator and verify that the app's
 * components integrate correctly with the Android system.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityInstrumentedTest {

    // Launches the MainActivity before each test
    @get:Rule
    var activityRule = ActivityScenarioRule(MainActivity::class.java)

    /**
     * Verifies that the package name is correct and the context is available.
     */
    @Test
    fun useAppContext() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.emergency.nineoneoneapp", appContext.packageName)
    }

    /**
     * Verifies that the Activity launches successfully.
     */
    @Test
    fun testActivityLaunches() {
        // If the rule launches it successfully, this test passes.
    }
}
