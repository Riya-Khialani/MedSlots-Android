package com.medslots.app.ui.auth

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class DoctorSignupActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private val firestoreService = FirestoreService()

    // Date-wise availability
    private val availabilityMap = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_doctor_signup)

        auth = FirebaseAuth.getInstance()
        val today = Doctor.todayStr()
        val tomorrow = Doctor.tomorrowStr()
        val dayAfter = Doctor.dayAfterStr()

        // Availability pickers — show actual dates
        findViewById<MaterialButton>(R.id.btnTodayAvailability).apply {
            text = "Set: ${Doctor.displayDate(today)}"
            setOnClickListener {
                pickTimeRange { start, end ->
                    availabilityMap[today] = "$start - $end"
                    (it as MaterialButton).text = "${Doctor.displayDate(today)}: $start - $end"
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnTomorrowAvailability).apply {
            text = "Set: ${Doctor.displayDate(tomorrow)}"
            setOnClickListener {
                pickTimeRange { start, end ->
                    availabilityMap[tomorrow] = "$start - $end"
                    (it as MaterialButton).text = "${Doctor.displayDate(tomorrow)}: $start - $end"
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnDayAfterAvailability).apply {
            text = "Set: ${Doctor.displayDate(dayAfter)}"
            setOnClickListener {
                pickTimeRange { start, end ->
                    availabilityMap[dayAfter] = "$start - $end"
                    (it as MaterialButton).text = "${Doctor.displayDate(dayAfter)}: $start - $end"
                }
            }
        }

        findViewById<MaterialButton>(R.id.btnSignup).setOnClickListener { signupDoctor() }

        findViewById<TextView>(R.id.tvLogin).setOnClickListener {
            startActivity(Intent(this, DoctorLoginActivity::class.java))
            finish()
        }
    }

    private fun pickTimeRange(callback: (String, String) -> Unit) {
        val cal = Calendar.getInstance()
        TimePickerDialog(this, { _, startHour, startMin ->
            val startTime = formatTime(startHour, startMin)
            TimePickerDialog(this, { _, endHour, endMin ->
                val endTime = formatTime(endHour, endMin)
                callback(startTime, endTime)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val period = if (hour >= 12) "PM" else "AM"
        val displayHour = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        return "$displayHour:${minute.toString().padStart(2, '0')} $period"
    }

    private fun signupDoctor() {
        val fullName = findViewById<TextInputEditText>(R.id.etFullName).text.toString().trim()
        val email = findViewById<TextInputEditText>(R.id.etEmail).text.toString().trim()
        val phone = findViewById<TextInputEditText>(R.id.etPhone).text.toString().trim()
        val clinicName = findViewById<TextInputEditText>(R.id.etClinicName).text.toString().trim()
        val location = findViewById<TextInputEditText>(R.id.etLocation).text.toString().trim()
        val specialization = findViewById<TextInputEditText>(R.id.etSpecialization).text.toString().trim()
        val password = findViewById<TextInputEditText>(R.id.etPassword).text.toString().trim()
        val confirmPassword = findViewById<TextInputEditText>(R.id.etConfirmPassword).text.toString().trim()

        if (fullName.isEmpty() || email.isEmpty() || phone.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show()
            return
        }
        if (password != confirmPassword) {
            Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
            return
        }
        if (password.length < 6) {
            Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
            return
        }

        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        val btnSignup = findViewById<MaterialButton>(R.id.btnSignup)
        progressBar.visibility = View.VISIBLE
        btnSignup.isEnabled = false

        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Auth succeeded — save role and navigate immediately
                    getSharedPreferences("MedSlots", MODE_PRIVATE).edit()
                        .putString("user_role", "doctor")
                        .putString("user_email", email)
                        .putString("user_name", fullName)
                        .apply()

                    // Save profile to Firestore in background (best-effort)
                    val doctor = Doctor(
                        fullName = fullName,
                        email = email,
                        contactNo = phone,
                        clinicName = clinicName,
                        location = location,
                        specialization = specialization.ifEmpty { "General" },
                        availability = availabilityMap
                    )
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            firestoreService.registerDoctor(doctor)
                        } catch (e: Exception) {
                            android.util.Log.e("DoctorSignup", "Profile save failed (non-critical)", e)
                        }
                    }

                    progressBar.visibility = View.GONE
                    Toast.makeText(this, "Registration successful!", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, com.medslots.app.ui.doctor.DoctorDashboardActivity::class.java))
                    finishAffinity()
                } else {
                    progressBar.visibility = View.GONE
                    btnSignup.isEnabled = true
                    val errorMsg = task.exception?.message ?: "Unknown error"
                    android.util.Log.e("DoctorSignup", "Signup failed", task.exception)
                    Toast.makeText(this, "Signup failed: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
    }
}
