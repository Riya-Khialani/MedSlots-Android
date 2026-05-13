package com.medslots.app.models

data class Appointment(
    var id: String = "",
    var doctorName: String = "",
    var doctorEmail: String = "",
    var doctorContact: String = "",
    var patientEmail: String = "",
    var patientContact: String = "",
    var clinicName: String = "",
    var timeSlot: String = "",
    var date: String = "",
    var status: String = "Booked",
    var specialization: String = "",
    var location: String = "",
    var bookedOn: String = "",
    var reason: String = ""
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "ClinicsName" to clinicName,
        "doctorName" to doctorName,
        "doctorEmail" to doctorEmail,
        "doctorContact" to doctorContact,
        "patientContact" to patientContact,
        "TimeSlot" to timeSlot,
        "date" to date,
        "Status" to status,
        "specialization" to specialization,
        "bookedOn" to bookedOn,
        "location" to location,
        "patientEmail" to patientEmail
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): Appointment {
            return Appointment(
                id = id,
                doctorName = (map["doctorName"] ?: "").toString(),
                doctorEmail = (map["doctorEmail"] ?: "").toString(),
                doctorContact = (map["doctorContact"] ?: "").toString(),
                patientEmail = (map["patientEmail"] ?: "").toString(),
                patientContact = (map["patientContact"] ?: "").toString(),
                clinicName = (map["ClinicsName"] ?: map["clinicName"] ?: "").toString(),
                timeSlot = (map["TimeSlot"] ?: "").toString(),
                date = (map["date"] ?: "").toString(),
                status = (map["Status"] ?: map["status"] ?: "Booked").toString(),
                specialization = (map["specialization"] ?: "").toString(),
                location = (map["location"] ?: "").toString(),
                bookedOn = (map["bookedOn"] ?: "").toString(),
                reason = (map["reason"] ?: map["reasonForVisit"] ?: "").toString()
            )
        }
    }
}
