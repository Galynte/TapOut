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

import android.app.usage.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ForegroundAppTest {

    @Test
    fun resumedPackageWinsOverAnEarlierOne() {
        var current: String? = null
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_RESUMED, "com.blocked")
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_PAUSED, "com.blocked")
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_RESUMED, "com.launcher")
        assertEquals("com.launcher", current)
    }

    @Test
    fun leavingTheForegroundClearsThatPackage() {
        var current: String? = applyForegroundUsageEvent(
            null,
            UsageEvents.Event.ACTIVITY_RESUMED,
            "com.blocked"
        )
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_PAUSED, "com.blocked")
        assertNull(current)
    }

    @Test
    fun pauseOfADifferentPackageDoesNotClearTheForeground() {
        var current: String? = applyForegroundUsageEvent(
            null,
            UsageEvents.Event.ACTIVITY_RESUMED,
            "com.blocked"
        )
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_PAUSED, "com.other")
        assertEquals("com.blocked", current)
    }

    @Test
    @Suppress("DEPRECATION")
    fun moveToForegroundIsTreatedAsResumeOnOlderApis() {
        val current = applyForegroundUsageEvent(
            null,
            UsageEvents.Event.MOVE_TO_FOREGROUND,
            "com.blocked"
        )
        assertEquals("com.blocked", current)
    }

    @Test
    fun lastUsedRankingWouldHaveKeptTheBlockedApp() {
        // queryUsageStats picks max lastTimeUsed. After leaving a blocked app
        // for the launcher, that ranking still returns the blocked package.
        // UsageEvents must return the launcher instead.
        var current: String? = null
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_RESUMED, "com.blocked")
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_PAUSED, "com.blocked")
        current = applyForegroundUsageEvent(current, UsageEvents.Event.ACTIVITY_RESUMED, "com.android.launcher")
        assertEquals("com.android.launcher", current)
    }
}
