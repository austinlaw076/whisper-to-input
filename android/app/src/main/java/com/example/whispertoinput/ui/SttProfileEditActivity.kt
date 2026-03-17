package com.example.whispertoinput.ui

import android.os.Bundle
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.SttProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SttProfileEditActivity : AppCompatActivity() {

    private var profileId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_stt_profile_edit)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        profileId = intent.getLongExtra(EXTRA_PROFILE_ID, -1L)
        supportActionBar?.title = if (profileId == -1L)
            getString(R.string.stt_add_profile)
        else
            getString(R.string.stt_edit_profile)

        if (profileId != -1L) loadProfile()

        findViewById<Button>(R.id.btn_save).setOnClickListener { saveProfile() }
    }

    private fun loadProfile() {
        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            val list = db.sttProfileDao().getAll().first()
            val profile = list.find { it.id == profileId } ?: return@launch
            val spinnerBackend = findViewById<Spinner>(R.id.spinner_backend)
            val backends = resources.getStringArray(R.array.settings_speech_to_text_backend_array)
            val idx = backends.indexOf(profile.backend)
            if (idx >= 0) spinnerBackend.setSelection(idx)
            findViewById<EditText>(R.id.et_name).setText(profile.name)
            findViewById<EditText>(R.id.et_endpoint).setText(profile.endpoint)
            findViewById<EditText>(R.id.et_api_key).setText(profile.apiKey)
            findViewById<EditText>(R.id.et_model).setText(profile.model)
            findViewById<EditText>(R.id.et_language).setText(profile.languageCode)
        }
    }

    private fun saveProfile() {
        val name = findViewById<EditText>(R.id.et_name).text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.error_name_required, Toast.LENGTH_SHORT).show()
            return
        }

        val backend = findViewById<Spinner>(R.id.spinner_backend).selectedItem.toString()
        val endpoint = findViewById<EditText>(R.id.et_endpoint).text.toString().trim()
        val apiKey = findViewById<EditText>(R.id.et_api_key).text.toString().trim()
        val model = findViewById<EditText>(R.id.et_model).text.toString().trim()
        val language = findViewById<EditText>(R.id.et_language).text.toString().trim()

        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            if (profileId == -1L) {
                val newId = db.sttProfileDao().insert(
                    SttProfile(name = name, backend = backend, endpoint = endpoint,
                        apiKey = apiKey, model = model, languageCode = language)
                )
                if (db.sttProfileDao().count() == 1) {
                    db.sttProfileDao().setDefault(newId)
                }
            } else {
                val existing = db.sttProfileDao().getDefault()
                db.sttProfileDao().update(
                    SttProfile(id = profileId, name = name, backend = backend,
                        endpoint = endpoint, apiKey = apiKey, model = model,
                        languageCode = language, isDefault = existing?.id == profileId)
                )
            }
            Toast.makeText(this@SttProfileEditActivity, R.string.successfully_set, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
    }
}
