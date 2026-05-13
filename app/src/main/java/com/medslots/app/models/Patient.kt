package com.medslots.app.models

data class Patient(
    var id: String = "",
    var fullName: String = "",
    var email: String = "",
    var contactNumber: String = "",
    var address: String = "",
    var age: Int = 0,
    var gender: String = "",
    var bloodGroup: String = "",
    var role: String = "patient"
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "fullName" to fullName,
        "name" to fullName,
        "email" to email,
        "contactNumber" to contactNumber,
        "address" to address,
        "age" to age,
        "gender" to gender,
        "bloodGroup" to bloodGroup,
        "role" to role
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): Patient {
            return Patient(
                id = id,
                fullName = (map["fullName"] ?: map["name"] ?: "").toString(),
                email = (map["email"] ?: "").toString(),
                contactNumber = (map["contactNumber"] ?: map["phone"] ?: "").toString(),
                address = (map["address"] ?: "").toString(),
                age = try { (map["age"] ?: 0).toString().toInt() } catch (e: Exception) { 0 },
                gender = (map["gender"] ?: "").toString(),
                bloodGroup = (map["bloodGroup"] ?: "").toString(),
                role = (map["role"] ?: "patient").toString()
            )
        }
    }
}
