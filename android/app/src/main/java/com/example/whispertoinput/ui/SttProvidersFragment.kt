package com.example.whispertoinput.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.datastore.preferences.core.edit
import com.example.whispertoinput.API_KEY
import com.example.whispertoinput.ENDPOINT
import com.example.whispertoinput.LANGUAGE_CODE
import com.example.whispertoinput.MODEL
import com.example.whispertoinput.R
import com.example.whispertoinput.SPEECH_TO_TEXT_BACKEND
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.SttProfile
import com.example.whispertoinput.dataStore
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class SttProvidersFragment : Fragment() {

    private lateinit var adapter: SttProfileAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_stt_providers, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = SttProfileAdapter(
            onSetDefault = { profile -> setDefault(profile) },
            onEdit = { profile -> editProfile(profile) },
            onDelete = { profile -> deleteProfile(profile) }
        )

        val rv = view.findViewById<RecyclerView>(R.id.rv_stt_profiles)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        view.findViewById<FloatingActionButton>(R.id.fab_add_stt).setOnClickListener {
            startActivity(Intent(requireContext(), SttProfileEditActivity::class.java))
        }

        val db = AppDatabase.getDatabase(requireContext())
        lifecycleScope.launch {
            db.sttProfileDao().getAll().collectLatest { profiles ->
                adapter.submitList(profiles)
            }
        }
    }

    private fun setDefault(profile: SttProfile) {
        val db = AppDatabase.getDatabase(requireContext())
        val ctx = requireContext()
        lifecycleScope.launch {
            db.sttProfileDao().clearDefaults()
            db.sttProfileDao().setDefault(profile.id)
            // Sync active profile to DataStore so IME can read it
            ctx.dataStore.edit { prefs ->
                prefs[SPEECH_TO_TEXT_BACKEND] = profile.backend
                prefs[ENDPOINT] = profile.endpoint
                prefs[API_KEY] = profile.apiKey
                prefs[MODEL] = profile.model
                prefs[LANGUAGE_CODE] = profile.languageCode
            }
            Toast.makeText(ctx, ctx.getString(R.string.profile_set_as_default, profile.name), Toast.LENGTH_SHORT).show()
        }
    }

    private fun editProfile(profile: SttProfile) {
        val intent = Intent(requireContext(), SttProfileEditActivity::class.java)
        intent.putExtra(SttProfileEditActivity.EXTRA_PROFILE_ID, profile.id)
        startActivity(intent)
    }

    private fun deleteProfile(profile: SttProfile) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_profile)
            .setMessage(getString(R.string.confirm_delete_profile, profile.name))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                val db = AppDatabase.getDatabase(requireContext())
                lifecycleScope.launch { db.sttProfileDao().delete(profile) }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}

class SttProfileAdapter(
    private val onSetDefault: (SttProfile) -> Unit,
    private val onEdit: (SttProfile) -> Unit,
    private val onDelete: (SttProfile) -> Unit
) : RecyclerView.Adapter<SttProfileAdapter.ViewHolder>() {

    private var items: List<SttProfile> = emptyList()

    fun submitList(list: List<SttProfile>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_stt_profile, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])
    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(profile: SttProfile) {
            itemView.findViewById<TextView>(R.id.tv_profile_name).text = profile.name
            itemView.findViewById<TextView>(R.id.tv_profile_backend).text = profile.backend
            itemView.findViewById<TextView>(R.id.tv_profile_model).text = profile.model

            val badge = itemView.findViewById<TextView>(R.id.tv_default_badge)
            badge.visibility = if (profile.isDefault) View.VISIBLE else View.GONE

            val starBtn = itemView.findViewById<ImageButton>(R.id.btn_set_default)
            starBtn.setImageResource(
                if (profile.isDefault) android.R.drawable.btn_star_big_on
                else android.R.drawable.btn_star_big_off
            )
            starBtn.setOnClickListener { onSetDefault(profile) }
            itemView.findViewById<ImageButton>(R.id.btn_edit).setOnClickListener { onEdit(profile) }
            itemView.findViewById<ImageButton>(R.id.btn_delete).setOnClickListener { onDelete(profile) }
        }
    }
}
