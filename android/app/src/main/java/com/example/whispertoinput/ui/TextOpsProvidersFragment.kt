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
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.TextOpsProfile
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class TextOpsProvidersFragment : Fragment() {

    private lateinit var adapter: TextOpsProfileAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_textops_providers, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = TextOpsProfileAdapter(
            onSetDefault = { profile -> setDefault(profile) },
            onEdit = { profile -> editProfile(profile) },
            onDelete = { profile -> deleteProfile(profile) }
        )

        val rv = view.findViewById<RecyclerView>(R.id.rv_textops_profiles)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        view.findViewById<FloatingActionButton>(R.id.fab_add_textops).setOnClickListener {
            startActivity(Intent(requireContext(), TextOpsProfileEditActivity::class.java))
        }

        val db = AppDatabase.getDatabase(requireContext())
        lifecycleScope.launch {
            db.textOpsProfileDao().getAll().collectLatest { profiles ->
                adapter.submitList(profiles)
            }
        }
    }

    private fun setDefault(profile: TextOpsProfile) {
        val db = AppDatabase.getDatabase(requireContext())
        lifecycleScope.launch {
            db.textOpsProfileDao().clearDefaults()
            db.textOpsProfileDao().setDefault(profile.id)
            Toast.makeText(requireContext(), getString(R.string.profile_set_as_default, profile.name), Toast.LENGTH_SHORT).show()
        }
    }

    private fun editProfile(profile: TextOpsProfile) {
        val intent = Intent(requireContext(), TextOpsProfileEditActivity::class.java)
        intent.putExtra(TextOpsProfileEditActivity.EXTRA_PROFILE_ID, profile.id)
        startActivity(intent)
    }

    private fun deleteProfile(profile: TextOpsProfile) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_profile)
            .setMessage(getString(R.string.confirm_delete_profile, profile.name))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                val db = AppDatabase.getDatabase(requireContext())
                lifecycleScope.launch {
                    db.textOpsProfileDao().delete(profile)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}

class TextOpsProfileAdapter(
    private val onSetDefault: (TextOpsProfile) -> Unit,
    private val onEdit: (TextOpsProfile) -> Unit,
    private val onDelete: (TextOpsProfile) -> Unit
) : RecyclerView.Adapter<TextOpsProfileAdapter.ViewHolder>() {

    private var items: List<TextOpsProfile> = emptyList()

    fun submitList(list: List<TextOpsProfile>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_textops_profile, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(profile: TextOpsProfile) {
            itemView.findViewById<TextView>(R.id.tv_profile_name).text = profile.name
            itemView.findViewById<TextView>(R.id.tv_profile_model).text = profile.model
            itemView.findViewById<TextView>(R.id.tv_profile_endpoint).text = profile.endpoint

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
