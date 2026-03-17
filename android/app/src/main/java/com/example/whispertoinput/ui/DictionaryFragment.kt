package com.example.whispertoinput.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.whispertoinput.R
import com.example.whispertoinput.data.AppDatabase
import com.example.whispertoinput.data.DictionaryEntry
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DictionaryFragment : Fragment() {

    private lateinit var adapter: DictionaryAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.fragment_dictionary, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = DictionaryAdapter(
            onEdit = { entry -> editEntry(entry) },
            onDelete = { entry -> deleteEntry(entry) }
        )

        val rv = view.findViewById<RecyclerView>(R.id.rv_dictionary)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        view.findViewById<FloatingActionButton>(R.id.fab_add_entry).setOnClickListener {
            startActivity(Intent(requireContext(), DictionaryEntryEditActivity::class.java))
        }

        val db = AppDatabase.getDatabase(requireContext())
        lifecycleScope.launch {
            db.dictionaryEntryDao().getAll().collectLatest { entries ->
                adapter.submitList(entries)
            }
        }
    }

    private fun editEntry(entry: DictionaryEntry) {
        val intent = Intent(requireContext(), DictionaryEntryEditActivity::class.java)
        intent.putExtra(DictionaryEntryEditActivity.EXTRA_ENTRY_ID, entry.id)
        startActivity(intent)
    }

    private fun deleteEntry(entry: DictionaryEntry) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_entry)
            .setMessage(getString(R.string.confirm_delete_entry, entry.term))
            .setPositiveButton(R.string.btn_delete) { _, _ ->
                val db = AppDatabase.getDatabase(requireContext())
                lifecycleScope.launch {
                    db.dictionaryEntryDao().delete(entry)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}

class DictionaryAdapter(
    private val onEdit: (DictionaryEntry) -> Unit,
    private val onDelete: (DictionaryEntry) -> Unit
) : RecyclerView.Adapter<DictionaryAdapter.ViewHolder>() {

    private var items: List<DictionaryEntry> = emptyList()

    fun submitList(list: List<DictionaryEntry>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_dictionary_entry, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount() = items.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(entry: DictionaryEntry) {
            val tvType = itemView.findViewById<TextView>(R.id.tv_type_badge)
            val tvTerm = itemView.findViewById<TextView>(R.id.tv_term)
            val tvReplacement = itemView.findViewById<TextView>(R.id.tv_replacement)

            tvTerm.text = entry.term

            when (entry.type) {
                DictionaryEntry.TYPE_KEEP -> {
                    tvType.text = "KEEP"
                    tvType.setTextColor(0xFF4CAF50.toInt())
                    tvReplacement.visibility = View.GONE
                }
                DictionaryEntry.TYPE_REPLACE -> {
                    tvType.text = "REPLACE"
                    tvType.setTextColor(0xFFFF9800.toInt())
                    tvReplacement.text = "→ ${entry.replacement}"
                    tvReplacement.visibility = View.VISIBLE
                }
                DictionaryEntry.TYPE_PREFERRED -> {
                    tvType.text = "PREFERRED"
                    tvType.setTextColor(0xFF2196F3.toInt())
                    tvReplacement.visibility = View.GONE
                }
            }

            itemView.findViewById<ImageButton>(R.id.btn_edit).setOnClickListener { onEdit(entry) }
            itemView.findViewById<ImageButton>(R.id.btn_delete).setOnClickListener { onDelete(entry) }
        }
    }
}
