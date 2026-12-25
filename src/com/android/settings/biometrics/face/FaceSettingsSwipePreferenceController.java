/*
 * SPDX-FileCopyrightText: 2020 ResurrectionRemix
 * SPDX-FileCopyrightText: 2026 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.biometrics.face;

import android.content.Context;
import android.hardware.face.FaceManager;
import android.os.UserManager;
import android.provider.Settings;

import androidx.preference.Preference;

import com.android.settings.Utils;

/**
 * Preference controller that controls whether face unlock on the lockscreen only starts after
 * swiping up, so that e.g. a pop-up camera does not come out on its own.
 */
public class FaceSettingsSwipePreferenceController extends FaceSettingsPreferenceController {

    private final FaceManager mFaceManager;
    private final UserManager mUserManager;

    public FaceSettingsSwipePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
        mFaceManager = Utils.getFaceManagerOrNull(context);
        mUserManager = context.getSystemService(UserManager.class);
    }

    @Override
    public boolean isChecked() {
        // Only offered on devices that enable it by default, see getAvailabilityStatus()
        return Settings.Secure.getIntForUser(mContext.getContentResolver(),
                Settings.Secure.FACE_UNLOCK_ALWAYS_REQUIRE_SWIPE, 1, getUserId()) != 0;
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        Settings.Secure.putIntForUser(mContext.getContentResolver(),
                Settings.Secure.FACE_UNLOCK_ALWAYS_REQUIRE_SWIPE, isChecked ? 1 : 0, getUserId());
        return true;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        preference.setEnabled(FaceSettings.isFaceHardwareDetected(mContext)
                && mFaceManager.hasEnrolledTemplates(getUserId()));
    }

    @Override
    public int getAvailabilityStatus() {
        if (!mContext.getResources().getBoolean(
                com.android.internal.R.bool.config_faceAuthOnSecurityView)
                || mUserManager.isManagedProfile(getUserId())
                || mFaceManager == null || !mFaceManager.isHardwareDetected()) {
            return UNSUPPORTED_ON_DEVICE;
        }
        return mFaceManager.hasEnrolledTemplates(getUserId())
                ? AVAILABLE : DISABLED_DEPENDENT_SETTING;
    }
}
