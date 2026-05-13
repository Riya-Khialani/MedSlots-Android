# MedSlots — Member 1: Backend Services, Data Models & Authentication

## Role: Backend & Core Architecture Developer

---

## 1. Overview of My Contribution

I was responsible for building the **core architecture** of the MedSlots application — the data models that define how information is structured, the backend service layer that handles all communication with Firebase Firestore and external APIs, and the complete authentication flow for both patients and doctors. My work forms the foundation that the other two modules depend on.

---

## 2. Files I Worked On

### 2.1 Data Models (`models/`)

#### `Doctor.kt`
This is the primary data model representing a doctor's profile in the system. I designed it as a Kotlin `data class` with fields for personal information, clinic details, and most importantly — a **date-wise availability map**.

**Key design decision:** Instead of storing availability as simple "Today/Tomorrow" labels, I implemented it as a `MutableMap<String, String>` where:
- Key = actual date string (e.g., `"2026-04-28"`)
- Value = time range (e.g., `"9:00 AM - 1:00 PM"`)

This allows doctors to set availability for **any future date**, not just the next 3 days.

**Helper methods I wrote:**
- `todayStr()`, `tomorrowStr()`, `dayAfterStr()` — return formatted date strings using `SimpleDateFormat`
- `displayDate(dateStr)` — converts `"2026-04-28"` to human-readable `"Mon, Apr 28"`
- `getAvailabilityToday()` — looks up today's date in the availability map
- `toMap()` — converts the Kotlin object to a `Map<String, Any?>` for Firestore storage
- `fromMap()` — parses a Firestore document back into a Doctor object, with **backward compatibility** for legacy field names like `"Current Availaibility"` (handles both old and new data formats)

```kotlin
// Example: How date-wise availability is stored in Firestore
availability: {
    "2026-04-28": "9:00 AM - 1:00 PM",
    "2026-04-29": "10:00 AM - 3:00 PM",
    "2026-04-30": "2:00 PM - 6:00 PM"
}
```

#### `Patient.kt`
Patient data model with fields: `fullName`, `email`, `contactNumber`, `address`, `age`, `gender`, `bloodGroup`, and `role`. The `fromMap()` method handles multiple possible field names (e.g., `"fullName"` or `"name"`, `"contactNumber"` or `"phone"`) to ensure compatibility with data entered from different parts of the app.

#### `Appointment.kt`
Represents a booked appointment. Key fields include `doctorName`, `patientEmail`, `date` (stored as `yyyy-MM-dd`), `timeSlot`, and `status` (either `"Booked"` or `"Done"`). The `toMap()` function maps field names to their Firestore equivalents (e.g., `timeSlot` → `"TimeSlot"`, `clinicName` → `"ClinicsName"`) to maintain consistency with the database schema.

#### `MedicalRecord.kt`
Represents an uploaded medical report file. Handles the conversion of Firestore `Timestamp` objects to Java `Long` timestamps for consistent date formatting across the app.

---

### 2.2 Backend Services (`services/`)

#### `FirestoreService.kt` — The Core Database Layer
This is the **most critical file** in the entire application. Every screen that reads or writes data calls methods from this service. I implemented it as a centralized repository pattern using Kotlin coroutines with `suspend` functions.

**Doctor Operations:**
- `registerDoctor(doctor)` — saves a new doctor profile using Firebase Auth UID as the document ID
- `getDoctorById(doctorId)` — fetches a single doctor's profile
- `getAllDoctors()` — retrieves the entire doctors collection and maps each document to a `Doctor` object
- `updateDoctorField(doctorId, field, value)` — updates a single field (used for toggling booking status)
- `updateDoctorFields(doctorId, fields)` — batch updates multiple fields at once (used when saving profile edits)

**Patient Operations:**
- `registerPatient(patient)` — saves patient profile to both `patients` (by UID) and `Patient` (by email) collections for backward compatibility
- `getPatientByUid(uid)` / `getPatientByEmail(email)` — two lookup methods since different parts of the app reference patients differently

**Appointment Operations:**
- `bookAppointment(appointment)` — creates a new document in the `appointments` collection with auto-generated ID
- `getAppointmentsForDoctor(doctorName, date)` — compound query filtering by doctor name AND date
- `getAppointmentsForPatient(email)` — fetches all appointments for a patient, sorted by date
- `markAppointmentDone(appointmentId)` — updates the `Status` field to `"Done"`

**Record Operations:**
- `addRecord(record)` — saves medical record metadata (file name, URL, upload date)
- `getPatientRecords(email)` — retrieves all records for a specific patient
- `deleteRecord(docId)` — removes a record document

**Design Pattern:** All methods return `Boolean` for write operations and nullable objects for read operations. Every method is wrapped in `try-catch` blocks to prevent crashes — if Firestore is unreachable, the app gracefully degrades instead of crashing.

```kotlin
// Example: How I implemented crash-proof database calls
suspend fun getAllDoctors(): List<Doctor> {
    return try {
        val snapshot = db.collection("doctors").get().await()
        snapshot.documents.mapNotNull { doc ->
            try { Doctor.fromMap(doc.id, doc.data ?: return@mapNotNull null) }
            catch (e: Exception) { null }
        }
    } catch (e: Exception) {
        e.printStackTrace()
        emptyList()  // Return empty list instead of crashing
    }
}
```

