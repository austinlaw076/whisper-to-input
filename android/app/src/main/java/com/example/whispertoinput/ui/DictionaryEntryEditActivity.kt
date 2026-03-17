package com.example.whispertoinput.ui

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.DictionaryEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DictionaryEntryEditActivity : AppCompatActivity() {

    private var entryId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dictionary_entry_edit)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        entryId = intent.getLongExtra(EXTRA_ENTRY_ID, -1L)
        supportActionBar?.title = if (entryId == -1L)
            getString(R.string.dict_add_entry)
        else
            getString(R.string.dict_edit_entry)

        val spinner = findViewById<Spinner>(R.id.spinner_type)
        val labelReplacement = findViewById<TextView>(R.id.label_replacement)
        val etReplacement = findViewById<EditText>(R.id.et_replacement)

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, pos: Int, id: Long) {
                val types = resources.getStringArray(R.array.dict_type_array)
                val isReplace = types[pos] == getString(R.string.dict_type_replace)
                labelReplacement.visibility = if (isReplace) View.VISIBLE else View.GONE
                etReplacement.visibility = if (isReplace) View.VISIBLE else View.GONE
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }

        if (entryId != -1L) loadEntry()

        findViewById<Button>(R.id.btn_save).setOnClickListener { saveEntry() }
    }

    private fun loadEntry() {
        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            val list = db.dictionaryEntryDao().getAll().first()
            val entry = list.find { it.id == entryId } ?: return@launch
            val spinner = findViewById<Spinner>(R.id.spinner_type)
            val types = resources.getStringArray(R.array.dict_type_array)
            val typeName = when (entry.type) {
                DictionaryEntry.TYPE_KEEP -> getString(R.string.dict_type_keep)
                DictionaryEntry.TYPE_REPLACE -> getString(R.string.dict_type_replace)
                DictionaryEntry.TYPE_PREFERRED -> getString(R.string.dict_type_preferred)
                else -> getString(R.string.dict_type_keep)
            }
            spinner.setSelection(types.indexOf(typeName).coerceAtLeast(0))
            findViewById<EditText>(R.id.et_term).setText(entry.term)
            if (entry.type == DictionaryEntry.TYPE_REPLACE) {
                findViewById<EditText>(R.id.et_replacement).setText(entry.replacement)
            }
        }
    }

    private fun saveEntry() {
        val types = resources.getStringArray(R.array.dict_type_array)
        val selectedType = types[findViewById<Spinner>(R.id.spinner_type).selectedItemPosition]
        val type = when (selectedType) {
            getString(R.string.dict_type_keep) -> DictionaryEntry.TYPE_KEEP
            getString(R.string.dict_type_replace) -> DictionaryEntry.TYPE_REPLACE
            getString(R.string.dict_type_preferred) -> DictionaryEntry.TYPE_PREFERRED
            else -> DictionaryEntry.TYPE_KEEP
        }

        val term = findViewById<EditText>(R.id.et_term).text.toString().trim()
        if (term.isEmpty()) {
            Toast.makeText(this, R.string.error_term_required, Toast.LENGTH_SHORT).show()
            return
        }

        val replacement = if (type == DictionaryEntry.TYPE_REPLACE)
            findViewById<EditText>(R.id.et_replacement).text.toString().trim()
        else ""

        val entry = DictionaryEntry(
            id = if (entryId == -1L) 0 else entryId,
            type = type, term = term, replacement = replacement
        )

        val db = AppDatabase.getDatabase(this)
        lifecycleScope.launch {
            if (entryId == -1L) db.dictionaryEntryDao().insert(entry)
            else db.dictionaryEntryDao().update(entry)
            Toast.makeText(this@DictionaryEntryEditActivity, R.string.successfully_set, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return super.onOptionsItemSelected(item)
    }

    companion object {
        const val EXTRA_ENTRY_ID = "entry_id"
    }
}
