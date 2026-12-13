/*
 * Copyright 2026 Galynte
 *
 * This file is part of TapOut, a fork of TapBlok by cajdata.
 * Original: https://github.com/cajdata/TapBlok
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.galynte.tapblok

import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SessionControlTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun clearSession() {
        prefs().edit().clear().commit()
    }

    @Test
    fun startMonitoringDoesNotResetAnAlreadyActiveSession() {
        prefs().edit()
            .putBoolean("is_monitoring_active", true)
            .putInt("blocked_app_attempts", 8)
            .putInt("breaks_remaining", 1)
            .putLong("session_start_timestamp", System.currentTimeMillis() - 30_000L)
            .putInt("monitoring_duration_minutes", 15)
            .commit()

        val blocked = serviceCallbackBlocked()
        val start = prefs().getLong("session_start_timestamp", 0L)
        assertFalse(startMonitoring(blocked))
        assertFalse(blocked.startedService)
        assertEquals(8, prefs().getInt("blocked_app_attempts", -1))
        assertEquals(1, prefs().getInt("breaks_remaining", -1))
        assertEquals(start, prefs().getLong("session_start_timestamp", 0L))
    }

    @Test
    fun ensureMonitoringServiceStartsWhenTheFlagIsOnButTheInstanceIsGone() {
        prefs().edit()
            .putBoolean("is_monitoring_active", true)
            .putInt("blocked_app_attempts", 5)
            .putInt("breaks_remaining", 1)
            .commit()
        assertFalse(AppMonitoringService.isInstanceRunning)

        val blocked = serviceCallbackBlocked()
        ensureMonitoringService(blocked)
        assertTrue(blocked.startedService)
        assertEquals(5, prefs().getInt("blocked_app_attempts", -1))
        assertEquals(1, prefs().getInt("breaks_remaining", -1))
    }

    @Test
    fun ensureMonitoringServiceDoesNotStartWhenTheInstanceIsAlreadyUp() {
        prefs().edit().putBoolean("is_monitoring_active", true).commit()
        val controller = Robolectric.buildService(AppMonitoringService::class.java).create()
        try {
            controller.startCommand(0, 1)
            assertTrue(AppMonitoringService.isInstanceRunning)

            val blocked = serviceCallbackBlocked()
            ensureMonitoringService(blocked)
            assertFalse(blocked.startedService)
        } finally {
            runCatching { controller.destroy() }
        }
    }

    @Test
    fun shortcutPublishesANewSession() {
        prefs().edit()
            .putBoolean("is_monitoring_active", false)
            .putInt("blocked_app_attempts", 5)
            .putInt("breaks_remaining", 1)
            .putInt("monitoring_duration_minutes", 15)
            .commit()

        val intent = Intent("com.galynte.tapblok.START_MONITORING")
        val activity = Robolectric.buildActivity(ShortcutHandlerActivity::class.java, intent)
            .create()
            .get()

        assertTrue(activity.isFinishing)
        assertEquals("Monitoring started.", ShadowToast.getTextOfLatestToast())
        assertTrue(isServiceRunning(context, AppMonitoringService::class.java))
        assertEquals(0, prefs().getInt("blocked_app_attempts", -1))
        assertEquals(DEFAULT_BREAKS_REMAINING, prefs().getInt("breaks_remaining", -1))
    }

    @Test
    fun shortcutLeavesAnActiveSessionAlone() {
        val start = System.currentTimeMillis() - 30_000L
        prefs().edit()
            .putBoolean("is_monitoring_active", true)
            .putInt("blocked_app_attempts", 4)
            .putInt("breaks_remaining", 1)
            .putLong("session_start_timestamp", start)
            .putInt("monitoring_duration_minutes", 15)
            .commit()

        val intent = Intent("com.galynte.tapblok.START_MONITORING")
        Robolectric.buildActivity(ShortcutHandlerActivity::class.java, intent).create()

        assertEquals(4, prefs().getInt("blocked_app_attempts", -1))
        assertEquals(1, prefs().getInt("breaks_remaining", -1))
        assertEquals(start, prefs().getLong("session_start_timestamp", 0L))
        assertTrue(prefs().getBoolean("is_monitoring_active", false))
    }

    @Test
    fun destroyingAnOldInstanceDoesNotClearANewerSession() {
        val controllerA = Robolectric.buildService(AppMonitoringService::class.java).create()
        val controllerB = Robolectric.buildService(AppMonitoringService::class.java).create()
        try {
            controllerA.startCommand(0, 1)
            prefs().edit()
                .putInt("blocked_app_attempts", 2)
                .putInt("breaks_remaining", 1)
                .commit()
            controllerB.startCommand(0, 1)
            controllerA.destroy()

            assertTrue(AppMonitoringService.isInstanceRunning)
            assertTrue(prefs().getBoolean("is_monitoring_active", false))
            assertEquals(2, prefs().getInt("blocked_app_attempts", -1))
            assertEquals(1, prefs().getInt("breaks_remaining", -1))
        } finally {
            runCatching { controllerB.destroy() }
            runCatching { controllerA.destroy() }
        }
    }

    @Test
    fun blockingActivityStaysAliveAfterOnStop() {
        val intent = Intent(context, BlockingActivity::class.java)
            .putExtra("BLOCKED_APP_PACKAGE_NAME", "com.example.app")
        val controller = Robolectric.buildActivity(BlockingActivity::class.java, intent).setup()
        val activity = controller.get()
        controller.stop()
        assertFalse(activity.isFinishing)
        controller.destroy()
    }

    @Test
    fun deactivateMonitoringClearsTheFlagWhenTheServiceIsAlreadyGone() {
        prefs().edit().putBoolean("is_monitoring_active", true).commit()
        deactivateMonitoring(context)
        assertFalse(prefs().getBoolean("is_monitoring_active", true))
        assertFalse(isServiceRunning(context, AppMonitoringService::class.java))
    }

    private fun prefs() = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private fun serviceCallbackBlocked() = object : ContextWrapper(context) {
        var startedService = false

        override fun startForegroundService(service: Intent): ComponentName {
            startedService = true
            return ComponentName(context, AppMonitoringService::class.java)
        }

        override fun startService(service: Intent): ComponentName {
            startedService = true
            return ComponentName(context, AppMonitoringService::class.java)
        }
    }
}
