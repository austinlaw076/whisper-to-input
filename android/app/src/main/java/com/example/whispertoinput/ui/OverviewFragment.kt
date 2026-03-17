package com.example.whispertoinput.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import kotlinx.coroutines.launch

class OverviewFragment : Fragment() {

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_overview, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<Button>(R.id.btn_open_ime_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        view.findViewById<Button>(R.id.btn_grant_microphone).setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            intent.data = android.net.Uri.fromParts("package", requireContext().packageName, null)
            startActivity(intent)
        }

        view.findViewById<Button>(R.id.btn_enable_ime).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val view = view ?: return

        // Check mic permission
        val micGranted = ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val tvMic = view.findViewById<TextView>(R.id.tv_mic_permission)
        tvMic.text = if (micGranted)
            getString(R.string.permission_mic_granted)
        else
            getString(R.string.permission_mic_denied)

        val btnGrant = view.findViewById<Button>(R.id.btn_grant_mic)
        btnGrant.visibility = if (micGranted) View.GONE else View.VISIBLE

        // Load active profiles
        val db = AppDatabase.getDatabase(requireContext())
        lifecycleScope.launch {
            val sttProfile = db.sttProfileDao().getDefault()
            val textOpsProfile = db.textOpsProfileDao().getDefault()

            view.findViewById<TextView>(R.id.tv_active_stt).text =
                sttProfile?.let { "${it.name} (${it.backend})" } ?: getString(R.string.overview_no_profile)

            view.findViewById<TextView>(R.id.tv_active_textops).text =
                textOpsProfile?.let { "${it.name} (${it.model})" } ?: getString(R.string.overview_no_profile)
        }
    }
}
