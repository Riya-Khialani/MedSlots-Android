package com.medslots.app.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.medslots.app.R
import com.medslots.app.models.Doctor

class DoctorListAdapter(
    private val doctors: List<Doctor>,
    private val onClick: (Doctor) -> Unit
) : RecyclerView.Adapter<DoctorListAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivImage: ImageView = view.findViewById(R.id.ivDoctorImage)
        val tvName: TextView = view.findViewById(R.id.tvDoctorName)
        val tvSpecialty: TextView = view.findViewById(R.id.tvSpecialty)
        val tvClinicLocation: TextView = view.findViewById(R.id.tvClinicLocation)
        val tvAvailability: TextView = view.findViewById(R.id.tvAvailability)
        val ivStatus: ImageView = view.findViewById(R.id.ivBookingStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_doctor, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val doctor = doctors[position]
        holder.tvName.text = doctor.fullName
        holder.tvSpecialty.text = doctor.specialization
        holder.tvClinicLocation.text = "${doctor.clinicName} - ${doctor.location}"
        // Show today's availability with actual date
        val todayAvail = doctor.getAvailabilityToday()
        holder.tvAvailability.text = "${Doctor.displayDate(Doctor.todayStr())}: $todayAvail"

        // Booking status icon
        if (doctor.bookingEnabled) {
            holder.ivStatus.setImageResource(android.R.drawable.presence_online)
        } else {
            holder.ivStatus.setImageResource(android.R.drawable.presence_busy)
        }

        // Load profile image
        if (doctor.profilePicture.isNotEmpty() && !doctor.profilePicture.startsWith("assets/")) {
            Glide.with(holder.itemView.context)
                .load(doctor.profilePicture)
                .circleCrop()
                .placeholder(android.R.drawable.ic_menu_myplaces)
                .into(holder.ivImage)
        }

        // Touch feedback + click
        holder.itemView.isClickable = true
        holder.itemView.isFocusable = true
        holder.itemView.setOnClickListener { onClick(doctor) }
    }

    override fun getItemCount() = doctors.size
}
