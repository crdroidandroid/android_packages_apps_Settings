/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.settings.wifi.tether

import android.Manifest
import android.content.Context
import android.net.wifi.SoftApConfiguration
import androidx.preference.ListPreference
import com.android.settings.R
import com.android.settings.overlay.FeatureFactory.Companion.featureFactory
import com.android.settings.wifi.utils.wifiManager
import com.android.settings.wifi.utils.wifiSoftApConfig
import com.android.settingslib.datastore.KeyValueStore
import com.android.settingslib.datastore.KeyedDataObservable
import com.android.settingslib.datastore.Permissions
import com.android.settingslib.metadata.DiscreteStringValue
import com.android.settingslib.metadata.PersistentPreference
import com.android.settingslib.metadata.PreferenceChangeReason
import com.android.settingslib.metadata.PreferenceLifecycleContext
import com.android.settingslib.metadata.PreferenceLifecycleProvider
import com.android.settingslib.metadata.PreferenceSummaryProvider
import com.android.settingslib.metadata.ReadWritePermit
import com.android.settingslib.metadata.SensitivityLevel
import com.android.settingslib.preference.PreferenceBinding

class WifiHotspotAutoOffPreference :
    PersistentPreference<String>,
    PreferenceBinding,
    DiscreteStringValue,
    PreferenceSummaryProvider,
    PreferenceLifecycleProvider {

    override val key: String
        get() = KEY

    override val purpose: Int
        get() = R.string.wifi_tether_auto_turn_off_purpose

    override val title: Int
        get() = R.string.wifi_hotspot_auto_off_title

    override val values: Int
        get() = R.array.custom_timeout_values

    override val valuesDescription: Int
        get() = R.array.custom_timeout_entries

    override val valueType: Class<String>
        get() = String::class.javaObjectType

    override fun getUnitOfMeasurement() = "milliseconds"

    override fun createWidget(context: Context) = ListPreference(context)

    override fun onResume(context: PreferenceLifecycleContext) {
        context.notifyPreferenceChange(KEY)
    }

    override fun getSummary(context: Context): CharSequence? {
        val timeout = getTimeout(context)
        val index = context.resources.getStringArray(values).indexOf(timeout.toString())
        return if (timeout > 0 && index >= 0) {
            context.resources.getStringArray(valuesDescription)[index]
        } else {
            context.getString(R.string.wifi_hotspot_auto_off_summary)
        }
    }

    override fun getReadPermissions(context: Context) =
        Permissions.allOf(Manifest.permission.ACCESS_WIFI_STATE)

    override fun getWritePermissions(context: Context) =
        Permissions.allOf(Manifest.permission.TETHER_PRIVILEGED)

    override fun getReadPermit(context: Context, callingPid: Int, callingUid: Int) =
        ReadWritePermit.ALLOW

    override fun getWritePermit(context: Context, callingPid: Int, callingUid: Int) =
        ReadWritePermit.ALLOW

    override val supportsWrite = true

    override val sensitivityLevel
        get() = SensitivityLevel.NO_SENSITIVITY

    override fun storage(context: Context): KeyValueStore = Storage(context)

    @Suppress("UNCHECKED_CAST")
    private class Storage(private val context: Context) :
        KeyedDataObservable<String>(), KeyValueStore {

        private var needShutdownSecondarySap: Boolean = false

        init {
            featureFactory.wifiFeatureProvider.wifiHotspotRepository.let {
                if (it.isSpeedFeatureAvailable && it.isDualBand) {
                    needShutdownSecondarySap = true
                }
            }
        }

        override fun contains(key: String) = key == KEY && context.wifiManager != null

        override fun <T : Any> getValue(key: String, valueType: Class<T>) =
            getTimeout(context).toString() as T?

        override fun <T : Any> setValue(key: String, valueType: Class<T>, value: T?) {
            val timeout = (value as? String)?.toLongOrNull() ?: return

            context.wifiSoftApConfig?.let { currentConfig ->
                val newConfig = SoftApConfiguration.Builder(currentConfig).apply {
                    setAutoShutdownEnabled(timeout > 0)
                    if (timeout > 0) setShutdownTimeoutMillis(timeout)
                    if (needShutdownSecondarySap) {
                        setBridgedModeOpportunisticShutdownEnabled(timeout > 0)
                    }
                }.build()

                context.wifiSoftApConfig = newConfig
            }
            notifyChange(KEY, PreferenceChangeReason.VALUE)
        }
    }

    companion object {
        const val KEY = "wifi_tether_auto_turn_off"

        private fun getTimeout(context: Context): Long {
            val config = context.wifiSoftApConfig ?: return 0
            return if (config.isAutoShutdownEnabled) config.shutdownTimeoutMillis else 0
        }
    }
}
