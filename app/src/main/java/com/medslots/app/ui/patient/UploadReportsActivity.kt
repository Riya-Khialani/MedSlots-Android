package com.medslots.app.ui.patient

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.firebase.auth.FirebaseAuth
import com.medslots.app.R
import com.medslots.app.adapters.ReportListAdapter
import com.medslots.app.services.CloudinaryService
import com.medslots.app.services.FirestoreService
import kotlinx.coroutines.*

class UploadReportsActivity : AppCompatActivity() {
    private val firestoreService = FirestoreService()
    private val auth = FirebaseAuth.getInstance()
    private val reports = mutableListOf<Map<String, Any?>>()
    private lateinit var adapter: ReportListAdapter
    private var patientName = ""

    private val filePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { uploadFile(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_upload_reports)

        adapter = ReportListAdapter(reports,
            onView = { viewFile(it) },
            onDelete = { deleteFile(it) }
        )

        findViewById<RecyclerView>(R.id.rvReports).apply {
            layoutManager = LinearLayoutManager(this@UploadReportsActivity)
            adapter = this@UploadReportsActivity.adapter
        }

        findViewById<ImageView>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageView>(R.id.btnRefresh).setOnClickListener { loadData() }
        findViewById<MaterialButton>(R.id.btnAddReports).setOnClickListener {
            filePicker.launch("*/*")
        }

        // Bottom nav
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)
        bottomNav.selectedItemId = R.id.nav_reports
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
                R.id.nav_reports -> true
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
        val email = auth.currentUser?.email
            ?: getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_email", "") ?: ""
        if (email.isEmpty()) return
        val progressBar = findViewById<ProgressBar>(R.id.progressBar)
        progressBar.visibility = View.VISIBLE

        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Load patient info
                val uid = auth.currentUser?.uid ?: ""
                val patient = try { firestoreService.getPatientByUid(uid) } catch (_: Exception) { null }
                    ?: try { firestoreService.getPatientByEmail(email) } catch (_: Exception) { null }
                patientName = patient?.fullName
                    ?: getSharedPreferences("MedSlots", MODE_PRIVATE).getString("user_name", "") ?: ""

                // Load reports
                val fetchedReports = try { firestoreService.getPatientRecords(email) } catch (_: Exception) { emptyList() }

                withContext(Dispatchers.Main) {
                    findViewById<TextView>(R.id.tvPatientName).text = patientName.ifEmpty { "Patient" }
                    findViewById<TextView>(R.id.tvPatientEmail).text = email

                    reports.clear()
                    reports.addAll(fetchedReports)
                    adapter.notifyDataSetChanged()

                    findViewById<TextView>(R.id.tvFileCount).text = "${reports.size} files"
                    progressBar.visibility = View.GONE
                    updateEmptyState()
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    updateEmptyState()
                }
            }
        }
    }

    private fun uploadFile(uri: Uri) {
        val email = auth.currentUser?.email ?: return
        val fileName = getFileName(uri)

        val layoutProgress = findViewById<LinearLayout>(R.id.layoutUploadProgress)
        val tvProgress = findViewById<TextView>(R.id.tvUploadProgress)
        val progressUpload = findViewById<ProgressBar>(R.id.progressUpload)
        layoutProgress.visibility = View.VISIBLE
        tvProgress.text = "Uploading to cloud..."
        progressUpload.isIndeterminate = true
        findViewById<MaterialButton>(R.id.btnAddReports).isEnabled = false

        CoroutineScope(Dispatchers.IO).launch {
            // Upload to Cloudinary (free cloud storage!)
            val result = CloudinaryService.uploadFile(this@UploadReportsActivity, uri, fileName)

            if (result.success) {
                // Save record to Firestore with Cloudinary URL
                val record = mapOf(
                    "fileName" to fileName,
                    "fileUrl" to result.url,
                    "uploadDate" to com.google.firebase.Timestamp.now(),
                    "patientId" to email,
                    "patientName" to patientName,
                    "fileSize" to result.fileSize,
                    "fileType" to fileName.substringAfterLast('.', ""),
                    "storagePath" to result.publicId,
                    "storageProvider" to "cloudinary"
                )

                try {
                    firestoreService.addRecord(record)
                } catch (e: Exception) {
                    android.util.Log.e("UploadReports", "Record save failed", e)
                }

                withContext(Dispatchers.Main) {
                    layoutProgress.visibility = View.GONE
                    findViewById<MaterialButton>(R.id.btnAddReports).isEnabled = true
                    Toast.makeText(this@UploadReportsActivity,
                        "✓ $fileName uploaded successfully!", Toast.LENGTH_SHORT).show()
                    loadData()
                }
            } else {
                withContext(Dispatchers.Main) {
                    layoutProgress.visibility = View.GONE
                    findViewById<MaterialButton>(R.id.btnAddReports).isEnabled = true
                    Toast.makeText(this@UploadReportsActivity,
                        "Upload failed: ${result.error}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun getFileName(uri: Uri): String {
        // Try to get real file name from content resolver
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    return cursor.getString(nameIndex)
                }
            }
        } catch (_: Exception) {}
        // Fallback
        return uri.lastPathSegment?.substringAfterLast('/') ?: "report_${System.currentTimeMillis()}"
    }

    private fun viewFile(report: Map<String, Any?>) {
        val url = report["fileUrl"]?.toString()
        if (url.isNullOrEmpty()) {
            Toast.makeText(this, "No file URL available", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            Toast.makeText(this, "Cannot open file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteFile(position: Int) {
        if (position < 0 || position >= reports.size) return
        val report = reports[position]
        val fileName = report["fileName"]?.toString() ?: "file"
        val docId = report["id"]?.toString() ?: return

        AlertDialog.Builder(this)
            .setTitle("Delete File")
            .setMessage("Delete \"$fileName\"?")
            .setPositiveButton("Delete") { _, _ ->
                CoroutineScope(Dispatchers.IO).launch {
                    // Delete Firestore record
                    firestoreService.deleteRecord(docId)

                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@UploadReportsActivity, "✓ $fileName deleted", Toast.LENGTH_SHORT).show()
                        loadData()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateEmptyState() {
        if (reports.isEmpty()) {
            findViewById<View>(R.id.emptyState).visibility = View.VISIBLE
            findViewById<RecyclerView>(R.id.rvReports).visibility = View.GONE
        } else {
            findViewById<View>(R.id.emptyState).visibility = View.GONE
            findViewById<RecyclerView>(R.id.rvReports).visibility = View.VISIBLE
        }
    }
}
