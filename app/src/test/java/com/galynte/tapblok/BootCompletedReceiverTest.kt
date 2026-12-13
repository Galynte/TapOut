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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BootCompletedReceiverTest {

    @Test
    fun bootClearsActiveSessionAndDoesNotStartService() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        prefs(base).edit()
            .putBoolean("is_monitoring_active", true)
            .putLong("session_start_timestamp", System.currentTimeMillis())
            .putInt("monitoring_duration_minutes", 30)
            .commit()

        val context = trackingContext(base)
        BootCompletedReceiver().onReceive(
            context,
            Intent(Intent.ACTION_BOOT_COMPLETED)
        )

        assertFalse(prefs(base).getBoolean("is_monitoring_active", true))
        assertFalse(isServiceRunning(base, AppMonitoringService::class.java))
        assertFalse(context.startedService)
        assertTrue(context.stoppedService)
    }

    @Test
    fun unrelatedActionLeavesMonitoringFlagAlone() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        prefs(base).edit()
            .putBoolean("is_monitoring_active", true)
            .commit()

        val context = trackingContext(base)
        BootCompletedReceiver().onReceive(
            context,
            Intent(Intent.ACTION_USER_PRESENT)
        )

        assertTrue(prefs(base).getBoolean("is_monitoring_active", false))
        assertFalse(context.startedService)
        assertFalse(context.stoppedService)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private fun trackingContext(base: Context) = object : ContextWrapper(base) {
        var startedService = false
        var stoppedService = false

        override fun startForegroundService(service: Intent): ComponentName {
            startedService = true
            return ComponentName(base, AppMonitoringService::class.java)
        }

        override fun startService(service: Intent): ComponentName {
            startedService = true
            return ComponentName(base, AppMonitoringService::class.java)
        }

        override fun stopService(name: Intent): Boolean {
            stoppedService = true
            return true
        }
    }
}
