package com.medslots.app.ui.auth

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
import com.medslots.app.models.Patient
import com.medslots.app.services.FirestoreService
import com.medslots.app.ui.patient.PatientDashboardActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PatientSignupActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private val firestoreService = FirestoreService()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_patient_signup)

        auth = FirebaseAuth.getInstance()

        findViewById<MaterialButton>(R.id.btnSignup).setOnClickListener { signupPatient() }

        findViewById<TextView>(R.id.tvLogin).setOnClickListener {
            startActivity(Intent(this, PatientLoginActivity::class.java))
            finish()
        }
    }

    private fun signupPatient() {
        val fullName = findViewById<TextInputEditText>(R.id.etFullName).text.toString().trim()
        val contact = findViewById<TextInputEditText>(R.id.etContact).text.toString().trim()
        val email = findViewById<TextInputEditText>(R.id.etEmail).text.toString().trim()
        val password = findViewById<TextInputEditText>(R.id.etPassword).text.toString().trim()
        val confirmPassword = findViewById<TextInputEditText>(R.id.etConfirmPassword).text.toString().trim()

        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty()) {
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
                        .putString("user_role", "patient")
                        .putString("user_email", email)
                        .putString("user_name", fullName)
                        .apply()

                    // Try to save profile to Firestore in background (best-effort)
                    val patient = Patient(
                        fullName = fullName,
                        email = email,
                        contactNumber = contact
                    )
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            firestoreService.registerPatient(patient)
                        } catch (e: Exception) {
                            android.util.Log.e("PatientSignup", "Profile save failed (non-critical)", e)
                        }
                    }

                    progressBar.visibility = View.GONE
                    Toast.makeText(this, "Registration successful!", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, PatientDashboardActivity::class.java))
                    finishAffinity()
                } else {
                    progressBar.visibility = View.GONE
                    btnSignup.isEnabled = true
                    val errorMsg = task.exception?.message ?: "Unknown error"
                    android.util.Log.e("PatientSignup", "Signup failed", task.exception)
                    Toast.makeText(this, "Signup failed: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
    }
}
