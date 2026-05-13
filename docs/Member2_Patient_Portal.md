# MedSlots — Member 2: Patient Portal & Features

## Role: Patient Experience Developer

---

## 1. Overview of My Contribution

I was responsible for designing and developing the **complete patient-facing side** of the MedSlots application. This includes the patient dashboard where users browse and search for doctors, the appointment booking flow with date/time selection, the GPS-based nearby doctors map using OpenStreetMap, the medical report upload system, the appointment history viewer, and the patient profile management screen. My work ensures that patients have a smooth, intuitive experience from login to booking to viewing their records.

---

## 2. Files I Worked On

### 2.1 Patient Dashboard — `PatientDashboardActivity.kt`

This is the **main home screen** for patients and the most complex activity I built. Here is what it does:

**Loading Doctor List:**
When the screen opens, it calls `FirestoreService.getAllDoctors()` to fetch all registered doctors from the Firestore database. The response is displayed in a `RecyclerView` using the `DoctorListAdapter`. If the database returns zero doctors, it automatically triggers the `MockDataSeeder` to populate demo data. If even that fails (e.g., no internet), it falls back to a **hardcoded list of 5 Indian doctors** embedded in the activity code — this ensures the demo always works.

```kotlin
// Three-layer fallback strategy for loading doctors
1. Firestore database → primary source
2. MockDataSeeder → seeds demo data if database is empty  
3. Hardcoded list → last resort if no internet
```

**Search Functionality:**
I implemented a `SearchView` in the toolbar that filters the doctor list in real-time. The search matches against four fields simultaneously:
- Doctor name (e.g., "Anika")
- Specialization (e.g., "Cardiologist")
- Location (e.g., "Mumbai")
- Clinic name (e.g., "City Care")

The filtering is case-insensitive and updates the RecyclerView instantly as the user types.

**Welcome Message:**
Displays a personalized greeting. It first reads the patient's name from `SharedPreferences` for instant display, then asynchronously updates from Firestore to get the latest name.

**Bottom Navigation:**
Implements a `BottomNavigationView` with 4 tabs: Dashboard, Map, Reports, Profile. Each tab navigates to the corresponding activity using Android `Intent`.

**Gesture Controls:**
- **Double-tap to refresh:** I used `GestureDetector.SimpleOnGestureListener.onDoubleTap()` to detect double-tap events on the doctor list area. When triggered, it reloads the doctor list from Firestore.
- **Activity transitions:** Smooth slide-in/slide-out animations using `overridePendingTransition()` when navigating between screens.

**Notification Badge:**
The notification bell icon shows a badge count of the patient's total appointments, fetched from Firestore.

---

### 2.2 Appointment Booking — `DoctorDetailsActivity.kt`

This is the core booking engine of the application. When a patient taps on a doctor card from the dashboard, this activity opens with the doctor's full details.

**Doctor Information Display:**
Shows the doctor's name, specialization, qualification, experience, clinic name, location, and contact number. The profile picture is loaded using the `Glide` library with a placeholder avatar.

**Date-Wise Availability Tabs:**
I implemented 3 `MaterialButton` tabs that show **actual dates** (e.g., "Mon, Apr 28", "Tue, Apr 29", "Wed, Apr 30") instead of generic "Today/Tomorrow" labels. Each tab dynamically looks up the doctor's availability map for that specific date. If the doctor has set availability for that date, the screen shows the time range (e.g., "Available: 9:00 AM - 1:00 PM"). If not, it shows "No availability set for this date."

**Time Slot Generation:**
When a date with availability is selected, I generate **15-minute interval time slots** from the doctor's available time range. For example, if the doctor is available from "9:00 AM - 1:00 PM", the spinner will show:
- 9:00 AM - 9:15 AM
- 9:15 AM - 9:30 AM
- 9:30 AM - 9:45 AM
- ... (and so on until 12:45 PM - 1:00 PM)

This involves parsing the AM/PM time strings, converting them to 24-hour format for calculation, generating intervals, and converting back to 12-hour format for display.

**Booking Process:**
When the user taps "Book Appointment":
1. Validates that a time slot is selected and contact number is entered
2. Creates an `Appointment` object with all details
3. Saves it to the Firestore `appointments` collection via `FirestoreService.bookAppointment()`
4. Attempts to send an SMS confirmation via `TwilioService.sendSms()` (best-effort, non-blocking)
5. Shows a success toast regardless of SMS result (for reliable demo experience)

**Gesture: Swipe to Switch Dates:**
I implemented `GestureDetector` with `onFling()` detection. Swiping left moves to the next date tab, swiping right moves to the previous one. The velocity threshold is set to 100 pixels to avoid accidental triggers.

**Keyboard Management:**
The activity automatically hides the soft keyboard when the user taps the "Book" button, using `InputMethodManager`, for a cleaner UX.

---

### 2.3 GPS Nearby Doctors Map — `NearbyDoctorsMapActivity.kt`

This is a completely new feature I built from scratch. It shows doctors on an interactive map so patients can find nearby clinics.

**Technology Choice:**
I used **OSMDroid** (OpenStreetMap for Android) instead of Google Maps because:
- It requires **no API key** (saving setup time and cost)
- It is completely free and open-source
- It provides the same core functionality (tiles, markers, zoom, gestures)

**GPS Location:**
I integrated Google Play Services `FusedLocationProviderClient` to get the user's current GPS coordinates. The activity:
1. Checks for `ACCESS_FINE_LOCATION` permission at runtime
2. Requests location updates with high accuracy
3. Centers the map on the user's position when available
4. Shows a "My Location" button to re-center

