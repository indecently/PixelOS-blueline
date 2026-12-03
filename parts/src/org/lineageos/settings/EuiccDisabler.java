/*
 * Copyright (C) 2021 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;
import android.telephony.UiccSlotInfo;
import android.telephony.euicc.EuiccManager;
import android.util.Log;

import java.util.List;

class EuiccDisabler {
    private static final String TAG = "GoogleParts";
    private static final String[] EUICC_DEPENDENCIES = new String[]{
        "com.google.android.gms",
        "com.google.android.gsf"
    };
    private static final String[] EUICC_PACKAGES = new String[]{
        "com.google.android.euicc",
        "com.google.euiccpixel",
        "com.google.android.ims"
    };

    private static boolean isInstalledAndEnabled(PackageManager pm, String pkgName) {
        try {
            PackageInfo info = pm.getPackageInfo(pkgName, 0);
            Log.d(TAG, "package " + pkgName + " installed, " +
                       "enabled = " + info.applicationInfo.enabled);
            return info.applicationInfo.enabled;
        } catch (PackageManager.NameNotFoundException e) {
            Log.d(TAG, "package " + pkgName + " is not installed");
            return false;
        }
    }

    private static boolean shouldDisable(PackageManager pm) {
        for (String dep : EUICC_DEPENDENCIES) {
            if (!isInstalledAndEnabled(pm, dep)) {
                // Disable if any of the dependencies are disabled
                return true;
            }
        }
        return false;
    }

    public static void enableOrDisableEuicc(Context context) {
        PackageManager pm = context.getPackageManager();
        boolean disable = shouldDisable(pm);
        int flag = disable
            ? PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            : PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
        for (String pkg : EUICC_PACKAGES) {
            pm.setApplicationEnabledSetting(pkg, flag, 0);
        }
        if (!disable) {
            ensureEuiccSlotActive(context);
        }
    }

    private static void ensureEuiccSlotActive(Context context) {
        TelephonyManager tm = context.getSystemService(TelephonyManager.class);
        if (tm == null || tm.getSupportedModemCount() != 1) {
            return;
        }
        UiccSlotInfo[] slots = tm.getUiccSlotsInfo();
        if (slots == null || slots.length < 2) {
            return;
        }
        boolean euiccPresentInactive = slots[0].getIsEuicc()
                && slots[0].getCardStateInfo() == UiccSlotInfo.CARD_STATE_INFO_PRESENT
                && !slots[0].getPorts().isEmpty()
                && !slots[0].getPorts().iterator().next().isActive();
        boolean psimAbsent = !slots[1].getIsEuicc()
                && slots[1].getCardStateInfo() == UiccSlotInfo.CARD_STATE_INFO_ABSENT;
        if (euiccPresentInactive && psimAbsent) {
            boolean ok = tm.switchSlots(new int[]{0});
            Log.i(TAG, "Switched single-SIM logical slot 0 to eUICC (physical slot 0): " + ok);
            if (ok) {
                new Handler(Looper.getMainLooper()).postDelayed(
                        () -> enableEuiccProfileIfNeeded(context.getApplicationContext()), 5000);
            }
        }
    }

    private static void enableEuiccProfileIfNeeded(Context context) {
        SubscriptionManager sm = context.getSystemService(SubscriptionManager.class);
        EuiccManager em = context.getSystemService(EuiccManager.class);
        if (sm == null || em == null || !em.isEnabled()) {
            return;
        }
        List<SubscriptionInfo> activeSubs = sm.getActiveSubscriptionInfoList();
        if (activeSubs != null && !activeSubs.isEmpty()) {
            return;
        }
        List<SubscriptionInfo> accessibleSubs = sm.getAccessibleSubscriptionInfoList();
        if (accessibleSubs == null || accessibleSubs.isEmpty()) {
            return;
        }
        for (SubscriptionInfo sub : accessibleSubs) {
            if (sub.isEmbedded()) {
                Log.i(TAG, "Auto-enabling eSIM profile subId=" + sub.getSubscriptionId());
                PendingIntent callback = PendingIntent.getBroadcast(
                        context, 0, new Intent("org.lineageos.settings.EUICC_SWITCH"),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                em.switchToSubscription(sub.getSubscriptionId(), callback);
                return;
            }
        }
    }
}
