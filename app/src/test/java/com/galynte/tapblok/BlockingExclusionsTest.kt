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

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BlockingExclusionsTest {

    @Test
    fun hardcodedDialerSmsSettingsAndLauncherStayExcluded() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val excluded = packagesExcludedFromBlocking(context)
        assertTrue(excluded.contains("com.android.dialer"))
        assertTrue(excluded.contains("com.google.android.apps.messaging"))
        assertTrue(excluded.contains("com.android.settings"))
        assertTrue(excluded.contains("com.android.systemui"))
    }

    @Test
    fun defaultDialerSmsHomeAndSettingsPackagesAreResolved() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager
        shadowOf(pm).addResolveInfoForIntent(Intent(Intent.ACTION_DIAL), resolveInfo("com.oem.phone"))
        shadowOf(pm).addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            resolveInfo("com.oem.messages")
        )
        shadowOf(pm).addResolveInfoForIntent(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            resolveInfo("com.oem.launcher")
        )
        shadowOf(pm).addResolveInfoForIntent(
            Intent(Settings.ACTION_SETTINGS),
            resolveInfo("com.oem.settings")
        )

        val excluded = packagesExcludedFromBlocking(context)
        assertTrue(excluded.contains("com.oem.phone"))
        assertTrue(excluded.contains("com.oem.messages"))
        assertTrue(excluded.contains("com.oem.launcher"))
        assertTrue(excluded.contains("com.oem.settings"))
    }

    private fun resolveInfo(packageName: String): ResolveInfo {
        return ResolveInfo().apply {
            activityInfo = ActivityInfo().apply {
                this.packageName = packageName
                name = "$packageName.Main"
                applicationInfo = ApplicationInfo().apply {
                    this.packageName = packageName
                }
            }
        }
    }
}
