package com.medslots.app.models

data class MedicalRecord(
    var id: String = "",
    var fileName: String = "",
    var fileUrl: String = "",
    var uploadDate: Long = 0L,
    var patientId: String = "",
    var patientName: String = "",
    var fileSize: Long = 0L,
    var fileType: String = "",
    var storagePath: String = ""
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "fileName" to fileName,
        "fileUrl" to fileUrl,
        "uploadDate" to com.google.firebase.Timestamp.now(),
        "patientId" to patientId,
        "patientName" to patientName,
        "fileSize" to fileSize,
        "fileType" to fileType,
        "storagePath" to storagePath
    )

    companion object {
        fun fromMap(id: String, map: Map<String, Any?>): MedicalRecord {
            val timestamp = map["uploadDate"] as? com.google.firebase.Timestamp
            return MedicalRecord(
                id = id,
                fileName = (map["fileName"] ?: "Unknown file").toString(),
                fileUrl = (map["fileUrl"] ?: "").toString(),
                uploadDate = timestamp?.toDate()?.time ?: 0L,
                patientId = (map["patientId"] ?: "").toString(),
                patientName = (map["patientName"] ?: "").toString(),
                fileSize = try { (map["fileSize"] ?: 0).toString().toLong() } catch (e: Exception) { 0L },
                fileType = (map["fileType"] ?: "").toString(),
                storagePath = (map["storagePath"] ?: "").toString()
            )
        }
    }
}
