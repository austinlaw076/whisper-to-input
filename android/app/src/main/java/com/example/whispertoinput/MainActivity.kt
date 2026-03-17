/*
 * This file is part of Whisper To Input, see <https://github.com/j3soon/whisper-to-input>.
 *
 * Copyright (c) 2023-2025 Yan-Bin Diau, Johnson Sun
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but
 * WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */

package com.example.whispertoinput

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import androidx.core.app.ActivityCompat
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.fragment.app.Fragment
import com.example.whispertoinput.ui.DictionaryFragment
import com.example.whispertoinput.ui.FeatureTogglesFragment
import com.example.whispertoinput.ui.OverviewFragment
import com.example.whispertoinput.ui.SttProvidersFragment
import com.example.whispertoinput.ui.TextOpsProvidersFragment
import com.google.android.material.bottomnavigation.BottomNavigationView

// 200 and 201 are an arbitrary values, as long as they do not conflict with each other
private const val MICROPHONE_PERMISSION_REQUEST_CODE = 200
private const val NOTIFICATION_PERMISSION_REQUEST_CODE = 201

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

// DataStore keys used by IME and settings
val SPEECH_TO_TEXT_BACKEND = stringPreferencesKey("speech-to-text-backend")
val ENDPOINT = stringPreferencesKey("endpoint")
val LANGUAGE_CODE = stringPreferencesKey("language-code")
val API_KEY = stringPreferencesKey("api-key")
val MODEL = stringPreferencesKey("model")
val AUTO_RECORDING_START = booleanPreferencesKey("is-auto-recording-start")
val AUTO_SWITCH_BACK = booleanPreferencesKey("auto-switch-back")
val ADD_TRAILING_SPACE = booleanPreferencesKey("add-trailing-space")
val POSTPROCESSING = stringPreferencesKey("postprocessing")

// Post-processing toggle keys
val FILLER_REMOVAL_ENABLED = booleanPreferencesKey("filler-removal-enabled")
val REPETITION_CLEANUP_ENABLED = booleanPreferencesKey("repetition-cleanup-enabled")
val AUTO_PUNCTUATION_ENABLED = booleanPreferencesKey("auto-punctuation-enabled")
val TEXTOPS_POLISH_ENABLED = booleanPreferencesKey("textops-polish-enabled")

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        supportActionBar?.title = getString(R.string.app_name)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        bottomNav.setBackgroundColor(resources.getColor(R.color.theme_rich_black, theme))

        // Show overview by default
        if (savedInstanceState == null) {
            showFragment(OverviewFragment())
        }

        bottomNav.setOnItemSelectedListener { item ->
            val fragment: Fragment = when (item.itemId) {
                R.id.nav_overview -> OverviewFragment()
                R.id.nav_stt_providers -> SttProvidersFragment()
                R.id.nav_textops -> TextOpsProvidersFragment()
                R.id.nav_dictionary -> DictionaryFragment()
                R.id.nav_toggles -> FeatureTogglesFragment()
                else -> OverviewFragment()
            }
            showFragment(fragment)
            true
        }

        checkPermissions()
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }

    private fun checkPermissions() {
        val permissionsToRequest = mutableListOf<Pair<String, Int>>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_DENIED) {
            permissionsToRequest.add(Pair(Manifest.permission.RECORD_AUDIO, MICROPHONE_PERMISSION_REQUEST_CODE))
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_DENIED) {
            permissionsToRequest.add(Pair(Manifest.permission.POST_NOTIFICATIONS, NOTIFICATION_PERMISSION_REQUEST_CODE))
        }
        for ((permission, code) in permissionsToRequest) {
            ActivityCompat.requestPermissions(this, arrayOf(permission), code)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val msg = when (requestCode) {
            MICROPHONE_PERMISSION_REQUEST_CODE -> getString(R.string.mic_permission_required)
            NOTIFICATION_PERMISSION_REQUEST_CODE -> getString(R.string.notification_permission_required)
            else -> return
        }
        for (result in grantResults) {
            if (result != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                return
            }
        }
    }
}
