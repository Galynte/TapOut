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
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager

/**
 * Packages that must stay off the block list so Select All cannot lock the user
 * out of calling, messaging, Settings, or the launcher. Hardcoded names cover
 * common OEM apps; the current default dialer, SMS app, home app, and Settings
 * activity are resolved at runtime because those packages vary by device.
 */
internal fun packagesExcludedFromBlocking(context: Context): Set<String> {
    val excluded = mutableSetOf(
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.dialer",
        "com.sonyericsson.android.socialphonebook",
        "com.android.systemui",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging"
    )

    val pm = context.packageManager
    defaultPackageFor(pm, Intent(Intent.ACTION_DIAL))?.let { excluded.add(it) }
    defaultPackageFor(
        pm,
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
    )?.let { excluded.add(it) }
    defaultPackageFor(
        pm,
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    )?.let { excluded.add(it) }
    defaultPackageFor(pm, Intent(Settings.ACTION_SETTINGS))?.let { excluded.add(it) }

    runCatching {
        context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
    }.getOrNull()?.let { excluded.add(it) }
    runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
        ?.let { excluded.add(it) }

    return excluded
}

private fun defaultPackageFor(pm: PackageManager, intent: Intent): String? {
    return pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo
        ?.packageName
        ?.takeIf { it != "android" }
}
