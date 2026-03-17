package com.example.whispertoinput.ui

import android.os.Bundle
import android.view.MenuItem
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.TextOpsProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TextOpsProfileEditActivity : AppCompatActivity() {

    private var profileId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_textops_profile_edit)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        profileId = intent.getLongExtra(EXTRA_PROFILE_ID, -1L)
        supportActionBar?.title = if (profileId == -1L)
            getString(R.string.textops_add_profile)
        else
            getString(R.string.textops_edit_profile)

        // Set sensible defaults for new profiles
        if (profileId == -1L) {
            findViewById<EditText>(R.id.et_endpoint).setText("https://api.openai.com/v1/chat/completions")
            findViewById<EditText>(R.id.et_model).setText("gpt-4o-mini")
            findViewById<EditText>(R.id.et_system_prompt).setText(
                "You are a helpful writing assistant. When given text and an editing command, return only the edited text without any preamble or explanation."
            )
        } else {
            loadProfile()
        }

        findViewById<Button>(R.id.btn_save).setOnClickListener { saveProfile() }
    }

    private fun loadProfile() {
        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            val list = db.textOpsProfileDao().getAll().first()
            val profile = list.find { it.id == profileId } ?: return@launch
            findViewById<EditText>(R.id.et_name).setText(profile.name)
            findViewById<EditText>(R.id.et_endpoint).setText(profile.endpoint)
            findViewById<EditText>(R.id.et_api_key).setText(profile.apiKey)
            findViewById<EditText>(R.id.et_model).setText(profile.model)
            findViewById<EditText>(R.id.et_system_prompt).setText(profile.systemPrompt)
        }
    }

    private fun saveProfile() {
        val name = findViewById<EditText>(R.id.et_name).text.toString().trim()
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.error_name_required, Toast.LENGTH_SHORT).show()
            return
        }

        val endpoint = findViewById<EditText>(R.id.et_endpoint).text.toString().trim()
        val apiKey = findViewById<EditText>(R.id.et_api_key).text.toString().trim()
        val model = findViewById<EditText>(R.id.et_model).text.toString().trim()
        val systemPrompt = findViewById<EditText>(R.id.et_system_prompt).text.toString().trim()

        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            if (profileId == -1L) {
                val newId = db.textOpsProfileDao().insert(
                    TextOpsProfile(name = name, endpoint = endpoint, apiKey = apiKey,
                        model = model, systemPrompt = systemPrompt)
                )
                if (db.textOpsProfileDao().count() == 1) {
                    db.textOpsProfileDao().setDefault(newId)
                }
            } else {
                val existing = db.textOpsProfileDao().getDefault()
                db.textOpsProfileDao().update(
                    TextOpsProfile(id = profileId, name = name, endpoint = endpoint,
                        apiKey = apiKey, model = model, systemPrompt = systemPrompt,
                        isDefault = existing?.id == profileId)
                )
            }
            Toast.makeText(this@TextOpsProfileEditActivity, R.string.successfully_set, Toast.LENGTH_SHORT).show()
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
