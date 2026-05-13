package com.medslots.app.ui.doctor

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.widget.SwitchCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import com.medslots.app.ui.welcome.WelcomeActivity
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class DoctorProfileFragment : Fragment() {
    private val firestoreService = FirestoreService()
    private val auth = FirebaseAuth.getInstance()
    private var doctor: Doctor? = null
    private val doctorId get() = auth.currentUser?.uid ?: ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_doctor_profile, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadProfile()

        view.findViewById<TextView>(R.id.tvSpecialization)?.setOnClickListener { editField("specialization", "Specialization") }
        view.findViewById<TextView>(R.id.tvQualification)?.setOnClickListener { editField("qualification", "Qualification") }
        view.findViewById<TextView>(R.id.tvExperience)?.setOnClickListener { editField("experience", "Experience") }
        view.findViewById<TextView>(R.id.tvClinic)?.setOnClickListener { editField("clinicName", "Clinic Name") }

        // Date-wise availability — tap to add availability for a specific date
        view.findViewById<TextView>(R.id.tvAvailToday)?.setOnClickListener { pickDateWiseAvailability() }
        view.findViewById<TextView>(R.id.tvAvailTomorrow)?.setOnClickListener { pickDateWiseAvailability() }
        view.findViewById<TextView>(R.id.tvAvailDayAfter)?.setOnClickListener { pickDateWiseAvailability() }

        view.findViewById<SwitchCompat>(R.id.switchBooking)?.setOnCheckedChangeListener { _, isChecked ->
            CoroutineScope(Dispatchers.IO).launch {
                try { firestoreService.updateDoctorField(doctorId, "booking_enabled", isChecked) } catch (_: Exception) {}
            }
        }

        view.findViewById<MaterialButton>(R.id.btnLogout)?.setOnClickListener {
            auth.signOut()
            requireActivity().getSharedPreferences("MedSlots", 0).edit().clear().apply()
            startActivity(Intent(requireContext(), WelcomeActivity::class.java))
            requireActivity().finishAffinity()
        }
    }

    private fun loadProfile() {
        view?.findViewById<ProgressBar>(R.id.progressBar)?.visibility = View.VISIBLE
        CoroutineScope(Dispatchers.IO).launch {
            try {
                doctor = firestoreService.getDoctorById(doctorId)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            withContext(Dispatchers.Main) {
                try {
                    val d = doctor
                    if (d != null) {
                        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                        val displayFormat = SimpleDateFormat("EEE, MMM dd", Locale.getDefault())
                        val today = Doctor.todayStr()
                        val tomorrow = Doctor.tomorrowStr()
                        val dayAfter = Doctor.dayAfterStr()

                        view?.apply {
                            findViewById<TextView>(R.id.tvName)?.text = "Name: Dr. ${d.fullName}"
                            findViewById<TextView>(R.id.tvSpecialization)?.text = "Specialization: ${d.specialization}"
                            findViewById<TextView>(R.id.tvQualification)?.text = "Qualification: ${d.qualification.ifEmpty { "Not specified" }}"
                            findViewById<TextView>(R.id.tvExperience)?.text = "Experience: ${d.experience.ifEmpty { "Not specified" }}"
                            findViewById<TextView>(R.id.tvEmail)?.text = "Email: ${d.email}"
                            findViewById<TextView>(R.id.tvPhone)?.text = "Phone: ${d.contactNo}"
                            findViewById<TextView>(R.id.tvClinic)?.text = "Clinic: ${d.clinicName}"
                            // Show date-wise availability with actual dates
                            findViewById<TextView>(R.id.tvAvailToday)?.text =
                                "${Doctor.displayDate(today)}: ${d.getAvailabilityForDate(today)}"
                            findViewById<TextView>(R.id.tvAvailTomorrow)?.text =
                                "${Doctor.displayDate(tomorrow)}: ${d.getAvailabilityForDate(tomorrow)}"
                            findViewById<TextView>(R.id.tvAvailDayAfter)?.text =
                                "${Doctor.displayDate(dayAfter)}: ${d.getAvailabilityForDate(dayAfter)}"
                            findViewById<SwitchCompat>(R.id.switchBooking)?.isChecked = d.bookingEnabled
                        }
                    } else {
                        view?.apply {
                            val email = auth.currentUser?.email ?: ""
                            findViewById<TextView>(R.id.tvName)?.text = "Name: Doctor"
                            findViewById<TextView>(R.id.tvEmail)?.text = "Email: $email"
                        }
                    }
                } catch (_: Exception) {}
                view?.findViewById<ProgressBar>(R.id.progressBar)?.visibility = View.GONE
            }
        }
    }

    /** Pick a specific date, then pick start/end time, and save as date-wise availability */
    private fun pickDateWiseAvailability() {
        try {
            val cal = Calendar.getInstance()
            DatePickerDialog(requireContext(), { _, year, month, day ->
                val selectedDate = String.format("%04d-%02d-%02d", year, month + 1, day)
                // Now pick start time
                TimePickerDialog(requireContext(), { _, startH, startM ->
                    val start = formatTime(startH, startM)
                    // Now pick end time
                    TimePickerDialog(requireContext(), { _, endH, endM ->
                        val end = formatTime(endH, endM)
                        val availability = "$start - $end"
                        // Save to date-wise map
                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                val currentAvail = doctor?.availability?.toMutableMap() ?: mutableMapOf()
                                currentAvail[selectedDate] = availability
                                firestoreService.updateDoctorField(doctorId, "availability", currentAvail)
                                // Also update legacy fields for backward compat
                                val today = Doctor.todayStr()
                                val tomorrow = Doctor.tomorrowStr()
                                val dayAfter = Doctor.dayAfterStr()
                                val legacyUpdates = mutableMapOf<String, Any?>()
                                if (selectedDate == today) legacyUpdates["Current Availaibility"] = availability
                                if (selectedDate == tomorrow) legacyUpdates["Tommorows Availaibility"] = availability
                                if (selectedDate == dayAfter) legacyUpdates["Day After Tommorows Availaibility"] = availability
                                if (legacyUpdates.isNotEmpty()) {
                                    firestoreService.updateDoctorFields(doctorId, legacyUpdates)
                                }
                            } catch (_: Exception) {}
                            withContext(Dispatchers.Main) {
                                loadProfile()
                                try {
                                    Toast.makeText(requireContext(),
                                        "Availability set for ${Doctor.displayDate(selectedDate)}",
                                        Toast.LENGTH_SHORT).show()
                                } catch (_: Exception) {}
                            }
                        }
                    }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
                }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).apply {
                datePicker.minDate = System.currentTimeMillis() - 1000
            }.show()
        } catch (_: Exception) {}
    }

    private fun editField(field: String, label: String) {
        try {
            val editText = EditText(requireContext())
            editText.setText(when(field) {
                "specialization" -> doctor?.specialization
                "qualification" -> doctor?.qualification
                "experience" -> doctor?.experience
                "clinicName" -> doctor?.clinicName
                else -> ""
            })

            AlertDialog.Builder(requireContext())
                .setTitle("Update $label")
                .setView(editText)
                .setPositiveButton("Save") { _, _ ->
                    val newValue = editText.text.toString().trim()
                    CoroutineScope(Dispatchers.IO).launch {
                        try { firestoreService.updateDoctorField(doctorId, field, newValue) } catch (_: Exception) {}
                        withContext(Dispatchers.Main) {
                            loadProfile()
                            try { Toast.makeText(requireContext(), "$label updated", Toast.LENGTH_SHORT).show() } catch (_: Exception) {}
                        }
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        } catch (_: Exception) {}
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        return "$h:${minute.toString().padStart(2, '0')} $period"
    }
}
