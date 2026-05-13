package com.medslots.app.ui.patient

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.medslots.app.R
import com.medslots.app.adapters.DoctorListAdapter
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import com.medslots.app.services.MockDataSeeder
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await

class PatientDashboardActivity : AppCompatActivity() {
    private val firestoreService = FirestoreService()
    private val auth = FirebaseAuth.getInstance()
    private val allDoctors = mutableListOf<Doctor>()
    private val filteredDoctors = mutableListOf<Doctor>()
    private lateinit var adapter: DoctorListAdapter
    private var patientEmail = ""
    private var patientName = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_patient_dashboard)

        patientEmail = auth.currentUser?.email
            ?: getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_email", "") ?: ""
        patientName = getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_name", "") ?: ""

        if (patientName.isNotEmpty()) {
            findViewById<TextView>(R.id.tvWelcome).text = "Welcome, $patientName!"
        }

        adapter = DoctorListAdapter(filteredDoctors) { doctor ->
            val intent = Intent(this, DoctorDetailsActivity::class.java).apply {
                putExtra("doctorName", doctor.fullName)
                putExtra("doctorEmail", doctor.email)
                putExtra("specialization", doctor.specialization)
                putExtra("clinicName", doctor.clinicName)
                putExtra("location", doctor.location)
                putExtra("contact", doctor.contactNo)
                putExtra("imageUrl", doctor.profilePicture)
                putExtra("patientEmail", patientEmail)
                putExtra("bookingEnabled", doctor.bookingEnabled)
                // Pass date-wise availability
                doctor.availability.forEach { (date, time) ->
                    putExtra("avail_$date", time)
                }
                // Legacy fallback
                putExtra("todayAvailability", doctor.getAvailabilityToday())
                putExtra("tomorrowAvailability", doctor.getAvailabilityTomorrow())
                putExtra("dayAfterAvailability", doctor.getAvailabilityDayAfter())
            }
            startActivity(intent)
        }

        val rv = findViewById<RecyclerView>(R.id.rvDoctors)
        rv.layoutManager = LinearLayoutManager(this)
        rv.adapter = adapter

        // Gesture: double-tap on list item shows doctor details
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                // The adapter handles clicks — double-tap on the RV just refreshes
                loadData()
                Toast.makeText(this@PatientDashboardActivity, "Refreshing...", Toast.LENGTH_SHORT).show()
                return true
            }
        })
        rv.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            false
        }

        // Search
        findViewById<EditText>(R.id.etSearch).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { filterDoctors(s.toString()) }
        })

        // Notification badge
        findViewById<FrameLayout>(R.id.notifContainer).setOnClickListener {
            startActivity(Intent(this, AppointmentHistoryActivity::class.java).apply {
                putExtra("patientEmail", patientEmail)
            })
        }

        // Refresh
        findViewById<TextView>(R.id.tvRefresh).setOnClickListener { loadData() }

        // Swipe-to-refresh gesture
        try {
            findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)?.setOnRefreshListener { loadData() }
        } catch (_: Exception) {}

        // Bottom Nav
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> true
                R.id.nav_map -> {
                    startActivity(Intent(this, NearbyDoctorsMapActivity::class.java))
                    true
                }
                R.id.nav_reports -> {
                    startActivity(Intent(this, UploadReportsActivity::class.java))
                    true
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, PatientProfileActivity::class.java))
                    true
                }
                else -> false
            }
        }

        loadData()
    }

    private fun loadData() {
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val uid = auth.currentUser?.uid ?: ""
                var patient = try {
                    withTimeoutOrNull(5000) { firestoreService.getPatientByUid(uid) }
                } catch (_: Exception) { null }
                if (patient == null && patientEmail.isNotEmpty()) {
                    patient = try {
                        withTimeoutOrNull(5000) { firestoreService.getPatientByEmail(patientEmail) }
                    } catch (_: Exception) { null }
                }

                var doctors = try {
                    withTimeoutOrNull(8000) { firestoreService.getAllDoctors() } ?: emptyList()
                } catch (_: Exception) { emptyList() }

                if (doctors.isEmpty()) {
                    try {
                        withTimeoutOrNull(10000) {
                            MockDataSeeder.seedIfNeeded()
                            firestoreService.getAllDoctors()
                        }?.let { doctors = it }
                    } catch (_: Exception) {}
                }

                if (doctors.isEmpty()) {
                    doctors = getHardcodedDoctors()
                }

                val apptCount = try {
                    withTimeoutOrNull(5000) {
                        FirebaseFirestore.getInstance().collection("appointments")
                            .whereEqualTo("patientEmail", patientEmail)
                            .get().await().size()
                    } ?: 0
                } catch (_: Exception) { 0 }

                withContext(Dispatchers.Main) {
                    patient?.let {
                        patientName = it.fullName
                        findViewById<TextView>(R.id.tvWelcome).text = "Welcome, $patientName!"
                    }

                    allDoctors.clear()
                    allDoctors.addAll(doctors)
                    filteredDoctors.clear()
                    filteredDoctors.addAll(doctors)
                    adapter.notifyDataSetChanged()

                    if (apptCount > 0) {
                        try {
                            findViewById<TextView>(R.id.tvBadge).apply {
                                visibility = View.VISIBLE
                                text = apptCount.toString()
                            }
                        } catch (_: Exception) {}
                    }

                    progressBar.visibility = View.GONE
                    try { findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)?.isRefreshing = false } catch (_: Exception) {}
                    updateEmptyState()
                }
            } catch (e: Exception) {
                android.util.Log.e("PatientDashboard", "loadData error", e)
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    try { findViewById<SwipeRefreshLayout>(R.id.swipeRefresh)?.isRefreshing = false } catch (_: Exception) {}
                    allDoctors.clear()
                    allDoctors.addAll(getHardcodedDoctors())
                    filteredDoctors.clear()
                    filteredDoctors.addAll(allDoctors)
                    adapter.notifyDataSetChanged()
                    updateEmptyState()
                }
            }
        }
    }

    private fun filterDoctors(query: String) {
        filteredDoctors.clear()
        if (query.isEmpty()) {
            filteredDoctors.addAll(allDoctors)
        } else {
            val q = query.lowercase()
            filteredDoctors.addAll(allDoctors.filter {
                it.fullName.lowercase().contains(q) ||
                it.specialization.lowercase().contains(q) ||
                it.location.lowercase().contains(q) ||
                it.clinicName.lowercase().contains(q)
            })
        }
        adapter.notifyDataSetChanged()
        findViewById<TextView>(R.id.tvDoctorsHeader).text =
            if (filteredDoctors.size != allDoctors.size) "Found ${filteredDoctors.size} doctors"
            else "Available Doctors"
        updateEmptyState()
    }

    private fun updateEmptyState() {
        if (filteredDoctors.isEmpty()) {
            findViewById<View>(R.id.emptyState).visibility = View.VISIBLE
            findViewById<RecyclerView>(R.id.rvDoctors).visibility = View.GONE
        } else {
            findViewById<View>(R.id.emptyState).visibility = View.GONE
            findViewById<RecyclerView>(R.id.rvDoctors).visibility = View.VISIBLE
        }
    }

    private fun getHardcodedDoctors(): List<Doctor> {
        val today = Doctor.todayStr()
        val tomorrow = Doctor.tomorrowStr()
        val dayAfter = Doctor.dayAfterStr()
        return listOf(
            Doctor(id = "fallback1", fullName = "Dr. Anika Sharma", email = "anika.sharma@medslots.com",
                contactNo = "+91 9876543210", clinicName = "City Care Hospital",
                location = "Mumbai, Maharashtra", specialization = "General Physician",
                qualification = "MBBS, MD", experience = "12 years",
                availability = mutableMapOf(today to "9:00 AM - 1:00 PM", tomorrow to "9:00 AM - 1:00 PM", dayAfter to "10:00 AM - 2:00 PM"),
                bookingEnabled = true, latitude = 19.0760, longitude = 72.8777),
            Doctor(id = "fallback2", fullName = "Dr. Rajesh Patel", email = "rajesh.patel@medslots.com",
                contactNo = "+91 9876543211", clinicName = "LifeLine Medical Center",
                location = "Delhi, NCR", specialization = "Cardiologist",
                qualification = "MBBS, DM Cardiology", experience = "18 years",
                availability = mutableMapOf(today to "10:00 AM - 3:00 PM", tomorrow to "10:00 AM - 3:00 PM", dayAfter to "11:00 AM - 4:00 PM"),
                bookingEnabled = true, latitude = 28.6139, longitude = 77.2090),
            Doctor(id = "fallback3", fullName = "Dr. Priya Reddy", email = "priya.reddy@medslots.com",
                contactNo = "+91 9876543212", clinicName = "Apollo Clinic",
                location = "Bangalore, Karnataka", specialization = "Dermatologist",
                qualification = "MBBS, MD Dermatology", experience = "8 years",
                availability = mutableMapOf(today to "2:00 PM - 6:00 PM", tomorrow to "2:00 PM - 6:00 PM", dayAfter to "2:00 PM - 6:00 PM"),
                bookingEnabled = true, latitude = 12.9716, longitude = 77.5946),
            Doctor(id = "fallback4", fullName = "Dr. Suresh Kumar", email = "suresh.kumar@medslots.com",
                contactNo = "+91 9876543213", clinicName = "Medanta Hospital",
                location = "Hyderabad, Telangana", specialization = "Orthopedic Surgeon",
                qualification = "MBBS, MS Orthopedics", experience = "15 years",
                availability = mutableMapOf(today to "8:00 AM - 12:00 PM", tomorrow to "8:00 AM - 12:00 PM", dayAfter to "9:00 AM - 1:00 PM"),
                bookingEnabled = true, latitude = 17.3850, longitude = 78.4867),
            Doctor(id = "fallback5", fullName = "Dr. Meera Iyer", email = "meera.iyer@medslots.com",
                contactNo = "+91 9876543214", clinicName = "Fortis Health Center",
                location = "Chennai, Tamil Nadu", specialization = "Pediatrician",
                qualification = "MBBS, DCH", experience = "10 years",
                availability = mutableMapOf(today to "11:00 AM - 5:00 PM", tomorrow to "11:00 AM - 5:00 PM", dayAfter to "10:00 AM - 4:00 PM"),
                bookingEnabled = true, latitude = 13.0827, longitude = 80.2707)
        )
    }
}
