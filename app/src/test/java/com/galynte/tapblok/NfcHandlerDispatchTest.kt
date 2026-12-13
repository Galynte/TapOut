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
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.os.Parcelable
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/**
 * Android 17 refuses to dispatch an NFC tag to an activity that is not guarded by
 * android.permission.DISPATCH_NFC_MESSAGE when the app targets a newer SDK than Android 16.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NfcHandlerDispatchTest {

    @Test
    fun nfcHandlerRequiresNfcServicePermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getActivityInfo(
            ComponentName(context, NfcHandlerActivity::class.java),
            PackageManager.GET_META_DATA
        )
        assertEquals("android.permission.DISPATCH_NFC_MESSAGE", info.permission)
    }

    @Test
    fun tagPublishesANewSessionBeforeTheServiceCallback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val previousStart = System.currentTimeMillis() - 20 * 60_000L
        prefs(context).edit()
            .putBoolean("is_monitoring_active", false)
            .putInt("blocked_app_attempts", 6)
            .putInt("breaks_remaining", 1)
            .putInt("monitoring_duration_minutes", 30)
            .putLong("session_start_timestamp", previousStart)
            .commit()

        val before = System.currentTimeMillis()
        launchTag()
        val after = System.currentTimeMillis()

        val stored = prefs(context)
        assertTrue(stored.getBoolean("is_monitoring_active", false))
        assertEquals(0, stored.getInt("blocked_app_attempts", -1))
        assertEquals(DEFAULT_BREAKS_REMAINING, stored.getInt("breaks_remaining", -1))
        val start = stored.getLong("session_start_timestamp", 0L)
        assertTrue(start in before..after)
        assertEquals("Monitoring started.", ShadowToast.getTextOfLatestToast())
        assertTrue(isServiceRunning(context, AppMonitoringService::class.java))
    }

    @Test
    fun secondTapStopsTheSessionCommittedByTheFirst() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs(context).edit()
            .putBoolean("is_monitoring_active", true)
            .putInt("blocked_app_attempts", 3)
            .commit()

        launchTag()

        assertEquals("Monitoring stopped.", ShadowToast.getTextOfLatestToast())
        assertFalse(isServiceRunning(context, AppMonitoringService::class.java))
        assertEquals(3, prefs(context).getInt("blocked_app_attempts", -1))
    }

    @Test
    @Config(sdk = [24])
    fun nougatStartUsesStartServiceInsteadOfStartForegroundService() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        prefs(context).edit().putBoolean("is_monitoring_active", false).commit()

        val activity = launchTag()

        assertTrue(isServiceRunning(context, AppMonitoringService::class.java))
        assertTrue(activity.isFinishing)
        assertEquals("Monitoring started.", ShadowToast.getTextOfLatestToast())
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    private fun launchTag(): NfcHandlerActivity {
        val record = NdefRecord.createMime(
            "application/vnd.com.galynte.tapblok",
            "TAGOUT_TOGGLE".toByteArray()
        )
        val intent = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED).apply {
            putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf<Parcelable>(NdefMessage(record)))
        }
        return Robolectric.buildActivity(NfcHandlerActivity::class.java, intent).create().get()
    }
}
