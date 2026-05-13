package com.medslots.app.ui.doctor

import android.os.Bundle
import android.view.GestureDetector
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.medslots.app.R
import com.medslots.app.adapters.AppointmentAdapter
import com.medslots.app.adapters.AppointmentItem
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

class DoctorHomeFragment : Fragment() {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val firestoreService = FirestoreService()
    private lateinit var adapter: AppointmentAdapter
    private val appointmentItems = mutableListOf<AppointmentItem>()
    private var doctorName = ""
    private var doctorId = ""

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        return inflater.inflate(R.layout.fragment_doctor_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        doctorId = auth.currentUser?.uid ?: ""

        adapter = AppointmentAdapter(appointmentItems,
            onDoneToggle = { position, isDone -> markAsDone(position) },
            onItemClick = { item -> showAppointmentDetails(item) }
        )

        val rv = view.findViewById<RecyclerView>(R.id.rvAppointments)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        // Gesture: Swipe-to-dismiss on appointment items → marks as done
        val swipeHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder) = false
            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val pos = viewHolder.adapterPosition
                if (pos >= 0 && pos < appointmentItems.size) {
                    markAsDone(pos)
                }
            }
        })
        swipeHelper.attachToRecyclerView(rv)

        view.findViewById<SwipeRefreshLayout>(R.id.swipeRefresh).setOnRefreshListener {
            loadAppointments()
        }

        view.findViewById<ImageView>(R.id.btnRefresh).setOnClickListener {
            loadAppointments()
        }

        loadDoctorData()
    }

    private fun loadDoctorData() {
        showLoading(true)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val doctor = firestoreService.getDoctorById(doctorId)
                withContext(Dispatchers.Main) {
                    if (doctor != null) {
                        doctorName = doctor.fullName
                    } else {
                        doctorName = auth.currentUser?.email?.substringBefore("@")?.replace(".", " ")?.replaceFirstChar { it.uppercase() } ?: "Doctor"
                    }
                    view?.findViewById<TextView>(R.id.tvWelcome)?.text = "Welcome, $doctorName"
                    loadAppointments()
                    loadMonthlyStats()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    doctorName = auth.currentUser?.email ?: "Doctor"
                    view?.findViewById<TextView>(R.id.tvWelcome)?.text = "Welcome, Doctor"
                    showLoading(false)
                    showEmptyState()
                }
            }
        }
    }

    /** Fix #2: Load monthly patient stats */
    private fun loadMonthlyStats() {
        if (doctorName.isEmpty()) return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val cal = Calendar.getInstance()
                val year = cal.get(Calendar.YEAR)
                val month = cal.get(Calendar.MONTH) + 1
                val monthPrefix = String.format("%04d-%02d", year, month)

                // Get all appointments for this doctor this month
                val snapshot = db.collection("appointments")
                    .whereEqualTo("doctorName", doctorName)
                    .get().await()

                var totalThisMonth = 0
                var completedThisMonth = 0
                var pendingThisMonth = 0
                val uniquePatients = mutableSetOf<String>()

                for (doc in snapshot.documents) {
                    val date = doc.getString("date") ?: ""
                    if (date.startsWith(monthPrefix)) {
                        totalThisMonth++
                        val status = doc.getString("Status") ?: doc.getString("status") ?: "Booked"
                        val patientEmail = doc.getString("patientEmail") ?: ""
                        if (patientEmail.isNotEmpty()) uniquePatients.add(patientEmail)
                        if (status == "Done") completedThisMonth++ else pendingThisMonth++
                    }
                }

                // Also check Records collection for completed ones
                val records = db.collection("Records")
                    .whereEqualTo("DoctorId", doctorId)
                    .get().await()

                for (doc in records.documents) {
                    val date = doc.getString("date") ?: ""
                    if (date.startsWith(monthPrefix)) {
                        val name = doc.getString("patientName") ?: ""
                        if (name.isNotEmpty()) uniquePatients.add(name)
                    }
                }

                withContext(Dispatchers.Main) {
                    try {
                        val monthName = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
                        view?.apply {
                            findViewById<TextView>(R.id.tvStatsTitle)?.text = "Stats: $monthName"
                            findViewById<TextView>(R.id.tvTotalPatients)?.text = "${uniquePatients.size}"
                            findViewById<TextView>(R.id.tvTotalAppointments)?.text = "$totalThisMonth"
                            findViewById<TextView>(R.id.tvCompletedCount)?.text = "$completedThisMonth"
                            findViewById<TextView>(R.id.tvPendingCount)?.text = "$pendingThisMonth"
                            findViewById<View>(R.id.statsCard)?.visibility = View.VISIBLE
                        }
                    } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                android.util.Log.e("DoctorHome", "Stats load error", e)
            }
        }
    }

    private fun loadAppointments() {
        if (doctorName.isEmpty()) {
            showLoading(false)
            showEmptyState()
            return
        }
        showLoading(true)

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val today = Doctor.todayStr()
        val tomorrow = Doctor.tomorrowStr()
        val dayAfter = Doctor.dayAfterStr()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val todayAppts = try { firestoreService.getAppointmentsForDoctor(doctorName, today) } catch (_: Exception) { emptyList() }
                val tomorrowAppts = try { firestoreService.getAppointmentsForDoctor(doctorName, tomorrow) } catch (_: Exception) { emptyList() }
                val dayAfterAppts = try { firestoreService.getAppointmentsForDoctor(doctorName, dayAfter) } catch (_: Exception) { emptyList() }

                withContext(Dispatchers.Main) {
                    appointmentItems.clear()

                    todayAppts.forEachIndexed { index, appt ->
                        appointmentItems.add(AppointmentItem(
                            id = appt.id, name = appt.patientEmail.ifEmpty { "Patient" },
                            contact = appt.patientContact, time = appt.timeSlot,
                            date = appt.date, clinicName = appt.clinicName,
                            dayLabel = "${Doctor.displayDate(today)} (Today)", isFirstOfDay = index == 0,
                            rawData = appt.toMap()
                        ))
                    }

                    tomorrowAppts.forEachIndexed { index, appt ->
                        appointmentItems.add(AppointmentItem(
                            id = appt.id, name = appt.patientEmail.ifEmpty { "Patient" },
                            contact = appt.patientContact, time = appt.timeSlot,
                            date = appt.date, clinicName = appt.clinicName,
                            dayLabel = Doctor.displayDate(tomorrow), isFirstOfDay = index == 0,
                            rawData = appt.toMap()
                        ))
                    }

                    dayAfterAppts.forEachIndexed { index, appt ->
                        appointmentItems.add(AppointmentItem(
                            id = appt.id, name = appt.patientEmail.ifEmpty { "Patient" },
                            contact = appt.patientContact, time = appt.timeSlot,
                            date = appt.date, clinicName = appt.clinicName,
                            dayLabel = Doctor.displayDate(dayAfter), isFirstOfDay = index == 0,
                            rawData = appt.toMap()
                        ))
                    }

                    adapter.notifyDataSetChanged()
                    showLoading(false)
                    if (appointmentItems.isEmpty()) showEmptyState() else hideEmptyState()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    showLoading(false)
                    showEmptyState()
                }
            }
        }
    }

    private fun markAsDone(position: Int) {
        if (position < 0 || position >= appointmentItems.size) return
        val item = appointmentItems[position]

        CoroutineScope(Dispatchers.IO).launch {
            try {
                firestoreService.markAppointmentDone(item.id)
                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                firestoreService.addRecord(mapOf(
                    "email" to (item.rawData["patientEmail"] ?: ""),
                    "DoctorId" to doctorId,
                    "date" to dateFormat.format(Date()),
                    "patientName" to item.name,
                    "patientContact" to item.contact,
                    "appointmentTime" to item.time,
                    "clinicName" to item.clinicName,
                    "status" to "Done"
                ))
            } catch (_: Exception) {}

            withContext(Dispatchers.Main) {
                try {
                    appointmentItems.removeAt(position)
                    adapter.notifyItemRemoved(position)
                    Toast.makeText(requireContext(), "✓ Marked as done", Toast.LENGTH_SHORT).show()
                    loadMonthlyStats() // refresh stats after marking done
                } catch (_: Exception) {}
            }
        }
    }

    private fun showAppointmentDetails(item: AppointmentItem) {
        try {
            val dialog = BottomSheetDialog(requireContext())
            val view = layoutInflater.inflate(R.layout.bottom_sheet_appointment_details, null)

            view.findViewById<TextView>(R.id.tvDetailName).text = item.name
            view.findViewById<TextView>(R.id.tvDetailContact).text = item.contact
            view.findViewById<TextView>(R.id.tvDetailDate).text = "${Doctor.displayDate(item.date)} (${item.date})"
            view.findViewById<TextView>(R.id.tvDetailTime).text = item.time
            view.findViewById<TextView>(R.id.tvDetailClinic).text = item.clinicName.ifEmpty { "N/A" }

            view.findViewById<View>(R.id.btnClose).setOnClickListener { dialog.dismiss() }

            dialog.setContentView(view)
            dialog.show()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showLoading(show: Boolean) {
        try {
            view?.findViewById<ProgressBar>(R.id.progressBar)?.visibility = if (show) View.VISIBLE else View.GONE
            view?.findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)?.isRefreshing = false
        } catch (_: Exception) {}
    }

    private fun showEmptyState() {
        try {
            view?.findViewById<View>(R.id.emptyState)?.visibility = View.VISIBLE
            view?.findViewById<RecyclerView>(R.id.rvAppointments)?.visibility = View.GONE
        } catch (_: Exception) {}
    }

    private fun hideEmptyState() {
        try {
            view?.findViewById<View>(R.id.emptyState)?.visibility = View.GONE
            view?.findViewById<RecyclerView>(R.id.rvAppointments)?.visibility = View.VISIBLE
        } catch (_: Exception) {}
    }
}
