package com.medslots.app.models

import java.text.SimpleDateFormat
import java.util.*

data class Doctor(
    var id: String = "",
    var fullName: String = "",
    var email: String = "",
    var contactNo: String = "",
    var clinicName: String = "",
    var location: String = "",
    var specialization: String = "General",
    var qualification: String = "",
    var experience: String = "",
    // Date-wise availability stored as "yyyy-MM-dd" -> "9:00 AM - 1:00 PM"
    var availability: MutableMap<String, String> = mutableMapOf(),
    var profilePicture: String = "",
    var bookingEnabled: Boolean = true,
    var role: String = "doctor",
    var latitude: Double = 0.0,
    var longitude: Double = 0.0
) {
    /** Get availability for a specific date string (yyyy-MM-dd) */
    fun getAvailabilityForDate(dateStr: String): String {
        return availability[dateStr] ?: "Not Set"
    }

    /** Convenience: get availability for today/tomorrow/day-after using actual dates */
    fun getAvailabilityToday(): String = getAvailabilityForDate(todayStr())
    fun getAvailabilityTomorrow(): String = getAvailabilityForDate(tomorrowStr())
    fun getAvailabilityDayAfter(): String = getAvailabilityForDate(dayAfterStr())

    fun toMap(): Map<String, Any?> = mapOf(
        "fullName" to fullName,
        "email" to email,
        "contactNo" to contactNo,
        "clinicName" to clinicName,
        "location" to location,
        "specialization" to specialization,
        "qualification" to qualification,
        "experience" to experience,
        "availability" to availability,
        // Legacy fields for backward compatibility
        "Current Availaibility" to getAvailabilityToday(),
        "Tommorows Availaibility" to getAvailabilityTomorrow(),
        "Day After Tommorows Availaibility" to getAvailabilityDayAfter(),
        "profile_picture" to profilePicture,
        "booking_enabled" to bookingEnabled,
        "role" to role,
        "latitude" to latitude,
        "longitude" to longitude
    )

    companion object {
        private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        fun todayStr(): String = dateFormat.format(Date())
        fun tomorrowStr(): String {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
            return dateFormat.format(cal.time)
        }
        fun dayAfterStr(): String {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 2) }
            return dateFormat.format(cal.time)
        }
        fun dateStr(daysFromNow: Int): String {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, daysFromNow) }
            return dateFormat.format(cal.time)
        }
        fun displayDate(dateStr: String): String {
            return try {
                val date = dateFormat.parse(dateStr)
                val display = SimpleDateFormat("EEE, MMM dd", Locale.getDefault())
                display.format(date!!)
            } catch (_: Exception) { dateStr }
        }

        @Suppress("UNCHECKED_CAST")
        fun fromMap(id: String, map: Map<String, Any?>): Doctor {
            // Parse date-wise availability map
            val availMap = mutableMapOf<String, String>()
            val rawAvail = map["availability"]
            if (rawAvail is Map<*, *>) {
                rawAvail.forEach { (k, v) ->
                    if (k is String && v is String) availMap[k] = v
                }
            }
            // If no date-wise map, migrate legacy fields
            if (availMap.isEmpty()) {
                val today = (map["Current Availaibility"] ?: map["currentAvailability"] ?: "").toString()
                val tomorrow = (map["Tommorows Availaibility"] ?: map["tommorowsAvailability"] ?: "").toString()
                val dayAfter = (map["Day After Tommorows Availaibility"] ?: "").toString()
                if (today.isNotEmpty() && today != "Not Set") availMap[todayStr()] = today
                if (tomorrow.isNotEmpty() && tomorrow != "Not Set") availMap[tomorrowStr()] = tomorrow
                if (dayAfter.isNotEmpty() && dayAfter != "Not Set") availMap[dayAfterStr()] = dayAfter
            }

            return Doctor(
                id = id,
                fullName = (map["fullName"] ?: map["name"] ?: "").toString(),
                email = (map["email"] ?: "").toString(),
                contactNo = (map["contactNo"] ?: map["phone"] ?: "").toString(),
                clinicName = (map["clinicName"] ?: "").toString(),
                location = (map["location"] ?: "").toString(),
                specialization = (map["specialization"] ?: "General").toString(),
                qualification = (map["qualification"] ?: "").toString(),
                experience = (map["experience"] ?: "").toString(),
                availability = availMap,
                profilePicture = (map["profile_picture"] ?: map["profileImage"] ?: "").toString(),
                bookingEnabled = map["booking_enabled"] as? Boolean ?: true,
                role = (map["role"] ?: "doctor").toString(),
                latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
                longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }
}