#### `TwilioService.kt` — SMS Notification Service
I integrated Twilio's REST API for sending SMS appointment confirmations. This was implemented as a Kotlin `object` (singleton) using OkHttp for HTTP requests.

**How it works:**
1. Takes the patient's phone number and formats it with `+91` prefix for Indian numbers
2. Builds a `FormBody` with `To`, `From`, and `Body` parameters
3. Authenticates via HTTP Basic Auth (Base64-encoded credentials) using `android.util.Base64` (not `java.util.Base64`, which isn't available on all Android versions)
4. Makes a POST request to `https://api.twilio.com/2010-04-01/Accounts/{SID}/Messages.json`
5. Returns `true` on HTTP 200/201, `false` otherwise

**Important note:** Twilio Trial accounts only send SMS to **verified phone numbers**. For the demo, the recipient's number must be added to the Twilio Console → Verified Caller IDs.

#### `CloudinaryService.kt` — Cloud File Storage
Since Firebase Storage requires a paid plan, I implemented Cloudinary as a free alternative (25 GB storage). This service:
1. Reads file bytes from the Android content URI using `ContentResolver`
2. Detects the MIME type automatically
3. Builds a multipart form request with the file, upload preset, and folder name
4. Uploads to Cloudinary's unsigned upload endpoint
5. Parses the JSON response to extract the `secure_url` (public download link)
6. Returns an `UploadResult` data class with success/failure status and the URL

#### `MockDataSeeder.kt` — Demo Data Generator
Seeds 5 realistic Indian doctor profiles into Firestore when the database is empty. Each mock doctor has:
- Real Indian names and city-based locations
- Specializations (Cardiologist, Dermatologist, Pediatrician, etc.)
- GPS coordinates matching their city (for the map feature)
- Date-wise availability for the next 3 days
- Contact numbers and clinic names

---

### 2.3 Authentication Screens (`ui/auth/` & `ui/welcome/`)

#### `WelcomeActivity.kt` — App Entry Point
The first screen the user sees. I implemented **auto-login**: on launch, it checks `FirebaseAuth.getInstance().currentUser`. If a user is already logged in, it reads their role from `SharedPreferences` and redirects them directly to the appropriate dashboard — patients never see the welcome screen again after logging in.

#### `PatientLoginActivity.kt`
- Validates email/password inputs
- Calls `auth.signInWithEmailAndPassword()`
- On success: saves `user_role = "patient"` to SharedPreferences, navigates to `PatientDashboardActivity`
- Implements "Forgot Password" using `auth.sendPasswordResetEmail()`
- Shows/hides a progress spinner during authentication

#### `PatientSignupActivity.kt`
- Validates: empty fields, password match, minimum 6 characters
- Creates Firebase Auth account, then saves role to SharedPreferences **immediately** (so the user isn't blocked)
- Saves the full patient profile to Firestore **in the background** (best-effort pattern — the user can start using the app even if Firestore is slow)

#### `DoctorLoginActivity.kt`
Same architecture as patient login, but navigates to `DoctorDashboardActivity` and saves `user_role = "doctor"`.

#### `DoctorSignupActivity.kt`
The most complex signup screen. Has input fields for: name, email, phone, specialization, qualification, experience, clinic name, and location. Plus **3 availability picker buttons** that show actual dates (e.g., "Set: Mon, Apr 28"). Each button triggers:
1. A `DatePickerDialog` to select the date
2. A `TimePickerDialog` for the start time
3. Another `TimePickerDialog` for the end time
4. The result is stored in the availability map as `"2026-04-28" → "9:00 AM - 1:00 PM"`

---

### 2.4 Application Class

#### `MedSlotsApp.kt`
Registered in `AndroidManifest.xml` as the custom `Application` class. On app startup, it:
1. Initializes Firebase with `FirebaseApp.initializeApp(this)`
2. Enables Firestore **offline persistence** with unlimited cache size — this means the app works even without internet, using locally cached data

---

## 3. Firestore Database Schema (Designed by Me)

```
Firestore (medslots-298b4)
├── doctors/{uid}         → Doctor profiles with date-wise availability maps
├── appointments/{autoId} → Booked appointments with actual date strings
├── patients/{uid}        → Patient profiles (by Firebase UID)
├── Patient/{email}       → Patient profiles (by email, legacy support)
├── Records/{autoId}      → Uploaded medical file metadata
└── users/{uid}           → Generic role lookup records
```

---

## 4. Technical Challenges I Solved

1. **Backward Compatibility:** The old Firestore data used fields like `"Current Availaibility"` (with a typo). My `Doctor.fromMap()` handles both old and new field names seamlessly.

2. **Offline-First Architecture:** Enabled Firestore persistence so the app caches data locally and syncs when online. Users can browse doctors even without internet.

3. **Crash-Proof Services:** Every Firestore call is wrapped in try-catch. If the database is unreachable, the app shows cached data or empty states — it never crashes.

4. **SMS Phone Formatting:** Indian phone numbers can come in many formats (10-digit, with +91, with spaces). My formatter strips all non-digit characters and adds the correct country code.

5. **Free Cloud Storage:** When Firebase Storage required a paid plan, I integrated Cloudinary's free tier as an alternative, using their unsigned upload REST API.
