package com.medslots.app.ui.welcome

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.ui.auth.DoctorLoginActivity
import com.medslots.app.ui.auth.PatientLoginActivity
import com.medslots.app.ui.doctor.DoctorDashboardActivity
import com.medslots.app.ui.patient.PatientDashboardActivity
import com.google.android.material.button.MaterialButton

class WelcomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Check if already logged in
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            // Check shared prefs for role
            val prefs = getSharedPreferences("MedSlots", MODE_PRIVATE)
            val role = prefs.getString("user_role", null)
            if (role == "doctor") {
                startActivity(Intent(this, DoctorDashboardActivity::class.java))
                finish()
                return
            } else if (role == "patient") {
                startActivity(Intent(this, PatientDashboardActivity::class.java))
                finish()
                return
            }
        }

        setContentView(R.layout.activity_welcome)

        findViewById<MaterialButton>(R.id.btnDoctorLogin).setOnClickListener {
            startActivity(Intent(this, DoctorLoginActivity::class.java))
        }

        findViewById<MaterialButton>(R.id.btnPatientLogin).setOnClickListener {
            startActivity(Intent(this, PatientLoginActivity::class.java))
        }
    }
}
