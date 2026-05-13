package com.medslots.app.ui.patient

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.medslots.app.R
import com.medslots.app.adapters.AppointmentHistoryAdapter
import com.medslots.app.adapters.HistoryItem
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

class AppointmentHistoryActivity : AppCompatActivity() {
    private val db = FirebaseFirestore.getInstance()
    private val allItems = mutableListOf<HistoryItem>()
    private lateinit var adapter: AppointmentHistoryAdapter
    private lateinit var patientEmail: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_appointment_history)

        patientEmail = intent.getStringExtra("patientEmail") ?: ""

        adapter = AppointmentHistoryAdapter(allItems,
            onShare = { shareAppointment(it) },
            onClick = { showDetails(it) }
        )

        findViewById<RecyclerView>(R.id.rvAppointments).apply {
            layoutManager = LinearLayoutManager(this@AppointmentHistoryActivity)
            adapter = this@AppointmentHistoryActivity.adapter
        }

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageView>(R.id.btnRefresh).setOnClickListener { loadAppointments() }
        findViewById<MaterialButton>(R.id.btnRetry).setOnClickListener { loadAppointments() }

        loadAppointments()
    }

    private fun loadAppointments() {
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val snapshot = db.collection("appointments")
                    .whereEqualTo("patientEmail", patientEmail)
                    .get().await()

                val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val displayFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                val days = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

                data class ParsedAppt(
                    val item: HistoryItem,
                    val parsedDate: Date
                )

                val parsed = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null

                    // Parse date
                    var appointmentDate = Date()
                    var dateStr = "Unknown"
                    var dayOfWeek = "Unknown"

                    val rawDate = data["date"]
                    if (rawDate is Timestamp) {
                        appointmentDate = rawDate.toDate()
                    } else if (rawDate is String) {
                        try { appointmentDate = dateFormat.parse(rawDate) ?: Date() } catch (_: Exception) {}
                    }
                    dateStr = displayFormat.format(appointmentDate)
                    val cal = Calendar.getInstance().apply { time = appointmentDate }
                    dayOfWeek = days[cal.get(Calendar.DAY_OF_WEEK) - 1]

                    // Parse booked on
                    var bookedOn = "Unknown"
                    val rawBooked = data["bookedOn"]
                    if (rawBooked is Timestamp) {
                        bookedOn = displayFormat.format(rawBooked.toDate())
                    } else if (rawBooked is String) {
                        bookedOn = rawBooked
                    }

                    ParsedAppt(
                        item = HistoryItem(
                            id = doc.id,
                            doctorName = (data["doctorName"] ?: "").toString(),
                            clinicName = (data["ClinicsName"] ?: data["clinicName"] ?: "").toString(),
                            specialization = (data["specialization"] ?: "").toString(),
                            location = (data["location"] ?: "").toString(),
                            date = dateStr,
                            dayOfWeek = dayOfWeek,
                            time = (data["TimeSlot"] ?: "").toString(),
                            status = (data["Status"] ?: data["status"] ?: "Booked").toString(),
                            bookedOn = bookedOn,
                            isFirstOfDate = false,
                            rawData = data
                        ),
                        parsedDate = appointmentDate
                    )
                }.sortedBy { it.parsedDate }

                // Mark first of each date group
                val items = mutableListOf<HistoryItem>()
                var lastDate = ""
                for (p in parsed) {
                    val isFirst = p.item.date != lastDate
                    lastDate = p.item.date
                    items.add(p.item.copy(isFirstOfDate = isFirst))
                }

                withContext(Dispatchers.Main) {
                    allItems.clear()
                    allItems.addAll(items)
                    adapter.notifyDataSetChanged()
                    progressBar.visibility = View.GONE
                    updateEmptyState()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    updateEmptyState()
                    Toast.makeText(this@AppointmentHistoryActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun shareAppointment(item: HistoryItem) {
        val message = """
📅 *Appointment Details* 📅

👨‍⚕️ *Doctor:* ${item.doctorName}
🏥 *Clinic:* ${item.clinicName}
📍 *Location:* ${item.location}
📆 *Date:* ${item.dayOfWeek}, ${item.date}
⏰ *Time Slot:* ${item.time}
📋 *Status:* ${item.status}

*Booked on:* ${item.bookedOn}
        """.trimIndent()

        // Try WhatsApp first
        try {
            val encoded = Uri.encode(message)
            val whatsappIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded"))
            startActivity(whatsappIntent)
        } catch (e: Exception) {
            // Fallback to general share
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                putExtra(Intent.EXTRA_SUBJECT, "My Appointment Details")
            }
            startActivity(Intent.createChooser(shareIntent, "Share via"))
        }
    }

    private fun showDetails(item: HistoryItem) {
        AlertDialog.Builder(this)
            .setTitle("Appointment Details")
            .setMessage("""
Doctor: ${item.doctorName}
Specialization: ${item.specialization}
Clinic: ${item.clinicName}
Location: ${item.location}
Date: ${item.dayOfWeek}, ${item.date}
Time: ${item.time}
Status: ${item.status}
Booked on: ${item.bookedOn}
            """.trimIndent())
            .setPositiveButton("Close", null)
            .setNeutralButton("Share") { _, _ -> shareAppointment(item) }
            .show()
    }

    private fun updateEmptyState() {
        if (allItems.isEmpty()) {
            findViewById<View>(R.id.emptyState).visibility = View.VISIBLE
            findViewById<RecyclerView>(R.id.rvAppointments).visibility = View.GONE
        } else {
            findViewById<View>(R.id.emptyState).visibility = View.GONE
            findViewById<RecyclerView>(R.id.rvAppointments).visibility = View.VISIBLE
        }
    }
}
