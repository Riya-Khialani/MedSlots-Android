package com.medslots.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.medslots.app.R

data class AppointmentItem(
    val id: String,
    val name: String,
    val contact: String,
    val time: String,
    val date: String,
    val clinicName: String,
    val dayLabel: String,  // "Today", "Tomorrow", "Day After Tomorrow"
    var done: Boolean = false,
    val isFirstOfDay: Boolean = false,
    val rawData: Map<String, Any?> = emptyMap()
)

class AppointmentAdapter(
    private val items: MutableList<AppointmentItem>,
    private val onDoneToggle: (Int, Boolean) -> Unit,
    private val onItemClick: (AppointmentItem) -> Unit
) : RecyclerView.Adapter<AppointmentAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDayHeader: TextView = view.findViewById(R.id.tvDayHeader)
        val tvPatientName: TextView = view.findViewById(R.id.tvPatientName)
        val tvTime: TextView = view.findViewById(R.id.tvTime)
        val tvContact: TextView = view.findViewById(R.id.tvContact)
        val tvClinic: TextView = view.findViewById(R.id.tvClinic)
        val layoutTodayActions: View = view.findViewById(R.id.layoutTodayActions)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val cbDone: CheckBox = view.findViewById(R.id.cbDone)
        val chipUpcoming: TextView = view.findViewById(R.id.chipUpcoming)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_appointment, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]

        // Day header
        if (item.isFirstOfDay) {
            holder.tvDayHeader.visibility = View.VISIBLE
            holder.tvDayHeader.text = item.dayLabel
        } else {
            holder.tvDayHeader.visibility = View.GONE
        }

        holder.tvPatientName.text = item.name
        holder.tvTime.text = "Time: ${item.time}"
        holder.tvContact.text = "Contact: ${item.contact}"

        if (item.clinicName.isNotEmpty()) {
            holder.tvClinic.visibility = View.VISIBLE
            holder.tvClinic.text = "Clinic: ${item.clinicName}"
        } else {
            holder.tvClinic.visibility = View.GONE
        }

        // Show checkbox for today, chip for other days
        if (item.dayLabel == "Today") {
            holder.layoutTodayActions.visibility = View.VISIBLE
            holder.chipUpcoming.visibility = View.GONE
            holder.tvStatus.text = if (item.done) "Done" else "Pending"
            holder.tvStatus.setTextColor(
                holder.itemView.context.getColor(
                    if (item.done) R.color.status_green else R.color.status_orange
                )
            )
            holder.cbDone.isChecked = item.done
            holder.cbDone.setOnCheckedChangeListener { _, isChecked ->
                onDoneToggle(holder.adapterPosition, isChecked)
            }
        } else {
            holder.layoutTodayActions.visibility = View.GONE
            holder.chipUpcoming.visibility = View.VISIBLE
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
    }

    override fun getItemCount() = items.size
}
