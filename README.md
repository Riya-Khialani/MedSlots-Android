# MedSlots Android Mini Project

MedSlots is a multi-screen Android app for doctor discovery, appointment booking, report upload, and profile management for both patients and doctors.

This README maps your checklist experiments to the features already implemented in this mini project.

## 1) Responsive UI using LinearLayout / ConstraintLayout

Status: Implemented (using LinearLayout-based responsive screens)

- The app uses responsive XML layouts with `LinearLayout`, weighted views (`layout_weight`), `RecyclerView`, and `Scroll/refresh` patterns.
- `ConstraintLayout` is included as a dependency, but current screens are mainly built with `LinearLayout`.

Key files:
- `app/src/main/res/layout/activity_welcome.xml`
- `app/src/main/res/layout/activity_patient_dashboard.xml`
- `app/src/main/res/layout/activity_doctor_dashboard.xml`
- `app/src/main/res/layout/fragment_doctor_home.xml`
- `app/src/main/res/layout/activity_upload_reports.xml`

## 2) Multiple screens using Intents and Fragments

Status: Implemented

- Navigation across many Activities is done with `Intent`.
- Doctor module uses `Fragments` inside `DoctorDashboardActivity`.

Activity examples:
- `WelcomeActivity` -> `DoctorLoginActivity` / `PatientLoginActivity`
- `DoctorLoginActivity` -> `DoctorDashboardActivity`
- `PatientLoginActivity` -> `PatientDashboardActivity`
- `PatientDashboardActivity` -> `DoctorDetailsActivity`, `UploadReportsActivity`, `AppointmentHistoryActivity`, `PatientProfileActivity`

Fragment examples (doctor dashboard tabs):
- `DoctorHomeFragment`
- `DoctorHistoryFragment`
- `DoctorProfileFragment`

Key files:
- `app/src/main/java/com/medslots/app/ui/welcome/WelcomeActivity.kt`
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorDashboardActivity.kt`
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorHomeFragment.kt`
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorHistoryFragment.kt`
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorProfileFragment.kt`
- `app/src/main/AndroidManifest.xml`

## 3) Buttons and gesture handling (event-driven interactions)

Status: Implemented

- Extensive `setOnClickListener` usage for login, signup, booking, refresh, profile edit, share, upload, and navigation.
- Gesture interaction is implemented via `SwipeRefreshLayout` (pull-to-refresh) in doctor home screen.

Key files:
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorHomeFragment.kt`
- `app/src/main/res/layout/fragment_doctor_home.xml`
- `app/src/main/java/com/medslots/app/ui/patient/DoctorDetailsActivity.kt`
- `app/src/main/java/com/medslots/app/ui/patient/AppointmentHistoryActivity.kt`

## 4) Save user data locally using SharedPreferences

Status: Implemented

- `SharedPreferences("MedSlots")` stores user session details such as role, email, and name.
- Used for auto-redirect on app start and fallback user info retrieval.
- Preferences are cleared on logout.

Key files:
- `app/src/main/java/com/medslots/app/ui/auth/DoctorLoginActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/DoctorSignupActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/PatientLoginActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/PatientSignupActivity.kt`
- `app/src/main/java/com/medslots/app/ui/welcome/WelcomeActivity.kt`
- `app/src/main/java/com/medslots/app/ui/patient/PatientProfileActivity.kt`

## 5) Fetch and display data from a REST API

Status: Partially implemented

- REST integration exists through Twilio SMS API using `OkHttp`.
- Appointment booking triggers a POST request to Twilio to send confirmation SMS.

Key files:
- `app/src/main/java/com/medslots/app/services/TwilioService.kt`
- `app/src/main/java/com/medslots/app/ui/patient/DoctorDetailsActivity.kt`

Note:
- Most displayed business data (doctors, appointments, records) is currently fetched from Firebase Firestore (cloud database), not from a separate public REST GET endpoint.

## 6) Database-backed app (SQLite/Room/Core Data)

Status: Implemented with Firebase Firestore (cloud DB), not with Room/SQLite

- Core entities are persisted in Firestore collections like:
  - `doctors`
  - `patients` / `Patient`
  - `appointments`
  - `Records`
- Patient reports are stored in Firebase Storage with metadata in Firestore.

Key files:
- `app/src/main/java/com/medslots/app/services/FirestoreService.kt`
- `app/src/main/java/com/medslots/app/ui/patient/UploadReportsActivity.kt`
- `app/src/main/java/com/medslots/app/ui/patient/PatientDashboardActivity.kt`
- `app/src/main/java/com/medslots/app/ui/doctor/DoctorHomeFragment.kt`

Checklist note:
- If your rubric strictly requires local SQL (`Room`/`SQLite`), that specific experiment is not yet added in this codebase.

## 7) User authentication (login and signup)

Status: Implemented with Firebase Authentication

- Email/password signup and login for both roles:
  - Doctor
  - Patient
- Includes password reset and role-based redirection.

Key files:
- `app/src/main/java/com/medslots/app/ui/auth/DoctorLoginActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/DoctorSignupActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/PatientLoginActivity.kt`
- `app/src/main/java/com/medslots/app/ui/auth/PatientSignupActivity.kt`
- `app/src/main/java/com/medslots/app/ui/welcome/WelcomeActivity.kt`
- `app/build.gradle.kts`

## App Modules Summary

- Authentication: Firebase Auth + role persistence
- Doctor side: dashboard with fragments, upcoming appointments, patient history, editable profile
- Patient side: doctor list, booking, appointment history, report upload, profile management
- Data layer: Firestore + Firebase Storage + Twilio REST SMS

## Build and Run

1. Open project in Android Studio.
2. Ensure Firebase config is present:
   - `google-services.json` in root and `app/` (already present in this project).
3. Sync Gradle and run on emulator/device.

## Optional Improvements for Full Checklist Compliance

If you need strict lab compliance for every item, add:

1. Room/SQLite local database module (for offline cache of doctors/appointments).
2. A dedicated REST GET integration (for example: fetch doctor list from an external API and display in `RecyclerView`).
3. Secure API key handling for Twilio via `local.properties` or encrypted config (avoid hardcoded credentials in source).