**Doctor Markers:**
Fetches all doctors from Firestore, reads their `latitude` and `longitude` fields, and places interactive markers on the map. Each marker shows the doctor's name when tapped, and a popup displays their specialization, clinic, and phone number.

If doctors don't have GPS coordinates in Firestore, I created **fallback coordinates** for major Indian cities (Mumbai, Delhi, Bangalore, Chennai, Kolkata) so the map always has markers for the demo.

**Map Controls:**
- `setMultiTouchControls(true)` — enables pinch-to-zoom gesture
- `CompassOverlay` — shows a compass in the corner
- `ScaleBarOverlay` — shows the current map scale
- Default zoom level set to 12 (city-level view)

**Layout:** The map layout (`activity_nearby_doctors_map.xml`) has a toolbar with a back button and an info bar showing "Pinch to zoom • Tap markers for info".

---

### 2.4 Medical Reports Upload — `UploadReportsActivity.kt`

This screen allows patients to upload and manage medical report files (PDFs, images, documents).

**File Selection:**
Uses `ActivityResultContracts.GetContent()` to open the Android system file picker. The picker is configured to accept all file types (`*/*`).

**File Name Resolution:**
I query the `ContentResolver` with `OpenableColumns.DISPLAY_NAME` to get the real file name (e.g., "blood_report.pdf") instead of the raw content URI path.

**Upload to Cloudinary:**
When a file is selected:
1. The upload progress layout becomes visible with an indeterminate progress bar
2. The file URI is sent to `CloudinaryService.uploadFile()` which handles the multipart upload
3. On success, the returned `secure_url` is saved as a Firestore record with metadata (file name, size, type, date)
4. On failure, an error message is shown to the user

**Report List:**
Uploaded reports are displayed in a `RecyclerView` using `ReportListAdapter`. Each item shows:
- File icon based on file type
- File name and size (formatted as KB/MB)
- Upload date
- "View" button — opens the Cloudinary URL in the device's default browser/viewer
- "Delete" button — shows a confirmation dialog, then removes the Firestore record

**Empty State:** When no reports exist, a friendly "No reports uploaded yet" message with an icon is shown instead of a blank screen.

---

### 2.5 Appointment History — `AppointmentHistoryActivity.kt`

Shows all of the patient's past and upcoming appointments.

**Data Loading:**
Queries Firestore for all appointments where `patientEmail` matches the current user. Results are sorted chronologically with date section headers.

**Appointment Cards:**
Each card shows the doctor name, clinic, time slot, date, and a status badge:
- Blue badge = "Booked" (upcoming)
- Green badge = "Done" (completed)

**Share Feature:**
Each appointment has a share button that formats the appointment details as text and opens a `WhatsApp` share intent, allowing patients to share appointment info with family members.

**Detail Dialog:**
Tapping an appointment card opens a detailed view with all appointment information.

---

### 2.6 Patient Profile — `PatientProfileActivity.kt`

Allows patients to view and edit their personal information.

**Data Loading:**
Loads profile from Firestore (tries by UID first, then by email). Falls back to `SharedPreferences` values if Firestore is unreachable.

**Editable Fields:**
Name, contact number, address, age, gender (dropdown), blood group (dropdown).

**Saving:**
On save, updates are written to both the `patients` collection (by UID) and the `Patient` collection (by email) to maintain backward compatibility.

---

### 2.7 Patient Adapters

#### `DoctorListAdapter.kt`
Binds doctor data to list cards on the dashboard. Shows:
- Doctor name and specialization
- Clinic name and location
- Today's availability (reads from the date-wise map using `getAvailabilityToday()`)
- A green/red dot indicating booking status (`bookingEnabled`)
- Touch ripple effect using `selectableItemBackground` for interactive feedback

#### `ReportListAdapter.kt`
Displays medical reports in the upload screen. Formats file sizes (bytes → KB/MB), formats upload dates using `SimpleDateFormat`, and wires up View/Delete button click listeners.

---

## 3. XML Layouts I Created

| Layout File | Purpose |
|---|---|
| `activity_patient_dashboard.xml` | Welcome header, search bar, doctor RecyclerView, bottom navigation |
| `activity_doctor_details.xml` | Doctor info card, 3 date tab buttons, time slot spinner, booking form |
| `activity_nearby_doctors_map.xml` | Toolbar + OpenStreetMap MapView + info bar |
| `activity_upload_reports.xml` | Patient info, upload progress bar, report list, "Add Reports" button |
| `activity_appointment_history.xml` | Toolbar, appointment list, empty state view |
| `activity_patient_profile.xml` | Editable profile form fields, bottom navigation |
| `item_doctor.xml` | Doctor card layout with avatar, info, availability, arrow |
| `item_report.xml` | Report file card with icon, name, size, View/Delete buttons |
| `item_appointment_history.xml` | History card with date header, doctor info, status badge |

---

## 4. Technical Challenges I Solved

1. **Three-Layer Data Fallback:** Ensured the doctor list always has data by implementing Firestore → MockSeeder → Hardcoded fallback chain.

2. **Time Slot Generation Algorithm:** Parsing AM/PM time strings, calculating 15-minute intervals, and handling edge cases like noon (12:00 PM) and midnight crossovers.

3. **GPS Permission Handling:** Implemented runtime permission requests with graceful degradation — the map works with hardcoded markers even if the user denies location permission.

4. **Real File Name Resolution:** Android content URIs don't directly expose file names, so I query the ContentResolver metadata cursor to get the actual display name.

5. **Swipe Gesture on Date Tabs:** Coordinated gesture detection with tab button state management to ensure visual feedback matches the swipe direction.
