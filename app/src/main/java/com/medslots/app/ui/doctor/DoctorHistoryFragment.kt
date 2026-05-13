package com.medslots.app.ui.doctor

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.adapters.PatientHistoryAdapter
import com.medslots.app.services.FirestoreService
import kotlinx.coroutines.*

class DoctorHistoryFragment : Fragment() {
    private val firestoreService = FirestoreService()
    private lateinit var adapter: PatientHistoryAdapter
    private val allHistory = mutableListOf<Map<String, Any?>>()
    private val filteredHistory = mutableListOf<Map<String, Any?>>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_doctor_history, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PatientHistoryAdapter(filteredHistory)
        view.findViewById<RecyclerView>(R.id.rvHistory).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = this@DoctorHistoryFragment.adapter
        }

        view.findViewById<EditText>(R.id.etSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { filterHistory(s.toString()) }
        })

        loadHistory()
    }

    private fun loadHistory() {
        val doctorId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        view?.findViewById<ProgressBar>(R.id.progressBar)?.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            val history = try { firestoreService.getDoctorHistory(doctorId) } catch (_: Exception) { emptyList() }
            withContext(Dispatchers.Main) {
                try {
                    allHistory.clear()
                    allHistory.addAll(history)
                    filteredHistory.clear()
                    filteredHistory.addAll(history)
                    adapter.notifyDataSetChanged()
                    view?.findViewById<ProgressBar>(R.id.progressBar)?.visibility = View.GONE
                    view?.findViewById<TextView>(R.id.tvRecordCount)?.text = "Total Records: ${filteredHistory.size}"
                    updateEmptyState()
                } catch (_: Exception) {}
            }
        }
    }

    private fun filterHistory(query: String) {
        filteredHistory.clear()
        if (query.isEmpty()) {
            filteredHistory.addAll(allHistory)
        } else {
            val q = query.lowercase()
            filteredHistory.addAll(allHistory.filter {
                (it["patientName"]?.toString()?.lowercase()?.contains(q) == true) ||
                (it["patientContact"]?.toString()?.lowercase()?.contains(q) == true) ||
                (it["diagnosis"]?.toString()?.lowercase()?.contains(q) == true)
            })
        }
        adapter.notifyDataSetChanged()
        view?.findViewById<TextView>(R.id.tvRecordCount)?.text = "Total Records: ${filteredHistory.size}"
        updateEmptyState()
    }

    private fun updateEmptyState() {
        val empty = view?.findViewById<View>(R.id.emptyState)
        val rv = view?.findViewById<RecyclerView>(R.id.rvHistory)
        if (filteredHistory.isEmpty()) {
            empty?.visibility = View.VISIBLE
            rv?.visibility = View.GONE
        } else {
            empty?.visibility = View.GONE
            rv?.visibility = View.VISIBLE
        }
    }
}
