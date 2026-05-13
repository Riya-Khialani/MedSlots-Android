package com.medslots.app.ui.patient

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.services.FirestoreService
import com.medslots.app.ui.welcome.WelcomeActivity
import kotlinx.coroutines.*

class PatientProfileActivity : AppCompatActivity() {
    private val firestoreService = FirestoreService()
    private val auth = FirebaseAuth.getInstance()
    private var isEditMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_patient_profile)

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        findViewById<ImageView>(R.id.btnEdit).setOnClickListener { toggleEditMode() }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener { saveProfile() }

        findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener {
            auth.signOut()
            getSharedPreferences("MedSlots", MODE_PRIVATE).edit().clear().apply()
            startActivity(Intent(this, WelcomeActivity::class.java))
            finishAffinity()
        }

        // Bottom nav
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        bottomNav.selectedItemId = R.id.nav_profile
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_dashboard -> {
                    startActivity(Intent(this, PatientDashboardActivity::class.java))
                    true
                }
                R.id.nav_map -> {
                    startActivity(Intent(this, NearbyDoctorsMapActivity::class.java))
                    true
                }
                R.id.nav_reports -> {
                    startActivity(Intent(this, UploadReportsActivity::class.java))
                    true
                }
                R.id.nav_profile -> true
                else -> false
            }
        }

        loadProfile()
    }

    private fun loadProfile() {
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        val uid = auth.currentUser?.uid ?: ""
        val email = auth.currentUser?.email
            ?: getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_email", "") ?: ""

        // Set fallback from prefs immediately
        val prefsName = getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_name", "") ?: ""
        if (prefsName.isNotEmpty()) {
            findViewById<TextView>(R.id.tvName).text = prefsName
            findViewById<TextView>(R.id.tvEmail).text = email
            findViewById<EditText>(R.id.etName).setText(prefsName)
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                var patient = try { firestoreService.getPatientByUid(uid) } catch (_: Exception) { null }
                if (patient == null) {
                    patient = try { firestoreService.getPatientByEmail(email) } catch (_: Exception) { null }
                }

                withContext(Dispatchers.Main) {
                    patient?.let { p ->
                        findViewById<TextView>(R.id.tvName).text = p.fullName
                        findViewById<TextView>(R.id.tvEmail).text = p.email
                        findViewById<EditText>(R.id.etName).setText(p.fullName)
                        findViewById<EditText>(R.id.etContact).setText(p.contactNumber)
                        findViewById<EditText>(R.id.etAge).setText(if (p.age > 0) p.age.toString() else "")
                        findViewById<EditText>(R.id.etGender).setText(p.gender)
                        findViewById<EditText>(R.id.etBloodGroup).setText(p.bloodGroup)
                        findViewById<EditText>(R.id.etAddress).setText(p.address)
                    }
                    progressBar.visibility = View.GONE
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                }
            }
        }
    }

    private fun toggleEditMode() {
        isEditMode = !isEditMode
        val fields = listOf(
            R.id.etName, R.id.etContact, R.id.etAge,
            R.id.etGender, R.id.etBloodGroup, R.id.etAddress
        )
        fields.forEach { id ->
            findViewById<EditText>(id).isEnabled = isEditMode
        }
        findViewById<MaterialButton>(R.id.btnSave).visibility = if (isEditMode) View.VISIBLE else View.GONE
    }

    private fun saveProfile() {
        val name = findViewById<EditText>(R.id.etName).text.toString().trim()
        val contact = findViewById<EditText>(R.id.etContact).text.toString().trim()
        val age = findViewById<EditText>(R.id.etAge).text.toString().trim()
        val gender = findViewById<EditText>(R.id.etGender).text.toString().trim()
        val bloodGroup = findViewById<EditText>(R.id.etBloodGroup).text.toString().trim()
        val address = findViewById<EditText>(R.id.etAddress).text.toString().trim()

        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        val data = mapOf<String, Any?>(
            "fullName" to name, "name" to name,
            "contactNumber" to contact,
            "age" to (age.toIntOrNull() ?: 0),
            "gender" to gender,
            "bloodGroup" to bloodGroup,
            "address" to address
        )

        val uid = auth.currentUser?.uid ?: ""
        val email = auth.currentUser?.email ?: ""

        CoroutineScope(Dispatchers.IO).launch {
            try {
                firestoreService.updatePatientProfile(uid, email, data)
            } catch (_: Exception) {}
            withContext(Dispatchers.Main) {
                progressBar.visibility = View.GONE
                toggleEditMode()
                Toast.makeText(this@PatientProfileActivity, "Profile updated", Toast.LENGTH_SHORT).show()
                loadProfile()
            }
        }
    }
}
