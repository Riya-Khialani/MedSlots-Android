package com.medslots.app.services

import android.util.Base64
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*

object TwilioService {
    private const val TAG = "TwilioService"

    // Twilio credentials — replace with your own from https://console.twilio.com
    private const val ACCOUNT_SID = "YOUR_TWILIO_ACCOUNT_SID"
    private const val AUTH_TOKEN  = "YOUR_TWILIO_AUTH_TOKEN"
    private const val FROM_NUMBER = "YOUR_TWILIO_PHONE_NUMBER"

    suspend fun sendSms(to: String, message: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                // Format phone number — add +91 for Indian numbers if needed
                var formattedTo = to.replace(Regex("[^\\d+]"), "") // remove spaces, dashes etc.
                if (!formattedTo.startsWith("+")) {
                    formattedTo = if (formattedTo.length == 10) "+91$formattedTo" else "+$formattedTo"
                }

                Log.d(TAG, "Sending SMS to: $formattedTo")
                Log.d(TAG, "Message: $message")

                val client = OkHttpClient.Builder()
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .build()

                val url = "https://api.twilio.com/2010-04-01/Accounts/$ACCOUNT_SID/Messages.json"

                // Use Android Base64 (works on all API levels)
                val credentials = Base64.encodeToString(
                    "$ACCOUNT_SID:$AUTH_TOKEN".toByteArray(),
                    Base64.NO_WRAP
                )

                val body = FormBody.Builder()
                    .add("To", formattedTo)
                    .add("From", FROM_NUMBER)
                    .add("Body", message)
                    .build()

                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Basic $credentials")
                    .post(body)
                    .build()

                val response = client.newCall(request).execute()
                val responseBody = response.body?.string() ?: ""

                Log.d(TAG, "Twilio response code: ${response.code}")
                Log.d(TAG, "Twilio response body: $responseBody")

                if (response.code == 201 || response.code == 200) {
                    Log.d(TAG, "SMS sent successfully!")
                    true
                } else {
                    Log.e(TAG, "SMS failed — code: ${response.code}, body: $responseBody")
                    false
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception sending SMS", e)
                false
            }
        }
    }
}
