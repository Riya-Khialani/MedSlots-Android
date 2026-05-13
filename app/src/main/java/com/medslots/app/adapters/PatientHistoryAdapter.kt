package com.medslots.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.medslots.app.R

class PatientHistoryAdapter(
    private val items: List<Map<String, Any?>>
) : RecyclerView.Adapter<PatientHistoryAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvHistoryName)
        val tvDate: TextView = view.findViewById(R.id.tvHistoryDate)
        val tvDiagnosis: TextView = view.findViewById(R.id.tvHistoryDiagnosis)
        val tvStatus: TextView = view.findViewById(R.id.tvHistoryStatus)
        val expandedLayout: LinearLayout = view.findViewById(R.id.expandedLayout)
        val tvDetailContact: TextView = view.findViewById(R.id.tvDetailContact)
        val tvDetailTime: TextView = view.findViewById(R.id.tvDetailTime)
        val tvDetailClinic: TextView = view.findViewById(R.id.tvDetailClinic)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_patient_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.tvName.text = (item["patientName"] ?: item["name"] ?: "Unknown Patient").toString()
        holder.tvDate.text = "Date: ${item["date"] ?: item["completedDate"] ?: "N/A"}"
        holder.tvDiagnosis.text = "Diagnosis: ${item["diagnosis"] ?: item["illness"] ?: "General Checkup"}"
        holder.tvStatus.text = "Completed"

        holder.tvDetailContact.text = "Contact: ${item["patientContact"] ?: item["contact"] ?: "N/A"}"
        holder.tvDetailTime.text = "Time: ${item["appointmentTime"] ?: item["time"] ?: "N/A"}"
        holder.tvDetailClinic.text = "Clinic: ${item["clinicName"] ?: "N/A"}"

        holder.expandedLayout.visibility = View.GONE

        holder.itemView.setOnClickListener {
            holder.expandedLayout.visibility =
                if (holder.expandedLayout.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }

    override fun getItemCount() = items.size
}
