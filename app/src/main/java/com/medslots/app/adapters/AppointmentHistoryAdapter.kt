package com.medslots.app.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.medslots.app.R

data class HistoryItem(
    val id: String,
    val doctorName: String,
    val clinicName: String,
    val specialization: String,
    val location: String,
    val date: String,
    val dayOfWeek: String,
    val time: String,
    val status: String,
    val bookedOn: String,
    val isFirstOfDate: Boolean,
    val rawData: Map<String, Any?> = emptyMap()
)

class AppointmentHistoryAdapter(
    private val items: List<HistoryItem>,
    private val onShare: (HistoryItem) -> Unit,
    private val onClick: (HistoryItem) -> Unit
) : RecyclerView.Adapter<AppointmentHistoryAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val layoutDateHeader: View = view.findViewById(R.id.layoutDateHeader)
        val tvDateHeader: TextView = view.findViewById(R.id.tvDateHeader)
        val tvDoctorName: TextView = view.findViewById(R.id.tvDoctorName)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvSpecialization: TextView = view.findViewById(R.id.tvSpecialization)
        val tvClinicName: TextView = view.findViewById(R.id.tvClinicName)
        val tvLocation: TextView = view.findViewById(R.id.tvLocation)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvBookedOn: TextView = view.findViewById(R.id.tvBookedOn)
        val btnShare: ImageView = view.findViewById(R.id.btnShare)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_appointment_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]

        // Date header
        if (item.isFirstOfDate) {
            holder.layoutDateHeader.visibility = View.VISIBLE
            holder.tvDateHeader.text = "${item.dayOfWeek}, ${item.date}"
        } else {
            holder.layoutDateHeader.visibility = View.GONE
        }

        holder.tvDoctorName.text = item.doctorName
        holder.tvClinicName.text = item.clinicName
        holder.tvTime.text = item.time
        holder.tvBookedOn.text = "Booked on: ${item.bookedOn}"

        // Specialization
        if (item.specialization.isNotEmpty()) {
            holder.tvSpecialization.visibility = View.VISIBLE
            holder.tvSpecialization.text = item.specialization
        } else {
            holder.tvSpecialization.visibility = View.GONE
        }

        // Location
        if (item.location.isNotEmpty()) {
            holder.tvLocation.visibility = View.VISIBLE
            holder.tvLocation.text = item.location
        } else {
            holder.tvLocation.visibility = View.GONE
        }

        // Status badge
        val statusColor = when (item.status.lowercase()) {
            "completed", "done" -> Color.parseColor("#4CAF50")
            "cancelled" -> Color.parseColor("#F44336")
            "rescheduled" -> Color.parseColor("#FF9800")
            else -> Color.parseColor("#2196F3")
        }
        val statusBgColor = when (item.status.lowercase()) {
            "completed", "done" -> Color.parseColor("#C8E6C9")
            "cancelled" -> Color.parseColor("#FFCDD2")
            "rescheduled" -> Color.parseColor("#FFE0B2")
            else -> Color.parseColor("#BBDEFB")
        }
        holder.tvStatus.text = item.status
        holder.tvStatus.setTextColor(statusColor)
        holder.tvStatus.setBackgroundColor(statusBgColor)

        holder.btnShare.setOnClickListener { onShare(item) }
        holder.itemView.setOnClickListener { onClick(item) }
    }

    override fun getItemCount() = items.size
}
