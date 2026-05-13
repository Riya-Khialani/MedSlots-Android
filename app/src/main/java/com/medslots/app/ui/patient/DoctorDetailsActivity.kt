package com.medslots.app.ui.patient

import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import com.medslots.app.R
import com.medslots.app.models.Appointment
import com.medslots.app.models.Doctor
import com.medslots.app.services.FirestoreService
import com.medslots.app.services.TwilioService
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.*

class DoctorDetailsActivity : AppCompatActivity() {
    private val firestoreService = FirestoreService()
    private var selectedDateStr = "" // actual yyyy-MM-dd date
    private val timeSlots = mutableListOf<String>()

    private lateinit var doctorName: String
    private lateinit var doctorEmail: String
    private lateinit var specialization: String
    private lateinit var clinicName: String
    private lateinit var location: String
    private lateinit var contact: String
    private lateinit var patientEmail: String
    private var bookingEnabled = true

    // Date-wise availability
    private val availabilityMap = mutableMapOf<String, String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_doctor_details)

        // Slide-in animation
        overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)

        // Get extras
        doctorName = intent.getStringExtra("doctorName") ?: ""
        doctorEmail = intent.getStringExtra("doctorEmail") ?: ""
        specialization = intent.getStringExtra("specialization") ?: ""
        clinicName = intent.getStringExtra("clinicName") ?: ""
        location = intent.getStringExtra("location") ?: ""
        contact = intent.getStringExtra("contact") ?: ""
        patientEmail = intent.getStringExtra("patientEmail") ?: ""
        bookingEnabled = intent.getBooleanExtra("bookingEnabled", true)

        // Parse date-wise availability from intent extras
        val today = Doctor.todayStr()
        val tomorrow = Doctor.tomorrowStr()
        val dayAfter = Doctor.dayAfterStr()
        availabilityMap[today] = intent.getStringExtra("avail_$today")
            ?: intent.getStringExtra("todayAvailability") ?: "Not Set"
        availabilityMap[tomorrow] = intent.getStringExtra("avail_$tomorrow")
            ?: intent.getStringExtra("tomorrowAvailability") ?: "Not Set"
        availabilityMap[dayAfter] = intent.getStringExtra("avail_$dayAfter")
            ?: intent.getStringExtra("dayAfterAvailability") ?: "Not Set"

        // Set doctor info
        findViewById<TextView>(R.id.tvDoctorName).text = doctorName
        findViewById<TextView>(R.id.tvSpecialization).text = specialization
        findViewById<TextView>(R.id.tvClinic).text = clinicName
        findViewById<TextView>(R.id.tvLocation).text = location
        findViewById<TextView>(R.id.tvContact).text = contact

        // Booking disabled warning
        if (!bookingEnabled) {
            findViewById<LinearLayout>(R.id.layoutBookingDisabled).visibility = View.VISIBLE
            findViewById<MaterialButton>(R.id.btnBook).isEnabled = false
        }

        // Back button
        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }

        // Date tabs — show actual dates
        val btnToday = findViewById<MaterialButton>(R.id.btnToday)
        val btnTomorrow = findViewById<MaterialButton>(R.id.btnTomorrow)
        val btnDayAfter = findViewById<MaterialButton>(R.id.btnDayAfter)

        btnToday.text = Doctor.displayDate(today)
        btnTomorrow.text = Doctor.displayDate(tomorrow)
        btnDayAfter.text = Doctor.displayDate(dayAfter)

        btnToday.setOnClickListener { selectDate(today, btnToday, btnTomorrow, btnDayAfter) }
        btnTomorrow.setOnClickListener { selectDate(tomorrow, btnToday, btnTomorrow, btnDayAfter) }
        btnDayAfter.setOnClickListener { selectDate(dayAfter, btnToday, btnTomorrow, btnDayAfter) }

        // Initial load — today
        selectDate(today, btnToday, btnTomorrow, btnDayAfter)

        // Book button
        findViewById<MaterialButton>(R.id.btnBook).setOnClickListener { bookAppointment() }

        // Gesture: swipe left/right to change dates
        setupSwipeGesture(btnToday, btnTomorrow, btnDayAfter)
    }

    private fun setupSwipeGesture(btnToday: MaterialButton, btnTomorrow: MaterialButton, btnDayAfter: MaterialButton) {
        val dates = listOf(Doctor.todayStr(), Doctor.tomorrowStr(), Doctor.dayAfterStr())
        val buttons = listOf(btnToday, btnTomorrow, btnDayAfter)
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                if (Math.abs(dx) > 100 && Math.abs(velocityX) > 200) {
                    val currentIdx = dates.indexOf(selectedDateStr)
                    val newIdx = if (dx < 0) minOf(currentIdx + 1, 2) else maxOf(currentIdx - 1, 0)
                    if (newIdx != currentIdx) {
                        selectDate(dates[newIdx], btnToday, btnTomorrow, btnDayAfter)
                    }
                    return true
                }
                return false
            }
        })
        val scrollView = findViewById<View>(android.R.id.content)
        scrollView.setOnTouchListener { _, event -> gestureDetector.onTouchEvent(event); false }
    }

    private fun selectDate(dateStr: String, btnToday: MaterialButton, btnTomorrow: MaterialButton, btnDayAfter: MaterialButton) {
        selectedDateStr = dateStr
        val dates = listOf(Doctor.todayStr(), Doctor.tomorrowStr(), Doctor.dayAfterStr())
        val buttons = listOf(btnToday, btnTomorrow, btnDayAfter)

        buttons.forEachIndexed { index, btn ->
            if (dates[index] == dateStr) {
                btn.setBackgroundColor(getColor(R.color.teal_primary))
                btn.setTextColor(getColor(R.color.white))
            } else {
                btn.setBackgroundColor(getColor(R.color.white))
                btn.setTextColor(getColor(R.color.teal_primary))
            }
        }

        val availability = availabilityMap[dateStr] ?: "Not Set"
        findViewById<TextView>(R.id.tvAvailabilityInfo).text = "Available: $availability (${Doctor.displayDate(dateStr)})"
        generateTimeSlots(availability)
    }

    private fun generateTimeSlots(availability: String) {
        timeSlots.clear()

        if (availability == "Not Set" || availability.isEmpty() || !availability.contains("-")) {
            timeSlots.add("No slots available")
            updateSpinner()
            return
        }

        try {
            val parts = availability.split("-").map { it.trim() }
            if (parts.size != 2) {
                timeSlots.add("No slots available")
                updateSpinner()
                return
            }

            val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
            val startTime = timeFormat.parse(parts[0]) ?: run { timeSlots.add("No slots available"); updateSpinner(); return }
            val endTime = timeFormat.parse(parts[1]) ?: run { timeSlots.add("No slots available"); updateSpinner(); return }

            val cal = Calendar.getInstance().apply { time = startTime }
            val endCal = Calendar.getInstance().apply { time = endTime }

            while (cal.before(endCal)) {
                val slotStart = timeFormat.format(cal.time)
                cal.add(Calendar.MINUTE, 15)
                if (cal.after(endCal)) break
                val slotEnd = timeFormat.format(cal.time)
                timeSlots.add("$slotStart - $slotEnd")
            }

            if (timeSlots.isEmpty()) timeSlots.add("No slots available")
        } catch (e: Exception) {
            e.printStackTrace()
            timeSlots.add("No slots available")
        }
        updateSpinner()
    }

    private fun updateSpinner() {
        val spinner = findViewById<Spinner>(R.id.spinnerTimeSlots)
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, timeSlots)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter
    }

    private fun bookAppointment() {
        val selectedSlot = findViewById<Spinner>(R.id.spinnerTimeSlots).selectedItem?.toString() ?: ""
        val patientContact = findViewById<TextInputEditText>(R.id.etPatientContact).text.toString().trim()

        if (selectedSlot == "No slots available" || selectedSlot.isEmpty()) {
            Toast.makeText(this, "Please select a valid time slot", Toast.LENGTH_SHORT).show()
            return
        }
        if (patientContact.isEmpty()) {
            Toast.makeText(this, "Please enter your contact number", Toast.LENGTH_SHORT).show()
            return
        }
        if (!bookingEnabled) {
            Toast.makeText(this, "Booking is disabled for this doctor", Toast.LENGTH_SHORT).show()
            return
        }

        // Dismiss keyboard
        currentFocus?.let {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(it.windowToken, 0)
        }

        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        val btnBook = findViewById<MaterialButton>(R.id.btnBook)
        progressBar.visibility = View.VISIBLE
        btnBook.isEnabled = false

        val displayFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        val bookedOn = displayFormat.format(Date())

        val appointment = Appointment(
            doctorName = doctorName,
            doctorEmail = doctorEmail,
            doctorContact = contact,
            patientEmail = patientEmail,
            patientContact = patientContact,
            clinicName = clinicName,
            timeSlot = selectedSlot,
            date = selectedDateStr, // actual date like 2026-04-28
            status = "Booked",
            specialization = specialization,
            location = location,
            bookedOn = bookedOn
        )

        CoroutineScope(Dispatchers.IO).launch {
            try {
                withTimeoutOrNull(8000) {
                    try { firestoreService.bookAppointment(appointment) }
                    catch (e: Exception) { android.util.Log.e("Booking", "Firestore save failed", e) }
                }
            } catch (e: Exception) {
                android.util.Log.e("Booking", "Booking timed out", e)
            }

            // SMS best-effort
            try {
                withTimeoutOrNull(5000) {
                    TwilioService.sendSms(patientContact,
                        "MedSlots: Your appointment with $doctorName at $clinicName is confirmed for ${Doctor.displayDate(selectedDateStr)} at $selectedSlot.")
                }
            } catch (_: Exception) {}

            withContext(Dispatchers.Main) {
                progressBar.visibility = View.GONE
                Toast.makeText(this@DoctorDetailsActivity, "Appointment booked successfully!", Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)
    }
}
