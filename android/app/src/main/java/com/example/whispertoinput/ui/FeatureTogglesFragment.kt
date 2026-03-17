package com.example.whispertoinput.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.Spinner
import android.widget.Switch
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.whispertoinput.ADD_TRAILING_SPACE
import com.example.whispertoinput.AUTO_PUNCTUATION_ENABLED
import com.example.whispertoinput.AUTO_RECORDING_START
import com.example.whispertoinput.AUTO_SWITCH_BACK
import com.example.whispertoinput.FILLER_REMOVAL_ENABLED
import com.example.whispertoinput.POSTPROCESSING
import com.example.whispertoinput.R
import com.example.whispertoinput.REPETITION_CLEANUP_ENABLED
import com.example.whispertoinput.TEXTOPS_POLISH_ENABLED
import com.example.whispertoinput.dataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FeatureTogglesFragment : Fragment() {

    private var isLoading = true

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_feature_toggles, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadSettings(view)
    }

    private fun loadSettings(view: View) {
        val context = requireContext()
        lifecycleScope.launch {
            val prefs = context.dataStore.data.first()

            isLoading = true

            view.findViewById<Switch>(R.id.switch_filler_removal).isChecked = prefs[FILLER_REMOVAL_ENABLED] ?: true
            view.findViewById<Switch>(R.id.switch_repetition_cleanup).isChecked = prefs[REPETITION_CLEANUP_ENABLED] ?: true
            view.findViewById<Switch>(R.id.switch_auto_punctuation).isChecked = prefs[AUTO_PUNCTUATION_ENABLED] ?: false
            view.findViewById<Switch>(R.id.switch_textops_polish).isChecked = prefs[TEXTOPS_POLISH_ENABLED] ?: false
            view.findViewById<Switch>(R.id.switch_auto_recording).isChecked = prefs[AUTO_RECORDING_START] ?: true
            view.findViewById<Switch>(R.id.switch_auto_switch_back).isChecked = prefs[AUTO_SWITCH_BACK] ?: false
            view.findViewById<Switch>(R.id.switch_trailing_space).isChecked = prefs[ADD_TRAILING_SPACE] ?: false

            val postprocessing = prefs[POSTPROCESSING] ?: context.getString(R.string.settings_option_no_conversion)
            val options = resources.getStringArray(R.array.settings_postprocessing_array)
            val idx = options.indexOf(postprocessing)
            val spinnerPostprocessing = view.findViewById<Spinner>(R.id.spinner_postprocessing)
            if (idx >= 0) spinnerPostprocessing.setSelection(idx)

            isLoading = false
            setupListeners(view)
        }
    }

    private fun setupListeners(view: View) {
        val context = requireContext()

        fun saveBool(key: Preferences.Key<Boolean>, value: Boolean) {
            lifecycleScope.launch {
                context.dataStore.edit { it[key] = value }
            }
        }

        view.findViewById<Switch>(R.id.switch_filler_removal).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(FILLER_REMOVAL_ENABLED, v)
        }
        view.findViewById<Switch>(R.id.switch_repetition_cleanup).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(REPETITION_CLEANUP_ENABLED, v)
        }
        view.findViewById<Switch>(R.id.switch_auto_punctuation).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(AUTO_PUNCTUATION_ENABLED, v)
        }
        view.findViewById<Switch>(R.id.switch_textops_polish).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(TEXTOPS_POLISH_ENABLED, v)
        }
        view.findViewById<Switch>(R.id.switch_auto_recording).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(AUTO_RECORDING_START, v)
        }
        view.findViewById<Switch>(R.id.switch_auto_switch_back).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(AUTO_SWITCH_BACK, v)
        }
        view.findViewById<Switch>(R.id.switch_trailing_space).setOnCheckedChangeListener { _, v ->
            if (!isLoading) saveBool(ADD_TRAILING_SPACE, v)
        }

        view.findViewById<Spinner>(R.id.spinner_postprocessing).onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>, v: View?, pos: Int, id: Long) {
                    if (isLoading) return
                    val value = parent.getItemAtPosition(pos).toString()
                    lifecycleScope.launch {
                        context.dataStore.edit { it[POSTPROCESSING] = value }
                    }
                }
                override fun onNothingSelected(parent: AdapterView<*>) {}
            }
    }
}
