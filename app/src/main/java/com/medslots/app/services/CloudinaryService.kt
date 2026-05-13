package com.medslots.app.services

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import org.json.JSONObject
import java.io.IOException

object CloudinaryService {
    private const val TAG = "CloudinaryService"

    private const val CLOUD_NAME = "ddlujzwiq"           
    private const val UPLOAD_PRESET = "medslots_uploads"  

    private const val UPLOAD_URL = "https://api.cloudinary.com/v1_1/$CLOUD_NAME/auto/upload"

    data class UploadResult(
        val success: Boolean,
        val url: String = "",
        val publicId: String = "",
        val fileSize: Long = 0,
        val error: String = ""
    )


    suspend fun uploadFile(context: Context, uri: Uri, fileName: String): UploadResult {
        return withContext(Dispatchers.IO) {
            try {
                // Read file bytes from content URI
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: return@withContext UploadResult(false, error = "Cannot read file")
                val fileBytes = inputStream.readBytes()
                inputStream.close()

                Log.d(TAG, "Uploading $fileName (${fileBytes.size} bytes) to Cloudinary...")

                // Determine MIME type
                val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"

                // Build multipart request
                val requestBody = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", UPLOAD_PRESET)
                    .addFormDataPart("folder", "medslots_reports")  // organize in a folder
                    .addFormDataPart(
                        "file",
                        fileName,
                        RequestBody.create(mimeType.toMediaType(), fileBytes)
                    )
                    .build()

                val client = OkHttpClient.Builder()
                    .connectTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                    .build()

                val request = Request.Builder()
                    .url(UPLOAD_URL)
                    .post(requestBody)
                    .build()

                val response = client.newCall(request).execute()
                val responseBody = response.body?.string() ?: ""

                Log.d(TAG, "Cloudinary response: ${response.code}")

                if (response.isSuccessful) {
                    val json = JSONObject(responseBody)
                    val secureUrl = json.optString("secure_url", "")
                    val publicId = json.optString("public_id", "")
                    val bytes = json.optLong("bytes", fileBytes.size.toLong())

                    Log.d(TAG, "✓ Upload success: $secureUrl")

                    UploadResult(
                        success = true,
                        url = secureUrl,
                        publicId = publicId,
                        fileSize = bytes
                    )
                } else {
                    val errorMsg = try {
                        JSONObject(responseBody).optJSONObject("error")?.optString("message") ?: responseBody
                    } catch (_: Exception) { responseBody }

                    Log.e(TAG, "Upload failed: $errorMsg")
                    UploadResult(false, error = errorMsg)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Upload exception", e)
                UploadResult(false, error = e.message ?: "Unknown error")
            }
        }
    }


    suspend fun deleteFile(publicId: String): Boolean {
        Log.d(TAG, "Delete requested for: $publicId (Firestore record only)")
        return true
    }
}
