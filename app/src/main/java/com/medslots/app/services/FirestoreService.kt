package com.medslots.app.services

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.medslots.app.models.Doctor
import com.medslots.app.models.Patient
import com.medslots.app.models.Appointment
import kotlinx.coroutines.tasks.await

class FirestoreService {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // ===================== DOCTOR OPERATIONS =====================

    suspend fun registerDoctor(doctor: Doctor): Boolean {
        return try {
            val userId = auth.currentUser?.uid ?: return false
            doctor.id = userId
            db.collection("doctors").document(userId).set(doctor.toMap()).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getDoctorById(doctorId: String): Doctor? {
        return try {
            val doc = db.collection("doctors").document(doctorId).get().await()
            if (doc.exists()) {
                Doctor.fromMap(doc.id, doc.data ?: emptyMap())
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getAllDoctors(): List<Doctor> {
        return try {
            val snapshot = db.collection("doctors").get().await()
            snapshot.documents.map { doc ->
                Doctor.fromMap(doc.id, doc.data ?: emptyMap())
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun updateDoctorField(doctorId: String, field: String, value: Any): Boolean {
        return try {
            db.collection("doctors").document(doctorId).update(field, value).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun updateDoctorFields(doctorId: String, fields: Map<String, Any?>): Boolean {
        return try {
            db.collection("doctors").document(doctorId).update(fields).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ===================== PATIENT OPERATIONS =====================

    suspend fun registerPatient(patient: Patient): Boolean {
        return try {
            val userId = auth.currentUser?.uid ?: return false
            patient.id = userId
            // Save in both collections for compatibility
            db.collection("patients").document(userId).set(patient.toMap()).await()
            if (patient.email.isNotEmpty()) {
                db.collection("Patient").document(patient.email).set(patient.toMap()).await()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getPatientByUid(uid: String): Patient? {
        return try {
            val doc = db.collection("patients").document(uid).get().await()
            if (doc.exists()) {
                Patient.fromMap(doc.id, doc.data ?: emptyMap())
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun getPatientByEmail(email: String): Patient? {
        return try {
            val doc = db.collection("Patient").document(email).get().await()
            if (doc.exists()) {
                Patient.fromMap(doc.id, doc.data ?: emptyMap())
            } else null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun updatePatientProfile(uid: String, email: String, data: Map<String, Any?>): Boolean {
        return try {
            db.collection("patients").document(uid).set(data, SetOptions.merge()).await()
            if (email.isNotEmpty()) {
                db.collection("Patient").document(email).set(data, SetOptions.merge()).await()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ===================== APPOINTMENT OPERATIONS =====================

    suspend fun bookAppointment(appointment: Appointment): Boolean {
        return try {
            val docRef = db.collection("appointments").add(appointment.toMap()).await()
            // Also add to user's myAppointments
            if (appointment.patientEmail.isNotEmpty()) {
                db.collection("users").document(appointment.patientEmail)
                    .collection("myAppointments").add(appointment.toMap()).await()
                // Update user's phone
                db.collection("users").document(appointment.patientEmail)
                    .set(mapOf("phone" to appointment.patientContact), SetOptions.merge()).await()
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getAppointmentsForDoctor(doctorName: String, date: String): List<Appointment> {
        return try {
            val snapshot = db.collection("appointments")
                .whereEqualTo("doctorName", doctorName)
                .whereEqualTo("date", date)
                .get().await()
            snapshot.documents.map { doc ->
                Appointment.fromMap(doc.id, doc.data ?: emptyMap())
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun getAppointmentsForPatient(patientEmail: String): List<Appointment> {
        return try {
            val snapshot = db.collection("appointments")
                .whereEqualTo("patientEmail", patientEmail)
                .get().await()
            snapshot.documents.map { doc ->
                Appointment.fromMap(doc.id, doc.data ?: emptyMap())
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun markAppointmentDone(appointmentId: String): Boolean {
        return try {
            db.collection("Appointment").document(appointmentId)
                .update("Status", "Done").await()
            true
        } catch (e: Exception) {
            try {
                db.collection("appointments").document(appointmentId)
                    .update("Status", "Done").await()
                true
            } catch (e2: Exception) {
                e2.printStackTrace()
                false
            }
        }
    }

    suspend fun addRecord(record: Map<String, Any?>): Boolean {
        return try {
            db.collection("Records").add(record).await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun getPatientRecords(patientEmail: String): List<Map<String, Any?>> {
        return try {
            val snapshot = db.collection("Records")
                .whereEqualTo("patientId", patientEmail)
                .get().await()
            snapshot.documents.map { doc ->
                val data = doc.data?.toMutableMap() ?: mutableMapOf()
                data["id"] = doc.id
                data
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun deleteRecord(recordId: String): Boolean {
        return try {
            db.collection("Records").document(recordId).delete().await()
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    // ===================== HISTORY OPERATIONS =====================

    suspend fun getDoctorHistory(doctorId: String): List<Map<String, Any?>> {
        return try {
            val snapshot = db.collection("Records")
                .whereEqualTo("DoctorId", doctorId)
                .get().await()
            snapshot.documents.map { doc ->
                val data = doc.data?.toMutableMap() ?: mutableMapOf()
                data["id"] = doc.id
                data
            }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
