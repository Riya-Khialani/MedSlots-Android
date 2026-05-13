package com.medslots.app.ui.doctor

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.ui.welcome.WelcomeActivity

class DoctorDashboardActivity : AppCompatActivity() {

    private val homeFragment by lazy { DoctorHomeFragment() }
    private val historyFragment by lazy { DoctorHistoryFragment() }
    private val profileFragment by lazy { DoctorProfileFragment() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_doctor_dashboard)

        // Check auth
        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, WelcomeActivity::class.java))
            finish()
            return
        }

        loadFragment(homeFragment)

        try {
            val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
            bottomNav.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.nav_home -> loadFragment(homeFragment)
                    R.id.nav_history -> loadFragment(historyFragment)
                    R.id.nav_profile -> loadFragment(profileFragment)
                }
                true
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadFragment(fragment: Fragment) {
        try {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
